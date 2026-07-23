//package com.buckit.ui.screens
//
//import androidx.compose.foundation.layout.*
//import androidx.compose.foundation.lazy.LazyColumn
//import androidx.compose.foundation.lazy.itemsIndexed
//import androidx.compose.foundation.text.KeyboardOptions
//import androidx.compose.material.icons.Icons
//import androidx.compose.material.icons.filled.Add
//import androidx.compose.material.icons.filled.Delete
//import androidx.compose.material3.*
//import androidx.compose.runtime.*
//import androidx.compose.ui.Alignment
//import androidx.compose.ui.Modifier
//import androidx.compose.ui.text.font.FontWeight
//import androidx.compose.ui.text.input.KeyboardType
//import androidx.compose.ui.unit.dp
//import androidx.compose.ui.unit.sp
//import androidx.hilt.navigation.compose.hiltViewModel
//import androidx.lifecycle.ViewModel
//import androidx.lifecycle.viewModelScope
//import com.buckit.data.repository.BuckitRepository
//import com.buckit.domain.model.BankAccount
//import com.buckit.domain.model.Wallet
//import com.buckit.util.KnownBank
//import com.buckit.util.SmsParserRegistry
//import dagger.hilt.android.lifecycle.HiltViewModel
//import kotlinx.coroutines.flow.MutableStateFlow
//import kotlinx.coroutines.flow.asStateFlow
//import kotlinx.coroutines.flow.update
//import kotlinx.coroutines.launch
//import javax.inject.Inject
//
//import com.buckit.ui.theme.BuckitTokens
//import androidx.compose.foundation.lazy.*
//import androidx.compose.foundation.shape.*
//import androidx.compose.animation.core.*
//import androidx.compose.ui.draw.*
//import androidx.compose.animation.*
//import androidx.compose.foundation.*
//
//// ─── State ────────────────────────────────────────────────────────────────────
//
//data class SetupUiState(
//    val accountNickname: String = "My Account",
//    val actualBalance: String = "",
//    val selectedBank: KnownBank? = null,
//    val customSenderFilter: String = "",
//    val walletDrafts: List<WalletDraft> = listOf(
//        WalletDraft(name = "Mom"),
//        WalletDraft(name = "Sister"),
//        WalletDraft(name = "Me")
//    ),
//    val isLoading: Boolean = false,
//    val isComplete: Boolean = false,
//    val savedBankAccountId: Long = 0L
//) {
//    val balancePaise: Long get() {
//        val cleaned = actualBalance.replace(",", "").replace("₹", "").trim()
//        return (cleaned.toDoubleOrNull()?.times(100))?.toLong() ?: 0L
//    }
//    val allocatedPaise: Long get() = walletDrafts.sumOf { draft ->
//        val cleaned = draft.amount.replace(",", "").trim()
//        (cleaned.toDoubleOrNull()?.times(100))?.toLong() ?: 0L
//    }
//    val remainingPaise: Long get() = balancePaise - allocatedPaise
//    val isFullyAllocated: Boolean get() = remainingPaise == 0L && balancePaise > 0
//    val senderFilter: String get() = if (selectedBank?.senderFilter?.isEmpty() == true)
//        customSenderFilter else selectedBank?.senderFilter ?: ""
//}
//
//data class WalletDraft(val name: String = "", val amount: String = "")
//
//// ─── ViewModel ────────────────────────────────────────────────────────────────
//
//@HiltViewModel
//class SetupViewModel @Inject constructor(private val repository: BuckitRepository) : ViewModel() {
//
//    private val _state = MutableStateFlow(SetupUiState())
//    val state = _state.asStateFlow()
//
//    fun updateNickname(s: String) = _state.update { it.copy(accountNickname = s) }
//    fun updateBalance(s: String) = _state.update { it.copy(actualBalance = s) }
//    fun selectBank(bank: KnownBank) = _state.update { it.copy(selectedBank = bank) }
//    fun updateCustomSender(s: String) = _state.update { it.copy(customSenderFilter = s) }
//
//    fun addWallet() = _state.update { it.copy(walletDrafts = it.walletDrafts + WalletDraft()) }
//    fun removeWallet(index: Int) = _state.update {
//        it.copy(walletDrafts = it.walletDrafts.toMutableList().also { list -> list.removeAt(index) })
//    }
//    fun updateWalletName(index: Int, name: String) = _state.update {
//        it.copy(walletDrafts = it.walletDrafts.toMutableList().also { list ->
//            list[index] = list[index].copy(name = name)
//        })
//    }
//    fun updateWalletAmount(index: Int, amount: String) = _state.update {
//        it.copy(walletDrafts = it.walletDrafts.toMutableList().also { list ->
//            list[index] = list[index].copy(amount = amount)
//        })
//    }
//
//    fun save() = viewModelScope.launch {
//        val s = _state.value
//        _state.update { it.copy(isLoading = true) }
//
//        val accountId = repository.saveAccount(
//            BankAccount(
//                nickname = s.accountNickname,
//                currentBalance = s.balancePaise,
//                smsSenderFilter = s.senderFilter
//            )
//        )
//
//        s.walletDrafts.forEachIndexed { index, draft ->
//            val amount = (draft.amount.replace(",", "").toDoubleOrNull()?.times(100))?.toLong() ?: 0L
//            repository.saveWallet(
//                Wallet(bankAccountId = accountId, name = draft.name.trim(), balance = amount, displayOrder = index)
//            )
//        }
//
//        _state.update { it.copy(isLoading = false, isComplete = true, savedBankAccountId = accountId) }
//    }
//}
//
//// ─── Composable ───────────────────────────────────────────────────────────────
//
//@OptIn(ExperimentalMaterial3Api::class)
//@Composable
//fun SetupScreen(
//    onSetupComplete: (Long) -> Unit,
//    vm: SetupViewModel = hiltViewModel()
//) {
//    val state by vm.state.collectAsState()
//
//    LaunchedEffect(state.isComplete) {
//        if (state.isComplete) onSetupComplete(state.savedBankAccountId)
//    }
//
//    var bankPickerExpanded by remember { mutableStateOf(false) }
//
//    Scaffold(
//        topBar = {
//            TopAppBar(title = { Text("Setup Buckit", fontWeight = FontWeight.Bold) })
//        }
//    ) { padding ->
//        LazyColumn(
//            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 20.dp),
//            verticalArrangement = Arrangement.spacedBy(16.dp)
//        ) {
//            item { Spacer(Modifier.height(8.dp)) }
//
//            // Account nickname
//            item {
//                SectionLabel("Account Nickname")
//                OutlinedTextField(
//                    value = state.accountNickname,
//                    onValueChange = vm::updateNickname,
//                    modifier = Modifier.fillMaxWidth(),
//                    singleLine = true,
//                    placeholder = { Text("e.g. DCB Shared") }
//                )
//            }
//
//            // Actual bank balance
//            item {
//                SectionLabel("Current Bank Balance (₹)")
//                OutlinedTextField(
//                    value = state.actualBalance,
//                    onValueChange = vm::updateBalance,
//                    modifier = Modifier.fillMaxWidth(),
//                    singleLine = true,
//                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
//                    placeholder = { Text("e.g. 50000") }
//                )
//            }
//
//            // Bank SMS picker
//            item {
//                SectionLabel("Which bank's SMS should Buckit track?")
//                ExposedDropdownMenuBox(
//                    expanded = bankPickerExpanded,
//                    onExpandedChange = { bankPickerExpanded = it }
//                ) {
//                    OutlinedTextField(
//                        value = state.selectedBank?.displayName ?: "Select bank",
//                        onValueChange = {},
//                        readOnly = true,
//                        modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable),
//                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(bankPickerExpanded) }
//                    )
//                    ExposedDropdownMenu(
//                        expanded = bankPickerExpanded,
//                        onDismissRequest = { bankPickerExpanded = false }
//                    ) {
//                        SmsParserRegistry.knownBanks.forEach { bank ->
//                            DropdownMenuItem(
//                                text = { Text(bank.displayName) },
//                                onClick = { vm.selectBank(bank); bankPickerExpanded = false }
//                            )
//                        }
//                    }
//                }
//
//                // Custom sender filter if "Other" selected
//                if (state.selectedBank?.senderFilter?.isEmpty() == true) {
//                    Spacer(Modifier.height(8.dp))
//                    OutlinedTextField(
//                        value = state.customSenderFilter,
//                        onValueChange = vm::updateCustomSender,
//                        modifier = Modifier.fillMaxWidth(),
//                        singleLine = true,
//                        label = { Text("SMS Sender ID") },
//                        placeholder = { Text("e.g. VM-MYBK") },
//                        supportingText = { Text("Check your bank SMS — the code before/after the dash") }
//                    )
//                }
//            }
//
//            // Wallet setup
//            item { SectionLabel("Virtual Wallets") }
//
//            itemsIndexed(state.walletDrafts) { index, draft ->
//                Row(
//                    modifier = Modifier.fillMaxWidth(),
//                    horizontalArrangement = Arrangement.spacedBy(12.dp),
//                    verticalAlignment = Alignment.CenterVertically
//                ) {
//                    OutlinedTextField(
//                        value = draft.name,
//                        onValueChange = { vm.updateWalletName(index, it) },
//                        modifier = Modifier.weight(1.4f),
//                        singleLine = true,
//                        placeholder = { Text("Name") }
//                    )
//                    OutlinedTextField(
//                        value = draft.amount,
//                        onValueChange = { vm.updateWalletAmount(index, it) },
//                        modifier = Modifier.weight(1f),
//                        singleLine = true,
//                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
//                        placeholder = { Text("₹") }
//                    )
//                    if (state.walletDrafts.size > 1) {
//                        IconButton(onClick = { vm.removeWallet(index) }) {
//                            Icon(Icons.Default.Delete, contentDescription = "Remove")
//                        }
//                    }
//                }
//            }
//
//            item {
//                OutlinedButton(onClick = vm::addWallet, modifier = Modifier.fillMaxWidth()) {
//                    Icon(Icons.Default.Add, contentDescription = null)
//                    Spacer(Modifier.width(8.dp))
//                    Text("Add Wallet")
//                }
//            }
//
//            // Allocation summary
//            if (state.balancePaise > 0) {
//                item {
//                    AllocationSummaryCard(
//                        totalBalance = state.balancePaise,
//                        allocated = state.allocatedPaise,
//                        remaining = state.remainingPaise
//                    )
//                }
//            }
//
//            // Done button
//            item {
//                Button(
//                    onClick = vm::save,
//                    modifier = Modifier.fillMaxWidth().height(56.dp),
//                    enabled = state.isFullyAllocated && !state.isLoading && state.senderFilter.isNotBlank()
//                ) {
//                    if (state.isLoading) CircularProgressIndicator(modifier = Modifier.size(20.dp))
//                    else Text("Let's go →", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
//                }
//                Spacer(Modifier.height(32.dp))
//            }
//        }
//    }
//}
//
//@Composable
//fun AllocationSummaryCard(totalBalance: Long, allocated: Long, remaining: Long) {
//    val isBalanced = remaining == 0L
//    val color = if (isBalanced) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
//
//    Card(
//        modifier = Modifier.fillMaxWidth(),
//        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
//    ) {
//        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
//            AllocationRow("Account Balance", totalBalance, MaterialTheme.colorScheme.onSurface)
//            AllocationRow("Allocated", allocated, MaterialTheme.colorScheme.primary)
//            HorizontalDivider()
//            AllocationRow(
//                label = if (isBalanced) "✓ Fully allocated" else "Remaining",
//                amount = remaining,
//                color = color
//            )
//        }
//    }
//}
//
//@Composable
//fun AllocationRow(label: String, amount: Long, color: androidx.compose.ui.graphics.Color) {
//    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
//        Text(label, style = MaterialTheme.typography.bodyMedium, color = color)
//        Text(
//            "₹%,.0f".format(amount / 100.0),
//            style = MaterialTheme.typography.bodyMedium,
//            fontWeight = FontWeight.Medium,
//            color = color
//        )
//    }
//}
//
//@Composable
//fun SectionLabel(text: String) {
//    Text(
//        text = text,
//        style = MaterialTheme.typography.labelLarge,
//        color = MaterialTheme.colorScheme.onSurfaceVariant,
//        modifier = Modifier.padding(bottom = 4.dp)
//    )
//}
//
//// COMPONENTS
//
//@Composable
//fun BuckitTextField(
//    value: String,
//    onValueChange: (String) -> Unit = {},
//    placeholder: String = "",
//    label: String? = null,
//    prefix: String? = null,
//    keyboardType: KeyboardType = KeyboardType.Text,
//    modifier: Modifier = Modifier.fillMaxWidth()
//) {
//    val colors = OutlinedTextFieldDefaults.colors(
//        focusedBorderColor = BuckitTokens.Gold.copy(alpha = 0.6f),
//        unfocusedBorderColor = BuckitTokens.InkBorder,
//        focusedContainerColor = BuckitTokens.InkRaised,
//        unfocusedContainerColor = BuckitTokens.InkRaised,
//        focusedTextColor = BuckitTokens.TextPrimary,
//        unfocusedTextColor = BuckitTokens.TextPrimary,
//        focusedPlaceholderColor = BuckitTokens.TextTertiary,
//        unfocusedPlaceholderColor = BuckitTokens.TextTertiary,
//        focusedLabelColor = BuckitTokens.Gold.copy(alpha = 0.8f),
//        unfocusedLabelColor = BuckitTokens.TextTertiary,
//        cursorColor = BuckitTokens.Gold
//    )
//    OutlinedTextField(
//        value = value,
//        onValueChange = onValueChange,
//        modifier = modifier,
//        placeholder = { Text(placeholder) },
//        label = label?.let { { Text(it) } },
//        prefix = prefix?.let { { Text(it, color = BuckitTokens.TextTertiary) } },
//        singleLine = true,
//        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
//        colors = colors,
//        shape = RoundedCornerShape(10.dp)
//    )
//}
//
//@OptIn(ExperimentalMaterial3Api::class)
//@Composable
//fun BuckitDropdownField(value: String, modifier: Modifier = Modifier) {
//    OutlinedTextField(
//        value = value,
//        onValueChange = {},
//        readOnly = true,
//        modifier = modifier.fillMaxWidth(),
//        colors = OutlinedTextFieldDefaults.colors(
//            focusedBorderColor = BuckitTokens.Gold.copy(alpha = 0.6f),
//            unfocusedBorderColor = BuckitTokens.InkBorder,
//            focusedContainerColor = BuckitTokens.InkRaised,
//            unfocusedContainerColor = BuckitTokens.InkRaised,
//            focusedTextColor = BuckitTokens.TextPrimary,
//            unfocusedTextColor = BuckitTokens.TextPrimary,
//        ),
//        shape = RoundedCornerShape(10.dp),
//        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(false) }
//    )
//}
//
//@Composable
//fun AllocationLine(label: String, amount: Long, color: androidx.compose.ui.graphics.Color) {
//    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
//        Text(label, style = MaterialTheme.typography.bodyMedium, color = color)
//        Text("₹%,.0f".format(amount / 100.0), style = MaterialTheme.typography.bodyMedium,
//            fontWeight = FontWeight.W500, color = color)
//    }
//}

