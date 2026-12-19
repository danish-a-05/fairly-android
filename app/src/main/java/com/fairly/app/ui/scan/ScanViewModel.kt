package com.fairly.app.ui.scan

import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import com.fairly.app.core.parse.ReceiptParser
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fairly.app.data.expenses.ExpenseRepository
import com.fairly.app.data.ocr.ReceiptTextReader
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface ScanState {
    data object Idle : ScanState
    /** [step] indexes the progress messages shown on the Scan screen. */
    data class Working(val step: Int) : ScanState
    data class Failed(val message: String) : ScanState
}

/**
 * Drives Scan → Review: takes the photo from the document scanner, reads its text,
 * and builds the draft receipt. Lives in a ViewModel so rotating the phone mid-scan
 * doesn't restart or lose the work.
 */
@HiltViewModel
class ScanViewModel @Inject constructor(
    private val repo: ExpenseRepository,
    private val reader: ReceiptTextReader,
) : ViewModel() {

    private val _state = MutableStateFlow<ScanState>(ScanState.Idle)
    val state: StateFlow<ScanState> = _state.asStateFlow()

    private val _finished = Channel<Unit>(Channel.BUFFERED)
    /** Emits once the draft is ready and the app should move to the Review screen. */
    val finished: Flow<Unit> = _finished.receiveAsFlow()

    fun onScanned(imageUri: Uri, groupId: String?) {
        if (_state.value is ScanState.Working) return // ignore a double delivery
        viewModelScope.launch {
            _state.value = ScanState.Working(step = 0)
            val ocr = try {
                reader.read(imageUri)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = ScanState.Failed(
                    "We couldn't open that photo. Try scanning again, or type the receipt in instead."
                )
                return@launch
            }
            if (ocr.isEmpty) {
                _state.value = ScanState.Failed(
                    "We couldn't find any text on that photo. Try again in better light with the whole receipt in frame."
                )
                return@launch
            }

            _state.value = ScanState.Working(step = 1)
            val parsed = withContext(Dispatchers.Default) { ReceiptParser.parse(ocr) }

            // "Checking the total": the parser has already reconciled items against the
            // printed total; the short pause just lets the step be read.
            _state.value = ScanState.Working(step = 2); delay(250)

            repo.startDraftFromScan(groupId, imageUri.toString(), ocr, parsed)
            _state.value = ScanState.Idle
            _finished.send(Unit)
        }
    }

    fun onScanError(message: String) {
        _state.value = ScanState.Failed(message)
    }

    fun clearError() {
        if (_state.value is ScanState.Failed) _state.value = ScanState.Idle
    }
}
