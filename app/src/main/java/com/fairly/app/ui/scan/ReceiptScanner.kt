package com.fairly.app.ui.scan

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult

/**
 * Google's ML Kit Document Scanner: opens a full-screen camera that finds the receipt's
 * edges, crops it and flattens perspective. It runs through Google Play services, so the
 * app needs no CAMERA permission and never handles the live camera feed itself.
 *
 * Returns a function that starts a scan. Exactly one of the callbacks fires per scan.
 */
@Composable
fun rememberReceiptScanner(
    onScanned: (Uri) -> Unit,
    onCancelled: () -> Unit,
    onError: (String) -> Unit,
): () -> Unit {
    val context = LocalContext.current
    val scanned by rememberUpdatedState(onScanned)
    val cancelled by rememberUpdatedState(onCancelled)
    val failed by rememberUpdatedState(onError)

    val scanner = remember {
        GmsDocumentScanning.getClient(
            GmsDocumentScannerOptions.Builder()
                .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL) // includes cleanup filters
                .setGalleryImportAllowed(true) // let people pick a photo they already took
                .setPageLimit(1) // one receipt per scan
                .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG)
                .build()
        )
    }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode != Activity.RESULT_OK) {
            cancelled()
            return@rememberLauncherForActivityResult
        }
        val uri = GmsDocumentScanningResult.fromActivityResultIntent(result.data)
            ?.pages?.firstOrNull()?.imageUri
        if (uri != null) scanned(uri)
        else failed("The scan didn't come back. Try again, or type the receipt in instead.")
    }

    return remember(scanner, launcher) {
        val start: () -> Unit = {
            val activity = context.findActivity()
            if (activity == null) {
                failed("The scanner couldn't start. Try again.")
            } else {
                scanner.getStartScanIntent(activity)
                    .addOnSuccessListener { sender ->
                        launcher.launch(IntentSenderRequest.Builder(sender).build())
                    }
                    .addOnFailureListener {
                        // Usually: Google Play services is missing/outdated, or the scanner
                        // module is still downloading on first use.
                        failed(
                            "The scanner isn't available on this phone right now. " +
                                "Check Google Play services is up to date, or type the receipt in instead."
                        )
                    }
            }
        }
        start
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