package com.buckit.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.*
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.buckit.data.repository.BuckitRepository
import com.buckit.domain.model.BankAccount
import com.buckit.domain.model.Wallet
import com.buckit.ui.theme.BuckitTokens
import com.buckit.util.KnownBank
import com.buckit.util.SmsParserRegistry
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

// ─── State & ViewModel (unchanged logic) ──────────────────────────────────────

data class SetupUiState(
    val accountNickname: String = "My Account",
    val actualBalance: String = "",
    val selectedBank: KnownBank? = null,
    val customSenderFilter: String = "",
    val walletDrafts: List<WalletDraft> = listOf(
        WalletDraft(name = "Mom"), WalletDraft(name = "Sister"), WalletDraft(name = "Me")
    ),
    val isLoading: Boolean = false,
    val isComplete: Boolean = false,
    val savedBankAccountId: Long = 0L
) {
    val balancePaise: Long get() {
        val cleaned = actualBalance.replace(",", "").replace("₹", "").trim()
        return (cleaned.toDoubleOrNull()?.times(100))?.toLong() ?: 0L
    }
    val allocatedPaise: Long get() = walletDrafts.sumOf { draft ->
        (draft.amount.replace(",", "").toDoubleOrNull()?.times(100))?.toLong() ?: 0L
    }
    val remainingPaise: Long get() = balancePaise - allocatedPaise
    val isFullyAllocated: Boolean get() = remainingPaise == 0L && balancePaise > 0
    val senderFilter: String get() = if (selectedBank?.senderFilter?.isEmpty() == true)
        customSenderFilter else selectedBank?.senderFilter ?: ""
}

