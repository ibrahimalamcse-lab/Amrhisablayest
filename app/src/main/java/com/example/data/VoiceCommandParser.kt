package com.example.data

import com.example.model.AppLanguage
import com.example.model.BudgetItem
import com.example.model.BudgetType
import com.example.model.CategoryItem
import com.example.model.CurrencyCode
import com.example.model.LoanDirection
import com.example.model.PaymentChannel
import com.example.model.ShopEntryType
import com.example.model.TxType
import com.example.util.CurrencyFormatter

sealed interface VoiceActionTarget {
    data class TransactionAction(
        val txType: TxType,
        val amountBdt: Double,
        val category: String,
        val channel: PaymentChannel,
        val note: String
    ) : VoiceActionTarget

    data class BudgetAction(
        val title: String,
        val budgetType: BudgetType,
        val channel: PaymentChannel,
        val items: List<BudgetItem>,
        val note: String
    ) : VoiceActionTarget

    data class LoanAction(
        val direction: LoanDirection,
        val personName: String,
        val amountBdt: Double,
        val channel: PaymentChannel,
        val dueDaysFromNow: Int,
        val note: String
    ) : VoiceActionTarget

    data class ShopAction(
        val entryType: ShopEntryType,
        val customerName: String,
        val itemSummary: String,
        val amountBdt: Double,
        val channel: PaymentChannel,
        val dueDaysFromNow: Int,
        val note: String
    ) : VoiceActionTarget
}

/**
 * 100% on-device bilingual (Bangla + English + Banglish) voice typing & command parser.
 * Uses deterministic keyword & pattern rules with zero AI or cloud dependency.
 */
object VoiceCommandParser {

    private val banglaDigits = mapOf(
        '০' to '0', '১' to '1', '২' to '2', '৩' to '3', '৪' to '4',
        '৫' to '5', '৬' to '6', '৭' to '7', '৮' to '8', '৯' to '9'
    )

    private fun normalizeDigits(input: String): String =
        input.map { banglaDigits[it] ?: it }.joinToString("")

    fun parse(
        transcript: String,
        activeCurrency: CurrencyCode,
        language: AppLanguage,
        categories: List<CategoryItem> = emptyList()
    ): Result<VoiceActionTarget> {
        val raw = transcript.trim()
        if (raw.isBlank()) {
            return Result.failure(IllegalArgumentException("Voice command is empty."))
        }

        val normalized = normalizeDigits(raw)
        val lower = normalized.lowercase()

        val channel = detectChannel(lower)
        val spokenCurrency = detectCurrency(lower, activeCurrency)
        val mainAmount = extractFirstNumber(normalized)
        val amountBdt = CurrencyFormatter.toBdt(mainAmount, spokenCurrency)

        // 1. Shopping / Budget command
        if (hasAny(lower, "budget", "বাজেট", "shopping", "list", "তালিকা", "কেনাকাটা", "বাজারের লিস্ট", "bazar list")) {
            val items = parseBudgetItems(normalized, spokenCurrency)
            val budgetType = when {
                hasAny(lower, "monthly", "মাসিক", "month") -> BudgetType.MONTHLY
                hasAny(lower, "shopping", "bazar", "বাজার", "কেনাকাটা", "list", "তালিকা") -> BudgetType.SHOPPING
                else -> BudgetType.OTHER
            }
            val title = extractBudgetTitle(raw, language, budgetType)
            return Result.success(
                VoiceActionTarget.BudgetAction(
                    title = title,
                    budgetType = budgetType,
                    channel = channel,
                    items = items,
                    note = raw
                )
            )
        }

        // 2. Loan / Lending command
        if (hasAny(lower, "loan", "lent", "lend", "borrow", "borrowed", "ধার", "ঋণ", "পাবো", "দিতে হবে", "দিলাম")) {
            val isBorrowed = hasAny(lower, "borrow", "borrowed", "নিলাম", "দিতে হবে", "নেওয়া", "নেয়া")
            val direction = if (isBorrowed) LoanDirection.BORROWED else LoanDirection.LENT
            val person = extractPersonName(raw) ?: if (language == AppLanguage.BN) "ব্যক্তি" else "Contact"
            val dueDays = extractDueDays(lower, defaultDays = 7)
            return Result.success(
                VoiceActionTarget.LoanAction(
                    direction = direction,
                    personName = person,
                    amountBdt = amountBdt,
                    channel = channel,
                    dueDaysFromNow = dueDays,
                    note = raw
                )
            )
        }

        // 3. Shop Sale / Buy / Due command
        if (hasAny(lower, "shop", "দোকান", "due", "বাকি", "বকেয়া", "sale", "বিক্রি", "customer", "ক্রেতা")) {
            val entryType = when {
                hasAny(lower, "due", "বাকি", "বকেয়া") -> ShopEntryType.DUE
                hasAny(lower, "buy", "কেনা", "purchase", "stock") -> ShopEntryType.CASH_BUY
                else -> ShopEntryType.CASH_SALE
            }
            val customer = extractPersonName(raw) ?: if (language == AppLanguage.BN) "ক্রেতা" else "Customer"
            val dueDays = extractDueDays(lower, defaultDays = 3)
            return Result.success(
                VoiceActionTarget.ShopAction(
                    entryType = entryType,
                    customerName = customer,
                    itemSummary = raw.take(80),
                    amountBdt = amountBdt,
                    channel = channel,
                    dueDaysFromNow = dueDays,
                    note = raw
                )
            )
        }

        // 4. Income vs Expense Transaction
        val isIncome = hasAny(
            lower,
            "income", "salary", "earned", "received", "profit", "bonus", "freelance", "sold",
            "আয়", "আয়", "বেতন", "লাভ", "পেলাম", "বোনাস", "ইনকাম"
        )
        val txType = if (isIncome) TxType.INCOME else TxType.EXPENSE
        val category = detectCategory(lower, txType, categories, language)

        return Result.success(
            VoiceActionTarget.TransactionAction(
                txType = txType,
                amountBdt = amountBdt,
                category = category,
                channel = channel,
                note = raw
            )
        )
    }

