package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.example.model.AppLanguage
import com.example.model.CategoryItem
import com.example.model.CurrencyCode
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val TAG = "LensOcrEngine"

data class LensNormalizedRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
)

data class LensTextBlock(
    val text: String,
    val rect: LensNormalizedRect
)

data class LensOcrResult(
    val fullText: String = "",
    val blocks: List<LensTextBlock> = emptyList(),
    val lines: List<String> = emptyList()
)

object LensOcrEngine {

    private val recognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    suspend fun recognizeBitmap(bitmap: Bitmap): LensOcrResult = withContext(Dispatchers.Default) {
        if (bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) {
            return@withContext LensOcrResult()
        }
        try {
            val image = InputImage.fromBitmap(bitmap, 0)
            val visionText = recognizer.process(image).await()
            val w = bitmap.width.toFloat().coerceAtLeast(1f)
            val h = bitmap.height.toFloat().coerceAtLeast(1f)

            val blocks = visionText.textBlocks.mapNotNull { block ->
                val clean = block.text.trim()
                val box = block.boundingBox ?: return@mapNotNull null
                if (clean.isBlank()) return@mapNotNull null
                LensTextBlock(
                    text = clean,
                    rect = LensNormalizedRect(
                        left = (box.left / w).coerceIn(0f, 1f),
                        top = (box.top / h).coerceIn(0f, 1f),
                        right = (box.right / w).coerceIn(0f, 1f),
                        bottom = (box.bottom / h).coerceIn(0f, 1f)
                    )
                )
            }

            val lines = visionText.textBlocks
                .flatMap { it.lines }
                .map { it.text.trim() }
                .filter { it.isNotBlank() }

            LensOcrResult(
                fullText = visionText.text.trim(),
                blocks = blocks,
                lines = lines
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "ML Kit OCR failed: ${e.message}", e)
            LensOcrResult()
        }
    }

    fun buildSmartDraftFromOcr(
        ocr: LensOcrResult,
        fallbackCurrency: CurrencyCode,
        language: AppLanguage,
        categories: List<CategoryItem>,
        targetHint: ScannedTargetKind? = null,
        defaultBookId: String = ""
    ): ScannedEntryDraft {
        val rawText = ocr.fullText.trim()
        val lines = ocr.lines.ifEmpty {
            rawText.lines().map { it.trim() }.filter { it.isNotBlank() }
        }
        val normalizedText = PhotoScanAnalyzer.normalizeBanglaDigits(rawText)
        val lower = normalizedText.lowercase()

        val detectedCurrency = detectCurrency(lower, fallbackCurrency)
        val detectedChannel = detectChannel(lower)
        val phone = extractPhone(normalizedText)
        val extractedItems = extractLineItems(lines)
        val totalAmount = extractTotalAmount(lines, normalizedText, extractedItems)

        val inferredTarget = targetHint ?: inferTargetKind(lower, extractedItems.size)
        val subType = inferSubType(inferredTarget, lower)
        val category = inferCategory(lower, inferredTarget)
        val title = extractHeaderTitle(lines, inferredTarget, language)
        val summary = lines.take(2).joinToString(" • ").take(120)

        return PhotoScanAnalyzer.mapRawFieldsToDraft(
            rawTargetKind = inferredTarget.name,
            rawAmount = totalAmount,
            rawCurrencyCode = detectedCurrency.code,
            rawChannel = detectedChannel,
            rawCategory = category,
            rawTitleOrPerson = title,
            rawPhone = phone,
            rawItemSummary = extractedItems.take(4).joinToString(", ") { it.name },
            rawSubType = subType,
            rawInstitution = if (detectedChannel != "CASH") title else "",
            rawGoldQty = extractGoldQuantity(lower),
            rawGoldUnit = detectGoldUnit(lower),
            rawDueDays = 7,
            rawDetectedLanguage = if (rawText.any { it in '\u0980'..'\u09FF' }) "Bangla & English" else "English (Lens OCR)",
            rawDetectedSummary = summary.ifBlank { if (language == AppLanguage.BN) "গুগল লেন্স ওসিআর স্ক্যান" else "On-device Lens OCR scan" },
            rawNote = rawText.take(220),
            rawItems = extractedItems,
            fallbackCurrency = fallbackCurrency,
            language = language,
            categories = categories,
            targetHint = targetHint,
            defaultBookId = defaultBookId
        )
    }

