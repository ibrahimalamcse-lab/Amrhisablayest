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
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.BiometricLockHelper
import com.example.data.AmarHishabDatabase
import com.example.data.LocalFinanceRepository
import com.example.data.LocalPrefsStore
import com.example.model.AppLanguage
import com.example.model.BudgetPlan
import com.example.model.DarkModeOption
import com.example.model.ShopEntryType
import com.example.model.TxType
import com.example.ui.BiometricLockOverlay
import com.example.ui.BudgetEditorScreen
import com.example.ui.BudgetsScreen
import com.example.ui.CategoryManagerSheet
import com.example.ui.HomeScreen
import com.example.ui.LedgerScreen
import com.example.ui.LoanEditorSheet
import com.example.ui.QuickAddHubSheet
import com.example.ui.QuickAddOption
import com.example.ui.ReportsScreen
import com.example.ui.SavedItemsManagerScreen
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
    val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()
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

    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 5 })
    var ledgerSubTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Loans, 1 = Shop
    var showQuickHub by rememberSaveable { mutableStateOf(false) }
    var showVoiceSheet by rememberSaveable { mutableStateOf(false) }
    var showCategorySheet by rememberSaveable { mutableStateOf(false) }
    var showSavedItemsScreen by rememberSaveable { mutableStateOf(false) }
    var showBudgetSheet by rememberSaveable { mutableStateOf(false) }
    var editingBudget by remember { mutableStateOf<BudgetPlan?>(null) }
    var showLoanSheet by rememberSaveable { mutableStateOf(false) }
    var showShopSheet by rememberSaveable { mutableStateOf(false) }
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

    val onContextFabClick: () -> Unit = {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        when (pagerState.currentPage) {
            0 -> showQuickHub = true
            1 -> {
                editingBudget = null
                showBudgetSheet = true
            }
            2 -> if (ledgerSubTab == 0) showLoanSheet = true else showShopSheet = true
            3 -> addTxType = TxType.EXPENSE
            else -> showCategorySheet = true
        }
    }

    val fabLabel = when (pagerState.currentPage) {
        0 -> strings.quickAddTitle
        1 -> strings.addBudget
        2 -> if (ledgerSubTab == 0) strings.addLoan else strings.addShopEntry
        3 -> strings.addTransaction
        else -> strings.addCategory
    }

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
                    Triple(3, strings.navReports, Icons.Default.Assessment),
                    Triple(4, strings.navSettings, Icons.Default.Settings)
                )

                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useRail = maxWidth >= 600.dp

                    Scaffold(
                        containerColor = Color.Transparent,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        floatingActionButton = {
                            if (pagerState.currentPage != 4) {
                                FloatingActionButton(
                                    onClick = onContextFabClick,
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.testTag("main_plus_fab")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = fabLabel)
                                }
                            }
                        },
                        bottomBar = {
                            if (!useRail) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    NavigationBar(
                                        containerColor = Color.Transparent,
                                        tonalElevation = 0.dp
                                    ) {
                                        navItems.forEach { (idx, label, icon) ->
                                            NavigationBarItem(
                                                selected = pagerState.currentPage == idx,
                                                onClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    scope.launch { pagerState.animateScrollToPage(idx) }
                                                },
                                                icon = { Icon(icon, contentDescription = label) },
                                                label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                                modifier = Modifier.testTag("nav_tab_$idx")
                                            )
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

                            // Responsive horizontal swipe across all 5 tabs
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
                                        swipeToDeleteEnabled = prefs.swipeToDeleteEnabled,
                                        onOpenQuickHub = { showQuickHub = true },
                                        onOpenVoice = { showVoiceSheet = true },
                                        onAddTransaction = { addTxType = it },
                                        onNavigateBudgets = { scope.launch { pagerState.animateScrollToPage(1) } },
                                        onNavigateLedger = { scope.launch { pagerState.animateScrollToPage(2) } },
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
                                        budgetsState = budgetsState,
                                        onRequestNewBudget = {
                                            editingBudget = null
                                            showBudgetSheet = true
                                        },
                                        onRequestEditBudget = { budget ->
                                            editingBudget = budget
                                            showBudgetSheet = true
                                        },
                                        onSaveBudget = viewModel::saveBudget,
                                        onSettleBudget = viewModel::settleBudget,
                                        onDeleteBudget = viewModel::deleteBudget,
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
                                        onRequestAddLoan = { showLoanSheet = true },
                                        onRequestAddShop = { showShopSheet = true },
                                        onSettleLoan = viewModel::settleLoan,
                                        onDeleteLoan = viewModel::deleteLoan,
                                        onSettleShopDue = viewModel::settleShopDue,
                                        onDeleteShopEntry = viewModel::deleteShopEntry
                                    )
                                    3 -> ReportsScreen(
                                        language = lang,
                                        currency = currency,
                                        darkTheme = isDark,
                                        transactionsState = transactionsState,
                                        loansState = loansState,
                                        shopState = shopState,
                                        filterFn = viewModel::filterTransactionsByPeriod,
                                        metricsFn = viewModel::computeMetrics,
                                        onMessage = viewModel::postStatus
                                    )
                                    4 -> SettingsScreen(
                                        activity = activity,
                                        prefs = prefs,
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
                                        onOpenCategories = { showCategorySheet = true },
                                        onOpenSavedItems = { showSavedItemsScreen = true },
                                        onDriveBackupWithToken = viewModel::backupToGoogleDrive,
                                        onDriveRestoreWithToken = viewModel::restoreFromGoogleDrive,
                                        onDriveConnected = viewModel::saveDriveEmail,
                                        onDisconnectDrive = viewModel::disconnectDriveAccount,
                                        onBuildBackupJson = viewModel::exportBackupJsonString,
                                        onRestoreBackupJson = viewModel::restoreFromBackupJson,
                                        onMessage = viewModel::postStatus
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showQuickHub) {
            QuickAddHubSheet(
                language = lang,
                onSelect = { option ->
                    showQuickHub = false
                    when (option) {
                        QuickAddOption.INCOME -> addTxType = TxType.INCOME
                        QuickAddOption.EXPENSE -> addTxType = TxType.EXPENSE
                        QuickAddOption.CATEGORY -> showCategorySheet = true
                        QuickAddOption.SAVED_ITEM -> showSavedItemsScreen = true
                        QuickAddOption.LOAN -> showLoanSheet = true
                        QuickAddOption.SHOP -> showShopSheet = true
                        QuickAddOption.BUDGET -> {
                            editingBudget = null
                            showBudgetSheet = true
                        }
                        QuickAddOption.VOICE -> showVoiceSheet = true
                    }
                },
                onDismiss = { showQuickHub = false }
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
                existing = editingBudget,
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
                existing = null,
                onSave = viewModel::saveLoan,
                onDismiss = { showLoanSheet = false }
            )
        }

        if (showShopSheet) {
            ShopEditorSheet(
                language = lang,
                currency = currency,
                existing = null,
                defaultEntryType = ShopEntryType.CASH_BUY,
                onSave = viewModel::saveShopEntry,
                onDismiss = { showShopSheet = false }
            )
        }
        }
    }
}
