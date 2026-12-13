package com.buckit.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.buckit.data.repository.BuckitRepository
import com.buckit.domain.model.*
import com.buckit.ui.theme.BuckitColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatter
import javax.inject.Inject

import com.buckit.ui.theme.BuckitTokens
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.animation.core.*
import androidx.compose.ui.draw.*
import androidx.compose.animation.*
import androidx.compose.foundation.*

import android.util.Log

private val txFormatter = DateTimeFormatter.ofPattern("d MMM, h:mm a")

// ─── Shared scaffold ──────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BuckitScaffold(
    title: String,
    onBack: () -> Unit,
    floatingActionButton: @Composable (() -> Unit)? = null,
    content: @Composable (PaddingValues) -> Unit
) {
    Scaffold(
        containerColor = BuckitTokens.Ink,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleMedium,
                        color = BuckitTokens.TextPrimary
                    ) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            null,
                            tint = BuckitTokens.TextSecondary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = BuckitTokens.Ink
                )
            )
        },
        floatingActionButton = {
            floatingActionButton?.invoke()
        },
        content = content
    )
}

// ═══════════════════════════════════════════════════════════════════════════════
// WALLET DETAIL
// ═══════════════════════════════════════════════════════════════════════════════

@HiltViewModel
class WalletDetailViewModel @Inject constructor(private val repository: BuckitRepository) : ViewModel() {
    private val walletIdFlow = MutableStateFlow(0L)

