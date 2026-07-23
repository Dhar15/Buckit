package com.buckit

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.*
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import com.buckit.ui.screens.*
import com.buckit.ui.theme.BuckitTheme
import dagger.hilt.android.AndroidEntryPoint
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.buckit.data.repository.BuckitRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.ui.unit.sp
import com.buckit.ui.theme.BuckitTokens
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.material3.MaterialTheme

// ─── Route constants ──────────────────────────────────────────────────────────

object Routes {
    const val SETUP          = "setup"
    const val PERMISSIONS    = "permissions"
    const val HOME           = "home/{bankAccountId}"
    const val WALLET_DETAIL  = "wallet/{walletId}"
    const val HISTORY        = "history/{bankAccountId}"
    const val MANUAL_TX      = "manual_tx/{bankAccountId}"
    const val RECONCILE      = "reconcile/{bankAccountId}"
    const val MANAGE_WALLETS = "manage_wallets/{bankAccountId}"
    const val TRANSFER       = "transfer/{bankAccountId}"
    const val SPLASH         = "splash"

    fun home(id: Long) = "home/$id"
    fun walletDetail(id: Long) = "wallet/$id"
    fun history(id: Long) = "history/$id"
    fun manualTx(id: Long) = "manual_tx/$id"
    fun reconcile(id: Long) = "reconcile/$id"
    fun manageWallets(id: Long) = "manage_wallets/$id"
    fun transfer(id: Long) = "transfer/$id"
}

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BuckitTheme {
                BuckitNavHost()
            }
        }
    }
}

@Composable
fun BuckitNavHost() {
    val navController = rememberNavController()

    NavHost(navController = navController, startDestination = Routes.SPLASH) {

        composable(Routes.SPLASH) {
            val vm: SplashViewModel = hiltViewModel()
            val destination by vm.destination.collectAsState()

            LaunchedEffect(destination) {
                destination?.let { dest ->
                    navController.navigate(dest) {
                        popUpTo(Routes.SPLASH) { inclusive = true }
                    }
                }
            }

            Box(
                modifier = Modifier.fillMaxSize().background(BuckitTokens.Ink),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "BUCKIT", style = MaterialTheme.typography.labelLarge,
                    color = BuckitTokens.Gold, letterSpacing = 4.sp
                )
            }
        }

        composable(Routes.PERMISSIONS){
            PermissionGateScreen(
                onAllGranted = {
                    navController.navigate(Routes.SETUP){
                        popUpTo(Routes.PERMISSIONS){ inclusive = true }
                    }
                }
            )
        }

        composable(Routes.SETUP) {
            SetupScreen(
                onSetupComplete = { bankAccountId ->
                    navController.navigate(Routes.home(bankAccountId)) {
                        popUpTo(Routes.SETUP) {
                            inclusive = true
                        }
                    }
                }
            )
        }

        composable(
            route = Routes.HOME,
            arguments = listOf(navArgument("bankAccountId") { type = NavType.LongType })
        ) { backStackEntry ->
            val bankAccountId = backStackEntry.arguments!!.getLong("bankAccountId")
            HomeScreen(
                bankAccountId = bankAccountId,
                onWalletClick = { walletId -> navController.navigate(Routes.walletDetail(walletId)) },
                onHistoryClick = { navController.navigate(Routes.history(bankAccountId)) },
                onAddManualTx = { navController.navigate(Routes.manualTx(bankAccountId)) },
                onReconcile = { navController.navigate(Routes.reconcile(bankAccountId)) },
                onManageWallets = { navController.navigate(Routes.manageWallets(bankAccountId)) },
                onTransfer = { navController.navigate(Routes.transfer(bankAccountId)) }
            )
        }

        composable(
            route = Routes.WALLET_DETAIL,
            arguments = listOf(navArgument("walletId") { type = NavType.LongType })
        ) { backStackEntry ->
            val walletId = backStackEntry.arguments!!.getLong("walletId")
            WalletDetailScreen(walletId = walletId, onBack = { navController.popBackStack() })
        }

        composable(
            route = Routes.HISTORY,
            arguments = listOf(navArgument("bankAccountId") { type = NavType.LongType })
        ) { backStackEntry ->
            val bankAccountId = backStackEntry.arguments!!.getLong("bankAccountId")
            TransactionHistoryScreen(bankAccountId = bankAccountId, onBack = { navController.popBackStack() })
        }

        composable(
            route = Routes.MANUAL_TX,
            arguments = listOf(navArgument("bankAccountId") { type = NavType.LongType })
        ) { backStackEntry ->
            val bankAccountId = backStackEntry.arguments!!.getLong("bankAccountId")
            ManualTransactionScreen(bankAccountId = bankAccountId, onDone = { navController.popBackStack() })
        }

        composable(
            route = Routes.RECONCILE,
            arguments = listOf(navArgument("bankAccountId") { type = NavType.LongType })
        ) { backStackEntry ->
            val bankAccountId = backStackEntry.arguments!!.getLong("bankAccountId")
            ReconcileScreen(bankAccountId = bankAccountId, onDone = { navController.popBackStack() })
        }

        composable(
            route = Routes.MANAGE_WALLETS,
            arguments = listOf(navArgument("bankAccountId") { type = NavType.LongType })
        ) { backStackEntry ->
            val bankAccountId = backStackEntry.arguments!!.getLong("bankAccountId")
            ManageWalletsScreen(bankAccountId = bankAccountId, onBack = { navController.popBackStack() })
        }

        composable(
            route = Routes.TRANSFER,
            arguments = listOf(navArgument("bankAccountId") { type = NavType.LongType })
        ) { backStackEntry ->
            val bankAccountId = backStackEntry.arguments!!.getLong("bankAccountId")
            TransferScreen(bankAccountId = bankAccountId, onDone = { navController.popBackStack() })
        }
    }
}

@HiltViewModel
class SplashViewModel @Inject constructor(
    private val repository: BuckitRepository
) : ViewModel() {
    val destination = MutableStateFlow<String?>(null)

    init {
        viewModelScope.launch {
            val accounts = repository.getAllAccounts().first()
            destination.value = if (accounts.isEmpty()) Routes.PERMISSIONS
            else Routes.home(accounts.first().id)
        }
    }
}
