package com.buckit.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        BankAccountEntity::class,
        WalletEntity::class,
        TransactionEntity::class,
        PendingTransactionEntity::class
    ],
    version = 1,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class BuckitDatabase : RoomDatabase() {
    abstract fun bankAccountDao(): BankAccountDao
    abstract fun walletDao(): WalletDao
    abstract fun transactionDao(): TransactionDao
    abstract fun pendingTransactionDao(): PendingTransactionDao
}