    private fun detectCurrency(lower: String, fallback: CurrencyCode): CurrencyCode = when {
        lower.contains("৳") || lower.contains("bdt") || Regex("""\btk\.?\b""").containsMatchIn(lower) || lower.contains("taka") -> CurrencyCode.BDT
        lower.contains("usd") || lower.contains("$") -> CurrencyCode.USD
        lower.contains("eur") || lower.contains("€") -> CurrencyCode.EUR
        lower.contains("gbp") || lower.contains("£") -> CurrencyCode.GBP
        lower.contains("inr") || lower.contains("₹") || lower.contains("rs.") -> CurrencyCode.INR
        lower.contains("sar") -> CurrencyCode.SAR
        lower.contains("aed") -> CurrencyCode.AED
        lower.contains("myr") -> CurrencyCode.MYR
        lower.contains("sgd") -> CurrencyCode.SGD
        else -> fallback
    }

    private fun detectChannel(lower: String): String = when {
        listOf("bkash", "nagad", "rocket", "upay", "cellfin", "mfs", "mobile banking").any { lower.contains(it) } -> "MFS"
        listOf("bank", "card", "visa", "mastercard", "amex", "dbbl", "brac", "islami", "city bank", "ebl", "transfer", "beftn", "npsb").any { lower.contains(it) } -> "BANK"
        else -> "CASH"
    }

    private fun extractPhone(normalizedText: String): String {
        val bdMatch = Regex("""(?:\+?88)?01[3-9]\d{2}[-\s]?\d{6}""").find(normalizedText)
        if (bdMatch != null) return bdMatch.value.replace(Regex("""[\s-]"""), "")
        val intlMatch = Regex("""\+\d{10,14}""").find(normalizedText.replace(" ", ""))
        return intlMatch?.value.orEmpty()
    }

    private fun extractLineItems(lines: List<String>): List<RawScannedItem> {
        val ignoreWords = listOf(
            "total", "subtotal", "sub total", "grand total", "net", "payable",
            "vat", "tax", "discount", "change", "cash", "paid", "due", "balance",
            "invoice", "receipt", "date", "time", "phone", "tel", "mobile", "trxid"
        )
        val items = mutableListOf<RawScannedItem>()
        val linePriceRegex = Regex("""^(.{2,48}?)\s+(?:(\d+(?:\.\d+)?\s*(?:kg|g|gm|l|ltr|ml|pcs|pc|pack|pkt|box))\s+)?(?:tk|bdt|৳|\$|₹|€|£)?\s*(\d{1,7}(?:,\d{3})*(?:\.\d{1,2})?)\s*(?:tk|bdt|৳)?$""", RegexOption.IGNORE_CASE)

        for (line in lines) {
            val norm = PhotoScanAnalyzer.normalizeBanglaDigits(line).trim()
            val low = norm.lowercase()
            if (ignoreWords.any { low.startsWith(it) || low.contains(" $it") }) continue
            if (Regex("""^(?:\+?88)?01[3-9]\d{8}$""").matches(norm.replace(" ", ""))) continue
            val m = linePriceRegex.find(norm) ?: continue
            val name = m.groupValues[1].trim().trimEnd('-', ':', '.', '*')
            val qty = m.groupValues[2].trim()
            val price = m.groupValues[3].replace(",", "").toDoubleOrNull() ?: continue
            if (name.length >= 2 && price > 0.0 && price < 10_000_000.0) {
                items.add(RawScannedItem(name = name, quantity = qty, price = price, category = "Grocery"))
            }
        }
        return items.take(40)
    }

