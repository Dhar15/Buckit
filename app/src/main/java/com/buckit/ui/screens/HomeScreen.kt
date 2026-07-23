package com.buckit.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.buckit.data.repository.BuckitRepository
import com.buckit.domain.model.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import javax.inject.Inject
import android.content.Intent

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.compose.ui.platform.LocalContext
import com.buckit.ui.theme.BuckitTokens
import androidx.compose.ui.graphics.*
import androidx.compose.foundation.shape.*
import androidx.compose.animation.core.*
import androidx.compose.ui.draw.*
import androidx.compose.animation.*
import androidx.compose.foundation.*
import com.buckit.service.EXTRA_PENDING_TX_ID
import com.buckit.service.EXTRA_BANK_ACCOUNT_ID

import android.Manifest
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.content.pm.PackageManager
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

// ─── ViewModel ────────────────────────────────────────────────────────────────

data class HomeUiState(
    val account: BankAccount? = null,
    val wallets: List<Wallet> = emptyList(),
    val pendingCount: Int = 0,
    val firstPendingId: Long? = null,
    val pendingTransactions: List<PendingTransaction> = emptyList()
) {
    val totalAllocated: Long get() = wallets.sumOf { it.balance }
}

@HiltViewModel
class HomeViewModel @Inject constructor(private val repository: BuckitRepository) : ViewModel() {

    private val bankAccountId = MutableStateFlow(0L)

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<HomeUiState> = bankAccountId
        .filter { it > 0 }
        .flatMapLatest { id ->
            combine(
                repository.getWallets(id),
                repository.getPendingTransactions(),
                repository.getAllAccounts()
            ) { wallets, pending, accounts ->
                HomeUiState(
                    account = accounts.find {it.id == id},
                    wallets = wallets,
                    pendingCount = pending.size,
                    firstPendingId = pending.firstOrNull()?.id,
                    pendingTransactions = pending
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HomeUiState())

    fun init(id: Long) { bankAccountId.value = id }
}

// ─── Composable ───────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    bankAccountId: Long,
    onWalletClick: (Long) -> Unit,
    onHistoryClick: () -> Unit,
    onAddManualTx: () -> Unit,
    onReconcile: () -> Unit,
    onManageWallets: () -> Unit,
    onTransfer: () -> Unit,
    vm: HomeViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    LaunchedEffect(bankAccountId) { vm.init(bankAccountId) }
    val state by vm.state.collectAsState()
    var menuExpanded by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = BuckitTokens.Ink,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        state.account?.nickname ?: "Buckit",
                        style = MaterialTheme.typography.labelLarge,
                        color = BuckitTokens.Gold,
                        letterSpacing = 3.sp
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = BuckitTokens.Ink,
                    actionIconContentColor = BuckitTokens.TextSecondary
                ),
                actions = {
                    // Pending badge
                    if (state.pendingCount > 0) {
                        BadgedBox(badge = { Badge { Text(state.pendingCount.toString()) } }) {
                            Icon(Icons.Default.Notifications, contentDescription = "Pending")
                        }
                        Spacer(Modifier.width(8.dp))
                    }

                    // Overflow menu
                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "Menu",
                                tint = BuckitTokens.TextSecondary)
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                            containerColor = BuckitTokens.InkHigher
                        ) {
                            DropdownMenuItem(
                                text = { Text("Manage Wallets") },
                                onClick = { menuExpanded = false; onManageWallets() },
                                leadingIcon = { Icon(Icons.Default.AccountBalanceWallet, null, tint = BuckitTokens.Gold, modifier = Modifier.size(18.dp)) }
                            )
                            DropdownMenuItem(
                                text = { Text("Transfer Between Wallets") },
                                onClick = { menuExpanded = false; onTransfer() },
                                leadingIcon = { Icon(Icons.Default.SwapHoriz, null, tint = BuckitTokens.Gold, modifier = Modifier.size(18.dp)) }
                            )
                            DropdownMenuItem(
                                text = { Text("Reconcile Balance") },
                                onClick = { menuExpanded = false; onReconcile() },
                                leadingIcon = { Icon(Icons.Default.Balance, null, tint = BuckitTokens.Gold, modifier = Modifier.size(18.dp)) }
                            )
                            DropdownMenuItem(
                                text = { Text("Transaction History") },
                                onClick = { menuExpanded = false; onHistoryClick() },
                                leadingIcon = { Icon(Icons.Default.History, null, tint = BuckitTokens.Gold, modifier = Modifier.size(18.dp)) }
                            )
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddManualTx,
                containerColor = BuckitTokens.Gold,
                contentColor = Color(0xFF1A1408),
                shape = CircleShape,
                elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp)
                ) {
                Icon(Icons.Default.Add, contentDescription = "Add transaction")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { Spacer(Modifier.height(8.dp)) }

            // Bank balance card
            item {
                BankBalanceCard(
                    balance = state.account?.currentBalance ?: 0L,
                    allocated = state.totalAllocated
                )
            }
            // Permission warning — shown only if permissions were revoked
            item {
                PermissionWarningBanner()
            }
//            if (state.pendingCount > 0) {
//                item {
//                    Card(
//                        modifier = Modifier.fillMaxWidth(),
//                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
//                        onClick = {
//                            state.firstPendingId?.let { pendingId ->
//                                val intent = Intent(context, ClassifyActivity::class.java).apply {
//                                    putExtra(EXTRA_PENDING_TX_ID, pendingId)
//                                    putExtra(EXTRA_BANK_ACCOUNT_ID, bankAccountId)
//                                }
//                                context.startActivity(intent)
//                            }
//                        }
//                    ) {
//                        Row(
//                            modifier = Modifier.padding(16.dp),
//                            verticalAlignment = Alignment.CenterVertically,
//                            horizontalArrangement = Arrangement.spacedBy(12.dp)
//                        ) {
//                            Icon(Icons.Default.NotificationImportant, contentDescription = null,
//                                tint = MaterialTheme.colorScheme.onErrorContainer)
//                            Column {
//                                Text("${state.pendingCount} unclassified transaction(s)",
//                                    fontWeight = FontWeight.SemiBold,
//                                    color = MaterialTheme.colorScheme.onErrorContainer)
//                                Text("Tap to classify", style = MaterialTheme.typography.bodySmall,
//                                    color = MaterialTheme.colorScheme.onErrorContainer)
//                            }
//                        }
//                    }
//                }
//            }

            itemsIndexed(state.pendingTransactions) { index, pending ->
                PendingTransactionBanner(
                    pending = pending,
                    index = index,
                    onClick = {
                        val intent = Intent(context, ClassifyActivity::class.java).apply {
                            putExtra(EXTRA_PENDING_TX_ID, pending.id)
                            putExtra(EXTRA_BANK_ACCOUNT_ID, bankAccountId)
                        }
                        context.startActivity(intent)
                    }
                )
            }

            item {
                Text(
                    "Wallets",
                    style = MaterialTheme.typography.labelLarge,
                    color = BuckitTokens.TextTertiary,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)
                )
            }

            // Wallet cards — staggered entrance
            itemsIndexed(state.wallets) { index, wallet ->
                AnimatedWalletCard(
                    wallet = wallet,
                    index = index,
                    onClick = { onWalletClick(wallet.id) }
                )
                Spacer(Modifier.height(10.dp))
            }

            item { Spacer(Modifier.height(80.dp)) } // FAB clearance
        }
    }
}

