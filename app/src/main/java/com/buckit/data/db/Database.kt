package com.buckit.data.db

import androidx.room.*
import com.buckit.domain.model.TransactionSource
import com.buckit.domain.model.TransactionType
import kotlinx.coroutines.flow.Flow
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

// ─── Type Converters ──────────────────────────────────────────────────────────

private val formatter = DateTimeFormatter.ISO_LOCAL_DATE_TIME

class Converters {
    @TypeConverter fun fromDateTime(value: String?): LocalDateTime? =
        value?.let { LocalDateTime.parse(it, formatter) }

    @TypeConverter fun toDateTime(date: LocalDateTime?): String? =
        date?.format(formatter)

    @TypeConverter fun fromTransactionType(value: String): TransactionType =
        TransactionType.valueOf(value)

    @TypeConverter fun toTransactionType(type: TransactionType): String = type.name

    @TypeConverter fun fromTransactionSource(value: String): TransactionSource =
        TransactionSource.valueOf(value)

    @TypeConverter fun toTransactionSource(source: TransactionSource): String = source.name
}

// ─── Entities ─────────────────────────────────────────────────────────────────

@Entity(tableName = "bank_accounts")
data class BankAccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nickname: String,
    val currentBalance: Long,           // paise
    val smsSenderFilter: String,        // "DCB-DCBBNK"
    val createdAt: LocalDateTime = LocalDateTime.now()
)

@Entity(tableName = "wallets")
data class WalletEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bankAccountId: Long,
    val name: String,
    val balance: Long,                  // paise
    val displayOrder: Int = 0,
    val createdAt: LocalDateTime = LocalDateTime.now()
)

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val walletId: Long,
    val bankAccountId: Long,
    val amount: Long,                   // paise, always positive
    val type: TransactionType,
    val source: TransactionSource,
    val note: String = "",
    val rawSmsBody: String? = null,
    val timestamp: LocalDateTime = LocalDateTime.now()
)

@Entity(tableName = "pending_transactions")
data class PendingTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bankAccountId: Long,
    val amount: Long,                   // paise
    val type: TransactionType,
    val rawSmsBody: String,
    val parsedAt: LocalDateTime = LocalDateTime.now()
)

// ─── DAOs ─────────────────────────────────────────────────────────────────────

@Dao
interface BankAccountDao {
    @Query("SELECT * FROM bank_accounts ORDER BY id ASC")
    fun getAllAccounts(): Flow<List<BankAccountEntity>>

    @Query("SELECT * FROM bank_accounts WHERE id = :id")
    suspend fun getById(id: Long): BankAccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(account: BankAccountEntity): Long

    @Update
    suspend fun update(account: BankAccountEntity)

    @Query("UPDATE bank_accounts SET currentBalance = :balance WHERE id = :id")
    suspend fun updateBalance(id: Long, balance: Long)

    @Query("SELECT COUNT(*) FROM bank_accounts")
    suspend fun count(): Int
}

@Dao
interface WalletDao {
    @Query("SELECT * FROM wallets WHERE bankAccountId = :bankAccountId ORDER BY displayOrder ASC, id ASC")
    fun getWalletsForAccount(bankAccountId: Long): Flow<List<WalletEntity>>

    @Query("SELECT * FROM wallets WHERE id = :id")
    suspend fun getById(id: Long): WalletEntity?

    @Query("SELECT SUM(balance) FROM wallets WHERE bankAccountId = :bankAccountId")
    suspend fun getTotalAllocated(bankAccountId: Long): Long?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(wallet: WalletEntity): Long

    @Update
    suspend fun update(wallet: WalletEntity)

    @Delete
    suspend fun delete(wallet: WalletEntity)

    @Query("UPDATE wallets SET balance = :balance WHERE id = :id")
    suspend fun updateBalance(id: Long, balance: Long)

    @Query("UPDATE wallets SET name = :name WHERE id = :id")
    suspend fun rename(id: Long, name: String)
}

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions WHERE bankAccountId = :bankAccountId ORDER BY timestamp DESC")
    fun getAll(bankAccountId: Long): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE walletId = :walletId ORDER BY timestamp DESC")
    fun getForWallet(walletId: Long): Flow<List<TransactionEntity>>

    @Query("UPDATE transactions SET note = :note WHERE id = :id")
    suspend fun updateNote(id: Long, note: String)

    @Query("""
        SELECT * FROM transactions 
        WHERE bankAccountId = :bankAccountId
        AND (:walletId IS NULL OR walletId = :walletId)
        AND (:type IS NULL OR type = :type)
        ORDER BY timestamp DESC
    """)
    fun getFiltered(bankAccountId: Long, walletId: Long?, type: String?): Flow<List<TransactionEntity>>

    @Insert
    suspend fun insert(tx: TransactionEntity): Long
}

@Dao
interface PendingTransactionDao {
    @Query("SELECT * FROM pending_transactions ORDER BY parsedAt DESC")
    fun getAll(): Flow<List<PendingTransactionEntity>>

    @Query("SELECT * FROM pending_transactions WHERE id = :id")
    suspend fun getById(id: Long): PendingTransactionEntity?

    @Insert
    suspend fun insert(tx: PendingTransactionEntity): Long

    @Delete
    suspend fun delete(tx: PendingTransactionEntity)

    @Query("DELETE FROM pending_transactions WHERE id = :id")
    suspend fun deleteById(id: Long)
}