    private fun extractTotalAmount(
        lines: List<String>,
        normalizedText: String,
        items: List<RawScannedItem>
    ): Double {
        val totalKeywords = listOf(
            "grand total", "net payable", "total payable", "net amount",
            "total amount", "total", "payable", "amount paid", "paid", "amount", "tk", "bdt"
        )
        val numRegex = Regex("""(?:tk\.?|bdt|৳|\$|₹|€|£)?\s*(\d{1,8}(?:,\d{3})*(?:\.\d{1,2})?)""", RegexOption.IGNORE_CASE)

        // Pass 1: Look for explicit total lines from bottom up (receipts put grand total near bottom)
        for (line in lines.asReversed()) {
            val norm = PhotoScanAnalyzer.normalizeBanglaDigits(line)
            val low = norm.lowercase()
            if (totalKeywords.any { low.contains(it) }) {
                val candidates = numRegex.findAll(norm)
                    .mapNotNull { it.groupValues[1].replace(",", "").toDoubleOrNull() }
                    .filter { it > 0.0 && it < 50_000_000.0 && !looksLikeYearOrPhone(it) }
                    .toList()
                if (candidates.isNotEmpty()) return candidates.last()
            }
        }

        // Pass 2: Sum of extracted items if multiple
        if (items.size >= 2) {
            val sum = items.sumOf { it.price }
            if (sum > 0.0) return sum
        }

        // Pass 3: Currency-prefixed or suffixed numbers anywhere in text
        val currencyTagged = Regex("""(?:৳|tk\.?|bdt|\$|₹|€|£)\s*(\d{1,8}(?:,\d{3})*(?:\.\d{1,2})?)|(\d{1,8}(?:,\d{3})*(?:\.\d{1,2})?)\s*(?:৳|tk\.?|bdt)""", RegexOption.IGNORE_CASE)
            .findAll(normalizedText)
            .mapNotNull { m ->
                val raw = m.groupValues[1].ifBlank { m.groupValues[2] }.replace(",", "")
                raw.toDoubleOrNull()
            }
            .filter { it > 0.0 && it < 50_000_000.0 && !looksLikeYearOrPhone(it) }
            .toList()
        if (currencyTagged.isNotEmpty()) return currencyTagged.maxOrNull() ?: 0.0

        // Pass 4: Fallback to largest plausible decimal or standalone number
        val allNumbers = Regex("""\b\d{1,7}(?:\.\d{1,2})?\b""")
            .findAll(normalizedText)
            .mapNotNull { it.value.toDoubleOrNull() }
            .filter { it >= 1.0 && it < 5_000_000.0 && !looksLikeYearOrPhone(it) }
            .toList()
        return allNumbers.maxOrNull() ?: 0.0
    }

    private fun looksLikeYearOrPhone(value: Double): Boolean {
        val asLong = value.toLong()
        if (value == asLong.toDouble() && asLong in 2020..2035) return true
        if (asLong >= 100_000_000L) return true
        return false
    }

    private fun inferTargetKind(lower: String, itemCount: Int): ScannedTargetKind = when {
        listOf("dps", "fdr", "sanchaypatra", "gold", "vori", "jewel", "savings", "deposit").any { lower.contains(it) } ->
            ScannedTargetKind.SAVINGS
        listOf("loan", "lent", "borrow", "iou").any { lower.contains(it) } ->
            ScannedTargetKind.LOAN
        listOf("due", "baki", "khata", "customer", "credit memo").any { lower.contains(it) } ->
            ScannedTargetKind.SHOP
        itemCount >= 2 || listOf("bazar", "shopping list", "grocery list").any { lower.contains(it) } ->
            ScannedTargetKind.BUDGET
        listOf("salary", "received", "credited", "cash in", "income", "bonus", "payment received").any { lower.contains(it) } ->
            ScannedTargetKind.INCOME
        else -> ScannedTargetKind.EXPENSE
    }

