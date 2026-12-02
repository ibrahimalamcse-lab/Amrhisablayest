package com.example.model

enum class AppLanguage(val code: String, val label: String) {
    EN("EN", "English"),
    BN("BN", "বাংলা")
}

enum class ThemeStyle(val labelEn: String, val labelBn: String) {
    EMERALD("Matte Emerald", "ম্যাট এমেরাল্ড"),
    LEAVES("Botanical Leaves", "সবুজ পাতা"),
    SEA("Ocean Sea", "নীল সমুদ্র"),
    MOUNTAINS("Misty Mountains", "কুয়াশাচ্ছন্ন পাহাড়"),
    DUSK("Calm Dusk", "শান্ত গোধূলি"),
    TERRACOTTA("Matte Clay", "ম্যাট টেরাকোটা"),
    SLATE("Matte Charcoal", "ম্যাট চারকোল"),
    ROYAL_VIOLET("Royal Violet", "রয়্যাল ভায়োলেট"),
    SUNSET_CORAL("Sunset Coral", "সানসেট কোরাল"),
    NEON_AURORA("Neon Aurora", "নিয়ন অরোরা"),
    BERRY_ROSE("Berry Rose", "বেরি রোজ"),
    COBALT_GOLD("Cobalt & Gold", "কোবাল্ট ও গোল্ড")
}

enum class DarkModeOption(val labelEn: String, val labelBn: String) {
    SYSTEM("System", "সিস্টেম"),
    LIGHT("Light", "লাইট"),
    DARK("Dark", "ডার্ক")
}

enum class FontChoice(val labelEn: String, val labelBn: String) {
    PLUS_JAKARTA("Plus Jakarta Sans", "প্লাস জাকার্তা"),
    HIND_SILIGURI("Hind Siliguri", "হিন্দ শিলিগুড়ি"),
    NOTO_BENGALI("Noto Sans Bengali", "নোটো বাংলা"),
    PLAYFAIR("Playfair Display", "প্লেফেয়ার"),
    JETBRAINS_MONO("JetBrains Mono", "জেটব্রেইনস মনো")
}

enum class CurrencyCode(
    val code: String,
    val symbol: String,
    val rateFromBdt: Double,
    val nameEn: String,
    val nameBn: String
) {
    BDT("BDT", "৳", 1.0, "Bangladeshi Taka", "বাংলাদেশি টাকা"),
    USD("USD", "$", 0.00833, "US Dollar", "মার্কিন ডলার"),
    EUR("EUR", "€", 0.00785, "Euro", "ইউরো"),
    GBP("GBP", "£", 0.00660, "British Pound", "ব্রিটিশ পাউন্ড"),
    INR("INR", "₹", 0.705, "Indian Rupee", "ভারতীয় রুপি"),
    SAR("SAR", "﷼", 0.0312, "Saudi Riyal", "সৌদি রিয়াল"),
    AED("AED", "د.إ", 0.0306, "UAE Dirham", "দিরহাম"),
    MYR("MYR", "RM", 0.0372, "Malaysian Ringgit", "মালয়েশিয়ান রিঙ্গিত"),
    SGD("SGD", "S$", 0.0112, "Singapore Dollar", "সিঙ্গাপুর ডলার")
}

enum class PaymentChannel(val labelEn: String, val labelBn: String) {
    CASH("Cash", "নগদ"),
    BANK("Bank", "ব্যাংক"),
    MFS("MFS", "এমএফএস")
}

enum class TxType(val labelEn: String, val labelBn: String) {
    INCOME("Income", "আয়"),
    EXPENSE("Expense", "ব্যয়")
}

enum class BudgetType(val labelEn: String, val labelBn: String) {
    SHOPPING("Shopping", "কেনাকাটা"),
    MONTHLY("Monthly", "মাসিক"),
    OTHER("Other", "অন্যান্য")
}

enum class LoanDirection(val labelEn: String, val labelBn: String) {
    BORROWED("Borrowed (Loan)", "নেওয়া ঋণ"),
    LENT("Lent (Receivable)", "দেওয়া টাকা")
}

enum class ShopEntryType(val labelEn: String, val labelBn: String) {
    CASH_SALE("Cash Sale", "নগদ বিক্রি"),
    CASH_BUY("Cash Buy", "নগদ কেনা"),
    DUE("Customer Due", "বাকি / বকেয়া")
}