// Permissions banner if notifications and SMS are not allowed
@Composable
fun PermissionWarningBanner() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    fun hasSms() =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED
                && ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED

    fun hasNotif() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    else true

    var smsOk by remember { mutableStateOf(hasSms()) }
    var notifOk by remember { mutableStateOf(hasNotif()) }

    // Re-check every time user comes back from Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                smsOk = hasSms()
                notifOk = hasNotif()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (smsOk && notifOk) return  // all good, show nothing

    val missingLabel = when {
        !smsOk && !notifOk -> "SMS and notification permissions are off"
        !smsOk             -> "SMS permission is off — transactions won't be detected"
        else               -> "Notification permission is off — you won't be alerted"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF1F1010))
            .border(0.5.dp, BuckitTokens.Debit.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
            .clickable {
                // One tap — opens app's permission settings page directly
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.fromParts("package", context.packageName, null)
                    }
                )
            }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            Icons.Default.Warning,
            contentDescription = null,
            tint = BuckitTokens.Debit,
            modifier = Modifier.size(18.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                missingLabel,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.W500,
                color = BuckitTokens.Debit
            )
            Text(
                "Tap to open Settings",
                style = MaterialTheme.typography.bodySmall,
                color = BuckitTokens.Debit.copy(alpha = 0.6f)
            )
        }
        Icon(
            Icons.Default.ChevronRight,
            contentDescription = null,
            tint = BuckitTokens.Debit.copy(alpha = 0.5f),
            modifier = Modifier.size(16.dp)
        )
    }
}