    @OptIn(ExperimentalCoroutinesApi::class)
    val wallet = walletIdFlow.filter { it > 0 }.flatMapLatest { id ->
        flow { emit(repository.getWallet(id)) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val transactions = walletIdFlow.filter { it > 0 }.flatMapLatest { id ->
        repository.getTransactionsForWallet(id)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun init(id: Long) { walletIdFlow.value = id }

    fun updateNote(txId: Long, note: String) = viewModelScope.launch {
        repository.updateTransactionNote(txId, note.trim())
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WalletDetailScreen(
    walletId: Long,
    onBack: () -> Unit,
    vm: WalletDetailViewModel = hiltViewModel()
) {
    LaunchedEffect(walletId) { vm.init(walletId) }
    val wallet by vm.wallet.collectAsState()
    val txList by vm.transactions.collectAsState()
    var editingTx by remember { mutableStateOf<Transaction?>(null) }

    BuckitScaffold(title = wallet?.name ?: "Wallet", onBack = onBack) { padding ->
        LazyColumn(modifier = Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp)) {
            item {
                // Balance card
                Box(
                    modifier = Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(BuckitTokens.InkRaised)
                        .border(0.5.dp, BuckitTokens.InkBorder, RoundedCornerShape(16.dp))
                        .padding(24.dp)
                ) {
                    Column {
                        Text("BALANCE", style = MaterialTheme.typography.labelLarge, color = BuckitTokens.TextTertiary)
                        Spacer(Modifier.height(6.dp))
                        Text(wallet?.balance?.toRupeeDisplay() ?: "—",
                            style = MaterialTheme.typography.displayMedium,
                            color = BuckitTokens.TextPrimary, fontWeight = FontWeight.W300)
                    }
                }
                Spacer(Modifier.height(24.dp))
                Text("HISTORY", style = MaterialTheme.typography.labelLarge, color = BuckitTokens.TextTertiary)
                Spacer(Modifier.height(12.dp))
            }

            if (txList.isEmpty()) {
                item {
                    Text("No transactions yet.", style = MaterialTheme.typography.bodyMedium,
                        color = BuckitTokens.TextTertiary, modifier = Modifier.padding(vertical = 8.dp))
                }
            } else {
                items(txList) { tx ->
                    TransactionRow(tx = tx, onClick = { editingTx = tx })
                    Box(Modifier.fillMaxWidth().height(0.5.dp).background(BuckitTokens.InkBorder))
                }
            }
        }
    }
    editingTx?.let { tx ->
        EditNoteDialog(
            tx = tx,
            onSave = { vm.updateNote(tx.id, it); editingTx = null },
            onDismiss = { editingTx = null }
        )
    }
}

// ═══════════════════════════════════════════════════════════════════════════════
// TRANSACTION HISTORY
// ═══════════════════════════════════════════════════════════════════════════════

@HiltViewModel
class HistoryViewModel @Inject constructor(private val repository: BuckitRepository) : ViewModel() {
    private val bankIdFlow = MutableStateFlow(0L)
    val walletFilter = MutableStateFlow<Long?>(null)
    val typeFilter = MutableStateFlow<TransactionType?>(null)

    val wallets = bankIdFlow.filter { it > 0 }.flatMapLatest { repository.getWallets(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val transactions = combine(bankIdFlow, walletFilter, typeFilter) { id, w, t -> Triple(id, w, t) }
        .filter { it.first > 0 }
        .flatMapLatest { (id, w, t) -> repository.getFilteredTransactions(id, w, t) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun init(id: Long) { bankIdFlow.value = id }

    fun updateNote(txId: Long, note: String) = viewModelScope.launch {
        repository.updateTransactionNote(txId, note.trim())
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionHistoryScreen(
    bankAccountId: Long,
    onBack: () -> Unit,
    vm: HistoryViewModel = hiltViewModel()
) {
    LaunchedEffect(bankAccountId) { vm.init(bankAccountId) }
    val txList by vm.transactions.collectAsState()
    val typeFilter by vm.typeFilter.collectAsState()
    var editingTx by remember { mutableStateOf<Transaction?>(null) }

    BuckitScaffold(title = "History", onBack = onBack) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(BuckitTokens.Ink)
        ) {
            // Filter chips
            Row(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BuckitFilterChip(
                    label = "Debits",
                    selected = typeFilter == TransactionType.DEBIT,
                    onClick = {
                        vm.typeFilter.value =
                            if (typeFilter == TransactionType.DEBIT) null
                            else TransactionType.DEBIT
                    }
                )
                BuckitFilterChip(
                    label = "Credits",
                    selected = typeFilter == TransactionType.CREDIT,
                    onClick = {
                        vm.typeFilter.value =
                            if (typeFilter == TransactionType.CREDIT) null
                            else TransactionType.CREDIT
                    }
                )
            }

            if (txList.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            "No transactions yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = BuckitTokens.TextTertiary
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp)
                ) {
                    items(txList) { tx ->
                        TransactionRow(tx = tx, onClick = { editingTx = tx })
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(0.5.dp)
                                .background(BuckitTokens.InkBorder)
                        )
                    }
                    item { Spacer(Modifier.height(32.dp)) }
                }
            }
        }
    }
    editingTx?.let { tx ->
        EditNoteDialog(
            tx = tx,
            onSave = { vm.updateNote(tx.id, it); editingTx = null },
            onDismiss = { editingTx = null }
        )
    }
}

@Composable
fun EditNoteDialog(
    tx: Transaction,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var note by remember(tx.id) { mutableStateOf(tx.note) }
    val sign = if (tx.type == TransactionType.DEBIT) "−" else "+"

    LaunchedEffect(tx.id) { Log.i("BuckitHistory", "Edit dialog opened for tx=${tx.id}") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BuckitTokens.InkHigher,
        title = { Text("What was this for?", color = BuckitTokens.TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "$sign${tx.amount.toRupeeDisplay()} · ${tx.timestamp.format(txFormatter)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = BuckitTokens.TextSecondary
                )
                BuckitTextField(
                    value = note,
                    onValueChange = { note = it },
                    placeholder = "e.g. Electricity bill"
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(note) }) { Text("Save", color = BuckitTokens.Gold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = BuckitTokens.TextSecondary) }
        }
    )
}

@Composable
fun BuckitFilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val bgColor = if (selected) BuckitTokens.GoldDim else BuckitTokens.InkRaised
    val borderColor = if (selected) BuckitTokens.GoldMuted.copy(alpha = 0.5f) else BuckitTokens.InkBorder
    val textColor = if (selected) BuckitTokens.Gold else BuckitTokens.TextSecondary

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(bgColor)
            .border(0.5.dp, borderColor, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = textColor
        )
    }
}

@Composable
fun TransactionRow(tx: Transaction, walletName: String? = null, onClick: (() -> Unit)? = null) {
    val isDebit = tx.type == TransactionType.DEBIT
    val amountColor = if (isDebit) BuckitTokens.Debit else BuckitTokens.Credit
    val amountPrefix = if (isDebit) "−" else "+"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = onClick != null) { onClick?.invoke() }
            .padding(vertical = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            // Type indicator dot
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(amountColor.copy(alpha = 0.7f), CircleShape)
            )

