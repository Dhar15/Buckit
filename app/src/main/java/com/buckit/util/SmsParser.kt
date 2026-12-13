package com.buckit.util

import com.buckit.domain.model.TransactionType

// ─── Parsed result ─────────────────────────────────────────────────────────────

data class ParsedSms(
    val amount: Long,               // paise
    val type: TransactionType,
    val rawBody: String,
    val balanceAfter: Long? = null  // paise, from "Bal INR ..." if present
)

private val balanceRegex = Regex(
    """\bBal(?:ance)?\.?\s*:?\s*(?:INR|Rs\.?|₹)\s*([\d,]+(?:\.\d{1,2})?)""",
    RegexOption.IGNORE_CASE
)

/** "42049.35" -> 4204935. BigDecimal avoids the float error in (x * 100).toLong() */
internal fun rupeesToPaise(text: String): Long? =
    text.replace(",", "").toBigDecimalOrNull()?.movePointRight(2)?.toLong()

internal fun parseBalanceAfter(body: String): Long? =
    balanceRegex.find(body)?.groupValues?.get(1)?.let(::rupeesToPaise)

// ─── Parser interface (strategy pattern) ──────────────────────────────────────

interface BankSmsParser {
    /** Returns true if this parser can handle the given SMS sender + body */
    fun canParse(sender: String, body: String): Boolean

    /** Parse and return a ParsedSms, or null if it's not a transaction message */
    fun parse(sender: String, body: String): ParsedSms?
}

// ─── Generic parser (works for most Indian banks) ─────────────────────────────

/**
 * Covers patterns like:
 *   "INR 1,250.00 debited from A/c **1234"
 *   "Rs.500 credited to your a/c"
 *   "Your A/c XXXX1234 is debited with INR 2000.00"
 *   "Debited INR 3,000 from your DCB Bank account"
 */
class GenericBankSmsParser : BankSmsParser {

    // OTP keywords — skip these
    private val otpKeywords = listOf("otp", "one time password", "verification code", "do not share")

    // Promo keywords — skip these
    private val promoKeywords = listOf(
        "offer", "cashback", "reward", "congratulations", "apply now",
        "click here", "limited period", "discount", "pre-approved"
    )

    // Balance-only alert — no actual transaction
    private val balanceAlertPattern = Regex(
        "(?i)(available balance|avl bal|closing balance|a/c bal)[:\\s]+(?:inr|rs\\.?)[\\s]?[\\d,]+",
        RegexOption.IGNORE_CASE
    )

    override fun canParse(sender: String, body: String): Boolean {
        val lower = body.lowercase()
        if (otpKeywords.any { lower.contains(it) }) return false
        if (promoKeywords.any { lower.contains(it) }) return false
        // Must contain a transaction-related word
        return lower.contains("debit") || lower.contains("credit") ||
                lower.contains("debited") || lower.contains("credited")
    }

    override fun parse(sender: String, body: String): ParsedSms? {
        val lower = body.lowercase()

        // Skip balance-only alerts
        if (isBalanceAlertOnly(body)) return null

        val amount = extractAmount(body) ?: return null
        val type = extractType(lower) ?: return null

        return ParsedSms(amount = amount, type = type, rawBody = body, balanceAfter = parseBalanceAfter(body))
    }

    private fun isBalanceAlertOnly(body: String): Boolean {
        val lower = body.lowercase()
        // Only skip if the message is PURELY a balance alert with zero transaction verbs
        val hasTransactionVerb = lower.contains("debited") || lower.contains("credited")
        return !hasTransactionVerb
    }

    private fun extractAmount(body: String): Long? {
        // Patterns:
        //   INR 1,250.00
        //   Rs. 500
        //   Rs 1,000
        //   ₹500
        //   INR1250
        val amountPattern = Regex(
            """(?:INR|Rs\.?|₹)\s*([\d,]+(?:\.\d{1,2})?)""",
            RegexOption.IGNORE_CASE
        )
        val match = amountPattern.find(body) ?: return null
        return rupeesToPaise(match.groupValues[1])
    }

    private fun extractType(lower: String): TransactionType? {
        return when {
            lower.contains("debited") || lower.contains("debit") -> TransactionType.DEBIT
            lower.contains("credited") || lower.contains("credit") -> TransactionType.CREDIT
            else -> null
        }
    }
}

// ─── DCB-specific parser (example of bank-specific extension) ─────────────────

