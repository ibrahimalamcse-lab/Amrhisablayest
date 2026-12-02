package com.example.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.backup.GoogleDriveBackupManager
import com.example.data.LocalFinanceRepository
import com.example.data.LocalPrefsStore
import com.example.data.VoiceActionTarget
import com.example.data.VoiceCommandParser
import com.example.export.BackupPayload
import com.example.export.ExportManager
import com.example.model.AppLanguage
import com.example.model.BudgetPlan
import com.example.model.CategoryItem
import com.example.model.CurrencyCode
import com.example.model.DarkModeOption
import com.example.model.FinanceTransaction
import com.example.model.FontChoice
import com.example.model.LoanDirection
import com.example.model.LoanRecord
import com.example.model.PaymentChannel
import com.example.model.ReportPeriod
import com.example.model.SavedItemPreset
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
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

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
    val channels: ChannelBalances = ChannelBalances()
)

class FinanceViewModel(
    private val localRepository: LocalFinanceRepository,
    private val localPrefsStore: LocalPrefsStore,
    private val appContext: Context
) : ViewModel() {

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _voiceState = MutableStateFlow<UiState<VoiceActionTarget>?>(null)
    val voiceState: StateFlow<UiState<VoiceActionTarget>?> = _voiceState.asStateFlow()

    private val _driveBusy = MutableStateFlow(false)
    val driveBusy: StateFlow<Boolean> = _driveBusy.asStateFlow()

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

    val summaryMetrics: StateFlow<SummaryMetrics> =
        transactionsState.combine(MutableStateFlow(Unit)) { txUi, _ ->
            val list = (txUi as? UiState.Success)?.data.orEmpty()
            computeMetrics(list)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), SummaryMetrics())

    init {
        viewModelScope.launch {
            localRepository.ensureDefaultCategories()
        }
        startWidgetSyncLoop()
    }

    @OptIn(FlowPreview::class)
    private fun startWidgetSyncLoop() {
        viewModelScope.launch(Dispatchers.IO) {
            combine(summaryMetrics, preferences) { metrics, prefs ->
                Triple(metrics, prefs.currencyEnum(), prefs.langEnum())
            }
                .distinctUntilChanged()
                .debounce(350L)
                .collect { (metrics, currency, lang) ->
                    localPrefsStore.updateWidgetCache(
                        incomeFormatted = CurrencyFormatter.format(metrics.incomeBdt, currency),
                        expenseFormatted = CurrencyFormatter.format(metrics.expenseBdt, currency),
                        savingsFormatted = CurrencyFormatter.format(metrics.savingsBdt, currency),
                        lang = lang
                    )
                    WidgetIntents.refreshAllWidgets(appContext)
                }
        }
    }

    fun computeMetrics(list: List<FinanceTransaction>): SummaryMetrics {
        var income = 0.0
        var expense = 0.0
        var cashIn = 0.0
        var cashOut = 0.0
        var bankIn = 0.0
        var bankOut = 0.0
        var mfsIn = 0.0
        var mfsOut = 0.0
        list.forEach { tx ->
            val isIn = tx.txTypeEnum() == TxType.INCOME
            if (isIn) income += tx.amountBdt else expense += tx.amountBdt
            when (tx.channelEnum()) {
                PaymentChannel.CASH -> if (isIn) cashIn += tx.amountBdt else cashOut += tx.amountBdt
                PaymentChannel.BANK -> if (isIn) bankIn += tx.amountBdt else bankOut += tx.amountBdt
                PaymentChannel.MFS -> if (isIn) mfsIn += tx.amountBdt else mfsOut += tx.amountBdt
            }
        }
        return SummaryMetrics(
            incomeBdt = income,
            expenseBdt = expense,
            savingsBdt = income - expense,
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

    fun filterTransactionsByPeriod(
        list: List<FinanceTransaction>,
        period: ReportPeriod,
        customStartMillis: Long,
        customEndMillis: Long
    ): List<FinanceTransaction> {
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
                cal.timeInMillis
            }
            ReportPeriod.CUSTOM -> minOf(customStartMillis, customEndMillis)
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

    fun addCategory(name: String, txType: TxType) {
        viewModelScope.launch {
            val clean = name.trim()
            if (clean.isNotBlank()) {
                localRepository.addCategory(clean, txType)
                _statusMessage.value = "Category '$clean' added"
            }
        }
    }

    fun deleteCategory(categoryId: String) {
        viewModelScope.launch {
            localRepository.deleteCategory(categoryId)
            _statusMessage.value = "Category deleted"
        }
    }

    fun addTransaction(tx: FinanceTransaction) {
        viewModelScope.launch {
            localRepository.saveTransaction(tx)
            _statusMessage.value = "Transaction saved"
        }
    }

    fun deleteTransaction(txId: String) {
        viewModelScope.launch {
            localRepository.deleteTransaction(txId)
            _statusMessage.value = "Transaction deleted"
        }
    }

    fun saveItemPreset(name: String, defaultCategory: String, lastPriceBdt: Double) {
        viewModelScope.launch {
            val clean = name.trim()
            if (clean.isNotBlank()) {
                localRepository.saveItemPreset(clean, defaultCategory, lastPriceBdt)
            }
        }
    }

    fun upsertSavedItemPreset(preset: SavedItemPreset) {
        viewModelScope.launch {
            if (preset.name.isNotBlank()) {
                localRepository.upsertSavedItemPreset(preset)
                _statusMessage.value = "Item '${preset.name.trim()}' saved"
            }
        }
    }

    fun deleteItemPreset(itemId: String) {
        viewModelScope.launch {
            localRepository.deleteSavedItem(itemId)
            _statusMessage.value = "Saved item removed"
        }
    }

    fun saveBudget(budget: BudgetPlan, showFeedback: Boolean = true) {
        viewModelScope.launch {
            localRepository.saveBudget(budget)
            val isMonthly = budget.budgetTypeEnum() == com.example.model.BudgetType.MONTHLY
            budget.items.forEach { item ->
                if (isMonthly && item.category.isNotBlank()) {
                    localRepository.addCategory(item.category, TxType.EXPENSE)
                }
                if (item.name.isNotBlank()) {
                    val presetCat = if (isMonthly && item.category.isNotBlank()) item.category else "Grocery"
                    localRepository.saveItemPreset(item.name, presetCat, item.approxPriceBdt)
                }
            }
            if (showFeedback) {
                _statusMessage.value = "Budget saved"
            }
        }
    }

    fun settleBudget(budget: BudgetPlan, actualAmountBdt: Double, channel: PaymentChannel) {
        viewModelScope.launch {
            localRepository.settleBudgetToExpense(budget, actualAmountBdt, channel)
            _statusMessage.value = "Budget settled & added to Expenses"
        }
    }

    fun deleteBudget(budgetId: String) {
        viewModelScope.launch {
            localRepository.deleteBudget(budgetId)
            _statusMessage.value = "Budget deleted"
        }
    }

    fun saveLoan(loan: LoanRecord) {
        viewModelScope.launch {
            val savedId = localRepository.saveLoan(loan)
            val key = "loan_$savedId"
            if (loan.reminderEnabled && !loan.settled) {
                val curr = preferences.value.currencyEnum()
                val amtStr = CurrencyFormatter.format(loan.remainingBdt(), curr)
                DueReminderScheduler.scheduleReminder(
                    appContext,
                    key,
                    loan.dueTimeMillis,
                    loan.reminderMinutesBefore,
                    "Loan Due: ${loan.personName}",
                    "${loan.directionEnum().labelEn} - $amtStr due soon"
                )
            } else {
                DueReminderScheduler.cancelReminder(appContext, key)
            }
            _statusMessage.value = "Loan record saved"
        }
    }

    fun settleLoan(loan: LoanRecord) {
        saveLoan(loan.copy(settled = true, paidAmountBdt = loan.amountBdt, reminderEnabled = false))
    }

    fun deleteLoan(loanId: String) {
        viewModelScope.launch {
            DueReminderScheduler.cancelReminder(appContext, "loan_$loanId")
            localRepository.deleteLoan(loanId)
            _statusMessage.value = "Loan deleted"
        }
    }

    fun saveShopEntry(entry: ShopEntry) {
        viewModelScope.launch {
            val savedId = localRepository.saveShopEntry(entry)
            val key = "shop_$savedId"
            if (entry.entryTypeEnum() == ShopEntryType.DUE && entry.reminderEnabled && !entry.settled) {
                val curr = preferences.value.currencyEnum()
                val amtStr = CurrencyFormatter.format(entry.remainingBdt(), curr)
                DueReminderScheduler.scheduleReminder(
                    appContext,
                    key,
                    entry.dueTimeMillis,
                    entry.reminderMinutesBefore,
                    "Shop Due: ${entry.customerName}",
                    "${entry.itemSummary.ifBlank { "Due" }} - $amtStr due soon"
                )
            } else {
                DueReminderScheduler.cancelReminder(appContext, key)
            }
            _statusMessage.value = "Shop entry saved"
        }
    }

    fun settleShopDue(entry: ShopEntry) {
        saveShopEntry(entry.copy(settled = true, paidAmountBdt = entry.amountBdt, reminderEnabled = false))
    }

    fun deleteShopEntry(entryId: String) {
        viewModelScope.launch {
            DueReminderScheduler.cancelReminder(appContext, "shop_$entryId")
            localRepository.deleteShopEntry(entryId)
            _statusMessage.value = "Shop entry deleted"
        }
    }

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
        }
        _voiceState.value = null
    }

    fun clearVoiceState() {
        _voiceState.value = null
    }

    fun backupToGoogleDrive(accessToken: String, email: String?) {
        viewModelScope.launch {
            _driveBusy.value = true
            val json = exportBackupJsonString()
            GoogleDriveBackupManager.uploadBackup(accessToken, json)
                .onSuccess { msg ->
                    updatePreferences {
                        it.copy(
                            driveAccountEmail = email?.takeIf { e -> e.isNotBlank() } ?: it.driveAccountEmail,
                            lastDriveBackupAt = System.currentTimeMillis()
                        )
                    }
                    _statusMessage.value = msg
                }
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Google Drive backup failed"
                }
            _driveBusy.value = false
        }
    }

    fun restoreFromGoogleDrive(accessToken: String, email: String?) {
        viewModelScope.launch {
            _driveBusy.value = true
            GoogleDriveBackupManager.downloadLatestBackup(accessToken)
                .onSuccess { json ->
                    if (!email.isNullOrBlank()) {
                        updatePreferences { it.copy(driveAccountEmail = email) }
                    }
                    restoreFromBackupJson(json)
                }
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Google Drive restore failed"
                }
            _driveBusy.value = false
        }
    }

    fun saveDriveEmail(email: String) {
        updatePreferences { it.copy(driveAccountEmail = email.trim()) }
    }

    fun disconnectDriveAccount() {
        updatePreferences { it.copy(driveAccountEmail = "") }
        _statusMessage.value = "Google Drive disconnected"
    }

    fun exportBackupJsonString(): String {
        val txs = (transactionsState.value as? UiState.Success)?.data.orEmpty()
        val budgets = (budgetsState.value as? UiState.Success)?.data.orEmpty()
        val loans = (loansState.value as? UiState.Success)?.data.orEmpty()
        val shops = (shopEntriesState.value as? UiState.Success)?.data.orEmpty()
        updatePreferences { it.copy(lastBackupAt = System.currentTimeMillis()) }
        return ExportManager.exportBackupJson(txs, budgets, loans, shops)
    }

    fun restoreFromBackupJson(jsonString: String) {
        viewModelScope.launch {
            val parsed = ExportManager.parseBackupJson(jsonString)
            parsed.onSuccess { payload: BackupPayload ->
                var count = 0
                payload.transactions.forEach { localRepository.saveTransaction(it); count++ }
                payload.budgets.forEach { localRepository.saveBudget(it); count++ }
                payload.loans.forEach { localRepository.saveLoan(it); count++ }
                payload.shopEntries.forEach { localRepository.saveShopEntry(it); count++ }
                _statusMessage.value = "Restored $count records"
            }.onFailure {
                _statusMessage.value = "Invalid backup file format"
            }
        }
    }
}