data class WalletDraft(val name: String = "", val amount: String = "")

@HiltViewModel
class SetupViewModel @Inject constructor(private val repository: BuckitRepository) : ViewModel() {
    private val _state = MutableStateFlow(SetupUiState())
    val state = _state.asStateFlow()

    fun updateNickname(s: String) = _state.update { it.copy(accountNickname = s) }
    fun updateBalance(s: String) = _state.update { it.copy(actualBalance = s) }
    fun selectBank(bank: KnownBank) = _state.update { it.copy(selectedBank = bank) }
    fun updateCustomSender(s: String) = _state.update { it.copy(customSenderFilter = s) }
    fun addWallet() = _state.update { it.copy(walletDrafts = it.walletDrafts + WalletDraft()) }
    fun removeWallet(index: Int) = _state.update {
        it.copy(walletDrafts = it.walletDrafts.toMutableList().also { list -> list.removeAt(index) })
    }
    fun updateWalletName(index: Int, name: String) = _state.update {
        it.copy(walletDrafts = it.walletDrafts.toMutableList().also { list ->
            list[index] = list[index].copy(name = name)
        })
    }
    fun updateWalletAmount(index: Int, amount: String) = _state.update {
        it.copy(walletDrafts = it.walletDrafts.toMutableList().also { list ->
            list[index] = list[index].copy(amount = amount)
        })
    }
    fun save() = viewModelScope.launch {
        val s = _state.value
        _state.update { it.copy(isLoading = true) }
        val accountId = repository.saveAccount(
            BankAccount(nickname = s.accountNickname, currentBalance = s.balancePaise, smsSenderFilter = s.senderFilter)
        )
        s.walletDrafts.forEachIndexed { index, draft ->
            val amount = (draft.amount.replace(",", "").toDoubleOrNull()?.times(100))?.toLong() ?: 0L
            repository.saveWallet(Wallet(bankAccountId = accountId, name = draft.name.trim(), balance = amount, displayOrder = index))
        }
        _state.update { it.copy(isLoading = false, isComplete = true, savedBankAccountId = accountId) }
    }
}

