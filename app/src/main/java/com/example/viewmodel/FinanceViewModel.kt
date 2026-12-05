package com.example.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.auth.AuthHelper
import com.example.auth.GoogleAccountSignInResult
import com.example.backup.GoogleDriveBackupManager
import com.example.data.CloudSyncRepository
import com.example.data.LocalFinanceRepository
import com.example.data.LocalPrefsStore
import com.example.data.LensOcrResult
import com.example.data.PhotoScanAnalyzer
import com.example.data.ScannedEntryDraft
import com.example.data.ScannedTargetKind
import com.example.data.VoiceActionTarget
import com.example.data.VoiceCommandParser
import com.example.export.BackupPayload
import com.example.export.ExportManager
import com.example.model.AccountBook
import com.example.model.AccountDeltaType
import com.example.model.AccountHistoryEntry
import com.example.model.AppLanguage
import com.example.model.BookEntry
import com.example.model.BookEntryType
import com.example.model.BookType
import com.example.model.BudgetItem
import com.example.model.BudgetPlan
import com.example.model.CategoryItem
import com.example.model.CurrencyCode
import com.example.model.DarkModeOption
import com.example.model.FinanceTransaction
import com.example.model.FontChoice
import com.example.model.LoanRecord
import com.example.model.PaymentChannel
import com.example.model.ReportPeriod
import com.example.model.SavedItemPreset
import com.example.model.SavingsAccount
import com.example.model.ShopEntry
import com.example.model.ShopEntryType
import com.example.model.ThemeStyle
import com.example.model.TxType
import com.example.model.UiState
import com.example.model.UserPreferences
import com.example.notifications.DueReminderScheduler
import com.example.util.CurrencyFormatter
import com.example.widget.WidgetIntents
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong

data class ChannelBalances(
    val cashNetBdt: Double = 0.0,
    val bankNetBdt: Double = 0.0,
    val mfsNetBdt: Double = 0.0,
    val cashInBdt: Double = 0.0,
    val cashOutBdt: Double = 0.0,
    val bankInBdt: Double = 0.0,
    val bankOutBdt: Double = 0.0,
    val mfsInBdt: Double = 0.0,
    val mfsOutBdt: Double = 0.0
)

data class SummaryMetrics(
    val incomeBdt: Double = 0.0,
    val expenseBdt: Double = 0.0,
    val savingsBdt: Double = 0.0,
    val openingBalanceBdt: Double = 0.0,
    val channels: ChannelBalances = ChannelBalances()
)

fun computeRawSummaryMetrics(list: List<FinanceTransaction>): SummaryMetrics {
    var income = 0.0
    var expense = 0.0
    var cashIn = 0.0
    var cashOut = 0.0
    var bankIn = 0.0
    var bankOut = 0.0
    var mfsIn = 0.0
    var mfsOut = 0.0

    list.forEach { tx ->
        val isIncome = tx.type == TxType.INCOME.name
        if (isIncome) income += tx.amountBdt else expense += tx.amountBdt
        val channel = runCatching { PaymentChannel.valueOf(tx.channel) }.getOrDefault(PaymentChannel.CASH)
        when (channel) {
            PaymentChannel.CASH -> if (isIncome) cashIn += tx.amountBdt else cashOut += tx.amountBdt
            PaymentChannel.BANK -> if (isIncome) bankIn += tx.amountBdt else bankOut += tx.amountBdt
            PaymentChannel.MFS -> if (isIncome) mfsIn += tx.amountBdt else mfsOut += tx.amountBdt
        }
    }

    return SummaryMetrics(
        incomeBdt = income,
        expenseBdt = expense,
        savingsBdt = income - expense,
        openingBalanceBdt = 0.0,
        channels = ChannelBalances(
            cashNetBdt = cashIn - cashOut,
            bankNetBdt = bankIn - bankOut,
            mfsNetBdt = mfsIn - mfsOut,
            cashInBdt = cashIn,
            cashOutBdt = cashOut,
            bankInBdt = bankIn,
            bankOutBdt = bankOut,
            mfsInBdt = mfsIn,
            mfsOutBdt = mfsOut
        )
    )
}

