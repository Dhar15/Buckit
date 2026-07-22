package com.buckit

import android.content.Context
import androidx.room.Room
import com.buckit.data.db.*
import com.buckit.data.repository.BuckitRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): BuckitDatabase =
        Room.databaseBuilder(context, BuckitDatabase::class.java, "buckit.db")
            .fallbackToDestructiveMigration()
            .build()

    @Provides fun provideBankAccountDao(db: BuckitDatabase): BankAccountDao = db.bankAccountDao()
    @Provides fun provideWalletDao(db: BuckitDatabase): WalletDao = db.walletDao()
    @Provides fun provideTransactionDao(db: BuckitDatabase): TransactionDao = db.transactionDao()
    @Provides fun providePendingTransactionDao(db: BuckitDatabase): PendingTransactionDao = db.pendingTransactionDao()
}

// ─── Application class ────────────────────────────────────────────────────────

@dagger.hilt.android.HiltAndroidApp
class BuckitApp : android.app.Application()