// ─── Composable ───────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetupScreen(
    onSetupComplete: (Long) -> Unit,
    vm: SetupViewModel = hiltViewModel()
) {
    val state by vm.state.collectAsState()
    LaunchedEffect(state.isComplete) { if (state.isComplete) onSetupComplete(state.savedBankAccountId) }

    var bankPickerExpanded by remember { mutableStateOf(false) }

    Surface(modifier = Modifier.fillMaxSize(), color = BuckitTokens.Ink) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            // Header
            item {
                Spacer(Modifier.height(16.dp))
                Text("BUCKIT", style = MaterialTheme.typography.labelLarge,
                    color = BuckitTokens.Gold, letterSpacing = 4.sp)
                Spacer(Modifier.height(8.dp))
                Text("Set up your account", style = MaterialTheme.typography.headlineMedium,
                    color = BuckitTokens.TextPrimary)
                Text("Takes about 2 minutes.", style = MaterialTheme.typography.bodyMedium,
                    color = BuckitTokens.TextSecondary)
            }

            // Section: Account
            item {
                SetupSection(number = "01", title = "Name your account") {
                    BuckitTextField(
                        value = state.accountNickname,
                        onValueChange = vm::updateNickname,
                        placeholder = "e.g. DCB Shared"
                    )
                }
            }

            // Section: Balance
            item {
                SetupSection(number = "02", title = "Current bank balance") {
                    BuckitTextField(
                        value = state.actualBalance,
                        onValueChange = vm::updateBalance,
                        placeholder = "50000",
                        prefix = "₹",
                        keyboardType = KeyboardType.Decimal
                    )
                }
            }

            // Section: Bank picker
            item {
                SetupSection(number = "03", title = "Which bank to track?") {
                    ExposedDropdownMenuBox(expanded = bankPickerExpanded, onExpandedChange = { bankPickerExpanded = it }) {
                        BuckitDropdownField(
                            value = state.selectedBank?.displayName ?: "Select your bank",
                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        )
                        ExposedDropdownMenu(
                            expanded = bankPickerExpanded,
                            onDismissRequest = { bankPickerExpanded = false },
                            containerColor = BuckitTokens.InkHigher
                        ) {
                            SmsParserRegistry.knownBanks.forEach { bank ->
                                DropdownMenuItem(
                                    text = { Text(bank.displayName, color = BuckitTokens.TextPrimary) },
                                    onClick = { vm.selectBank(bank); bankPickerExpanded = false }
                                )
                            }
                        }
                    }
                    if (state.selectedBank?.senderFilter?.isEmpty() == true) {
                        Spacer(Modifier.height(10.dp))
                        BuckitTextField(
                            value = state.customSenderFilter,
                            onValueChange = vm::updateCustomSender,
                            placeholder = "e.g. VM-MYBK",
                            label = "SMS sender ID"
                        )
                        Text("Check your bank SMS for the sender code, e.g. JD-DCBANK-T",
                            style = MaterialTheme.typography.bodySmall,
                            color = BuckitTokens.TextTertiary,
                            modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }

            // Section: Wallets
            item {
                SetupSection(number = "04", title = "Create wallets") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        state.walletDrafts.forEachIndexed { index, draft ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                BuckitTextField(
                                    value = draft.name,
                                    onValueChange = { vm.updateWalletName(index, it) },
                                    placeholder = "Name",
                                    modifier = Modifier.weight(1.4f)
                                )
                                BuckitTextField(
                                    value = draft.amount,
                                    onValueChange = { vm.updateWalletAmount(index, it) },
                                    placeholder = "Amount",
                                    prefix = "₹",
                                    keyboardType = KeyboardType.Decimal,
                                    modifier = Modifier.weight(1f)
                                )
                                if (state.walletDrafts.size > 1) {
                                    IconButton(
                                        onClick = { vm.removeWallet(index) },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(Icons.Default.Delete, null,
                                            tint = BuckitTokens.TextTertiary, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }

                        // Add wallet
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .border(0.5.dp, BuckitTokens.InkBorder, RoundedCornerShape(10.dp))
                                .clickable { vm.addWallet() }
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Add, null,
                                tint = BuckitTokens.TextTertiary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Add wallet", style = MaterialTheme.typography.bodySmall,
                                color = BuckitTokens.TextTertiary)
                        }
                    }
                }
            }

            // Allocation summary
            if (state.balancePaise > 0) {
                item {
                    AllocationCard(
                        total = state.balancePaise,
                        allocated = state.allocatedPaise,
                        remaining = state.remainingPaise
                    )
                }
            }

            // CTA
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (state.isFullyAllocated && state.senderFilter.isNotBlank())
                            BuckitTokens.Gold else BuckitTokens.InkBorder)
                        .clickable(enabled = state.isFullyAllocated && !state.isLoading && state.senderFilter.isNotBlank()) {
                            vm.save()
                        }
                        .padding(vertical = 18.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (state.isLoading) {
                        CircularProgressIndicator(color = BuckitTokens.Ink, modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                    } else {
                        Text(
                            "Create account",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (state.isFullyAllocated && state.senderFilter.isNotBlank())
                                BuckitTokens.Ink else BuckitTokens.TextTertiary,
                            fontWeight = FontWeight.W600
                        )
                    }
                }
                Spacer(Modifier.height(32.dp))
            }
        }
    }
}

