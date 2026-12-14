package com.fairly.app.core.security

import android.os.SystemClock
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Locks the app when it has been in the background for longer than [graceMs].
 * Whether locking is switched on at all is decided by the user in Settings;
 * this class only tracks *when* a lock is due.
 */
class AppLockManager(private val graceMs: Long = 30_000L) : DefaultLifecycleObserver {

    // Locked at cold start; the root screen ignores this if app lock is switched off.
    private val _locked = MutableStateFlow(true)
    val locked: StateFlow<Boolean> = _locked.asStateFlow()

    private var backgroundedAt: Long? = null

    fun start() {
        ProcessLifecycleOwner.get().lifecycle.addObserver(this)
    }

    override fun onStop(owner: LifecycleOwner) {
        backgroundedAt = SystemClock.elapsedRealtime()
    }

    override fun onStart(owner: LifecycleOwner) {
        val at = backgroundedAt ?: return
        if (SystemClock.elapsedRealtime() - at > graceMs) _locked.value = true
        backgroundedAt = null
    }

    fun unlock() { _locked.value = false }
    fun lockNow() { _locked.value = true }
}