/**
 * DCB Bank SMS examples:
 *   "DCB Bank: INR 1,250.00 debited from A/c no. XX1234 on 15-Jul-25. Avl Bal: INR 48,750.00"
 *   "DCB Bank: INR 10,000.00 credited to A/c no. XX1234 on 15-Jul-25."
 */
class DcbBankSmsParser : BankSmsParser {

    // Matches: "INR 1250.00 debited DCB a/c"
    private val dcbPattern = Regex(
        """INR\s*([\d,]+(?:\.\d{1,2})?)\s*(debited|credited)""",
        RegexOption.IGNORE_CASE
    )

    override fun canParse(sender: String, body: String): Boolean {
        val isDcb = sender.uppercase().contains("DCB")
        val lower = body.lowercase()
        val isOtp = lower.contains("otp") || lower.contains("do not share")
        return isDcb && !isOtp && (lower.contains("debited") || lower.contains("credited"))
    }

    override fun parse(sender: String, body: String): ParsedSms? {
        val match = dcbPattern.find(body) ?: return null
        val amount = rupeesToPaise(match.groupValues[1]) ?: return null
        val type = if (match.groupValues[2].lowercase() == "debited")
            TransactionType.DEBIT else TransactionType.CREDIT
        return ParsedSms(amount = amount, type = type, rawBody = body, balanceAfter = parseBalanceAfter(body))
    }
}

// ─── HDFC-specific parser ─────────────────────────────────────────────────────

class HdfcBankSmsParser : BankSmsParser {
    private val genericParser = GenericBankSmsParser()

    override fun canParse(sender: String, body: String): Boolean {
        val isHdfcSender = sender.uppercase().let { it.contains("HDFC") || it.contains("HDFCBK") }
        return isHdfcSender && genericParser.canParse(sender, body)
    }

    override fun parse(sender: String, body: String): ParsedSms? = genericParser.parse(sender, body)
}

// ─── Axis-specific parser ─────────────────────────────────────────────────────

class AxisBankSmsParser : BankSmsParser {
    private val genericParser = GenericBankSmsParser()

    override fun canParse(sender: String, body: String): Boolean {
        val isAxisSender = sender.uppercase().let { it.contains("AXIS") || it.contains("UTIBOP") }
        return isAxisSender && genericParser.canParse(sender, body)
    }

    override fun parse(sender: String, body: String): ParsedSms? = genericParser.parse(sender, body)
}

// ─── SmsParserRegistry — central dispatcher ───────────────────────────────────

object SmsParserRegistry {
    private val parsers: List<BankSmsParser> = listOf(
        DcbBankSmsParser(),
        HdfcBankSmsParser(),
        AxisBankSmsParser(),
        GenericBankSmsParser()         // fallback
    )

    /**
     * Given a sender filter (user's chosen bank sender ID) and incoming SMS,
     * check if sender matches the filter, then parse.
     */
    fun tryParse(
        userSenderFilter: String,       // what user configured, e.g. "DCB-DCBBNK"
        incomingSender: String,         // actual SMS sender
        body: String
    ): ParsedSms? {
        // Only process SMS from the user's chosen bank
        if (!senderMatches(userSenderFilter, incomingSender)) return null

        // Try each parser in priority order
        for (parser in parsers) {
            if (parser.canParse(incomingSender, body)) {
                return parser.parse(incomingSender, body)
            }
        }
        return null
    }

    private fun senderMatches(filter: String, incoming: String): Boolean {
        val filterNorm = filter.uppercase().replace("-", "").replace(" ", "")
        val incomingNorm = incoming.uppercase().replace("-", "").replace(" ", "")
        // Extract the bank code token from either side and check for substring overlap
        return incomingNorm.contains("DCB") || incomingNorm.contains(filterNorm) || filterNorm.contains(incomingNorm)
    }

    // ── Well-known Indian bank sender IDs for setup screen picker ────────────
    val knownBanks: List<KnownBank> = listOf(
        KnownBank("DCB Bank", "DCB-DCBBNK"),
        KnownBank("HDFC Bank", "HD-HDFCBK"),
        KnownBank("Axis Bank", "AX-AXISBK"),
        KnownBank("SBI", "SB-SBIINB"),
        KnownBank("ICICI Bank", "IC-ICICIB"),
        KnownBank("Kotak Bank", "KT-KOTAK"),
        KnownBank("Yes Bank", "YB-YESBK"),
        KnownBank("IndusInd Bank", "IN-INDBNK"),
        KnownBank("Federal Bank", "FD-FEDBK"),
        KnownBank("Other / Custom", "")
    )
}

data class KnownBank(val displayName: String, val senderFilter: String)
