package com.fairly.app

import android.app.Application
import com.fairly.app.core.security.AppLockManager
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class FairlyApp : Application() {

    @Inject lateinit var appLockManager: AppLockManager

    override fun onCreate() {
        super.onCreate()
        appLockManager.start()
    }
}
