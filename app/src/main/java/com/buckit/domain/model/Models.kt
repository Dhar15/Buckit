package com.buckit.domain.model

import java.time.LocalDateTime
import java.math.RoundingMode

// ─── Core domain models ───────────────────────────────────────────────────────

data class BankAccount(
    val id: Long = 0,
    val nickname: String,
    val currentBalance: Long,           // stored in paise (₹1 = 100 paise) for precision
    val smsSenderFilter: String,        // e.g. "DCB-DCBBNK" — which SMS sender to listen to
    val createdAt: LocalDateTime = LocalDateTime.now()
)

data class Wallet(
    val id: Long = 0,
    val bankAccountId: Long,
    val name: String,                   // "Mom", "Sister", "Me"
    val balance: Long,                  // paise
    val displayOrder: Int = 0,
    val createdAt: LocalDateTime = LocalDateTime.now()
)

data class Transaction(
    val id: Long = 0,
    val walletId: Long,
    val bankAccountId: Long,
    val amount: Long,                   // always positive paise
    val type: TransactionType,
    val source: TransactionSource,
    val note: String = "",
    val rawSmsBody: String? = null,
    val timestamp: LocalDateTime = LocalDateTime.now()
)

// A transaction detected from SMS but not yet assigned to any wallet
data class PendingTransaction(
    val id: Long = 0,
    val bankAccountId: Long,
    val amount: Long,                   // paise
    val type: TransactionType,
    val rawSmsBody: String,
    val parsedAt: LocalDateTime = LocalDateTime.now()
)

enum class TransactionType { DEBIT, CREDIT }

enum class TransactionSource { SMS, MANUAL }

// ─── Helper extension ─────────────────────────────────────────────────────────

/** Convert paise Long to display rupee string, e.g. 150025 → "₹1,500.25" */
fun Long.toRupeeDisplay(): String {
    val rupees = this / 100
    val paise = this % 100
    val formatted = "%,d".format(rupees)
    return if (paise == 0L) "₹$formatted" else "₹$formatted.%02d".format(paise)
}

/** Parse a rupee string like "1,250.00" or "1250" into paise */
fun String.parseRupeesToPaise(): Long {
    val cleaned = this.replace(",", "").replace("₹", "").trim()
    return (cleaned.toDoubleOrNull()?.times(100))?.toLong() ?: 0L
}

/** "17000.35" -> 1700035. Exact decimal math, no float error. Null if not a number. */
fun String.toPaiseOrNull(): Long? =
    replace(",", "").replace("₹", "").trim().toBigDecimalOrNull()
        ?.movePointRight(2)
        ?.setScale(0, RoundingMode.HALF_UP)
        ?.toLong()

/** Like toRupeeDisplay but keeps the sign: -1 -> "−₹0.01", 0 -> "₹0" */
fun Long.toSignedRupeeDisplay(): String =
    (if (this < 0) "−" else "") + kotlin.math.abs(this).toRupeeDisplay()