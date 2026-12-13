package com.buckit.data.repository

import com.buckit.data.db.*
import com.buckit.domain.model.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton
import android.util.Log

// ─── Mappers ──────────────────────────────────────────────────────────────────

fun BankAccountEntity.toDomain() = BankAccount(id, nickname, currentBalance, smsSenderFilter, createdAt)
fun BankAccount.toEntity() = BankAccountEntity(id, nickname, currentBalance, smsSenderFilter, createdAt)

fun WalletEntity.toDomain() = Wallet(id, bankAccountId, name, balance, displayOrder, createdAt)
fun Wallet.toEntity() = WalletEntity(id, bankAccountId, name, balance, displayOrder, createdAt)

fun TransactionEntity.toDomain() = Transaction(id, walletId, bankAccountId, amount, type, source, note, rawSmsBody, timestamp)
fun Transaction.toEntity() = TransactionEntity(id, walletId, bankAccountId, amount, type, source, note, rawSmsBody, timestamp)

fun PendingTransactionEntity.toDomain() = PendingTransaction(id, bankAccountId, amount, type, rawSmsBody, parsedAt)
fun PendingTransaction.toEntity() = PendingTransactionEntity(id, bankAccountId, amount, type, rawSmsBody, parsedAt)

// ─── Repository ───────────────────────────────────────────────────────────────

