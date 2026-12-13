package com.buckit.service

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Telephony
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.buckit.R
import com.buckit.data.db.BuckitDatabase
import com.buckit.data.repository.BuckitRepository
import com.buckit.domain.model.PendingTransaction
import com.buckit.domain.model.TransactionType
import com.buckit.domain.model.toRupeeDisplay
import com.buckit.ui.screens.ClassifyActivity
import com.buckit.util.SmsParserRegistry
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject
import android.util.Log

const val CHANNEL_ID = "buckit_transactions"
private const val TAG = "BuckitSms"
const val EXTRA_PENDING_TX_ID = "pending_tx_id"
const val EXTRA_BANK_ACCOUNT_ID = "bank_account_id"

@AndroidEntryPoint
class SmsReceiver : BroadcastReceiver() {

    @Inject lateinit var repository: BuckitRepository

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (messages.isNullOrEmpty()) return

        // Reconstruct full message body (multi-part SMS)
        val sender = messages[0].displayOriginatingAddress ?: return
        val body = messages.joinToString("") { it.displayMessageBody ?: "" }
        Log.i(TAG, "SMS received from=$sender length=${body.length}")

        val pendingResult = goAsync()   // keeps the process alive until finish() is called
        CoroutineScope(Dispatchers.IO).launch {
            try {
                processIncomingSms(context, sender, body)
            } catch (e: Exception) {
                Log.e(TAG, "Failed processing SMS from $sender", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun processIncomingSms(context: Context, sender: String, body: String) {
        // Load all configured bank accounts to find which one matches this sender
        val accounts = repository.getAllAccounts().first()
        Log.i(TAG, "Accounts configured: ${accounts.size}")

        for (account in accounts) {
            val parsed = SmsParserRegistry.tryParse(
                userSenderFilter = account.smsSenderFilter,
                incomingSender = sender,
                body = body
            )
            if (parsed == null) {
                Log.i(TAG, "Not a transaction for account=${account.id} filter=${account.smsSenderFilter} sender=$sender")
                continue
            }
            Log.i(TAG, "Parsed amount=${parsed.amount} type=${parsed.type} balanceAfter=${parsed.balanceAfter}")

            val newBalance = when (parsed.type) {
                TransactionType.DEBIT ->
                    account.currentBalance - parsed.amount

                TransactionType.CREDIT ->
                    account.currentBalance + parsed.amount
            }

            repository.updateAccountBalance(
                account.id,
                newBalance.coerceAtLeast(0)
            )

            // Save as pending transaction
            val pending = PendingTransaction(
                bankAccountId = account.id,
                amount = parsed.amount,
                type = parsed.type,
                rawSmsBody = parsed.rawBody
            )
            val pendingId = repository.savePendingTransaction(pending)
            Log.i(TAG, "Saved pending id=$pendingId")

            repository.syncBankBalanceFromSms(account.id, parsed.type, parsed.amount, parsed.balanceAfter)

            // Fire notification
            showClassificationNotification(
                context = context,
                pendingId = pendingId,
                bankAccountId = account.id,
                amount = parsed.amount,
                type = parsed.type
            )
            break // matched — no need to check other accounts
        }
    }

    private fun showClassificationNotification(
        context: Context,
        pendingId: Long,
        bankAccountId: Long,
        amount: Long,
        type: TransactionType
    ) {
        ensureNotificationChannel(context)

        val verb = if (type == TransactionType.DEBIT) "debited" else "credited"
        val question = if (type == TransactionType.DEBIT) "Who was this for?" else "Who does this belong to?"

        val classifyIntent = Intent(context, ClassifyActivity::class.java).apply {
            putExtra(EXTRA_PENDING_TX_ID, pendingId)
            putExtra(EXTRA_BANK_ACCOUNT_ID, bankAccountId)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            pendingId.toInt(),
            classifyIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_wallet_notification)
            .setContentTitle("${amount.toRupeeDisplay()} $verb")
            .setContentText(question)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        if (ActivityCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            == PackageManager.PERMISSION_GRANTED) {
            NotificationManagerCompat.from(context).notify(pendingId.toInt(), notification)
        } else {
            Log.w(TAG, "POST_NOTIFICATIONS not granted, notification skipped")
        }
    }

    private fun ensureNotificationChannel(context: Context) {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Transaction Alerts",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Alerts when a bank transaction is detected"
        }
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(channel)
    }
}

// ─── Boot receiver — re-registers SMS listener after reboot ──────────────────

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // BroadcastReceivers declared in manifest auto-register on boot;
        // this receiver just exists so the SMS receiver wakes up again.
        // No extra work needed for manifest-declared receivers.
    }
}
