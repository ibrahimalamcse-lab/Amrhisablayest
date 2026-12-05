package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.BiometricLockHelper
import com.example.firebase.configureAppCheck
import com.example.data.AmarHishabDatabase
import com.example.data.LocalFinanceRepository
import com.example.data.LocalPrefsStore
import com.example.data.ScannedTargetKind
import com.example.model.AccountBook
import com.example.model.AppLanguage
import com.example.model.BudgetPlan
import com.example.model.DarkModeOption
import com.example.model.LoanRecord
import com.example.model.SavingsAccount
import com.example.model.ShopEntry
import com.example.model.ShopEntryType
import com.example.model.TxType
import com.example.model.UiState
import com.example.ui.AccountBookEditorDialog
import com.example.ui.BiometricLockOverlay
import com.example.ui.BookDetailScreen
import com.example.ui.BudgetEditorScreen
import com.example.ui.BudgetsScreen
import com.example.ui.CategoryManagerSheet
import com.example.ui.HomeScreen
import com.example.ui.LedgerScreen
import com.example.ui.LoanEditorSheet
import com.example.ui.PhotoScanSheet
import com.example.ui.QuickAddOption
import com.example.ui.ReportsScreen
import com.example.ui.SavedItemsManagerScreen
import com.example.ui.SavingsEditorSheet
import com.example.ui.SavingsScreen
import com.example.ui.SettingsScreen
import com.example.ui.ShopEditorSheet
import com.example.ui.TransactionEditorSheet
import com.example.ui.VoiceCommandSheet
import com.example.ui.theme.AmarHishabTheme
import com.example.ui.theme.ThemedBackground
import com.example.util.AppStrings
import com.example.viewmodel.FinanceViewModel
import com.example.widget.WidgetIntents
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {

    private var widgetLaunchAction = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        widgetLaunchAction.value = intent?.getStringExtra(WidgetIntents.EXTRA_LAUNCH_ACTION)
        enableEdgeToEdge()

        setContent {
            AppNavigation(
                activity = this,
                pendingLaunchAction = widgetLaunchAction.value,
                onConsumeLaunchAction = { widgetLaunchAction.value = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.hasExtra("FIREBASE_APPCHECK_DEBUG_TOKEN")) {
            configureAppCheck(this, intent)
        }
        widgetLaunchAction.value = intent.getStringExtra(WidgetIntents.EXTRA_LAUNCH_ACTION)
    }
}

@Composable
fun AppNavigation(
    activity: FragmentActivity,
    pendingLaunchAction: String?,
    onConsumeLaunchAction: () -> Unit
) {
    val financeViewModel: FinanceViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val localDb = AmarHishabDatabase.getInstance(app)
                FinanceViewModel(
                    localRepository = LocalFinanceRepository(localDb.financeDao()),
                    localPrefsStore = LocalPrefsStore(app),
                    appContext = app
                )
            }
        }
    )

    MainAppShell(
        activity = activity,
        viewModel = financeViewModel,
        pendingLaunchAction = pendingLaunchAction,
        onConsumeLaunchAction = onConsumeLaunchAction
    )
}