// Pending Transactions which have not been classified yet
@Composable
fun PendingTransactionBanner(
    pending: PendingTransaction,
    index: Int,
    onClick: () -> Unit
) {
    val isDebit = pending.type == TransactionType.DEBIT
    val accentColor = if (isDebit) BuckitTokens.Debit else BuckitTokens.Credit
    val bgColor = if (isDebit) Color(0xFF1F1010) else Color(0xFF0D1F14)
    val verb = if (isDebit) "debited" else "credited"

    // Staggered entrance
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(index * 80L)
        visible = true
    }

    // Pulse animation on the dot
    val infiniteTransition = rememberInfiniteTransition(label = "pulse_$index")
    val dotAlpha by infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
        label = "dot"
    )

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(300)) + slideInVertically(tween(300)) { it / 3 }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(bgColor)
                .border(0.5.dp, accentColor.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Pulsing dot
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(accentColor.copy(alpha = dotAlpha), CircleShape)
            )

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "${pending.amount.toRupeeDisplay()} $verb",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.W500,
                    color = accentColor
                )
                Text(
                    "Tap to assign to a wallet",
                    style = MaterialTheme.typography.bodySmall,
                    color = accentColor.copy(alpha = 0.6f)
                )
            }

            Icon(
                Icons.Default.ChevronRight,
                contentDescription = null,
                tint = accentColor.copy(alpha = 0.5f),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

// ─── Bank Balance Card ────────────────────────────────────────────────────────

@Composable
fun BankBalanceCard(balance: Long, allocated: Long) {
    // Animate balance counting up
    val animatedBalance by animateFloatAsState(
        targetValue = balance.toFloat(),
        animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
        label = "balance"
    )

    Box(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        // Card Surface
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(BuckitTokens.InkRaised)
                .border(
                    width = 0.5.dp,
                    color = BuckitTokens.InkBorder,
                    shape = RoundedCornerShape(20.dp)
                )
                .padding(horizontal = 24.dp, vertical = 28.dp)
        ) {
            Column {
                Text(
                    "TOTAL BALANCE",
                    style = MaterialTheme.typography.labelLarge,
                    color = BuckitTokens.TextTertiary
                )
                Spacer(Modifier.height(8.dp))

                // Animated rupee display
                val rupees = (animatedBalance / 100).toLong()
                val formatted = "₹%,d".format(rupees)
                Text(
                    text = formatted,
                    style = MaterialTheme.typography.displayMedium,
                    color = BuckitTokens.TextPrimary,
                    fontWeight = FontWeight.W300
                )

                Spacer(Modifier.height(16.dp))

                // Thin gold divider
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(0.5.dp)
                        .background(BuckitTokens.InkBorder)
                )

                Spacer(Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    BalanceStat("ALLOCATED", allocated)
                    BalanceStat("UNALLOCATED", (balance - allocated).coerceAtLeast(0L), alignEnd = true)
                }
            }
        }
        // Gold corner accent — top right
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 16.dp, end = 16.dp)
                .size(6.dp)
                .background(BuckitTokens.Gold, CircleShape)
        )
    }
}

@Composable
fun BalanceStat(label: String, amount: Long, alignEnd: Boolean = false) {
    Column(horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = BuckitTokens.TextTertiary)
        Spacer(Modifier.height(4.dp))
        Text(
            "₹%,d".format(amount / 100),
            style = MaterialTheme.typography.titleMedium,
            color = BuckitTokens.TextSecondary,
            fontWeight = FontWeight.W400
        )
    }
}

// ─── Wallet Card ──────────────────────────────────────────────────────────────

@Composable
fun AnimatedWalletCard(wallet: Wallet, index: Int, onClick: () -> Unit) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(index * 60L)
        visible = true
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(300)) + slideInVertically(tween(300)) { it / 4 }
    ) {
        WalletCard(wallet = wallet, onClick = onClick)
    }
}

@Composable
fun WalletCard(wallet: Wallet, onClick: () -> Unit) {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.98f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "scale"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .scale(scale)
            .clip(RoundedCornerShape(16.dp))
            .background(BuckitTokens.InkRaised)
            .border(0.5.dp, BuckitTokens.InkBorder, RoundedCornerShape(16.dp))
            .clickable {
                pressed = true
                onClick()
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Embossed Initial
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(BuckitTokens.GoldDim)
                        .border(
                            0.5.dp,
                            BuckitTokens.GoldMuted.copy(alpha = 0.4f),
                            RoundedCornerShape(10.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        wallet.name.take(1).uppercase(),
                        style = MaterialTheme.typography.titleLarge,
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
                style = MaterialTheme.typography.titleLarge,
                color = BuckitTokens.TextPrimary,
                fontWeight = FontWeight.W300
            )
        }
    }
}