// ─── Components ───────────────────────────────────────────────────────────────

@Composable
fun SetupSection(number: String, title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(number, style = MaterialTheme.typography.labelLarge, color = BuckitTokens.GoldMuted)
            Box(Modifier.height(0.5.dp).weight(1f).background(BuckitTokens.InkBorder))
        }
        Text(title, style = MaterialTheme.typography.titleMedium, color = BuckitTokens.TextPrimary)
        content()
    }
}

@Composable
fun BuckitTextField(
    value: String,
    onValueChange: (String) -> Unit = {},
    placeholder: String = "",
    label: String? = null,
    prefix: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    modifier: Modifier = Modifier.fillMaxWidth()
) {
    val colors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = BuckitTokens.Gold.copy(alpha = 0.6f),
        unfocusedBorderColor = BuckitTokens.InkBorder,
        focusedContainerColor = BuckitTokens.InkRaised,
        unfocusedContainerColor = BuckitTokens.InkRaised,
        focusedTextColor = BuckitTokens.TextPrimary,
        unfocusedTextColor = BuckitTokens.TextPrimary,
        focusedPlaceholderColor = BuckitTokens.TextTertiary,
        unfocusedPlaceholderColor = BuckitTokens.TextTertiary,
        focusedLabelColor = BuckitTokens.Gold.copy(alpha = 0.8f),
        unfocusedLabelColor = BuckitTokens.TextTertiary,
        cursorColor = BuckitTokens.Gold
    )
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        placeholder = { Text(placeholder) },
        label = label?.let { { Text(it) } },
        prefix = prefix?.let { { Text(it, color = BuckitTokens.TextTertiary) } },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        colors = colors,
        shape = RoundedCornerShape(10.dp)
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BuckitDropdownField(value: String, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = {},
        readOnly = true,
        modifier = modifier.fillMaxWidth(),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = BuckitTokens.Gold.copy(alpha = 0.6f),
            unfocusedBorderColor = BuckitTokens.InkBorder,
            focusedContainerColor = BuckitTokens.InkRaised,
            unfocusedContainerColor = BuckitTokens.InkRaised,
            focusedTextColor = BuckitTokens.TextPrimary,
            unfocusedTextColor = BuckitTokens.TextPrimary,
        ),
        shape = RoundedCornerShape(10.dp),
        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(false) }
    )
}