@Composable
private fun MainAppShell(
    activity: FragmentActivity,
    viewModel: FinanceViewModel,
    pendingLaunchAction: String?,
    onConsumeLaunchAction: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val categories by viewModel.categoriesState.collectAsStateWithLifecycle()
    val savedItems by viewModel.savedItemsState.collectAsStateWithLifecycle()
    val metrics by viewModel.summaryMetrics.collectAsStateWithLifecycle()
    val transactionsState by viewModel.transactionsState.collectAsStateWithLifecycle()
    val budgetsState by viewModel.budgetsState.collectAsStateWithLifecycle()
    val loansState by viewModel.loansState.collectAsStateWithLifecycle()
    val shopState by viewModel.shopEntriesState.collectAsStateWithLifecycle()
    val booksState by viewModel.booksState.collectAsStateWithLifecycle()
    val bookEntriesState by viewModel.bookEntriesState.collectAsStateWithLifecycle()
    val savingsState by viewModel.savingsState.collectAsStateWithLifecycle()
    val totalSavingsVaultBdt by viewModel.totalSavingsVaultBdt.collectAsStateWithLifecycle()
    val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()
    val scanState by viewModel.scanState.collectAsStateWithLifecycle()
    val scannedPreviewBitmap by viewModel.scannedPreviewBitmap.collectAsStateWithLifecycle()
    val scanOcrResult by viewModel.scanOcrResult.collectAsStateWithLifecycle()
    val scanAiWarning by viewModel.scanAiWarning.collectAsStateWithLifecycle()
    val isCloudSignedIn by viewModel.isCloudSignedIn.collectAsStateWithLifecycle()
    val driveBusy by viewModel.driveBusy.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

    val lang = prefs.langEnum()
    val currency = prefs.currencyEnum()
    val strings = AppStrings.get(lang)
    val isDark = when (prefs.darkModeEnum()) {
        DarkModeOption.SYSTEM -> isSystemInDarkTheme()
        DarkModeOption.LIGHT -> false
        DarkModeOption.DARK -> true
    }

    // 6 Top-Level Tabs: 0=Home, 1=Budgets, 2=Khata (Shop / Books / Loans), 3=Savings, 4=Reports, 5=Settings
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 6 })
    var ledgerSubTab by rememberSaveable { mutableIntStateOf(0) } // 0=Shop, 1=Books, 2=Loans

    var homeSpeedDialExpanded by rememberSaveable { mutableStateOf(false) }
    val calculatorState = com.example.ui.rememberCalculatorPopupState()
    var showVoiceSheet by rememberSaveable { mutableStateOf(false) }
    var showPhotoScanSheet by rememberSaveable { mutableStateOf(false) }
    var photoScanHint by remember { mutableStateOf<ScannedTargetKind?>(null) }
    var photoScanDefaultBookId by rememberSaveable { mutableStateOf("") }
    var showCategorySheet by rememberSaveable { mutableStateOf(false) }
    var showSavedItemsScreen by rememberSaveable { mutableStateOf(false) }
    var showBudgetSheet by rememberSaveable { mutableStateOf(false) }
    var budgetEditorNonce by rememberSaveable { mutableIntStateOf(0) }
    var editingBudget by remember { mutableStateOf<BudgetPlan?>(null) }

    var showLoanSheet by rememberSaveable { mutableStateOf(false) }
    var editingLoan by remember { mutableStateOf<LoanRecord?>(null) }

    var showShopSheet by rememberSaveable { mutableStateOf(false) }
    var editingShopEntry by remember { mutableStateOf<ShopEntry?>(null) }

    var showBookDialog by rememberSaveable { mutableStateOf(false) }
    var editingBook by remember { mutableStateOf<AccountBook?>(null) }
    var activeBookId by rememberSaveable { mutableStateOf<String?>(null) }

    var showSavingsSheet by rememberSaveable { mutableStateOf(false) }
    var editingSavings by remember { mutableStateOf<SavingsAccount?>(null) }

    var addTxType by remember { mutableStateOf<TxType?>(null) }

    var biometricUnlocked by rememberSaveable { mutableStateOf(false) }
    var biometricError by remember { mutableStateOf<String?>(null) }

    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {}

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(pagerState.currentPage) {
        if (pagerState.currentPage != 0 && homeSpeedDialExpanded) {
            homeSpeedDialExpanded = false
        }
    }

    val triggerBiometric = {
        BiometricLockHelper.authenticate(
            activity = activity,
            title = strings.appTitle,
            subtitle = strings.unlockWithBiometric,
            onSuccess = {
                biometricUnlocked = true
                biometricError = null
            },
            onError = { msg -> biometricError = msg }
        )
    }

    LaunchedEffect(prefs.biometricEnabled, biometricUnlocked) {
        if (prefs.biometricEnabled && !biometricUnlocked) {
            triggerBiometric()
        }
    }

    LaunchedEffect(pendingLaunchAction) {
        when (pendingLaunchAction) {
            WidgetIntents.ACTION_VOICE -> {
                showVoiceSheet = true
                onConsumeLaunchAction()
            }
            WidgetIntents.ACTION_ADD_EXPENSE -> {
                addTxType = TxType.EXPENSE
                onConsumeLaunchAction()
            }
            WidgetIntents.ACTION_ADD_INCOME -> {
                addTxType = TxType.INCOME
                onConsumeLaunchAction()
            }
            WidgetIntents.ACTION_LEDGER -> {
                pagerState.animateScrollToPage(2)
                onConsumeLaunchAction()
            }
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusMessage) {
        if (!statusMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(statusMessage!!)
            viewModel.clearStatus()
        }
    }

    val handleQuickOption: (QuickAddOption) -> Unit = { option ->
        homeSpeedDialExpanded = false
        when (option) {
            QuickAddOption.INCOME -> addTxType = TxType.INCOME
            QuickAddOption.EXPENSE -> addTxType = TxType.EXPENSE
            QuickAddOption.CATEGORY -> showCategorySheet = true
            QuickAddOption.SAVED_ITEM -> showSavedItemsScreen = true
            QuickAddOption.LOAN -> {
                editingLoan = null
                showLoanSheet = true
            }
            QuickAddOption.SHOP -> {
                editingShopEntry = null
                showShopSheet = true
            }
            QuickAddOption.BOOK -> {
                editingBook = null
                showBookDialog = true
            }
            QuickAddOption.SAVINGS -> {
                editingSavings = null
                showSavingsSheet = true
            }
            QuickAddOption.BUDGET -> {
                editingBudget = null
                budgetEditorNonce++
                showBudgetSheet = true
            }
            QuickAddOption.VOICE -> showVoiceSheet = true
            QuickAddOption.SCAN_PHOTO -> {
                photoScanHint = null
                photoScanDefaultBookId = ""
                showPhotoScanSheet = true
            }
        }
    }

    val openPhotoScan: (ScannedTargetKind?, String) -> Unit = { hint, bookId ->
        photoScanHint = hint
        photoScanDefaultBookId = bookId
        showPhotoScanSheet = true
    }

    val onContextFabClick: () -> Unit = {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        when (pagerState.currentPage) {
            0 -> homeSpeedDialExpanded = !homeSpeedDialExpanded
            1 -> {
                editingBudget = null
                budgetEditorNonce++
                showBudgetSheet = true
            }
            2 -> when (ledgerSubTab) {
                0 -> {
                    editingShopEntry = null
                    showShopSheet = true
                }
                1 -> {
                    editingBook = null
                    showBookDialog = true
                }
                else -> {
                    editingLoan = null
                    showLoanSheet = true
                }
            }
            3 -> {
                editingSavings = null
                showSavingsSheet = true
            }
            4 -> addTxType = TxType.EXPENSE
            else -> showCategorySheet = true
        }
    }

    val fabLabel = when (pagerState.currentPage) {
        0 -> strings.quickAddTitle
        1 -> strings.addBudget
        2 -> when (ledgerSubTab) {
            0 -> strings.addShopEntry
            1 -> strings.createBook
            else -> strings.addLoan
        }
        3 -> strings.addSavings
        4 -> strings.addTransaction
        else -> strings.addCategory
    }

    val activeBooksList = (booksState as? UiState.Success)?.data.orEmpty()
    val allBookEntries = (bookEntriesState as? UiState.Success)?.data.orEmpty()

    AmarHishabTheme(
        themeStyle = prefs.themeEnum(),
        darkModeOption = prefs.darkModeEnum(),
        fontChoice = prefs.fontEnum(),
        fontScale = prefs.fontScale
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (prefs.biometricEnabled && !biometricUnlocked) {
                BiometricLockOverlay(
                    language = lang,
                    errorText = biometricError,
                    onUnlockClick = triggerBiometric
                )
            } else {
                ThemedBackground(
                    themeStyle = prefs.themeEnum(),
                    darkModeOption = prefs.darkModeEnum()
                ) {
                    val navItems = listOf(
                        Triple(0, strings.navHome, Icons.Default.Home),
                        Triple(1, strings.navBudgets, Icons.Default.ShoppingBag),
                        Triple(2, strings.navLedger, Icons.Default.AccountBalanceWallet),
                        Triple(3, strings.navSavings, Icons.Default.Savings),
                        Triple(4, strings.navReports, Icons.Default.Assessment),
                        Triple(5, strings.navSettings, Icons.Default.Settings)
                    )

                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val useRail = maxWidth >= 600.dp

                        Scaffold(
                            containerColor = Color.Transparent,
                            snackbarHost = { SnackbarHost(snackbarHostState) },
                            floatingActionButton = {
                                if (pagerState.currentPage != 5) {
                                    FloatingActionButton(
                                        onClick = onContextFabClick,
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                        elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp),
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.testTag("main_plus_fab")
                                    ) {
                                        Icon(
                                            imageVector = if (pagerState.currentPage == 0 && homeSpeedDialExpanded) Icons.Default.Close else Icons.Default.Add,
                                            contentDescription = fabLabel
                                        )
                                    }
                                }
                            },
                            bottomBar = {
                                if (!useRail) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .windowInsetsPadding(WindowInsets.navigationBars)
                                                .padding(horizontal = 4.dp, vertical = 4.dp)
                                                .height(58.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            navItems.forEach { (idx, label, icon) ->
                                                val selected = pagerState.currentPage == idx
                                                Column(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(56.dp)
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .clickable {
                                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            scope.launch { pagerState.animateScrollToPage(idx) }
                                                        }
                                                        .testTag("nav_tab_$idx"),
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.Center
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .width(44.dp)
                                                            .height(26.dp)
                                                            .clip(RoundedCornerShape(13.dp))
                                                            .background(
                                                                if (selected) MaterialTheme.colorScheme.secondaryContainer
                                                                else Color.Transparent
                                                            ),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(
                                                            imageVector = icon,
                                                            contentDescription = label,
                                                            tint = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                                            modifier = Modifier.size(20.dp)
                                                        )
                                                    }
                                                    Text(
                                                        text = label,
                                                        fontSize = 10.sp,
                                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                        color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        softWrap = false,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        ) { innerPadding ->
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding)
                            ) {
                                if (useRail) {
                                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)) {
                                        navItems.forEach { (idx, label, icon) ->
                                            NavigationRailItem(
                                                selected = pagerState.currentPage == idx,
                                                onClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    scope.launch { pagerState.animateScrollToPage(idx) }
                                                },
                                                icon = { Icon(icon, contentDescription = label) },
                                                label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                            )
                                        }
                                    }
                                }

                                HorizontalPager(
                                    state = pagerState,
                                    beyondViewportPageCount = 0,
                                    modifier = Modifier.fillMaxSize()
                                ) { page ->
                                    when (page) {
                                        0 -> HomeScreen(
                                            language = lang,
                                            currency = currency,
                                            metrics = metrics,
                                            transactionsState = transactionsState,
                                            totalSavingsVaultBdt = totalSavingsVaultBdt,
                                            booksCount = activeBooksList.size,
                                            budgets = (budgetsState as? UiState.Success)?.data.orEmpty(),
                                            shopEntries = (shopState as? UiState.Success)?.data.orEmpty(),
                                            savingsAccounts = (savingsState as? UiState.Success)?.data.orEmpty(),
                                            books = activeBooksList,
                                            bookEntries = allBookEntries,
                                            loans = (loansState as? UiState.Success)?.data.orEmpty(),
                                            swipeToDeleteEnabled = prefs.swipeToDeleteEnabled,
                                            hideAmounts = prefs.hideHomeAmounts,
                                            blurLevelDp = prefs.homeBlurLevelDp,
                                            speedDialExpanded = homeSpeedDialExpanded,
                                            onToggleSpeedDial = { homeSpeedDialExpanded = !homeSpeedDialExpanded },
                                            onToggleHideAmounts = { viewModel.setHideHomeAmounts(!prefs.hideHomeAmounts) },
                                            onSpeedDialAction = handleQuickOption,
                                            onOpenVoice = { showVoiceSheet = true },
                                            onOpenPhotoScan = { openPhotoScan(null, "") },
                                            onOpenCalculator = { calculatorState.open() },
                                            onAddTransaction = { addTxType = it },
                                            onNavigateBudgets = { scope.launch { pagerState.animateScrollToPage(1) } },
                                            onNavigateLedger = {
                                                ledgerSubTab = 0
                                                scope.launch { pagerState.animateScrollToPage(2) }
                                            },
                                            onNavigateBooks = {
                                                ledgerSubTab = 1
                                                scope.launch { pagerState.animateScrollToPage(2) }
                                            },
                                            onNavigateLoans = {
                                                ledgerSubTab = 2
                                                scope.launch { pagerState.animateScrollToPage(2) }
                                            },
                                            onNavigateSavings = { scope.launch { pagerState.animateScrollToPage(3) } },
                                            onOpenBook = { bk -> activeBookId = bk.id },
                                            onDeleteTransaction = viewModel::deleteTransaction,
                                            onToggleLanguage = {
                                                viewModel.setLanguage(if (lang == AppLanguage.BN) AppLanguage.EN else AppLanguage.BN)
                                            }
                                        )
                                        1 -> BudgetsScreen(
                                            language = lang,
                                            currency = currency,
                                            darkTheme = isDark,
                                            swipeToDeleteEnabled = prefs.swipeToDeleteEnabled,
                                            hideScreenshotAmounts = prefs.hideScreenshotAmounts,
                                            onToggleHideScreenshotAmounts = viewModel::setHideScreenshotAmounts,
                                            budgetsState = budgetsState,
                                            onRequestNewBudget = {
                                                editingBudget = null
                                                budgetEditorNonce++
                                                showBudgetSheet = true
                                            },
                                            onRequestEditBudget = { budget ->
                                                editingBudget = budget
                                                budgetEditorNonce++
                                                showBudgetSheet = true
                                            },
                                            onCopyBudget = { budget ->
                                                val suffix = if (lang == AppLanguage.BN) "(কপি)" else "(Copy)"
                                                editingBudget = budget.duplicateForCopy(suffix)
                                                budgetEditorNonce++
                                                showBudgetSheet = true
                                            },
                                            onSaveBudget = viewModel::saveBudget,
                                            onSettleBudget = viewModel::settleBudget,
                                            onDeleteBudget = viewModel::deleteBudget,
                                            onOpenVoice = { showVoiceSheet = true },
                                            onOpenPhotoScan = { openPhotoScan(ScannedTargetKind.BUDGET, "") },
                                            onOpenCalculator = { calculatorState.open() },
                                            onMessage = viewModel::postStatus
                                        )
                                        2 -> LedgerScreen(
                                            language = lang,
                                            currency = currency,
                                            swipeToDeleteEnabled = prefs.swipeToDeleteEnabled,
                                            selectedSubTab = ledgerSubTab,
                                            onSubTabChange = { ledgerSubTab = it },
                                            loansState = loansState,
                                            shopState = shopState,
                                            booksState = booksState,
                                            bookEntriesState = bookEntriesState,
                                            onOpenVoice = { showVoiceSheet = true },
                                            onOpenPhotoScan = {
                                                val hint = when (ledgerSubTab) {
                                                    0 -> ScannedTargetKind.SHOP
                                                    1 -> ScannedTargetKind.BOOK_ENTRY
                                                    else -> ScannedTargetKind.LOAN
                                                }
                                                openPhotoScan(hint, "")
                                            },
                                            onOpenCalculator = { calculatorState.open() },
                                            onRequestAddShop = {
                                                editingShopEntry = null
                                                showShopSheet = true
                                            },
                                            onRequestEditShop = { entry ->
                                                editingShopEntry = entry
                                                showShopSheet = true
                                            },
                                            onAddMoreShopDue = { entry, amt, ch, note ->
                                                viewModel.addMoreDueToShopEntry(entry, amt, ch, note)
                                            },
                                            onPayShopPartial = viewModel::payShopEntryAmount,
                                            onSettleShopDue = viewModel::settleShopDue,
                                            onReopenShop = viewModel::reopenShopAccount,
                                            onDeleteShopEntry = viewModel::deleteShopEntry,
                                            onRequestNewBook = {
                                                editingBook = null
                                                showBookDialog = true
                                            },
                                            onRequestEditBook = { bk ->
                                                editingBook = bk
                                                showBookDialog = true
                                            },
                                            onOpenBook = { bk -> activeBookId = bk.id },
                                            onDeleteBook = viewModel::deleteBook,
                                            onRequestAddLoan = {
                                                editingLoan = null
                                                showLoanSheet = true
                                            },
                                            onRequestEditLoan = { loan ->
                                                editingLoan = loan
                                                showLoanSheet = true
                                            },
                                            onAddMoreLoanDue = viewModel::addMoreToLoan,
                                            onPayLoanPartial = viewModel::payLoanAmount,
                                            onSettleLoan = viewModel::settleLoan,
                                            onReopenLoan = viewModel::reopenLoanAccount,
                                            onDeleteLoan = viewModel::deleteLoan,
                                            onMessage = viewModel::postStatus
                                        )
                                        3 -> SavingsScreen(
                                            language = lang,
                                            currency = currency,
                                            savingsState = savingsState,
                                            totalSavingsVaultBdt = totalSavingsVaultBdt,
                                            onOpenVoice = { showVoiceSheet = true },
                                            onOpenPhotoScan = { openPhotoScan(ScannedTargetKind.SAVINGS, "") },
                                            onOpenCalculator = { calculatorState.open() },
                                            onRequestAddSavings = {
                                                editingSavings = null
                                                showSavingsSheet = true
                                            },
                                            onRequestEditSavings = { acc ->
                                                editingSavings = acc
                                                showSavingsSheet = true
                                            },
                                            onAdjustSavings = viewModel::adjustSavingsBalance,
                                            onDeleteSavings = viewModel::deleteSavingsAccount
                                        )
                                        4 -> ReportsScreen(
                                            language = lang,
                                            currency = currency,
                                            darkTheme = isDark,
                                            hideScreenshotAmounts = prefs.hideScreenshotAmounts,
                                            onToggleHideScreenshotAmounts = viewModel::setHideScreenshotAmounts,
                                            transactionsState = transactionsState,
                                            loansState = loansState,
                                            shopState = shopState,
                                            totalSavingsVaultBdt = totalSavingsVaultBdt,
                                            activeBooksCount = activeBooksList.size,
                                            filterFn = viewModel::filterTransactionsByPeriod,
                                            metricsFn = viewModel::computeMetrics,
                                            onOpenVoice = { showVoiceSheet = true },
                                            onOpenPhotoScan = { openPhotoScan(null, "") },
                                            onOpenCalculator = { calculatorState.open() },
                                            onMessage = viewModel::postStatus
                                        )
                                        5 -> SettingsScreen(
                                            activity = activity,
                                            prefs = prefs,
                                            isCloudSignedIn = isCloudSignedIn,
                                            driveBusy = driveBusy,
                                            onLanguageChange = viewModel::setLanguage,
                                            onThemeChange = viewModel::setThemeStyle,
                                            onDarkModeChange = viewModel::setDarkMode,
                                            onFontChange = viewModel::setFontChoice,
                                            onFontScaleChange = viewModel::setFontScale,
                                            onCurrencyChange = viewModel::setCurrency,
                                            onBiometricToggle = { enabled ->
                                                if (enabled && !BiometricLockHelper.canAuthenticate(activity)) {
                                                    viewModel.postStatus(
                                                        if (lang == AppLanguage.BN) "ডিভাইসে ফিঙ্গারপ্রিন্ট বা পিন সেট করা নেই"
                                                        else "No biometric or device PIN configured on this device"
                                                    )
                                                } else {
                                                    if (enabled) biometricUnlocked = true
                                                    viewModel.setBiometricEnabled(enabled)
                                                }
                                            },
                                            onSwipeToDeleteToggle = viewModel::setSwipeToDeleteEnabled,
                                            onAutoSyncToggle = viewModel::setAutoSyncEnabled,
                                            onHideHomeAmountsToggle = viewModel::setHideHomeAmounts,
                                            onHideScreenshotAmountsToggle = viewModel::setHideScreenshotAmounts,
                                            onHomeBlurLevelChange = viewModel::setHomeBlurLevelDp,
                                            onOpenCategories = { showCategorySheet = true },
                                            onOpenSavedItems = { showSavedItemsScreen = true },
                                            onGoogleSignedIn = viewModel::onGoogleSignedIn,
                                            onSignOutGoogle = viewModel::disconnectGoogleAccount,
                                            onSyncNow = viewModel::syncNow,
                                            onRestoreCloud = viewModel::restoreFromCloud,
                                            onLinkDriveAutoSyncFile = viewModel::linkDriveAutoSyncFile,
                                            onUnlinkDriveAutoSyncFile = viewModel::unlinkDriveAutoSyncFile,
                                            onRestoreLinkedDriveFile = viewModel::restoreFromLinkedDriveFile,
                                            onBuildBackupJson = viewModel::exportBackupJsonString,
                                            onRestoreBackupJson = viewModel::restoreFromBackupJson,
                                            onOpenVoice = { showVoiceSheet = true },
                                            onOpenCalculator = { calculatorState.open() },
                                            onMessage = viewModel::postStatus
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Full-Screen Talikhata Book Ledger Screen
            val activeBook = activeBookId?.let { id -> activeBooksList.firstOrNull { it.id == id } }
            if (activeBook != null) {
                BookDetailScreen(
                    book = activeBook,
                    entries = allBookEntries.filter { it.bookId == activeBook.id },
                    language = lang,
                    currency = currency,
                    onEditBook = {
                        editingBook = activeBook
                        showBookDialog = true
                    },
                    onOpenVoice = { showVoiceSheet = true },
                    onOpenPhotoScan = { openPhotoScan(ScannedTargetKind.BOOK_ENTRY, activeBook.id) },
                    onOpenCalculator = { calculatorState.open() },
                    onSaveEntry = viewModel::saveBookEntry,
                    onAddMoreDue = viewModel::addMoreDueToBookEntry,
                    onPayEntryPartial = viewModel::payBookEntryAmount,
                    onReopenEntry = viewModel::reopenBookEntry,
                    onDeleteEntry = viewModel::deleteBookEntry,
                    onDismiss = { activeBookId = null }
                )
            }

            if (showBookDialog) {
                AccountBookEditorDialog(
                    language = lang,
                    existing = editingBook,
                    onSave = viewModel::saveBook,
                    onDismiss = {
                        showBookDialog = false
                        editingBook = null
                    }
                )
            }

            if (showSavingsSheet) {
                SavingsEditorSheet(
                    language = lang,
                    currency = currency,
                    existing = editingSavings,
                    onSave = viewModel::saveSavingsAccount,
                    onDismiss = {
                        showSavingsSheet = false
                        editingSavings = null
                    }
                )
            }

            if (showCategorySheet) {
                CategoryManagerSheet(
                    language = lang,
                    categories = categories,
                    onAddCategory = viewModel::addCategory,
                    onDeleteCategory = viewModel::deleteCategory,
                    onDismiss = { showCategorySheet = false }
                )
            }

            if (showSavedItemsScreen) {
                SavedItemsManagerScreen(
                    language = lang,
                    currency = currency,
                    categories = categories,
                    savedItems = savedItems,
                    onSavePreset = viewModel::upsertSavedItemPreset,
                    onDeletePreset = viewModel::deleteItemPreset,
                    onDismiss = { showSavedItemsScreen = false }
                )
            }

            if (showVoiceSheet) {
                VoiceCommandSheet(
                    language = lang,
                    currency = currency,
                    voiceState = voiceState,
                    onAnalyze = viewModel::parseVoiceTranscript,
                    onConfirmAction = { action ->
                        viewModel.commitVoiceAction(action)
                        showVoiceSheet = false
                    },
                    onDismiss = {
                        viewModel.clearVoiceState()
                        showVoiceSheet = false
                    }
                )
            }

            if (showPhotoScanSheet) {
                PhotoScanSheet(
                    language = lang,
                    currency = currency,
                    categories = categories,
                    books = activeBooksList,
                    defaultHint = photoScanHint,
                    defaultBookId = photoScanDefaultBookId,
                    scanState = scanState,
                    previewBitmap = scannedPreviewBitmap,
                    ocrResult = scanOcrResult,
                    aiWarning = scanAiWarning,
                    onAnalyzeImage = viewModel::analyzeScannedImage,
                    onConfirmSave = { draft ->
                        viewModel.commitScannedDraft(draft)
                        showPhotoScanSheet = false
                    },
                    onDismiss = {
                        viewModel.clearScanState()
                        showPhotoScanSheet = false
                    }
                )
            }

            if (addTxType != null) {
                TransactionEditorSheet(
                    language = lang,
                    currency = currency,
                    categories = categories,
                    initialType = addTxType!!,
                    onManageCategories = {
                        addTxType = null
                        showCategorySheet = true
                    },
                    onSave = viewModel::addTransaction,
                    onDismiss = { addTxType = null }
                )
            }

            if (showBudgetSheet) {
                BudgetEditorScreen(
                    language = lang,
                    currency = currency,
                    categories = categories,
                    savedItems = savedItems,
                    previousBudgets = (budgetsState as? UiState.Success)?.data.orEmpty(),
                    existing = editingBudget,
                    sessionNonce = budgetEditorNonce,
                    onAddCategory = viewModel::addCategory,
                    onSaveItemPreset = viewModel::saveItemPreset,
                    onDeleteItemPreset = viewModel::deleteItemPreset,
                    onSave = viewModel::saveBudget,
                    onAutoSave = { viewModel.saveBudget(it, showFeedback = false) },
                    onDismiss = {
                        showBudgetSheet = false
                        editingBudget = null
                    }
                )
            }

            if (showLoanSheet) {
                LoanEditorSheet(
                    language = lang,
                    currency = currency,
                    existing = editingLoan,
                    onSave = viewModel::saveLoan,
                    onDismiss = {
                        showLoanSheet = false
                        editingLoan = null
                    }
                )
            }

            if (showShopSheet) {
                ShopEditorSheet(
                    language = lang,
                    currency = currency,
                    existing = editingShopEntry,
                    defaultEntryType = ShopEntryType.CASH_BUY,
                    onSave = viewModel::saveShopEntry,
                    onDismiss = {
                        showShopSheet = false
                        editingShopEntry = null
                    }
                )
            }

            com.example.ui.GlobalCalculatorOverlay(
                state = calculatorState,
                language = lang,
                onCopiedMessage = viewModel::postStatus
            )
        }
    }
}