enum class ReportPeriod(val labelEn: String, val labelBn: String) {
    DAILY("Daily", "দৈনিক"),
    WEEKLY("Weekly", "সাপ্তাহিক"),
    MONTHLY("Monthly", "মাসিক"),
    CUSTOM("Custom", "কাস্টম")
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class CategoryItem(
    val id: String = "",
    val name: String = "",
    val txType: String = TxType.EXPENSE.name
) {
    fun txTypeEnum(): TxType = enumSafe(txType, TxType.EXPENSE)
}

data class SavedItemPreset(
    val id: String = "",
    val name: String = "",
    val defaultCategory: String = "Grocery",
    val lastPriceBdt: Double = 0.0
)

data class UserPreferences(
    val language: String = AppLanguage.EN.name,
    val themeStyle: String = ThemeStyle.EMERALD.name,
    val darkMode: String = DarkModeOption.SYSTEM.name,
    val fontChoice: String = FontChoice.PLUS_JAKARTA.name,
    val fontScale: Float = 1.0f,
    val currency: String = CurrencyCode.BDT.name,
    val biometricEnabled: Boolean = false,
    val swipeToDeleteEnabled: Boolean = true,
    val driveAccountEmail: String = "",
    val lastBackupAt: Long = 0L,
    val lastDriveBackupAt: Long = 0L
) {
    fun langEnum(): AppLanguage = enumSafe(language, AppLanguage.EN)
    fun themeEnum(): ThemeStyle = enumSafe(themeStyle, ThemeStyle.EMERALD)
    fun darkModeEnum(): DarkModeOption = enumSafe(darkMode, DarkModeOption.SYSTEM)
    fun fontEnum(): FontChoice = enumSafe(fontChoice, FontChoice.PLUS_JAKARTA)
    fun currencyEnum(): CurrencyCode = enumSafe(currency, CurrencyCode.BDT)
}

data class FinanceTransaction(
    val id: String = "",
    val type: String = TxType.EXPENSE.name,
    val amountBdt: Double = 0.0,
    val category: String = "General",
    val channel: String = PaymentChannel.CASH.name,
    val accountLabel: String? = null,
    val note: String = "",
    val txTimeMillis: Long = System.currentTimeMillis(),
    val linkedBudgetId: String? = null
) {
    fun txTypeEnum(): TxType = enumSafe(type, TxType.EXPENSE)
    fun channelEnum(): PaymentChannel = enumSafe(channel, PaymentChannel.CASH)
}

data class BudgetItem(
    val name: String = "",
    val quantity: String = "",
    val approxPriceBdt: Double = 0.0,
    val category: String = "General",
    val purchased: Boolean = false
)

data class BudgetPlan(
    val id: String = "",
    val title: String = "",
    val budgetType: String = BudgetType.SHOPPING.name,
    val channel: String = PaymentChannel.CASH.name,
    val settled: Boolean = false,
    val linkedTxId: String? = null,
    val items: List<BudgetItem> = emptyList(),
    val note: String = ""
) {
    fun budgetTypeEnum(): BudgetType = enumSafe(budgetType, BudgetType.SHOPPING)
    fun channelEnum(): PaymentChannel = enumSafe(channel, PaymentChannel.CASH)
    fun totalApproxBdt(): Double = items.sumOf { it.approxPriceBdt }
}

data class LoanRecord(
    val id: String = "",
    val direction: String = LoanDirection.LENT.name,
    val personName: String = "",
    val personPhone: String? = null,
    val amountBdt: Double = 0.0,
    val paidAmountBdt: Double = 0.0,
    val channel: String = PaymentChannel.CASH.name,
    val settled: Boolean = false,
    val dueTimeMillis: Long = System.currentTimeMillis() + 7L * 86_400_000L,
    val reminderMinutesBefore: Long = 60L,
    val reminderEnabled: Boolean = true,
    val note: String = ""
) {
    fun directionEnum(): LoanDirection = enumSafe(direction, LoanDirection.LENT)
    fun channelEnum(): PaymentChannel = enumSafe(channel, PaymentChannel.CASH)
    fun remainingBdt(): Double = (amountBdt - paidAmountBdt).coerceAtLeast(0.0)
}

data class ShopEntry(
    val id: String = "",
    val entryType: String = ShopEntryType.CASH_SALE.name,
    val customerName: String = "",
    val customerPhone: String? = null,
    val itemSummary: String = "",
    val amountBdt: Double = 0.0,
    val paidAmountBdt: Double = 0.0,
    val channel: String = PaymentChannel.CASH.name,
    val settled: Boolean = false,
    val dueTimeMillis: Long = System.currentTimeMillis() + 3L * 86_400_000L,
    val reminderMinutesBefore: Long = 60L,
    val reminderEnabled: Boolean = true,
    val note: String = ""
) {
    fun entryTypeEnum(): ShopEntryType = enumSafe(entryType, ShopEntryType.CASH_SALE)
    fun channelEnum(): PaymentChannel = enumSafe(channel, PaymentChannel.CASH)
    fun remainingBdt(): Double = (amountBdt - paidAmountBdt).coerceAtLeast(0.0)
}

inline fun <reified T : Enum<T>> enumSafe(raw: String?, default: T): T {
    if (raw.isNullOrBlank()) return default
    return enumValues<T>().firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: default
}