fun computeMonthlyCarryoverMetrics(
    list: List<FinanceTransaction>,
    nowMillis: Long = System.currentTimeMillis()
): SummaryMetrics {
    val startCal = Calendar.getInstance().apply {
        timeInMillis = nowMillis
        set(Calendar.DAY_OF_MONTH, 1)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val monthStartMillis = startCal.timeInMillis
    val nextMonthCal = (startCal.clone() as Calendar).apply {
        add(Calendar.MONTH, 1)
    }
    val nextMonthStartMillis = nextMonthCal.timeInMillis

    val priorTxs = list.filter { it.txTimeMillis < monthStartMillis }
    val currentMonthTxs = list.filter { it.txTimeMillis in monthStartMillis until nextMonthStartMillis }
    val upToCurrentMonthTxs = list.filter { it.txTimeMillis < nextMonthStartMillis }

    val priorMetrics = computeRawSummaryMetrics(priorTxs)
    val monthMetrics = computeRawSummaryMetrics(currentMonthTxs)
    val cumulativeMetrics = computeRawSummaryMetrics(upToCurrentMonthTxs)

    val openingBalance = priorMetrics.incomeBdt - priorMetrics.expenseBdt
    return SummaryMetrics(
        incomeBdt = monthMetrics.incomeBdt,
        expenseBdt = monthMetrics.expenseBdt,
        savingsBdt = openingBalance + monthMetrics.incomeBdt - monthMetrics.expenseBdt,
        openingBalanceBdt = openingBalance,
        channels = ChannelBalances(
            cashNetBdt = cumulativeMetrics.channels.cashNetBdt,
            bankNetBdt = cumulativeMetrics.channels.bankNetBdt,
            mfsNetBdt = cumulativeMetrics.channels.mfsNetBdt,
            cashInBdt = monthMetrics.channels.cashInBdt,
            cashOutBdt = monthMetrics.channels.cashOutBdt,
            bankInBdt = monthMetrics.channels.bankInBdt,
            bankOutBdt = monthMetrics.channels.bankOutBdt,
            mfsInBdt = monthMetrics.channels.mfsInBdt,
            mfsOutBdt = monthMetrics.channels.mfsOutBdt
        )
    )
}

class FinanceViewModel(
    private val localRepository: LocalFinanceRepository,
    private val localPrefsStore: LocalPrefsStore,
    private val appContext: Context,
    private val cloudSyncRepository: CloudSyncRepository = CloudSyncRepository(appContext)
) : ViewModel() {

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _voiceState = MutableStateFlow<UiState<VoiceActionTarget>?>(null)
    val voiceState: StateFlow<UiState<VoiceActionTarget>?> = _voiceState.asStateFlow()

    private val _scanState = MutableStateFlow<UiState<ScannedEntryDraft>?>(null)
    val scanState: StateFlow<UiState<ScannedEntryDraft>?> = _scanState.asStateFlow()

    private val _scannedPreviewBitmap = MutableStateFlow<Bitmap?>(null)
    val scannedPreviewBitmap: StateFlow<Bitmap?> = _scannedPreviewBitmap.asStateFlow()

    private val _scanOcrResult = MutableStateFlow<LensOcrResult?>(null)
    val scanOcrResult: StateFlow<LensOcrResult?> = _scanOcrResult.asStateFlow()

    private val _scanAiWarning = MutableStateFlow<String?>(null)
    val scanAiWarning: StateFlow<String?> = _scanAiWarning.asStateFlow()

    private val _driveBusy = MutableStateFlow(false)
    val driveBusy: StateFlow<Boolean> = _driveBusy.asStateFlow()

    private val _isCloudSignedIn = MutableStateFlow(cloudSyncRepository.currentUserId() != null)
    val isCloudSignedIn: StateFlow<Boolean> = _isCloudSignedIn.asStateFlow()

    private val suppressCloudPushUntil = AtomicLong(0L)
    private var lastAutoDriveContentHash: Int = 0

    val preferences: StateFlow<UserPreferences> = localPrefsStore.localPrefsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UserPreferences()
        )

    val categoriesState: StateFlow<List<CategoryItem>> =
        localRepository.observeCategories()
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val savedItemsState: StateFlow<List<SavedItemPreset>> =
        localRepository.observeSavedItems()
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val transactionsState: StateFlow<UiState<List<FinanceTransaction>>> =
        localRepository.observeTransactions()
            .catch { error ->
                if (error is CancellationException) throw error
            }
            .combine(MutableStateFlow(Unit)) { list, _ ->
                UiState.Success(list) as UiState<List<FinanceTransaction>>
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val budgetsState: StateFlow<UiState<List<BudgetPlan>>> =
        localRepository.observeBudgets()
            .catch { error ->
                if (error is CancellationException) throw error
            }
            .combine(MutableStateFlow(Unit)) { list, _ ->
                UiState.Success(list) as UiState<List<BudgetPlan>>
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val loansState: StateFlow<UiState<List<LoanRecord>>> =
        localRepository.observeLoans()
            .catch { error ->
                if (error is CancellationException) throw error
            }
            .combine(MutableStateFlow(Unit)) { list, _ ->
                UiState.Success(list) as UiState<List<LoanRecord>>
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val shopEntriesState: StateFlow<UiState<List<ShopEntry>>> =
        localRepository.observeShopEntries()
            .catch { error ->
                if (error is CancellationException) throw error
            }
            .combine(MutableStateFlow(Unit)) { list, _ ->
                UiState.Success(list) as UiState<List<ShopEntry>>
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val booksState: StateFlow<UiState<List<AccountBook>>> =
        localRepository.observeBooks()
            .catch { error ->
                if (error is CancellationException) throw error
            }
            .combine(MutableStateFlow(Unit)) { list, _ ->
                UiState.Success(list) as UiState<List<AccountBook>>
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val bookEntriesState: StateFlow<UiState<List<BookEntry>>> =
        localRepository.observeBookEntries()
            .catch { error ->
                if (error is CancellationException) throw error
            }
            .combine(MutableStateFlow(Unit)) { list, _ ->
                UiState.Success(list) as UiState<List<BookEntry>>
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val savingsState: StateFlow<UiState<List<SavingsAccount>>> =
        localRepository.observeSavings()
            .catch { error ->
                if (error is CancellationException) throw error
            }
            .combine(MutableStateFlow(Unit)) { list, _ ->
                UiState.Success(list) as UiState<List<SavingsAccount>>
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val totalSavingsVaultBdt: StateFlow<Double> =
        savingsState.combine(MutableStateFlow(Unit)) { sUi, _ ->
            (sUi as? UiState.Success)?.data?.sumOf { it.balanceBdt } ?: 0.0
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0.0)

    val summaryMetrics: StateFlow<SummaryMetrics> =
        transactionsState.combine(MutableStateFlow(Unit)) { txUi, _ ->
            val list = (txUi as? UiState.Success)?.data.orEmpty()
            computeMonthlyHomeMetrics(list)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), SummaryMetrics())

    init {
        viewModelScope.launch {
            localRepository.ensureDefaultCategories()
        }
        startWidgetSyncLoop()
        startCloudStartupSync()
        startDriveAutoSyncLoop()
    }

    override fun onCleared() {
        cloudSyncRepository.detachListeners()
        super.onCleared()
    }

    private data class WidgetSyncState(
        val metrics: SummaryMetrics,
        val currency: CurrencyCode,
        val lang: AppLanguage,
        val hideAmounts: Boolean
    )

    @OptIn(FlowPreview::class)
    private fun startWidgetSyncLoop() {
        viewModelScope.launch(Dispatchers.IO) {
            combine(summaryMetrics, preferences) { metrics, prefs ->
                WidgetSyncState(metrics, prefs.currencyEnum(), prefs.langEnum(), prefs.hideHomeAmounts)
            }
                .distinctUntilChanged()
                .debounce(350L)
                .collect { (metrics, currency, lang, hideAmounts) ->
                    localPrefsStore.updateWidgetCache(
                        incomeFormatted = CurrencyFormatter.formatOrMask(metrics.incomeBdt, currency, hideAmounts),
                        expenseFormatted = CurrencyFormatter.formatOrMask(metrics.expenseBdt, currency, hideAmounts),
                        savingsFormatted = CurrencyFormatter.formatOrMask(metrics.savingsBdt, currency, hideAmounts),
                        lang = lang
                    )
                    WidgetIntents.refreshAllWidgets(appContext)
                }
        }
    }

    private fun startCloudStartupSync() {
        viewModelScope.launch(Dispatchers.IO) {
            val prefs = localPrefsStore.localPrefsFlow.first()
            val existingUid = cloudSyncRepository.currentUserId()
            if (existingUid != null) {
                _isCloudSignedIn.value = true
                if (prefs.autoSyncEnabled) {
                    attachCloudListeners()
                    syncWithCloudInternal(preferRemoteOnConflict = false, showToast = false)
                }
            } else if (prefs.driveAccountEmail.isNotBlank() && prefs.autoSyncEnabled) {
                val silentRes = AuthHelper.trySilentGoogleSignIn(appContext)
                if (silentRes is GoogleAccountSignInResult.Success) {
                    _isCloudSignedIn.value = true
                    localPrefsStore.save(
                        localPrefsStore.localPrefsFlow.first().copy(driveAccountEmail = silentRes.email)
                    )
                    attachCloudListeners()
                    syncWithCloudInternal(preferRemoteOnConflict = false, showToast = false)
                }
            }
        }
    }

    @OptIn(FlowPreview::class)
    private fun startDriveAutoSyncLoop() {
        viewModelScope.launch(Dispatchers.IO) {
            val coreFlow = combine(
                transactionsState,
                budgetsState,
                loansState,
                shopEntriesState
            ) { txUi, bUi, lUi, sUi ->
                listOf(txUi, bUi, lUi, sUi)
            }
            val extendedFlow = combine(
                booksState,
                bookEntriesState,
                savingsState,
                preferences
            ) { bkUi, beUi, svUi, prefs ->
                Pair(listOf(bkUi, beUi, svUi), prefs)
            }
            combine(coreFlow, extendedFlow) { core, (ext, prefs) ->
                val ready = core.all { it is UiState.Success } && ext.all { it is UiState.Success }
                val hash = listOf(
                    (core[0] as? UiState.Success)?.data,
                    (core[1] as? UiState.Success)?.data,
                    (core[2] as? UiState.Success)?.data,
                    (core[3] as? UiState.Success)?.data,
                    (ext[0] as? UiState.Success)?.data,
                    (ext[1] as? UiState.Success)?.data,
                    (ext[2] as? UiState.Success)?.data
                ).hashCode()
                Triple(ready && prefs.autoSyncEnabled && prefs.driveAutoSyncUri.isNotBlank(), hash, prefs.driveAutoSyncUri)
            }
                .distinctUntilChanged()
                .debounce(1500L)
                .collect { (shouldWrite, hash, uriStr) ->
                    if (shouldWrite && hash != lastAutoDriveContentHash) {
                        val txs = (transactionsState.value as? UiState.Success)?.data.orEmpty()
                        val budgets = (budgetsState.value as? UiState.Success)?.data.orEmpty()
                        val loans = (loansState.value as? UiState.Success)?.data.orEmpty()
                        val shops = (shopEntriesState.value as? UiState.Success)?.data.orEmpty()
                        val books = (booksState.value as? UiState.Success)?.data.orEmpty()
                        val bookEntries = (bookEntriesState.value as? UiState.Success)?.data.orEmpty()
                        val savings = (savingsState.value as? UiState.Success)?.data.orEmpty()
                        val json = ExportManager.exportBackupJson(txs, budgets, loans, shops, books, bookEntries, savings)
                        val res = GoogleDriveBackupManager.writeBackupToUri(appContext, uriStr, json)
                        if (res.isSuccess) {
                            lastAutoDriveContentHash = hash
                            val current = localPrefsStore.localPrefsFlow.first()
                            localPrefsStore.save(current.copy(lastDriveBackupAt = System.currentTimeMillis()))
                        }
                    }
                }
        }
    }

    private fun attachCloudListeners() {
        if (cloudSyncRepository.currentUserId() == null) return
        cloudSyncRepository.attachRealtimeListeners(viewModelScope, localRepository) { ts ->
            suppressCloudPushUntil.set(System.currentTimeMillis() + 1200L)
            viewModelScope.launch(Dispatchers.IO) {
                val cur = localPrefsStore.localPrefsFlow.first()
                localPrefsStore.save(cur.copy(lastCloudSyncAt = ts))
            }
        }
    }

    private fun pushIfAutoSync(block: suspend CloudSyncRepository.() -> Unit) {
        if (!preferences.value.autoSyncEnabled) return
        if (cloudSyncRepository.currentUserId() == null) return
        if (System.currentTimeMillis() < suppressCloudPushUntil.get()) return
        viewModelScope.launch(Dispatchers.IO) {
            cloudSyncRepository.block()
            val cur = localPrefsStore.localPrefsFlow.first()
            localPrefsStore.save(cur.copy(lastCloudSyncAt = System.currentTimeMillis()))
        }
    }

    fun computeMetrics(list: List<FinanceTransaction>): SummaryMetrics =
        computeRawSummaryMetrics(list)

    fun computeMonthlyHomeMetrics(
        list: List<FinanceTransaction>,
        nowMillis: Long = System.currentTimeMillis()
    ): SummaryMetrics = computeMonthlyCarryoverMetrics(list, nowMillis)

    fun filterTransactionsByPeriod(
        list: List<FinanceTransaction>,
        period: ReportPeriod,
        customStartMillis: Long,
        customEndMillis: Long
    ): List<FinanceTransaction> {
        if (period == ReportPeriod.ALL) return list
        val cal = Calendar.getInstance()
        val now = System.currentTimeMillis()
        val start = when (period) {
            ReportPeriod.DAILY -> {
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                cal.timeInMillis
            }
            ReportPeriod.WEEKLY -> now - 7L * 86_400_000L
            ReportPeriod.MONTHLY -> {
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                cal.timeInMillis
            }
            ReportPeriod.CUSTOM -> minOf(customStartMillis, customEndMillis)
            ReportPeriod.ALL -> 0L
        }
        val end = if (period == ReportPeriod.CUSTOM) maxOf(customStartMillis, customEndMillis) + 86_399_999L else now + 60_000L
        return list.filter { it.txTimeMillis in start..end }
    }

    fun clearStatus() {
        _statusMessage.value = null
    }

    fun postStatus(msg: String) {
        _statusMessage.value = msg
    }

    fun updatePreferences(transform: (UserPreferences) -> UserPreferences) {
        viewModelScope.launch {
            val updated = transform(preferences.value)
            localPrefsStore.save(updated)
            pushIfAutoSync { upsertPreferences(updated) }
        }
    }

    fun setLanguage(lang: AppLanguage) = updatePreferences { it.copy(language = lang.name) }
    fun setThemeStyle(style: ThemeStyle) = updatePreferences { it.copy(themeStyle = style.name) }
    fun setDarkMode(mode: DarkModeOption) = updatePreferences { it.copy(darkMode = mode.name) }
    fun setFontChoice(font: FontChoice) = updatePreferences { it.copy(fontChoice = font.name) }
    fun setFontScale(scale: Float) = updatePreferences { it.copy(fontScale = scale.coerceIn(0.85f, 1.35f)) }
    fun setCurrency(currency: CurrencyCode) = updatePreferences { it.copy(currency = currency.name) }
    fun setBiometricEnabled(enabled: Boolean) = updatePreferences { it.copy(biometricEnabled = enabled) }
    fun setSwipeToDeleteEnabled(enabled: Boolean) = updatePreferences { it.copy(swipeToDeleteEnabled = enabled) }
    fun setHideHomeAmounts(hidden: Boolean) = updatePreferences { it.copy(hideHomeAmounts = hidden) }
    fun setHideScreenshotAmounts(hidden: Boolean) = updatePreferences { it.copy(hideScreenshotAmounts = hidden) }
    fun setHomeBlurLevelDp(levelDp: Float) = updatePreferences { it.copy(homeBlurLevelDp = levelDp.coerceIn(0f, 30f)) }

    fun setAutoSyncEnabled(enabled: Boolean) {
        viewModelScope.launch {
            val updated = preferences.value.copy(autoSyncEnabled = enabled)
            localPrefsStore.save(updated)
            if (enabled) {
                if (cloudSyncRepository.currentUserId() != null) {
                    attachCloudListeners()
                    syncWithCloudInternal(preferRemoteOnConflict = false, showToast = false)
                }
                if (updated.driveAutoSyncUri.isNotBlank()) {
                    writeToLinkedDriveUriInternal(updated.driveAutoSyncUri, showToast = false)
                }
            } else {
                cloudSyncRepository.detachListeners()
            }
            if (cloudSyncRepository.currentUserId() != null) {
                cloudSyncRepository.upsertPreferences(updated)
            }
        }
    }

    fun addCategory(name: String, txType: TxType) {
        viewModelScope.launch {
            val clean = name.trim()
            if (clean.isNotBlank()) {
                val saved = localRepository.addCategory(clean, txType)
                if (saved != null) {
                    pushIfAutoSync { upsertCategory(saved) }
                }
                _statusMessage.value = "Category '$clean' added"
            }
        }
    }

    fun deleteCategory(categoryId: String) {
        viewModelScope.launch {
            localRepository.deleteCategory(categoryId)
            pushIfAutoSync { deleteCategory(categoryId) }
            _statusMessage.value = "Category deleted"
        }
    }

    fun addTransaction(tx: FinanceTransaction) {
        viewModelScope.launch {
            val id = localRepository.saveTransaction(tx)
            pushIfAutoSync { upsertTransaction(tx.copy(id = id)) }
            _statusMessage.value = "Transaction saved"
        }
    }

    fun deleteTransaction(txId: String) {
        viewModelScope.launch {
            localRepository.deleteTransaction(txId)
            pushIfAutoSync { deleteTransaction(txId) }
            _statusMessage.value = "Transaction deleted"
        }
    }

    fun saveItemPreset(name: String, defaultCategory: String, lastPriceBdt: Double) {
        viewModelScope.launch {
            val clean = name.trim()
            if (clean.isNotBlank()) {
                val saved = localRepository.saveItemPreset(clean, defaultCategory, lastPriceBdt)
                if (saved != null) {
                    pushIfAutoSync { upsertSavedItem(saved) }
                }
            }
        }
    }

    fun upsertSavedItemPreset(preset: SavedItemPreset) {
        viewModelScope.launch {
            if (preset.name.isNotBlank()) {
                val saved = localRepository.upsertSavedItemPreset(preset)
                if (saved != null) {
                    pushIfAutoSync { upsertSavedItem(saved) }
                }
                _statusMessage.value = "Item '${preset.name.trim()}' saved"
            }
        }
    }

    fun deleteItemPreset(itemId: String) {
        viewModelScope.launch {
            localRepository.deleteSavedItem(itemId)
            pushIfAutoSync { deleteSavedItem(itemId) }
            _statusMessage.value = "Saved item removed"
        }
    }

    fun saveBudget(budget: BudgetPlan, showFeedback: Boolean = true) {
        viewModelScope.launch {
            val id = localRepository.saveBudget(budget)
            val savedBudget = budget.copy(id = id)
            val isMonthly = budget.budgetTypeEnum() == com.example.model.BudgetType.MONTHLY
            budget.items.forEach { item ->
                if (isMonthly && item.category.isNotBlank()) {
                    val savedCat = localRepository.addCategory(item.category, TxType.EXPENSE)
                    if (savedCat != null) {
                        pushIfAutoSync { upsertCategory(savedCat) }
                    }
                }
                if (item.name.isNotBlank()) {
                    val presetCat = if (isMonthly && item.category.isNotBlank()) item.category else "Grocery"
                    val savedPreset = localRepository.saveItemPreset(item.name, presetCat, item.approxPriceBdt)
                    if (savedPreset != null) {
                        pushIfAutoSync { upsertSavedItem(savedPreset) }
                    }
                }
            }
            pushIfAutoSync { upsertBudget(savedBudget) }
            if (showFeedback) {
                _statusMessage.value = "Budget saved"
            }
        }
    }

    fun settleBudget(
        budget: BudgetPlan,
        actualAmountBdt: Double,
        channel: PaymentChannel,
        addToMainAccount: Boolean = true
    ) {
        viewModelScope.launch {
            val (budgetId, txId) = localRepository.settleBudget(budget, actualAmountBdt, channel, addToMainAccount)
            val settledBudget = budget.copy(
                id = budgetId,
                channel = channel.name,
                settled = true,
                linkedTxId = txId,
                items = budget.items.map { it.copy(purchased = true) }
            )
            pushIfAutoSync {
                upsertBudget(settledBudget)
                if (txId != null) {
                    val txs = localRepository.observeTransactions().first()
                    txs.firstOrNull { it.id == txId }?.let { upsertTransaction(it) }
                }
            }
            _statusMessage.value = if (addToMainAccount) {
                "Budget settled & added to Expenses"
            } else {
                "Budget marked done (Main Account unchanged)"
            }
        }
    }

    fun deleteBudget(budgetId: String) {
        viewModelScope.launch {
            localRepository.deleteBudget(budgetId)
            pushIfAutoSync { deleteBudget(budgetId) }
            _statusMessage.value = "Budget deleted"
        }
    }

    // --- Loans (with Continuous Account Maintenance) ---

    fun saveLoan(loan: LoanRecord) {
        viewModelScope.launch {
            val seeded = if (loan.history.isEmpty() && loan.amountBdt > 0.0) {
                val initEntry = AccountHistoryEntry(
                    id = UUID.randomUUID().toString(),
                    deltaType = AccountDeltaType.INITIAL.name,
                    amountBdt = loan.amountBdt,
                    channel = loan.channel,
                    note = loan.note.ifBlank { loan.directionEnum().labelEn },
                    timeMillis = System.currentTimeMillis()
                )
                loan.copy(history = listOf(initEntry))
            } else loan
            val savedId = localRepository.saveLoan(seeded)
            val savedLoan = seeded.copy(id = savedId)
            val key = "loan_$savedId"
            if (savedLoan.reminderEnabled && !savedLoan.settled) {
                val curr = preferences.value.currencyEnum()
                val amtStr = CurrencyFormatter.format(savedLoan.remainingBdt(), curr)
                DueReminderScheduler.scheduleReminder(
                    appContext,
                    key,
                    savedLoan.dueTimeMillis,
                    savedLoan.reminderMinutesBefore,
                    "Loan Due: ${savedLoan.personName}",
                    "${savedLoan.directionEnum().labelEn} - $amtStr due soon"
                )
            } else {
                DueReminderScheduler.cancelReminder(appContext, key)
            }
            pushIfAutoSync { upsertLoan(savedLoan) }
            _statusMessage.value = "Loan account saved"
        }
    }

    fun addMoreToLoan(loan: LoanRecord, extraAmountBdt: Double, channel: PaymentChannel, itemNote: String) {
        if (extraAmountBdt <= 0.0) return
        val h = AccountHistoryEntry(
            id = UUID.randomUUID().toString(),
            deltaType = AccountDeltaType.DUE_ADDED.name,
            amountBdt = extraAmountBdt,
            channel = channel.name,
            note = itemNote.trim(),
            timeMillis = System.currentTimeMillis()
        )
        val newTotal = loan.amountBdt + extraAmountBdt
        saveLoan(
            loan.copy(
                amountBdt = newTotal,
                settled = loan.paidAmountBdt >= newTotal - 0.01,
                history = loan.history + h
            )
        )
    }

    fun payLoanAmount(loan: LoanRecord, payBdt: Double, channel: PaymentChannel, payNote: String) {
        val cleanPay = payBdt.coerceAtLeast(0.0)
        if (cleanPay <= 0.0) return
        val newPaid = (loan.paidAmountBdt + cleanPay).coerceAtMost(loan.amountBdt)
        val nowSettled = newPaid >= loan.amountBdt - 0.01
        val h = AccountHistoryEntry(
            id = UUID.randomUUID().toString(),
            deltaType = AccountDeltaType.PAYMENT.name,
            amountBdt = cleanPay,
            channel = channel.name,
            note = payNote.trim().ifBlank { if (nowSettled) "Full Settlement" else "Partial Payment" },
            timeMillis = System.currentTimeMillis()
        )
        saveLoan(
            loan.copy(
                paidAmountBdt = if (nowSettled) loan.amountBdt else newPaid,
                settled = nowSettled,
                reminderEnabled = if (nowSettled) false else loan.reminderEnabled,
                history = loan.history + h
            )
        )
    }

    fun settleLoan(loan: LoanRecord) {
        val rem = loan.remainingBdt()
        if (rem <= 0.0) {
            saveLoan(loan.copy(settled = true, paidAmountBdt = loan.amountBdt, reminderEnabled = false))
        } else {
            payLoanAmount(loan, rem, loan.channelEnum(), "Full Settlement")
        }
    }

    fun reopenLoanAccount(loan: LoanRecord) {
        val h = AccountHistoryEntry(
            id = UUID.randomUUID().toString(),
            deltaType = AccountDeltaType.REOPENED.name,
            amountBdt = 0.0,
            channel = loan.channel,
            note = "Reopened account",
            timeMillis = System.currentTimeMillis()
        )
        saveLoan(loan.copy(settled = false, history = loan.history + h))
    }

    fun deleteLoan(loanId: String) {
        viewModelScope.launch {
            DueReminderScheduler.cancelReminder(appContext, "loan_$loanId")
            localRepository.deleteLoan(loanId)
            pushIfAutoSync { deleteLoan(loanId) }
            _statusMessage.value = "Loan deleted"
        }
    }

    // --- Shop Ledger (with Continuous Hisab Maintenance: Edit, Add Due, Partial Settle, Full Settle, Reopen) ---

    fun saveShopEntry(entry: ShopEntry) {
        viewModelScope.launch {
            val isDue = entry.entryTypeEnum() == ShopEntryType.DUE
            val seeded = if (entry.history.isEmpty() && entry.amountBdt > 0.0) {
                val initEntry = AccountHistoryEntry(
                    id = UUID.randomUUID().toString(),
                    deltaType = AccountDeltaType.INITIAL.name,
                    amountBdt = entry.amountBdt,
                    channel = entry.channel,
                    note = entry.itemSummary.ifBlank { entry.entryTypeEnum().labelEn },
                    timeMillis = System.currentTimeMillis()
                )
                entry.copy(history = listOf(initEntry))
            } else entry

            val savedId = localRepository.saveShopEntry(seeded)
            val savedEntry = seeded.copy(id = savedId)
            val key = "shop_$savedId"
            if (isDue && savedEntry.reminderEnabled && !savedEntry.settled) {
                val curr = preferences.value.currencyEnum()
                val amtStr = CurrencyFormatter.format(savedEntry.remainingBdt(), curr)
                DueReminderScheduler.scheduleReminder(
                    appContext,
                    key,
                    savedEntry.dueTimeMillis,
                    savedEntry.reminderMinutesBefore,
                    "Shop Due: ${savedEntry.customerName}",
                    "${savedEntry.itemSummary.ifBlank { "Due" }} - $amtStr due soon"
                )
            } else {
                DueReminderScheduler.cancelReminder(appContext, key)
            }
            pushIfAutoSync { upsertShopEntry(savedEntry) }
            _statusMessage.value = "Shop account saved"
        }
    }

    fun addMoreDueToShopEntry(
        entry: ShopEntry,
        extraDueBdt: Double,
        channel: PaymentChannel,
        itemDesc: String,
        newDueTimeMillis: Long = entry.dueTimeMillis
    ) {
        if (extraDueBdt <= 0.0) return
        val cleanDesc = itemDesc.trim()
        val h = AccountHistoryEntry(
            id = UUID.randomUUID().toString(),
            deltaType = AccountDeltaType.DUE_ADDED.name,
            amountBdt = extraDueBdt,
            channel = channel.name,
            note = cleanDesc,
            timeMillis = System.currentTimeMillis()
        )
        val mergedSummary = when {
            cleanDesc.isBlank() -> entry.itemSummary
            entry.itemSummary.isBlank() -> cleanDesc
            else -> "${entry.itemSummary}, $cleanDesc".take(300)
        }
        val newTotal = entry.amountBdt + extraDueBdt
        saveShopEntry(
            entry.copy(
                entryType = ShopEntryType.DUE.name,
                itemSummary = mergedSummary,
                amountBdt = newTotal,
                settled = entry.paidAmountBdt >= newTotal - 0.01,
                dueTimeMillis = newDueTimeMillis,
                history = entry.history + h
            )
        )
    }

    fun payShopEntryAmount(
        entry: ShopEntry,
        payBdt: Double,
        channel: PaymentChannel,
        payNote: String
    ) {
        val cleanPay = payBdt.coerceAtLeast(0.0)
        if (cleanPay <= 0.0) return
        val newPaid = (entry.paidAmountBdt + cleanPay).coerceAtMost(entry.amountBdt)
        val nowSettled = newPaid >= entry.amountBdt - 0.01
        val h = AccountHistoryEntry(
            id = UUID.randomUUID().toString(),
            deltaType = AccountDeltaType.PAYMENT.name,
            amountBdt = cleanPay,
            channel = channel.name,
            note = payNote.trim().ifBlank { if (nowSettled) "Full Settlement" else "Partial Payment" },
            timeMillis = System.currentTimeMillis()
        )
        saveShopEntry(
            entry.copy(
                paidAmountBdt = if (nowSettled) entry.amountBdt else newPaid,
                settled = nowSettled,
                reminderEnabled = if (nowSettled) false else entry.reminderEnabled,
                history = entry.history + h
            )
        )
    }

    fun settleShopDue(entry: ShopEntry) {
        val rem = entry.remainingBdt()
        if (rem <= 0.0) {
            saveShopEntry(entry.copy(settled = true, paidAmountBdt = entry.amountBdt, reminderEnabled = false))
        } else {
            payShopEntryAmount(entry, rem, entry.channelEnum(), "Full Settlement")
        }
    }

    fun reopenShopAccount(entry: ShopEntry) {
        val h = AccountHistoryEntry(
            id = UUID.randomUUID().toString(),
            deltaType = AccountDeltaType.REOPENED.name,
            amountBdt = 0.0,
            channel = entry.channel,
            note = "Account reopened",
            timeMillis = System.currentTimeMillis()
        )
        saveShopEntry(entry.copy(settled = false, history = entry.history + h))
    }

    fun deleteShopEntry(entryId: String) {
        viewModelScope.launch {
            DueReminderScheduler.cancelReminder(appContext, "shop_$entryId")
            localRepository.deleteShopEntry(entryId)
            pushIfAutoSync { deleteShopEntry(entryId) }
            _statusMessage.value = "Shop entry deleted"
        }
    }

    // --- Talikhata Custom Business / Work Books ---

    fun saveBook(book: AccountBook) {
        viewModelScope.launch {
            val stamped = book.copy(updatedMillis = System.currentTimeMillis())
            val savedId = localRepository.saveBook(stamped)
            val savedBook = stamped.copy(id = savedId)
            pushIfAutoSync { upsertBook(savedBook) }
            _statusMessage.value = "Book '${savedBook.name}' saved"
        }
    }

    fun deleteBook(bookId: String) {
        viewModelScope.launch {
            val childIds = localRepository.deleteBookAndEntries(bookId)
            pushIfAutoSync { deleteBook(bookId, childIds) }
            _statusMessage.value = "Book deleted"
        }
    }

    fun saveBookEntry(entry: BookEntry) {
        viewModelScope.launch {
            val seeded = if (entry.history.isEmpty() && entry.amountBdt > 0.0) {
                val init = AccountHistoryEntry(
                    id = UUID.randomUUID().toString(),
                    deltaType = AccountDeltaType.INITIAL.name,
                    amountBdt = entry.amountBdt,
                    channel = entry.channel,
                    note = entry.note.ifBlank { entry.entryTypeEnum().labelEn },
                    timeMillis = entry.entryTimeMillis
                )
                entry.copy(history = listOf(init))
            } else entry

            val savedId = localRepository.saveBookEntry(seeded)
            val savedEntry = seeded.copy(id = savedId)
            val books = (booksState.value as? UiState.Success)?.data.orEmpty()
            books.firstOrNull { it.id == savedEntry.bookId }?.let { bk ->
                val touched = bk.copy(updatedMillis = System.currentTimeMillis())
                localRepository.saveBook(touched)
                pushIfAutoSync { upsertBook(touched) }
            }
            pushIfAutoSync { upsertBookEntry(savedEntry) }
            _statusMessage.value = "Book entry saved"
        }
    }

    fun addMoreDueToBookEntry(entry: BookEntry, extraDueBdt: Double, channel: PaymentChannel, itemNote: String) {
        if (extraDueBdt <= 0.0) return
        val h = AccountHistoryEntry(
            id = UUID.randomUUID().toString(),
            deltaType = AccountDeltaType.DUE_ADDED.name,
            amountBdt = extraDueBdt,
            channel = channel.name,
            note = itemNote.trim(),
            timeMillis = System.currentTimeMillis()
        )
        val newTotal = entry.amountBdt + extraDueBdt
        saveBookEntry(
            entry.copy(
                entryType = BookEntryType.DUE_GIVEN.name,
                amountBdt = newTotal,
                settled = entry.paidAmountBdt >= newTotal - 0.01,
                history = entry.history + h
            )
        )
    }

    fun payBookEntryAmount(entry: BookEntry, payBdt: Double, channel: PaymentChannel, payNote: String) {
        val cleanPay = payBdt.coerceAtLeast(0.0)
        if (cleanPay <= 0.0) return
        val newPaid = (entry.paidAmountBdt + cleanPay).coerceAtMost(entry.amountBdt)
        val nowSettled = newPaid >= entry.amountBdt - 0.01
        val h = AccountHistoryEntry(
            id = UUID.randomUUID().toString(),
            deltaType = AccountDeltaType.PAYMENT.name,
            amountBdt = cleanPay,
            channel = channel.name,
            note = payNote.trim().ifBlank { if (nowSettled) "Full Settlement" else "Partial Payment" },
            timeMillis = System.currentTimeMillis()
        )
        saveBookEntry(
            entry.copy(
                paidAmountBdt = if (nowSettled) entry.amountBdt else newPaid,
                settled = nowSettled,
                history = entry.history + h
            )
        )
    }

    fun reopenBookEntry(entry: BookEntry) {
        val h = AccountHistoryEntry(
            id = UUID.randomUUID().toString(),
            deltaType = AccountDeltaType.REOPENED.name,
            amountBdt = 0.0,
            channel = entry.channel,
            note = "Reopened entry",
            timeMillis = System.currentTimeMillis()
        )
        saveBookEntry(entry.copy(settled = false, history = entry.history + h))
    }

    fun deleteBookEntry(entryId: String) {
        viewModelScope.launch {
            localRepository.deleteBookEntry(entryId)
            pushIfAutoSync { deleteBookEntry(entryId) }
            _statusMessage.value = "Book entry deleted"
        }
    }

    // --- Separate Savings Vault (Bank, DPS/FDR, Gold, MFS, Cash, Investments) ---

    fun saveSavingsAccount(account: SavingsAccount) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val seeded = if (account.history.isEmpty() && account.balanceBdt > 0.0) {
                val init = AccountHistoryEntry(
                    id = UUID.randomUUID().toString(),
                    deltaType = AccountDeltaType.DEPOSIT.name,
                    amountBdt = account.balanceBdt,
                    channel = PaymentChannel.BANK.name,
                    note = account.institution.ifBlank { account.categoryEnum().labelEn },
                    timeMillis = now
                )
                account.copy(updatedMillis = now, history = listOf(init))
            } else {
                account.copy(updatedMillis = now)
            }
            val savedId = localRepository.saveSavings(seeded)
            val savedAcc = seeded.copy(id = savedId)
            pushIfAutoSync { upsertSavings(savedAcc) }
            _statusMessage.value = "Savings '${savedAcc.title}' saved"
        }
    }

    fun adjustSavingsBalance(
        account: SavingsAccount,
        isDeposit: Boolean,
        deltaBdt: Double,
        channel: PaymentChannel,
        note: String,
        newGoldQty: Double? = null
    ) {
        val cleanDelta = deltaBdt.coerceAtLeast(0.0)
        val newBalance = if (isDeposit) {
            account.balanceBdt + cleanDelta
        } else {
            (account.balanceBdt - cleanDelta).coerceAtLeast(0.0)
        }
        val h = AccountHistoryEntry(
            id = UUID.randomUUID().toString(),
            deltaType = if (isDeposit) AccountDeltaType.DEPOSIT.name else AccountDeltaType.WITHDRAWAL.name,
            amountBdt = cleanDelta,
            channel = channel.name,
            note = note.trim().ifBlank { if (isDeposit) "Deposit" else "Withdrawal" },
            timeMillis = System.currentTimeMillis()
        )
        saveSavingsAccount(
            account.copy(
                balanceBdt = newBalance,
                goldQuantity = newGoldQty?.coerceAtLeast(0.0) ?: account.goldQuantity,
                history = account.history + h
            )
        )
    }

    fun deleteSavingsAccount(savingId: String) {
        viewModelScope.launch {
            localRepository.deleteSavings(savingId)
            pushIfAutoSync { deleteSavings(savingId) }
            _statusMessage.value = "Savings account deleted"
        }
    }

    // --- Bilingual Voice Parser Actions ---

    fun parseVoiceTranscript(transcript: String) {
        val prefs = preferences.value
        val result = VoiceCommandParser.parse(
            transcript = transcript,
            activeCurrency = prefs.currencyEnum(),
            language = prefs.langEnum(),
            categories = categoriesState.value
        )
        result.onSuccess { action ->
            _voiceState.value = UiState.Success(action)
        }.onFailure { err ->
            _voiceState.value = UiState.Error(err.localizedMessage ?: "Could not parse voice command")
        }
    }

    fun commitVoiceAction(action: VoiceActionTarget) {
        when (action) {
            is VoiceActionTarget.TransactionAction -> addTransaction(
                FinanceTransaction(
                    type = action.txType.name,
                    amountBdt = action.amountBdt,
                    category = action.category,
                    channel = action.channel.name,
                    note = action.note,
                    txTimeMillis = System.currentTimeMillis()
                )
            )
            is VoiceActionTarget.BudgetAction -> saveBudget(
                BudgetPlan(
                    title = action.title,
                    budgetType = action.budgetType.name,
                    channel = action.channel.name,
                    settled = false,
                    items = action.items,
                    note = action.note
                )
            )
            is VoiceActionTarget.LoanAction -> saveLoan(
                LoanRecord(
                    direction = action.direction.name,
                    personName = action.personName,
                    amountBdt = action.amountBdt,
                    paidAmountBdt = 0.0,
                    channel = action.channel.name,
                    settled = false,
                    dueTimeMillis = System.currentTimeMillis() + action.dueDaysFromNow * 86_400_000L,
                    reminderMinutesBefore = 60L,
                    reminderEnabled = true,
                    note = action.note
                )
            )
            is VoiceActionTarget.ShopAction -> saveShopEntry(
                ShopEntry(
                    entryType = action.entryType.name,
                    customerName = action.customerName,
                    itemSummary = action.itemSummary,
                    amountBdt = action.amountBdt,
                    paidAmountBdt = if (action.entryType == ShopEntryType.DUE) 0.0 else action.amountBdt,
                    channel = action.channel.name,
                    settled = action.entryType != ShopEntryType.DUE,
                    dueTimeMillis = System.currentTimeMillis() + action.dueDaysFromNow * 86_400_000L,
                    reminderMinutesBefore = 60L,
                    reminderEnabled = action.entryType == ShopEntryType.DUE,
                    note = action.note
                )
            )
            is VoiceActionTarget.BookEntryAction -> {
                viewModelScope.launch {
                    val existingBooks = localRepository.observeBooks().first()
                    val targetBookId = existingBooks.firstOrNull { !it.archived }?.id
                        ?: run {
                            val defaultName = if (preferences.value.langEnum() == AppLanguage.BN) "ব্যবসার খাতা" else "Business Book"
                            val newBook = AccountBook(name = defaultName, bookType = BookType.BUSINESS.name)
                            val newId = localRepository.saveBook(newBook)
                            pushIfAutoSync { upsertBook(newBook.copy(id = newId)) }
                            newId
                        }
                    saveBookEntry(
                        BookEntry(
                            bookId = targetBookId,
                            entryType = action.entryType.name,
                            titleOrPerson = action.titleOrPerson,
                            amountBdt = action.amountBdt,
                            paidAmountBdt = if (action.entryType == BookEntryType.DUE_GIVEN) 0.0 else action.amountBdt,
                            settled = action.entryType != BookEntryType.DUE_GIVEN,
                            channel = action.channel.name,
                            note = action.note,
                            entryTimeMillis = System.currentTimeMillis()
                        )
                    )
                }
            }
            is VoiceActionTarget.SavingsAction -> saveSavingsAccount(
                SavingsAccount(
                    title = action.title,
                    category = action.category.name,
                    balanceBdt = action.balanceBdt,
                    goldQuantity = action.goldQuantity,
                    goldUnit = action.goldUnit.name,
                    note = action.note
                )
            )
        }
        _voiceState.value = null
    }

    fun clearVoiceState() {
        _voiceState.value = null
    }

    // --- Bilingual Camera & Photo Document Scanner (Gemini AI Logic) ---

    fun analyzeScannedImage(
        uri: Uri,
        targetHint: ScannedTargetKind? = null,
        defaultBookId: String = "",
        autoCropDocument: Boolean = false
    ) {
        viewModelScope.launch {
            _scanState.value = UiState.Loading
            _scanAiWarning.value = null
            _scanOcrResult.value = null
            try {
                val bitmap = PhotoScanAnalyzer.decodeBitmapForScan(
                    context = appContext,
                    uri = uri,
                    autoCropDocument = autoCropDocument
                )
                _scannedPreviewBitmap.value = bitmap
                val prefs = preferences.value
                val result = PhotoScanAnalyzer.analyzeImageWithLens(
                    bitmap = bitmap,
                    activeCurrency = prefs.currencyEnum(),
                    language = prefs.langEnum(),
                    categories = categoriesState.value,
                    targetHint = targetHint,
                    defaultBookId = defaultBookId,
                    context = appContext
                )
                result.onSuccess { outcome ->
                    _scanOcrResult.value = outcome.ocrResult
                    _scanAiWarning.value = outcome.aiWarning
                    _scanState.value = UiState.Success(outcome.draft)
                }.onFailure { err ->
                    Log.e("FinanceViewModel", "Photo scan inference failed", err)
                    _scanState.value = UiState.Error(
                        err.localizedMessage ?: "Failed to scan image. Please check network & try again."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("FinanceViewModel", "Photo scan preparation failed", e)
                _scanState.value = UiState.Error(
                    e.localizedMessage ?: "Could not load selected image."
                )
            }
        }
    }

    fun commitScannedDraft(draft: ScannedEntryDraft) {
        val cleanTitle = draft.titleOrPerson.trim()
        val cleanNote = draft.note.trim()
        when (draft.targetKind) {
            ScannedTargetKind.EXPENSE, ScannedTargetKind.INCOME -> addTransaction(
                FinanceTransaction(
                    type = if (draft.targetKind == ScannedTargetKind.INCOME) TxType.INCOME.name else TxType.EXPENSE.name,
                    amountBdt = draft.amountBdt.coerceAtLeast(0.0),
                    category = draft.category.ifBlank { "General" },
                    channel = draft.channel.name,
                    note = cleanNote.ifBlank { cleanTitle },
                    txTimeMillis = System.currentTimeMillis()
                )
            )
            ScannedTargetKind.BUDGET -> {
                val items = if (draft.budgetItems.isNotEmpty()) {
                    draft.budgetItems.map { row ->
                        BudgetItem(
                            name = row.name.ifBlank { "Item" },
                            quantity = row.quantity,
                            approxPriceBdt = row.approxPriceBdt.coerceAtLeast(0.0),
                            category = row.category.ifBlank { draft.category.ifBlank { "Grocery" } },
                            purchased = false
                        )
                    }
                } else if (draft.amountBdt > 0.0) {
                    listOf(
                        BudgetItem(
                            name = cleanTitle.ifBlank { "Scanned Item" },
                            quantity = "",
                            approxPriceBdt = draft.amountBdt,
                            category = draft.category.ifBlank { "Grocery" },
                            purchased = false
                        )
                    )
                } else {
                    emptyList()
                }
                saveBudget(
                    BudgetPlan(
                        title = cleanTitle.ifBlank { "Scanned Budget" },
                        budgetType = draft.budgetType.name,
                        channel = draft.channel.name,
                        settled = false,
                        items = items,
                        note = cleanNote
                    )
                )
            }
            ScannedTargetKind.SHOP -> {
                val isDue = draft.shopEntryType == ShopEntryType.DUE
                saveShopEntry(
                    ShopEntry(
                        entryType = draft.shopEntryType.name,
                        customerName = cleanTitle.ifBlank { "Customer" },
                        customerPhone = draft.phone.trim().takeIf { it.isNotBlank() },
                        itemSummary = draft.itemSummary.ifBlank { cleanNote },
                        amountBdt = draft.amountBdt.coerceAtLeast(0.0),
                        paidAmountBdt = if (isDue) 0.0 else draft.amountBdt.coerceAtLeast(0.0),
                        channel = draft.channel.name,
                        settled = !isDue,
                        dueTimeMillis = System.currentTimeMillis() + draft.dueDaysFromNow.coerceIn(1, 3650) * 86_400_000L,
                        reminderMinutesBefore = 60L,
                        reminderEnabled = isDue,
                        note = cleanNote
                    )
                )
            }
            ScannedTargetKind.BOOK_ENTRY -> {
                viewModelScope.launch {
                    val existingBooks = localRepository.observeBooks().first()
                    val targetBookId = draft.bookId.takeIf { id ->
                        id.isNotBlank() && existingBooks.any { it.id == id }
                    } ?: existingBooks.firstOrNull { !it.archived }?.id
                    ?: run {
                        val defaultName = if (preferences.value.langEnum() == AppLanguage.BN) "ব্যবসার খাতা" else "Business Book"
                        val newBook = AccountBook(name = defaultName, bookType = BookType.BUSINESS.name)
                        val newId = localRepository.saveBook(newBook)
                        pushIfAutoSync { upsertBook(newBook.copy(id = newId)) }
                        newId
                    }
                    val isDue = draft.bookEntryType == BookEntryType.DUE_GIVEN
                    saveBookEntry(
                        BookEntry(
                            bookId = targetBookId,
                            entryType = draft.bookEntryType.name,
                            titleOrPerson = cleanTitle.ifBlank { "Book Entry" },
                            phone = draft.phone.trim().takeIf { it.isNotBlank() },
                            amountBdt = draft.amountBdt.coerceAtLeast(0.0),
                            paidAmountBdt = if (isDue) 0.0 else draft.amountBdt.coerceAtLeast(0.0),
                            settled = !isDue,
                            channel = draft.channel.name,
                            note = cleanNote,
                            entryTimeMillis = System.currentTimeMillis()
                        )
                    )
                }
            }
            ScannedTargetKind.LOAN -> saveLoan(
                LoanRecord(
                    direction = draft.loanDirection.name,
                    personName = cleanTitle.ifBlank { "Contact" },
                    personPhone = draft.phone.trim().takeIf { it.isNotBlank() },
                    amountBdt = draft.amountBdt.coerceAtLeast(0.0),
                    paidAmountBdt = 0.0,
                    channel = draft.channel.name,
                    settled = false,
                    dueTimeMillis = System.currentTimeMillis() + draft.dueDaysFromNow.coerceIn(1, 3650) * 86_400_000L,
                    reminderMinutesBefore = 60L,
                    reminderEnabled = true,
                    note = cleanNote
                )
            )
            ScannedTargetKind.SAVINGS -> saveSavingsAccount(
                SavingsAccount(
                    title = cleanTitle.ifBlank { draft.savingsCategory.labelEn },
                    category = draft.savingsCategory.name,
                    institution = draft.institution.trim(),
                    balanceBdt = draft.amountBdt.coerceAtLeast(0.0),
                    goldQuantity = draft.goldQuantity.coerceAtLeast(0.0),
                    goldUnit = draft.goldUnit.name,
                    note = cleanNote
                )
            )
        }
        clearScanState()
    }

    fun clearScanState() {
        _scanState.value = null
        _scannedPreviewBitmap.value = null
        _scanOcrResult.value = null
        _scanAiWarning.value = null
    }

    // --- Cloud & Google Drive SAF Auto-Sync ---

    fun onGoogleSignedIn(email: String) {
        viewModelScope.launch {
            _isCloudSignedIn.value = cloudSyncRepository.currentUserId() != null
            val current = localPrefsStore.localPrefsFlow.first()
            localPrefsStore.save(current.copy(driveAccountEmail = email.trim()))
            if (current.autoSyncEnabled && _isCloudSignedIn.value) {
                attachCloudListeners()
            }
            if (_isCloudSignedIn.value) {
                syncWithCloudInternal(preferRemoteOnConflict = false, showToast = true)
            }
        }
    }

    fun disconnectGoogleAccount() {
        viewModelScope.launch {
            cloudSyncRepository.detachListeners()
            AuthHelper.signOut(appContext)
            _isCloudSignedIn.value = false
            val current = localPrefsStore.localPrefsFlow.first()
            localPrefsStore.save(current.copy(driveAccountEmail = ""))
            _statusMessage.value = "Google account signed out"
        }
    }

    fun syncNow() {
        viewModelScope.launch {
            _driveBusy.value = true
            val prefs = localPrefsStore.localPrefsFlow.first()
            val cloudSignedIn = cloudSyncRepository.currentUserId() != null
            _isCloudSignedIn.value = cloudSignedIn
            val linkedDrive = prefs.driveAutoSyncUri.isNotBlank()

            if (!cloudSignedIn && !linkedDrive) {
                _driveBusy.value = false
                _statusMessage.value = if (prefs.langEnum() == AppLanguage.BN) {
                    "সিঙ্ক করতে গুগল সাইন-ইন করুন অথবা ড্রাইভ ফাইল লিংক করুন"
                } else {
                    "Sign in with Google or link a Drive backup file first"
                }
                return@launch
            }

            val parts = mutableListOf<String>()
            if (cloudSignedIn) {
                syncWithCloudInternal(preferRemoteOnConflict = false, showToast = false)
                    .onSuccess { summary ->
                        parts.add("Cloud ↑${summary.uploadedCount} ↓${summary.downloadedCount}")
                    }
                    .onFailure { err ->
                        parts.add(err.localizedMessage ?: "Cloud sync error")
                    }
            }
            if (linkedDrive) {
                writeToLinkedDriveUriInternal(prefs.driveAutoSyncUri, showToast = false)
                    .onSuccess { parts.add("Drive updated") }
                    .onFailure { err -> parts.add(err.localizedMessage ?: "Drive write error") }
            }
            _driveBusy.value = false
            if (parts.isNotEmpty()) {
                _statusMessage.value = parts.joinToString(" • ")
            }
        }
    }

    fun restoreFromCloud() {
        viewModelScope.launch {
            _driveBusy.value = true
            syncWithCloudInternal(preferRemoteOnConflict = true, showToast = true)
            _driveBusy.value = false
        }
    }

    fun linkDriveAutoSyncFile(uri: Uri) {
        viewModelScope.launch {
            _driveBusy.value = true
            val linked = GoogleDriveBackupManager.takePersistablePermission(appContext, uri)
            val current = localPrefsStore.localPrefsFlow.first()
            localPrefsStore.save(
                current.copy(
                    driveAutoSyncUri = linked.uriString,
                    driveAutoSyncLabel = linked.displayName
                )
            )
            writeToLinkedDriveUriInternal(linked.uriString, showToast = false)
                .onSuccess {
                    _statusMessage.value = "Drive auto-sync linked: ${linked.displayName}"
                }
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Linked ${linked.displayName}, write failed"
                }
            _driveBusy.value = false
        }
    }

    fun unlinkDriveAutoSyncFile() {
        viewModelScope.launch {
            val current = localPrefsStore.localPrefsFlow.first()
            GoogleDriveBackupManager.releasePersistedPermission(appContext, current.driveAutoSyncUri)
            localPrefsStore.save(
                current.copy(
                    driveAutoSyncUri = "",
                    driveAutoSyncLabel = ""
                )
            )
            _statusMessage.value = "Drive auto-sync file unlinked"
        }
    }

    fun restoreFromLinkedDriveFile() {
        viewModelScope.launch {
            val uriStr = localPrefsStore.localPrefsFlow.first().driveAutoSyncUri
            if (uriStr.isBlank()) {
                _statusMessage.value = "No Drive auto-sync file linked"
                return@launch
            }
            _driveBusy.value = true
            GoogleDriveBackupManager.readBackupFromUri(appContext, uriStr)
                .onSuccess { json -> restoreFromBackupJson(json) }
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Could not read linked Drive file"
                }
            _driveBusy.value = false
        }
    }

    private suspend fun syncWithCloudInternal(
        preferRemoteOnConflict: Boolean,
        showToast: Boolean
    ): Result<com.example.data.CloudSyncSummary> {
        val currentPrefs = localPrefsStore.localPrefsFlow.first()
        suppressCloudPushUntil.set(System.currentTimeMillis() + 1500L)
        val res = cloudSyncRepository.syncAll(
            localRepository = localRepository,
            localPrefsStore = localPrefsStore,
            currentPrefs = currentPrefs,
            preferRemoteOnConflict = preferRemoteOnConflict
        )
        res.onSuccess { summary ->
            if (showToast) {
                _statusMessage.value = "Cloud synced (↑${summary.uploadedCount}, ↓${summary.downloadedCount})"
            }
        }.onFailure { err ->
            if (showToast) {
                _statusMessage.value = err.localizedMessage ?: "Cloud sync failed"
            }
        }
        return res
    }

    private suspend fun writeToLinkedDriveUriInternal(uriStr: String, showToast: Boolean): Result<Unit> {
        val txs = localRepository.observeTransactions().first()
        val budgets = localRepository.observeBudgets().first()
        val loans = localRepository.observeLoans().first()
        val shops = localRepository.observeShopEntries().first()
        val books = localRepository.observeBooks().first()
        val bookEntries = localRepository.observeBookEntries().first()
        val savings = localRepository.observeSavings().first()
        val json = ExportManager.exportBackupJson(txs, budgets, loans, shops, books, bookEntries, savings)
        val res = GoogleDriveBackupManager.writeBackupToUri(appContext, uriStr, json)
        if (res.isSuccess) {
            lastAutoDriveContentHash = listOf(txs, budgets, loans, shops, books, bookEntries, savings).hashCode()
            val cur = localPrefsStore.localPrefsFlow.first()
            localPrefsStore.save(cur.copy(lastDriveBackupAt = System.currentTimeMillis()))
            if (showToast) {
                _statusMessage.value = "Drive backup updated"
            }
        } else if (showToast) {
            _statusMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Drive backup failed"
        }
        return res
    }

    fun exportBackupJsonString(): String {
        val txs = (transactionsState.value as? UiState.Success)?.data.orEmpty()
        val budgets = (budgetsState.value as? UiState.Success)?.data.orEmpty()
        val loans = (loansState.value as? UiState.Success)?.data.orEmpty()
        val shops = (shopEntriesState.value as? UiState.Success)?.data.orEmpty()
        val books = (booksState.value as? UiState.Success)?.data.orEmpty()
        val bookEntries = (bookEntriesState.value as? UiState.Success)?.data.orEmpty()
        val savings = (savingsState.value as? UiState.Success)?.data.orEmpty()
        updatePreferences { it.copy(lastBackupAt = System.currentTimeMillis()) }
        return ExportManager.exportBackupJson(txs, budgets, loans, shops, books, bookEntries, savings)
    }

    fun restoreFromBackupJson(jsonString: String) {
        viewModelScope.launch {
            val parsed = ExportManager.parseBackupJson(jsonString)
            parsed.onSuccess { payload: BackupPayload ->
                var count = 0
                payload.transactions.forEach {
                    val id = localRepository.saveTransaction(it)
                    pushIfAutoSync { upsertTransaction(it.copy(id = id)) }
                    count++
                }
                payload.budgets.forEach {
                    val id = localRepository.saveBudget(it)
                    pushIfAutoSync { upsertBudget(it.copy(id = id)) }
                    count++
                }
                payload.loans.forEach {
                    val id = localRepository.saveLoan(it)
                    pushIfAutoSync { upsertLoan(it.copy(id = id)) }
                    count++
                }
                payload.shopEntries.forEach {
                    val id = localRepository.saveShopEntry(it)
                    pushIfAutoSync { upsertShopEntry(it.copy(id = id)) }
                    count++
                }
                val bookIdMap = mutableMapOf<String, String>()
                payload.books.forEach { bk ->
                    val id = localRepository.saveBook(bk)
                    if (bk.id.isNotBlank()) bookIdMap[bk.id] = id
                    pushIfAutoSync { upsertBook(bk.copy(id = id)) }
                    count++
                }
                payload.bookEntries.forEach { be ->
                    val mappedBookId = bookIdMap[be.bookId] ?: be.bookId
                    val fixed = be.copy(bookId = mappedBookId)
                    val id = localRepository.saveBookEntry(fixed)
                    pushIfAutoSync { upsertBookEntry(fixed.copy(id = id)) }
                    count++
                }
                payload.savings.forEach { sv ->
                    val id = localRepository.saveSavings(sv)
                    pushIfAutoSync { upsertSavings(sv.copy(id = id)) }
                    count++
                }
                _statusMessage.value = "Restored $count records"
            }.onFailure {
                _statusMessage.value = "Invalid backup file format"
            }
        }
    }
}