    private fun detectChannel(lower: String): PaymentChannel = when {
        hasAny(lower, "bkash", "bikas", "বিকাশ", "nagad", "নগদ", "rocket", "রকেট", "upay", "উপায়", "mfs", "mobile") ->
            PaymentChannel.MFS
        hasAny(lower, "bank", "ব্যাংক", "card", "কার্ড", "dbbl", "brac", "city", "islami", "transfer") ->
            PaymentChannel.BANK
        else -> PaymentChannel.CASH
    }

    private fun detectCurrency(lower: String, fallback: CurrencyCode): CurrencyCode = when {
        hasAny(lower, "usd", "dollar", "ডলার", "$") -> CurrencyCode.USD
        hasAny(lower, "eur", "euro", "ইউরো", "€") -> CurrencyCode.EUR
        hasAny(lower, "gbp", "pound", "পাউন্ড", "£") -> CurrencyCode.GBP
        hasAny(lower, "inr", "rupee", "রুপি", "₹") -> CurrencyCode.INR
        hasAny(lower, "sar", "riyal", "রিয়াল") -> CurrencyCode.SAR
        hasAny(lower, "aed", "dirham", "দিরহাম") -> CurrencyCode.AED
        hasAny(lower, "myr", "ringgit", "রিঙ্গিত") -> CurrencyCode.MYR
        hasAny(lower, "sgd") -> CurrencyCode.SGD
        hasAny(lower, "bdt", "taka", "tk", "টাকা", "৳") -> CurrencyCode.BDT
        else -> fallback
    }

    private fun extractFirstNumber(normalized: String): Double {
        val match = Regex("""\d+(?:\.\d+)?""").find(normalized)
        return match?.value?.toDoubleOrNull() ?: 0.0
    }

    private fun extractDueDays(lower: String, defaultDays: Int): Int {
        val match = Regex("""(\d+)\s*(?:day|days|দিন)""").find(lower)
        return match?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceIn(1, 3650) ?: defaultDays
    }

