package com.fairly.app.di

import android.content.Context
import com.fairly.app.BuildConfig
import com.fairly.app.core.security.AppLockManager
import com.fairly.app.data.auth.AuthRepository
import com.fairly.app.data.auth.FirebaseAuthRepository
import com.fairly.app.data.auth.LocalAuthRepository
import com.fairly.app.data.expenses.ExpenseRepository
import com.fairly.app.data.ocr.ReceiptTextReader
import com.fairly.app.data.settings.SettingsRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    /** Firebase when google-services.json is present, secure local accounts otherwise. */
    @Provides
    @Singleton
    fun provideAuthRepository(@ApplicationContext context: Context): AuthRepository =
        if (BuildConfig.FIREBASE_ENABLED) FirebaseAuthRepository() else LocalAuthRepository(context)

    @Provides
    @Singleton
    fun provideSettingsRepository(@ApplicationContext context: Context): SettingsRepository = SettingsRepository(context)

    @Provides
    @Singleton
    fun provideExpenseRepository(): ExpenseRepository = ExpenseRepository()

    @Provides
    @Singleton
    fun provideReceiptTextReader(@ApplicationContext context: Context): ReceiptTextReader =
        ReceiptTextReader(context)

    @Provides
    @Singleton
    fun provideAppLockManager(): AppLockManager = AppLockManager()
}