    private fun inferSubType(kind: ScannedTargetKind, lower: String): String = when (kind) {
        ScannedTargetKind.BUDGET -> if (lower.contains("month")) "MONTHLY" else "SHOPPING"
        ScannedTargetKind.SHOP -> if (lower.contains("due") || lower.contains("baki")) "DUE" else "CASH_BUY"
        ScannedTargetKind.BOOK_ENTRY -> if (lower.contains("due") || lower.contains("baki")) "DUE_GIVEN" else "CASH_OUT"
        ScannedTargetKind.LOAN -> if (lower.contains("borrow")) "BORROWED" else "LENT"
        ScannedTargetKind.SAVINGS -> when {
            lower.contains("gold") || lower.contains("vori") || lower.contains("jewel") -> "GOLD"
            lower.contains("dps") || lower.contains("fdr") -> "DPS_FDR"
            else -> "BANK"
        }
        else -> ""
    }

    private fun inferCategory(lower: String, target: ScannedTargetKind): String {
        if (target == ScannedTargetKind.INCOME) {
            return when {
                lower.contains("salary") || lower.contains("payroll") -> "Salary"
                lower.contains("business") || lower.contains("sale") -> "Business"
                else -> "Salary"
            }
        }
        return when {
            listOf("grocery", "shwapno", "agora", "meena", "unimart", "chaldal", "super", "mart", "bazar", "rice", "oil").any { lower.contains(it) } -> "Grocery"
            listOf("restaurant", "cafe", "coffee", "food", "kitchen", "biryani", "burger", "pizza", "tea").any { lower.contains(it) } -> "Food"
            listOf("uber", "pathao", "fuel", "petrol", "octane", "bus", "ticket", "metro", "cng").any { lower.contains(it) } -> "Transport"
            listOf("electric", "desco", "dpdc", "nesco", "wasa", "titas", "gas", "wifi", "internet", "bill", "recharge").any { lower.contains(it) } -> "Bills"
            listOf("pharmacy", "medicine", "hospital", "clinic", "diagnostic", "doctor", "lazz").any { lower.contains(it) } -> "Health"
            listOf("aarong", "fashion", "cloth", "shoe", "apex", "bata", "store").any { lower.contains(it) } -> "Shopping"
            else -> "General"
        }
    }

    private fun extractHeaderTitle(
        lines: List<String>,
        target: ScannedTargetKind,
        language: AppLanguage
    ): String {
        val skip = listOf("receipt", "invoice", "cash memo", "memo", "date", "time", "welcome", "thank you")
        val header = lines.firstOrNull { line ->
            val clean = line.trim()
            val low = clean.lowercase()
            clean.length in 3..48 &&
                clean.any { it.isLetter() } &&
                skip.none { low == it || low.startsWith("$it:") || low.startsWith("$it #") }
        }
        if (!header.isNullOrBlank()) return header.take(60)
        return when (target) {
            ScannedTargetKind.BUDGET -> if (language == AppLanguage.BN) "স্ক্যান করা তালিকা" else "Scanned List"
            ScannedTargetKind.SHOP -> if (language == AppLanguage.BN) "দোকান এন্ট্রি" else "Shop Entry"
            ScannedTargetKind.LOAN -> if (language == AppLanguage.BN) "ঋণ / ধার" else "Loan Entry"
            else -> if (language == AppLanguage.BN) "স্ক্যান করা রসিদ" else "Scanned Receipt"
        }
    }

    private fun extractGoldQuantity(lower: String): Double {
        val m = Regex("""(\d+(?:\.\d+)?)\s*(?:vori|gram|gm|g|ana)""").find(lower)
        return m?.groupValues?.getOrNull(1)?.toDoubleOrNull() ?: 0.0
    }

    private fun detectGoldUnit(lower: String): String = when {
        lower.contains("vori") -> "VORI"
        lower.contains("ana") -> "ANA"
        lower.contains("gram") || lower.contains("gm") -> "GRAM"
        else -> "NONE"
    }
}