            Column {
                Text(
                    walletName ?: tx.note.ifBlank { if (isDebit) "Debit" else "Credit" },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.W500,
                    color = BuckitTokens.TextPrimary
                )
                Text(
                    buildString {
                        append(tx.timestamp.format(txFormatter))
                        append(" · ${if (tx.source == TransactionSource.MANUAL) "Manual" else "SMS"}")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = BuckitTokens.TextTertiary
                )
            }
        }

        // Amount pill
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(amountColor.copy(alpha = 0.1f))
                .padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Text(
                "$amountPrefix${tx.amount.toRupeeDisplay()}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.W500,
                color = amountColor
            )
        }
    }
}

// ═══════════════════════════════════════════════════════════════════════════════
// MANUAL TRANSACTIONS
// ═══════════════════════════════════════════════════════════════════════════════
@HiltViewModel
class ManualTxViewModel @Inject constructor(private val repository: BuckitRepository) : ViewModel() {
    private val _state = MutableStateFlow(ManualTxUiState())
    val state = _state.asStateFlow()

    fun init(bankAccountId: Long) = viewModelScope.launch {
        repository.getWallets(bankAccountId).collect { wallets ->
            _state.update { it.copy(wallets = wallets, selectedWalletId = wallets.firstOrNull()?.id ?: 0L) }
        }
    }
    fun selectWallet(id: Long) = _state.update { it.copy(selectedWalletId = id) }
    fun setAmount(s: String) = _state.update { it.copy(amount = s) }
    fun setType(t: TransactionType) = _state.update { it.copy(type = t) }
    fun setNote(s: String) = _state.update { it.copy(note = s) }
    fun submit(bankAccountId: Long) = viewModelScope.launch {
        val s = _state.value
        val paise = s.amount.toPaiseOrNull() ?: return@launch
        repository.addManualTransaction(s.selectedWalletId, bankAccountId, paise, s.type, s.note)
        _state.update { it.copy(isDone = true) }
    }
}