    private fun extractPersonName(raw: String): String? {
        val cleaned = raw
            .replace(Regex("""[0-9০-৯.,]+"""), " ")
            .replace(
                Regex(
                    """(?i)\b(loan|lent|lend|borrow|borrowed|shop|due|sale|buy|cash|bank|bkash|nagad|rocket|taka|tk|from|to|for|days?|pay)\b"""
                ),
                " "
            )
            .replace(Regex("""(ধার|ঋণ|দোকান|বাকি|বিক্রি|কেনা|টাকা|কাছে|থেকে|দিলাম|নিলাম|পাবো|বিকাশ|নগদ|ব্যাংক|দিন)"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
        return cleaned.split(" ").firstOrNull { it.length >= 2 }?.take(40)
    }

    private fun parseBudgetItems(normalized: String, spokenCurrency: CurrencyCode): List<BudgetItem> {
        val body = normalized
            .replace(Regex("""(?i)\b(add|create|make|shopping|budget|list|for)\b"""), " ")
            .replace(Regex("""(বাজেট|বাজারের লিস্ট|তালিকা|কেনাকাটা|যোগ)"""), " ")
            .trim()

        val chunks = body.split(",", "এবং", "and", ";")
            .map { it.trim() }
            .filter { it.isNotBlank() }

        val items = mutableListOf<BudgetItem>()
        for (chunk in chunks) {
            val qtyRegex = Regex("""(\d+(?:\.\d+)?\s*(?:liters?|ltr|ml|kg|gm|pcs|pc|l|g|কেজি|গ্রাম|লিটার|পিস|ডজন))(?:\b|\s|$)""", RegexOption.IGNORE_CASE)
            val qtyMatch = qtyRegex.find(chunk)
            val qty = qtyMatch?.groupValues?.getOrNull(1)?.trim().orEmpty()
            val withoutQty = if (qtyMatch != null) chunk.removeRange(qtyMatch.range) else chunk

            val numMatches = Regex("""\d+(?:\.\d+)?""").findAll(withoutQty).toList()
            val price = numMatches.lastOrNull()?.value?.toDoubleOrNull() ?: 0.0
            val name = withoutQty
                .replace(Regex("""\d+(?:\.\d+)?"""), " ")
                .replace(Regex("""(?i)\b(taka|tk|bdt)\b"""), " ")
                .replace("টাকা", " ")
                .replace(Regex("""\s+"""), " ")
                .trim()
                .ifBlank { "Item" }

            if (name.isNotBlank() || price > 0.0) {
                items.add(
                    BudgetItem(
                        name = name.take(60),
                        quantity = qty,
                        approxPriceBdt = CurrencyFormatter.toBdt(price, spokenCurrency),
                        category = "Grocery",
                        purchased = false
                    )
                )
            }
        }
        return items
    }

    private fun extractBudgetTitle(raw: String, language: AppLanguage, type: BudgetType): String {
        val prefix = if (language == AppLanguage.BN) type.labelBn else type.labelEn
        val firstPart = raw.split(",", ";").firstOrNull()?.trim().orEmpty()
        return if (firstPart.length in 3..32) firstPart else "$prefix List"
    }

    private fun detectCategory(
        lower: String,
        txType: TxType,
        categories: List<CategoryItem>,
        language: AppLanguage
    ): String {
        val customMatch = categories
            .filter { it.txTypeEnum() == txType }
            .firstOrNull { lower.contains(it.name.lowercase()) }
        if (customMatch != null) return customMatch.name

        if (txType == TxType.INCOME) {
            return when {
                hasAny(lower, "salary", "বেতন") -> if (language == AppLanguage.BN) "বেতন" else "Salary"
                hasAny(lower, "business", "ব্যবসা", "sale", "বিক্রি") -> if (language == AppLanguage.BN) "ব্যবসা" else "Business"
                hasAny(lower, "freelance", "ফ্রিল্যান্স") -> "Freelance"
                hasAny(lower, "gift", "bonus", "উপহার", "বোনাস") -> "Gift / Bonus"
                else -> categories.firstOrNull { it.txTypeEnum() == TxType.INCOME }?.name
                    ?: if (language == AppLanguage.BN) "আয়" else "Salary"
            }
        }

        return when {
            hasAny(lower, "bazar", "বাজার", "grocery", "চাল", "ডাল", "তেল", "সবজি", "মাছ", "মাংস", "rice", "oil") ->
                if (language == AppLanguage.BN) "বাজার" else "Grocery"
            hasAny(lower, "food", "lunch", "dinner", "breakfast", "tea", "coffee", "খাবার", "নাস্তা", "চা", "ভাত", "রেস্তোরাঁ") ->
                if (language == AppLanguage.BN) "খাবার" else "Food"
            hasAny(lower, "rickshaw", "uber", "pathao", "bus", "cng", "train", "fuel", "transport", "ভাড়া", "রিকশা", "যাতায়াত", "বাস") ->
                if (language == AppLanguage.BN) "যাতায়াত" else "Transport"
            hasAny(lower, "bill", "electricity", "gas", "water", "wifi", "internet", "recharge", "বিল", "বিদ্যুৎ", "গ্যাস", "ইন্টারনেট") ->
                if (language == AppLanguage.BN) "বিল" else "Bills"
            hasAny(lower, "medicine", "doctor", "hospital", "pharmacy", "ওষুধ", "ডাক্তার", "চিকিৎসা") ->
                if (language == AppLanguage.BN) "চিকিৎসা" else "Health"
            hasAny(lower, "rent", "house", "বাসা ভাড়া", "ভাড়া") ->
                if (language == AppLanguage.BN) "ভাড়া" else "Rent"
            hasAny(lower, "cloth", "shirt", "shoe", "shopping", "কাপড়", "জুতা", "কেনাকাটা") ->
                if (language == AppLanguage.BN) "কেনাকাটা" else "Shopping"
            else -> categories.firstOrNull { it.txTypeEnum() == TxType.EXPENSE }?.name
                ?: if (language == AppLanguage.BN) "অন্যান্য" else "General"
        }
    }

    private fun hasAny(text: String, vararg keywords: String): Boolean =
        keywords.any { text.contains(it) }
}