@Composable
fun AllocationCard(total: Long, allocated: Long, remaining: Long) {
    val isBalanced = remaining == 0L
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(BuckitTokens.InkRaised)
            .border(
                0.5.dp,
                if (isBalanced) BuckitTokens.Credit.copy(alpha = 0.3f) else BuckitTokens.InkBorder,
                RoundedCornerShape(14.dp)
            )
            .padding(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            AllocationLine("Total balance", total, BuckitTokens.TextSecondary)
            AllocationLine("Allocated", allocated, BuckitTokens.TextPrimary)
            Box(Modifier.fillMaxWidth().height(0.5.dp).background(BuckitTokens.InkBorder))
            AllocationLine(
                label = if (isBalanced) "✓ Fully allocated" else "Remaining",
                amount = remaining,
                color = if (isBalanced) BuckitTokens.Credit else BuckitTokens.Debit
            )
        }
    }
}

@Composable
fun AllocationLine(label: String, amount: Long, color: androidx.compose.ui.graphics.Color) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = color)
        Text("₹%,.0f".format(amount / 100.0), style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.W500, color = color)
    }
}

// Kept for OtherScreens.kt compatibility
@Composable
fun SectionLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = BuckitTokens.TextTertiary,
        modifier = Modifier.padding(bottom = 4.dp))
}

@Composable
fun AllocationSummaryCard(totalBalance: Long, allocated: Long, remaining: Long) =
    AllocationCard(total = totalBalance, allocated = allocated, remaining = remaining)

@Composable
fun AllocationRow(label: String, amount: Long, color: androidx.compose.ui.graphics.Color) =
    AllocationLine(label = label, amount = amount, color = color)