data class ManualTxUiState(
    val wallets: List<Wallet> = emptyList(),
    val selectedWalletId: Long = 0L,
    val amount: String = "",
    val type: TransactionType = TransactionType.DEBIT,
    val note: String = "",
    val isDone: Boolean = false
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManualTransactionScreen(bankAccountId: Long, onDone: () -> Unit, vm: ManualTxViewModel = hiltViewModel()) {
    LaunchedEffect(bankAccountId) { vm.init(bankAccountId) }
    val state by vm.state.collectAsState()
    LaunchedEffect(state.isDone) { if (state.isDone) onDone() }
    var walletMenuExpanded by remember { mutableStateOf(false) }
    val selectedWallet = state.wallets.find { it.id == state.selectedWalletId }

    BuckitScaffold(title = "Add transaction", onBack = onDone) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Spacer(Modifier.height(4.dp))

            // Type selector
            Column {
                Text("TYPE", style = MaterialTheme.typography.labelLarge, color = BuckitTokens.TextTertiary)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(TransactionType.DEBIT to "Debit  −", TransactionType.CREDIT to "Credit  +").forEach { (type, label) ->
                        val selected = state.type == type
                        val selectedColor = if (type == TransactionType.DEBIT) BuckitColors.debit else BuckitColors.credit
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) selectedColor.copy(alpha = 0.12f) else BuckitTokens.InkRaised)
                                .border(0.5.dp,
                                    if (selected) selectedColor.copy(alpha = 0.4f) else BuckitTokens.InkBorder,
                                    RoundedCornerShape(10.dp))
                                .clickable { vm.setType(type) }
                                .padding(vertical = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(label, style = MaterialTheme.typography.bodyMedium,
                                color = if (selected) selectedColor else BuckitTokens.TextSecondary,
                                fontWeight = if (selected) FontWeight.W600 else FontWeight.W400)
                        }
                    }
                }
            }

            // Amount
            Column {
                Text("AMOUNT", style = MaterialTheme.typography.labelLarge, color = BuckitTokens.TextTertiary)
                Spacer(Modifier.height(10.dp))
                BuckitTextField(value = state.amount, onValueChange = vm::setAmount,
                    placeholder = "0", prefix = "₹", keyboardType = KeyboardType.Decimal)
            }

            // Wallet picker
            Column {
                Text("WALLET", style = MaterialTheme.typography.labelLarge, color = BuckitTokens.TextTertiary)
                Spacer(Modifier.height(10.dp))
                ExposedDropdownMenuBox(expanded = walletMenuExpanded, onExpandedChange = { walletMenuExpanded = it }) {
                    BuckitDropdownField(
                        value = selectedWallet?.let { "${it.name}  ·  ${it.balance.toRupeeDisplay()}" } ?: "Select wallet",
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(expanded = walletMenuExpanded, onDismissRequest = { walletMenuExpanded = false },
                        containerColor = BuckitTokens.InkHigher) {
                        state.wallets.forEach { wallet ->
                            DropdownMenuItem(
                                text = { Text("${wallet.name}  ·  ${wallet.balance.toRupeeDisplay()}", color = BuckitTokens.TextPrimary) },
                                onClick = { vm.selectWallet(wallet.id); walletMenuExpanded = false }
                            )
                        }
                    }
                }
            }

            // Note
            Column {
                Text("NOTE (OPTIONAL)", style = MaterialTheme.typography.labelLarge, color = BuckitTokens.TextTertiary)
                Spacer(Modifier.height(10.dp))
                BuckitTextField(value = state.note, onValueChange = vm::setNote, placeholder = "e.g. Electricity bill")
            }

            Spacer(Modifier.weight(1f))

            Box(
                modifier = Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (state.amount.isNotBlank()) BuckitTokens.Gold else BuckitTokens.InkBorder)
                    .clickable(enabled = state.amount.isNotBlank() && state.selectedWalletId > 0) { vm.submit(bankAccountId) }
                    .padding(vertical = 18.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("Save", style = MaterialTheme.typography.titleMedium,
                    color = if (state.amount.isNotBlank()) BuckitTokens.Ink else BuckitTokens.TextTertiary,
                    fontWeight = FontWeight.W600)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

// ═══════════════════════════════════════════════════════════════════════════════
// MANAGE WALLETS
// ═══════════════════════════════════════════════════════════════════════════════

@HiltViewModel
class ManageWalletsViewModel @Inject constructor(private val repository: BuckitRepository) : ViewModel() {
    private val bankIdFlow = MutableStateFlow(0L)

    val wallets = bankIdFlow.filter { it > 0 }.flatMapLatest { repository.getWallets(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun init(id: Long) { bankIdFlow.value = id }

    fun rename(walletId: Long, newName: String) = viewModelScope.launch {
        repository.renameWallet(walletId, newName)
    }

    fun adjustBalance(walletId: Long, newBalance: Long) = viewModelScope.launch {
        repository.updateWalletBalance(walletId, newBalance)
    }

    fun delete(wallet: Wallet) = viewModelScope.launch { repository.deleteWallet(wallet) }

    fun addWallet(bankAccountId: Long, name: String, balance: Long) = viewModelScope.launch {
        repository.saveWallet(
            Wallet(bankAccountId = bankAccountId, name = name.trim(), balance = balance)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManageWalletsScreen(bankAccountId: Long, onBack: () -> Unit, vm: ManageWalletsViewModel = hiltViewModel()) {
    LaunchedEffect(bankAccountId) { vm.init(bankAccountId) }
    val wallets by vm.wallets.collectAsState()
    var editingWallet by remember { mutableStateOf<Wallet?>(null) }
    var renameValue by remember { mutableStateOf("") }
    var balanceValue by remember { mutableStateOf("") }
    var showDeleteConfirm by remember { mutableStateOf<Wallet?>(null) }

    var showAddDialog by remember { mutableStateOf(false) }
    var newWalletName by remember { mutableStateOf("") }
    var newWalletBalance by remember { mutableStateOf("") }

    BuckitScaffold(
        title = "Manage wallets",
        onBack = onBack,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    newWalletName = ""
                    newWalletBalance = ""
                    showAddDialog = true
                },
                containerColor = BuckitTokens.Gold,
                contentColor = BuckitTokens.Ink
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add wallet")
            }
        }
    ) { padding ->
        LazyColumn(modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            contentPadding = PaddingValues(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(wallets) { wallet ->
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(BuckitTokens.InkRaised)
                        .border(0.5.dp, BuckitTokens.InkBorder, RoundedCornerShape(14.dp))
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(wallet.name, style = MaterialTheme.typography.titleMedium, color = BuckitTokens.TextPrimary)
                        Text(wallet.balance.toRupeeDisplay(), style = MaterialTheme.typography.bodyMedium, color = BuckitTokens.Gold)
                    }
                    Row {
                        IconButton(onClick = { editingWallet = wallet; renameValue = wallet.name; balanceValue = "%.2f".format(wallet.balance / 100.0) }) {
                            Icon(Icons.Default.Edit, null, tint = BuckitTokens.TextSecondary, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { showDeleteConfirm = wallet }) {
                            Icon(Icons.Default.Delete, null, tint = BuckitTokens.Debit.copy(alpha = 0.7f), modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }

    editingWallet?.let { wallet ->
        AlertDialog(
            onDismissRequest = { editingWallet = null },
            containerColor = BuckitTokens.InkHigher,
            title = { Text("Edit wallet", color = BuckitTokens.TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    BuckitTextField(value = renameValue, onValueChange = { renameValue = it }, label = "Name")
                    BuckitTextField(value = balanceValue, onValueChange = { balanceValue = it },
                        label = "Balance (₹)", keyboardType = KeyboardType.Decimal)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (renameValue.isNotBlank()) vm.rename(wallet.id, renameValue.trim())
                    val paise = balanceValue.toPaiseOrNull()
                    if (paise != null) vm.adjustBalance(wallet.id, paise)
                    editingWallet = null
                }) { Text("Save", color = BuckitTokens.Gold) }
            },
            dismissButton = { TextButton(onClick = { editingWallet = null }) { Text("Cancel", color = BuckitTokens.TextSecondary) } }
        )
    }

    showDeleteConfirm?.let { wallet ->
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = null },
            containerColor = BuckitTokens.InkHigher,
            title = { Text("Delete ${wallet.name}?", color = BuckitTokens.TextPrimary) },
            text = { Text("This wallet and its history will be removed.", color = BuckitTokens.TextSecondary) },
            confirmButton = {
                TextButton(onClick = { vm.delete(wallet); showDeleteConfirm = null }) {
                    Text("Delete", color = BuckitTokens.Debit)
                }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = null }) { Text("Cancel", color = BuckitTokens.TextSecondary) } }
        )
    }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = BuckitTokens.InkHigher,
            title = {
                Text(
                    "New wallet",
                    color = BuckitTokens.TextPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {

                    BuckitTextField(
                        value = newWalletName,
                        onValueChange = { newWalletName = it },
                        label = "Name"
                    )

                    BuckitTextField(
                        value = newWalletBalance,
                        onValueChange = { newWalletBalance = it },
                        label = "Opening Balance (₹)",
                        keyboardType = KeyboardType.Decimal
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val paise = newWalletBalance.toPaiseOrNull() ?: 0L

                        if (newWalletName.isNotBlank()) {
                            vm.addWallet(
                                bankAccountId,
                                newWalletName.trim(),
                                paise
                            )

                            showAddDialog = false
                        }
                    }
                ) {
                    Text(
                        "Add",
                        color = BuckitTokens.Gold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showAddDialog = false }
                ) {
                    Text(
                        "Cancel",
                        color = BuckitTokens.TextSecondary
                    )
                }
            }
        )
    }
}

// ═══════════════════════════════════════════════════════════════════════════════
// RECONCILE
// ═══════════════════════════════════════════════════════════════════════════════

@HiltViewModel
class ReconcileViewModel @Inject constructor(private val repository: BuckitRepository) : ViewModel() {
    private val _account = MutableStateFlow<BankAccount?>(null)
    val account = _account.asStateFlow()
    private val _allocated = MutableStateFlow(0L)
    val allocated = _allocated.asStateFlow()
    private val _wallets = MutableStateFlow<List<Wallet>>(emptyList())
    val wallets = _wallets.asStateFlow()

    val selectedWalletId = MutableStateFlow(0L)
    val newBalance = MutableStateFlow("")
    val isDone = MutableStateFlow(false)

    fun init(bankAccountId: Long) = viewModelScope.launch {
        _account.value = repository.getAccount(bankAccountId)
        _allocated.value = repository.getTotalAllocated(bankAccountId)
        _wallets.value = repository.getWallets(bankAccountId).first()
    }

    fun updateBalance(s: String) { newBalance.value = s }

    fun reconcile(bankAccountId: Long) = viewModelScope.launch {
        val paise = newBalance.value.toPaiseOrNull() ?: return@launch
        repository.reconcile(bankAccountId, paise, selectedWalletId.value.takeIf { it > 0 })
        isDone.value = true
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReconcileScreen(bankAccountId: Long, onDone: () -> Unit, vm: ReconcileViewModel = hiltViewModel()) {
    LaunchedEffect(bankAccountId) { vm.init(bankAccountId) }
    val account by vm.account.collectAsState()
    val allocated by vm.allocated.collectAsState()
    val wallets by vm.wallets.collectAsState()
    val selectedWalletId by vm.selectedWalletId.collectAsState()
    val newBalance by vm.newBalance.collectAsState()
    val isDone by vm.isDone.collectAsState()
    LaunchedEffect(isDone) { if (isDone) onDone() }

    var walletMenuExpanded by remember { mutableStateOf(false) }
    val newPaise = newBalance.toPaiseOrNull()
    val diff = if (newPaise != null) newPaise - allocated else 0L
    val canSave = newPaise != null && (diff == 0L || selectedWalletId > 0)

    BuckitScaffold(title = "Reconcile balance", onBack = onDone) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Spacer(Modifier.height(4.dp))

            Box(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                .background(BuckitTokens.InkRaised).border(0.5.dp, BuckitTokens.InkBorder, RoundedCornerShape(14.dp)).padding(16.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AllocationLine("Recorded balance", account?.currentBalance ?: 0L, BuckitTokens.TextSecondary)
                    AllocationLine("Total allocated", allocated, BuckitTokens.TextPrimary)
                }
            }

            Column {
                Text("ACTUAL BALANCE NOW", style = MaterialTheme.typography.labelLarge, color = BuckitTokens.TextTertiary)
                Spacer(Modifier.height(10.dp))
                BuckitTextField(value = newBalance, onValueChange = vm::updateBalance,
                    placeholder = "Enter current balance", prefix = "₹", keyboardType = KeyboardType.Decimal)
            }

            if (newPaise != null && diff != 0L) {
                Box(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                    .background(BuckitTokens.InkRaised).border(0.5.dp, BuckitTokens.InkBorder, RoundedCornerShape(12.dp)).padding(16.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Difference", style = MaterialTheme.typography.bodyMedium, color = BuckitTokens.TextSecondary)
                        Text(diff.toSignedRupeeDisplay(),
                            color = if (diff > 0) BuckitColors.credit else BuckitColors.debit,
                            fontWeight = FontWeight.W500)
                    }
                }
                Column {
                    Text("ALLOCATE DIFFERENCE TO", style = MaterialTheme.typography.labelLarge, color = BuckitTokens.TextTertiary)
                    Spacer(Modifier.height(10.dp))
                    WalletDropdown(wallets, selectedWalletId, walletMenuExpanded, { walletMenuExpanded = it }) {
                        vm.selectedWalletId.value = it
                    }
                }
            }

            Spacer(Modifier.weight(1f))
            Box(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                    .background(if (canSave) BuckitTokens.Gold else BuckitTokens.InkBorder)
                    .clickable(enabled = canSave) { vm.reconcile(bankAccountId) }
                    .padding(vertical = 18.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("Update balance", style = MaterialTheme.typography.titleMedium,
                    color = if (canSave) BuckitTokens.Ink else BuckitTokens.TextTertiary,
                    fontWeight = FontWeight.W600)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}


// ═══════════════════════════════════════════════════════════════════════════════
// TRANSFER BETWEEN WALLETS
// ═══════════════════════════════════════════════════════════════════════════════

@HiltViewModel
class TransferViewModel @Inject constructor(private val repository: BuckitRepository) : ViewModel() {
    private val bankIdFlow = MutableStateFlow(0L)

    val wallets = bankIdFlow.filter { it > 0 }.flatMapLatest { repository.getWallets(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val fromWalletId = MutableStateFlow(0L)
    val toWalletId = MutableStateFlow(0L)
    val amount = MutableStateFlow("")
    val isDone = MutableStateFlow(false)

    fun init(id: Long) { bankIdFlow.value = id }

    fun transfer() = viewModelScope.launch {
        val paise = amount.value.toPaiseOrNull() ?: return@launch
        repository.transferBetweenWallets(fromWalletId.value, toWalletId.value, paise)
        isDone.value = true
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransferScreen(bankAccountId: Long, onDone: () -> Unit, vm: TransferViewModel = hiltViewModel()) {
    LaunchedEffect(bankAccountId) { vm.init(bankAccountId) }
    val wallets by vm.wallets.collectAsState()
    val fromId by vm.fromWalletId.collectAsState()
    val toId by vm.toWalletId.collectAsState()
    val amount by vm.amount.collectAsState()
    val isDone by vm.isDone.collectAsState()
    LaunchedEffect(isDone) { if (isDone) onDone() }
    var fromExpanded by remember { mutableStateOf(false) }
    var toExpanded by remember { mutableStateOf(false) }

    BuckitScaffold(title = "Transfer", onBack = onDone) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Spacer(Modifier.height(4.dp))

            Column {
                Text("FROM", style = MaterialTheme.typography.labelLarge, color = BuckitTokens.TextTertiary)
                Spacer(Modifier.height(10.dp))
                WalletDropdown(wallets, fromId, fromExpanded, { fromExpanded = it }) { vm.fromWalletId.value = it }
            }

            Icon(Icons.Default.ArrowDownward, null, tint = BuckitTokens.TextTertiary,
                modifier = Modifier.align(Alignment.CenterHorizontally).size(20.dp))

            Column {
                Text("TO", style = MaterialTheme.typography.labelLarge, color = BuckitTokens.TextTertiary)
                Spacer(Modifier.height(10.dp))
                WalletDropdown(wallets, toId, toExpanded, { toExpanded = it }) { vm.toWalletId.value = it }
            }

            Column {
                Text("AMOUNT", style = MaterialTheme.typography.labelLarge, color = BuckitTokens.TextTertiary)
                Spacer(Modifier.height(10.dp))
                BuckitTextField(value = amount, onValueChange = { vm.amount.value = it },
                    placeholder = "0", prefix = "₹", keyboardType = KeyboardType.Decimal)
            }

            Spacer(Modifier.weight(1f))
            val canTransfer = fromId > 0 && toId > 0 && fromId != toId && amount.isNotBlank()
            Box(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                    .background(if (canTransfer) BuckitTokens.Gold else BuckitTokens.InkBorder)
                    .clickable(enabled = canTransfer) { vm.transfer() }
                    .padding(vertical = 18.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("Transfer", style = MaterialTheme.typography.titleMedium,
                    color = if (canTransfer) BuckitTokens.Ink else BuckitTokens.TextTertiary,
                    fontWeight = FontWeight.W600)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WalletDropdown(wallets: List<Wallet>, selectedId: Long, expanded: Boolean,
                   onExpandedChange: (Boolean) -> Unit, onSelect: (Long) -> Unit) {
    val selected = wallets.find { it.id == selectedId }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = onExpandedChange) {
        BuckitDropdownField(
            value = selected?.let { "${it.name}  ·  ${it.balance.toRupeeDisplay()}" } ?: "Select wallet",
            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable)
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { onExpandedChange(false) },
            containerColor = BuckitTokens.InkHigher) {
            wallets.forEach { wallet ->
                DropdownMenuItem(
                    text = { Text("${wallet.name}  ·  ${wallet.balance.toRupeeDisplay()}", color = BuckitTokens.TextPrimary) },
                    onClick = { onSelect(wallet.id); onExpandedChange(false) }
                )
            }
        }
    }
}
