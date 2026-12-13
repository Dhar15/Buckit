package com.buckit.ui.screens

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope

import com.buckit.data.repository.BuckitRepository
import com.buckit.domain.model.*
import com.buckit.service.EXTRA_BANK_ACCOUNT_ID
import com.buckit.service.EXTRA_PENDING_TX_ID
import com.buckit.ui.theme.BuckitColors
import com.buckit.ui.theme.BuckitTheme
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

import com.buckit.ui.theme.BuckitTokens
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.animation.core.*
import androidx.compose.ui.draw.*
import androidx.compose.animation.*
import androidx.compose.foundation.*

import android.content.Intent
import androidx.compose.ui.platform.LocalContext
import com.buckit.MainActivity
import android.util.Log

// ─── ViewModel ────────────────────────────────────────────────────────────────

data class ClassifyUiState(
    val pending: PendingTransaction? = null,
    val wallets: List<Wallet> = emptyList(),
    val isDone: Boolean = false,
    val note: String = "",
)

@HiltViewModel
class ClassifyViewModel @Inject constructor(private val repository: BuckitRepository) : ViewModel() {

    private val _state = MutableStateFlow(ClassifyUiState())
    val state = _state.asStateFlow()

    fun setNote(s: String) = _state.update { it.copy(note = s) }

    fun load(pendingId: Long, bankAccountId: Long) = viewModelScope.launch {

        val pending = repository.getPending(pendingId) ?: return@launch

        val wallets = repository.getWallets(bankAccountId).first()

        _state.update { it.copy(pending = pending, wallets = wallets) }
    }

    fun classify(walletId: Long) = viewModelScope.launch {
        val s = _state.value
        val pending = s.pending ?: return@launch
        repository.classifyTransaction(pending, walletId, pending.bankAccountId, _state.value.note)
        _state.update { it.copy(isDone = true) }
    }

    fun skip() = viewModelScope.launch {
        Log.i("BuckitClassify", "Skipped pending=${_state.value.pending?.id}, kept for later")
        _state.update { it.copy(isDone = true) }
    }
}

// ─── Activity ─────────────────────────────────────────────────────────────────

@AndroidEntryPoint
class ClassifyActivity : ComponentActivity() {

    private val vm: ClassifyViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val pendingId = intent.getLongExtra(EXTRA_PENDING_TX_ID, -1L)
        val bankAccountId = intent.getLongExtra(EXTRA_BANK_ACCOUNT_ID, -1L)

        vm.load(pendingId, bankAccountId)

        setContent {
            BuckitTheme {
                val state by vm.state.collectAsState()

                LaunchedEffect(state.isDone) {
                    if (state.isDone) {
                        startActivity(
                            Intent(this@ClassifyActivity, MainActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                            }
                        )
                        finish()
                    }
                }

                ClassifyScreen(
                    state = state,
                    onWalletSelected = vm::classify,
                    onSkip = vm::skip,
                    onNoteChange = vm::setNote,
                )
            }
        }
    }
}

// ─── Composable ───────────────────────────────────────────────────────────────

@Composable
fun ClassifyScreen(
    state: ClassifyUiState,
    onWalletSelected: (Long) -> Unit,
    onSkip: () -> Unit,
    onNoteChange: (String) -> Unit
) {
    val pending = state.pending
    val isDebit = pending?.type == TransactionType.DEBIT
    val amountColor = if (isDebit) BuckitColors.debit else BuckitColors.credit

    // Amount entrance animation
    var contentVisible by remember { mutableStateOf(false) }
    LaunchedEffect(pending) { if (pending != null) contentVisible = true }

    Surface(modifier = Modifier.fillMaxSize(), color = BuckitTokens.Ink) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(40.dp))

            // Transaction summary
            AnimatedVisibility(
                visible = contentVisible,
                enter = fadeIn(tween(400)) + slideInVertically(
                    tween(
                        400,
                        easing = FastOutSlowInEasing
                    )
                ) { -30 }
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    // Debit/Credit pill
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(amountColor.copy(alpha = 0.12f))
                            .padding(horizontal = 14.dp, vertical = 5.dp)
                    ) {
                        Text(
                            if (isDebit) "DEBIT" else "CREDIT",
                            style = MaterialTheme.typography.labelLarge,
                            color = amountColor
                        )
                    }

                    Spacer(Modifier.height(16.dp))

                    if (pending != null) {
                        Text(
                            pending.amount.toRupeeDisplay(),
                            style = MaterialTheme.typography.displayMedium,
                            fontWeight = FontWeight.W300,
                            color = amountColor,
                            textAlign = TextAlign.Center
                        )
                    } else {
                        CircularProgressIndicator(
                            color = BuckitTokens.Gold,
                            modifier = Modifier.size(32.dp)
                        )
                    }

                    Spacer(Modifier.height(12.dp))

                    Text(
                        if (isDebit) "Who was this for?" else "Who does this belong to?",
                        style = MaterialTheme.typography.bodyLarge,
                        color = BuckitTokens.TextSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Spacer(Modifier.height(40.dp))

            // Thin separator
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(BuckitTokens.InkBorder)
            )

            Spacer(Modifier.height(32.dp))

            BuckitTextField(
                value = state.note,
                onValueChange = onNoteChange,
                placeholder = "What was this for? (optional)"
            )
            Spacer(Modifier.height(16.dp))

            // Wallet buttons — large, one tap
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                itemsIndexed(state.wallets) { index, wallet ->
                    var visible by remember { mutableStateOf(false) }
                    LaunchedEffect(Unit) {
                        kotlinx.coroutines.delay(index * 70L)
                        visible = true
                    }
                    AnimatedVisibility(
                        visible = visible,
                        enter = fadeIn(tween(250)) + slideInHorizontally(tween(250)) { -20 }
                    ) {
                        ClassifyWalletButton(
                            wallet = wallet,
                            onClick = { onWalletSelected(wallet.id) }
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            TextButton(
                onClick = onSkip,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    "Skip for now",
                    style = MaterialTheme.typography.bodyMedium,
                    color = BuckitTokens.TextTertiary
                )
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
fun ClassifyWalletButton(wallet: Wallet, onClick: () -> Unit) {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "scale"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .scale(scale)
            .clip(RoundedCornerShape(14.dp))
            .background(BuckitTokens.InkRaised)
            .border(0.5.dp, BuckitTokens.InkBorder, RoundedCornerShape(14.dp))
            .clickable {
                pressed = true
                onClick()
            }
            .padding(horizontal = 20.dp, vertical = 18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(BuckitTokens.GoldDim)
                        .border(0.5.dp, BuckitTokens.GoldMuted.copy(alpha = 0.3f), RoundedCornerShape(9.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        wallet.name.take(1).uppercase(),
                        style = MaterialTheme.typography.titleMedium,
                        color = BuckitTokens.Gold,
                        fontWeight = FontWeight.W600
                    )
                }
                Text(
                    wallet.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = BuckitTokens.TextPrimary
                )
            }
            Text(
                wallet.balance.toRupeeDisplay(),
                style = MaterialTheme.typography.bodyMedium,
                color = BuckitTokens.TextSecondary
            )
        }
    }
}