@Singleton
class BuckitRepository @Inject constructor(
    private val bankAccountDao: BankAccountDao,
    private val walletDao: WalletDao,
    private val transactionDao: TransactionDao,
    private val pendingTransactionDao: PendingTransactionDao
) {

    // ── Bank Accounts ─────────────────────────────────────────────────────────

    fun getAllAccounts(): Flow<List<BankAccount>> =
        bankAccountDao.getAllAccounts().map { list -> list.map { it.toDomain() } }

    suspend fun getAccount(id: Long): BankAccount? = bankAccountDao.getById(id)?.toDomain()

    suspend fun saveAccount(account: BankAccount): Long =
        bankAccountDao.insert(account.toEntity())

    suspend fun updateAccountBalance(id: Long, balance: Long) =
        bankAccountDao.updateBalance(id, balance)

    suspend fun isFirstLaunch(): Boolean = bankAccountDao.count() == 0

    suspend fun syncBankBalanceFromSms(
        accountId: Long,
        type: TransactionType,
        amount: Long,
        balanceAfter: Long?
    ) {
        val account = bankAccountDao.getById(accountId) ?: return
        val newBalance = balanceAfter ?: when (type) {
            TransactionType.DEBIT  -> account.currentBalance - amount
            TransactionType.CREDIT -> account.currentBalance + amount
        }
        bankAccountDao.updateBalance(accountId, newBalance)
        Log.i("BuckitRepo", "Bank balance ${account.currentBalance} -> $newBalance " +
                "(source=${if (balanceAfter != null) "sms" else "computed"})")
    }

    // ── Wallets ───────────────────────────────────────────────────────────────

    fun getWallets(bankAccountId: Long): Flow<List<Wallet>> =
        walletDao.getWalletsForAccount(bankAccountId).map { list -> list.map { it.toDomain() } }

    suspend fun getWallet(id: Long): Wallet? = walletDao.getById(id)?.toDomain()

    suspend fun saveWallet(wallet: Wallet): Long = walletDao.insert(wallet.toEntity())

    suspend fun updateWalletBalance(walletId: Long, newBalance: Long) =
        walletDao.updateBalance(walletId, newBalance)

    suspend fun renameWallet(walletId: Long, newName: String) =
        walletDao.rename(walletId, newName)

    suspend fun deleteWallet(wallet: Wallet) = walletDao.delete(wallet.toEntity())

    suspend fun getTotalAllocated(bankAccountId: Long): Long =
        walletDao.getTotalAllocated(bankAccountId) ?: 0L

    suspend fun reconcile(accountId: Long, actualBalance: Long, walletId: Long?) {
        val allocated = walletDao.getTotalAllocated(accountId) ?: 0L
        val diff = actualBalance - allocated
        bankAccountDao.updateBalance(accountId, actualBalance)
        if (diff != 0L && walletId != null) {
            val wallet = walletDao.getById(walletId) ?: return
            walletDao.updateBalance(walletId, wallet.balance + diff)
        }
        Log.i("BuckitRepo", "Reconciled: bank=$actualBalance allocated=$allocated diff=$diff -> wallet=$walletId")
    }

    /**
     * Transfer amount from one wallet to another.
     * Total allocated stays the same.
     */
    suspend fun transferBetweenWallets(fromWalletId: Long, toWalletId: Long, amount: Long) {
        val from = walletDao.getById(fromWalletId) ?: return
        val to = walletDao.getById(toWalletId) ?: return
        walletDao.updateBalance(fromWalletId, (from.balance - amount).coerceAtLeast(0))
        walletDao.updateBalance(toWalletId, to.balance + amount)
    }

    // ── Transactions ──────────────────────────────────────────────────────────

    fun getAllTransactions(bankAccountId: Long): Flow<List<Transaction>> =
        transactionDao.getAll(bankAccountId).map { list -> list.map { it.toDomain() } }

    fun getTransactionsForWallet(walletId: Long): Flow<List<Transaction>> =
        transactionDao.getForWallet(walletId).map { list -> list.map { it.toDomain() } }

    fun getFilteredTransactions(
        bankAccountId: Long,
        walletId: Long? = null,
        type: TransactionType? = null
    ): Flow<List<Transaction>> =
        transactionDao.getFiltered(bankAccountId, walletId, type?.name)
            .map { list -> list.map { it.toDomain() } }

    /**
     * Classify a pending transaction: apply to a wallet, save as committed transaction,
     * remove from pending, and update wallet balance.
     */
    suspend fun classifyTransaction(
        pending: PendingTransaction,
        walletId: Long,
        bankAccountId: Long,
        note: String = ""
    ) {
        val wallet = walletDao.getById(walletId) ?: return

        // Adjust wallet balance
        val newBalance = when (pending.type) {
            TransactionType.DEBIT  -> wallet.balance - pending.amount
            TransactionType.CREDIT -> wallet.balance + pending.amount
        }
        walletDao.updateBalance(walletId, newBalance.coerceAtLeast(0))

        // Save committed transaction
        transactionDao.insert(
            TransactionEntity(
                walletId = walletId,
                bankAccountId = bankAccountId,
                amount = pending.amount,
                type = pending.type,
                source = TransactionSource.SMS,
                rawSmsBody = pending.rawSmsBody,
                note = note.trim()
            )
        )

        Log.i("BuckitRepo", "Classified pending=${pending.id} -> wallet=$walletId note='${note.trim()}'")
        // Remove pending
        pendingTransactionDao.deleteById(pending.id)
    }

    suspend fun updateTransactionNote(id: Long, note: String) {
        transactionDao.updateNote(id, note)
        Log.i("BuckitRepo", "Updated note for tx=$id -> '$note'")
    }

    /** Add a manual transaction directly to a wallet */
    suspend fun addManualTransaction(
        walletId: Long,
        bankAccountId: Long,
        amount: Long,
        type: TransactionType,
        note: String = ""
    ) {
        val wallet = walletDao.getById(walletId) ?: return
        val newBalance = when (type) {
            TransactionType.DEBIT  -> wallet.balance - amount
            TransactionType.CREDIT -> wallet.balance + amount
        }
        walletDao.updateBalance(walletId, newBalance.coerceAtLeast(0))
        transactionDao.insert(
            TransactionEntity(
                walletId = walletId,
                bankAccountId = bankAccountId,
                amount = amount,
                type = type,
                source = TransactionSource.MANUAL,
                note = note
            )
        )
        bankAccountDao.getById(bankAccountId)?.let { acct ->
            val updated = when (type) {
                TransactionType.DEBIT  -> acct.currentBalance - amount
                TransactionType.CREDIT -> acct.currentBalance + amount
            }
            bankAccountDao.updateBalance(bankAccountId, updated)
            Log.i("BuckitRepo", "Manual tx moved bank balance ${acct.currentBalance} -> $updated")
        }
    }

    // ── Pending Transactions ──────────────────────────────────────────────────

    fun getPendingTransactions(): Flow<List<PendingTransaction>> =
        pendingTransactionDao.getAll().map { list -> list.map { it.toDomain() } }

    suspend fun getPending(id: Long): PendingTransaction? =
        pendingTransactionDao.getById(id)?.toDomain()

    suspend fun savePendingTransaction(tx: PendingTransaction): Long =
        pendingTransactionDao.insert(tx.toEntity())

    suspend fun deletePending(id: Long) = pendingTransactionDao.deleteById(id)
}
