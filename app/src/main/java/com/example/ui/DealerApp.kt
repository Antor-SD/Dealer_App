package com.example.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.DealerProfile
import com.example.data.DealerRepository
import com.example.data.Memo
import com.example.data.MemoExportHelper
import com.example.data.UiState
import com.example.ui.ai.BusinessContextBuilder
import com.example.ui.ai.DealerAiSheet
import com.example.ui.ai.DealerAiViewModel
import com.example.ui.auth.performSignOut
import com.example.ui.components.ErrorBanner
import com.example.ui.components.LoadingCentered
import com.example.ui.components.ShopSettingsDialog
import com.example.ui.screens.BakiScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MemoScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.StockScreen
import com.google.firebase.firestore.FirebaseFirestore

private enum class DealerTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String,
) {
    HOME(R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    STOCK(R.string.nav_stock, Icons.Rounded.Inventory2, Icons.Outlined.Inventory2, "nav_stock"),
    MEMO(R.string.nav_memo, Icons.Rounded.ReceiptLong, Icons.Outlined.ReceiptLong, "nav_memo"),
    BAKI(R.string.nav_baki, Icons.Rounded.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet, "nav_baki"),
    REPORT(R.string.nav_report, Icons.Rounded.BarChart, Icons.Outlined.BarChart, "nav_report"),
}

@Composable
fun DealerApp(
    currentUserId: String,
    userEmail: String?,
    onSignedOut: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val vm: DealerViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) { "APPLICATION_KEY missing" }
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                DealerViewModel(DealerRepository(db), currentUserId)
            }
        },
    )

    val profileState by vm.profileState.collectAsStateWithLifecycle()
    val productsState by vm.productsState.collectAsStateWithLifecycle()
    val customersState by vm.customersState.collectAsStateWithLifecycle()
    val memosState by vm.memosState.collectAsStateWithLifecycle()
    val paymentsState by vm.paymentsState.collectAsStateWithLifecycle()
    val isBusy by vm.isBusy.collectAsStateWithLifecycle()

    val aiVm: DealerAiViewModel = viewModel(key = "${currentUserId}_ai")
    val aiMessages by aiVm.messages.collectAsStateWithLifecycle()
    val aiUiState by aiVm.uiState.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var currentTab by remember { mutableStateOf(DealerTab.HOME) }
    var showSettings by remember { mutableStateOf(false) }
    var showAiAssistant by remember { mutableStateOf(false) }

    // Cross-tab action triggers
    var stockFilterLow by remember { mutableStateOf(false) }
    var stockOpenAdd by remember { mutableStateOf(false) }
    var memoOpenCreate by remember { mutableStateOf(false) }
    var selectedMemo by remember { mutableStateOf<Memo?>(null) }
    var bakiOpenCollect by remember { mutableStateOf(false) }
    var reportOpenCommission by remember { mutableStateOf(false) }

    LaunchedEffect(vm) {
        vm.events.collect { event ->
            when (event) {
                is AppEvent.Message -> snackbarHostState.showSnackbar(event.text)
                is AppEvent.MemoCreated -> {
                    currentTab = DealerTab.MEMO
                    selectedMemo = event.memo
                }
            }
        }
    }

    val profile = (profileState as? UiState.Success)?.data ?: DealerProfile()
    val products = (productsState as? UiState.Success)?.data.orEmpty()
    val customers = (customersState as? UiState.Success)?.data.orEmpty()
    val memos = (memosState as? UiState.Success)?.data.orEmpty()
    val payments = (paymentsState as? UiState.Success)?.data.orEmpty()

    val firstError = listOfNotNull(
        (profileState as? UiState.Error)?.message,
        (productsState as? UiState.Error)?.message,
        (customersState as? UiState.Error)?.message,
        (memosState as? UiState.Error)?.message,
        (paymentsState as? UiState.Error)?.message,
    ).firstOrNull()

    val isInitialLoading = productsState is UiState.Loading &&
        customersState is UiState.Loading &&
        memosState is UiState.Loading

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface,
                    ) {
                        DealerTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    selectedMemo = null
                                    currentTab = tab
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes),
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.tag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail(
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
                        containerColor = MaterialTheme.colorScheme.surface,
                        header = {
                            Icon(
                                imageVector = Icons.Rounded.ReceiptLong,
                                contentDescription = stringResource(R.string.app_name),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 12.dp, bottom = 12.dp),
                            )
                        },
                    ) {
                        DealerTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    selectedMemo = null
                                    currentTab = tab
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes),
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.tag),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when {
                        isInitialLoading -> LoadingCentered()
                        firstError != null && products.isEmpty() && memos.isEmpty() -> {
                            ErrorBanner(
                                message = firstError,
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                        else -> Crossfade(
                            targetState = currentTab,
                            animationSpec = tween(durationMillis = 160),
                            label = "dealer_tab_transition",
                        ) { tab ->
                            when (tab) {
                                DealerTab.HOME -> HomeScreen(
                                    profile = profile,
                                    products = products,
                                    customers = customers,
                                    memos = memos,
                                    payments = payments,
                                    onOpenSettings = { showSettings = true },
                                    onQuickNewMemo = {
                                        selectedMemo = null
                                        memoOpenCreate = true
                                        currentTab = DealerTab.MEMO
                                    },
                                    onQuickAddStock = {
                                        stockOpenAdd = true
                                        currentTab = DealerTab.STOCK
                                    },
                                    onQuickBakiCollect = {
                                        bakiOpenCollect = true
                                        currentTab = DealerTab.BAKI
                                    },
                                    onQuickPriceUpdate = {
                                        stockFilterLow = false
                                        stockOpenAdd = false
                                        currentTab = DealerTab.STOCK
                                    },
                                    onQuickCommission = {
                                        reportOpenCommission = true
                                        currentTab = DealerTab.REPORT
                                    },
                                    onOpenAiAssistant = { showAiAssistant = true },
                                    onOpenMemo = { m ->
                                        selectedMemo = m
                                        currentTab = DealerTab.MEMO
                                    },
                                    onGoToMemos = {
                                        selectedMemo = null
                                        currentTab = DealerTab.MEMO
                                    },
                                    onGoToLowStock = {
                                        stockFilterLow = true
                                        currentTab = DealerTab.STOCK
                                    },
                                )

                                DealerTab.STOCK -> StockScreen(
                                    products = products,
                                    priceHistoryStateFlow = vm.priceHistoryState,
                                    stockLogsStateFlow = vm.stockLogsState,
                                    initialFilterLowStock = stockFilterLow,
                                    openAddDialogInitially = stockOpenAdd,
                                    onConsumeInitialTriggers = {
                                        stockFilterLow = false
                                        stockOpenAdd = false
                                    },
                                    onSelectProductForAudit = vm::selectProductForAudit,
                                    onAddProduct = { b, m, v, buy, sell, stock, low ->
                                        vm.addProduct(b, m, v, buy, sell, stock, low)
                                    },
                                    onUpdatePrice = { pid, buy, sell, reason ->
                                        vm.updateProductPrice(pid, buy, sell, reason)
                                    },
                                    onAdjustStock = { pid, delta, note ->
                                        vm.adjustStock(pid, delta, note)
                                    },
                                    onDeleteProduct = { pid -> vm.deleteProduct(pid) },
                                )

                                DealerTab.MEMO -> MemoScreen(
                                    profile = profile,
                                    products = products,
                                    customers = customers,
                                    memos = memos,
                                    isBusy = isBusy,
                                    openCreateInitially = memoOpenCreate,
                                    selectedMemo = selectedMemo,
                                    onSelectMemo = { selectedMemo = it },
                                    onConsumeCreateTrigger = { memoOpenCreate = false },
                                    onCreateMemo = { cid, name, shop, phone, addr, items, disc, commPct, paid, note ->
                                        vm.createMemo(cid, name, shop, phone, addr, items, disc, commPct, paid, note)
                                    },
                                )

                                DealerTab.BAKI -> BakiScreen(
                                    profile = profile,
                                    customers = customers,
                                    memos = memos,
                                    payments = payments,
                                    openQuickCollectInitially = bakiOpenCollect,
                                    onConsumeQuickCollect = { bakiOpenCollect = false },
                                    onAddCustomer = { n, s, p, a, due ->
                                        vm.addCustomer(n, s, p, a, due)
                                    },
                                    onCollectPayment = { cid, amt, method, note ->
                                        vm.collectDuePayment(cid, amt, method, note)
                                    },
                                    onOpenMemo = { m ->
                                        selectedMemo = m
                                        currentTab = DealerTab.MEMO
                                    },
                                )

                                DealerTab.REPORT -> ReportsScreen(
                                    profile = profile,
                                    memos = memos,
                                    payments = payments,
                                    openCommissionInitially = reportOpenCommission,
                                    onConsumeCommissionTrigger = { reportOpenCommission = false },
                                    onOpenMemo = { m ->
                                        selectedMemo = m
                                        currentTab = DealerTab.MEMO
                                    },
                                    onNotify = vm::emitMessage,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSettings) {
        ShopSettingsDialog(
            profile = profile,
            userEmail = userEmail,
            isBusy = isBusy,
            onDismiss = { showSettings = false },
            onSave = { shop, owner, phone, addr ->
                vm.saveProfile(shop, owner, phone, addr) { showSettings = false }
            },
            onBuildBackupJson = {
                MemoExportHelper.buildFullBackupJson(profile, products, customers, memos, payments)
            },
            onBuildSalesCsv = {
                MemoExportHelper.buildSalesCsv(memos)
            },
            onNotify = vm::emitMessage,
            onDeleteAllData = {
                showSettings = false
                selectedMemo = null
                vm.deleteAllData()
            },
            onSignOut = {
                showSettings = false
                performSignOut(credentialManager, scope, onSignOutComplete = onSignedOut)
            },
        )
    }

    if (showAiAssistant) {
        DealerAiSheet(
            messages = aiMessages,
            uiState = aiUiState,
            onSendQuestion = { question ->
                val snapshot = BusinessContextBuilder.buildSnapshot(
                    profile = profile,
                    products = products,
                    customers = customers,
                    memos = memos,
                    payments = payments,
                )
                aiVm.sendQuestion(question, snapshot)
            },
            onRetry = aiVm::retryLast,
            onClearChat = aiVm::clearChat,
            onNotify = vm::emitMessage,
            onDismiss = { showAiAssistant = false },
        )
    }
}
