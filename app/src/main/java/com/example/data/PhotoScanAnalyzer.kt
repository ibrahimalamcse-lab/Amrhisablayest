package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.util.Log
import com.example.model.AppLanguage
import com.example.model.BudgetType
import com.example.model.BookEntryType
import com.example.model.CategoryItem
import com.example.model.CurrencyCode
import com.example.model.GoldUnit
import com.example.model.LoanDirection
import com.example.model.PaymentChannel
import com.example.model.SavingsCategory
import com.example.model.ShopEntryType
import com.example.model.TxType
import com.example.model.enumSafe
import com.example.util.CurrencyFormatter
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.IOException
import java.util.UUID
import kotlin.math.max

private const val TAG = "PhotoScanAnalyzer"

enum class ScannedTargetKind(val labelEn: String, val labelBn: String) {
    EXPENSE("Expense", "ব্যয়"),
    INCOME("Income", "আয়"),
    BUDGET("Budget / List", "বাজেট / তালিকা"),
    SHOP("Shop Khata", "দোকান খাতা"),
    BOOK_ENTRY("Book Entry", "বই এন্ট্রি"),
    LOAN("Loan / Lend", "ঋণ / ধার"),
    SAVINGS("Savings / Gold", "সঞ্চয় / সোনা")
}

data class ScannedBudgetRow(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val quantity: String = "",
    val approxPriceBdt: Double = 0.0,
    val category: String = "Grocery"
)

data class ScannedEntryDraft(
    val targetKind: ScannedTargetKind = ScannedTargetKind.EXPENSE,
    val amountBdt: Double = 0.0,
    val channel: PaymentChannel = PaymentChannel.CASH,
    val category: String = "General",
    val titleOrPerson: String = "",
    val phone: String = "",
    val itemSummary: String = "",
    val budgetType: BudgetType = BudgetType.SHOPPING,
    val budgetItems: List<ScannedBudgetRow> = emptyList(),
    val shopEntryType: ShopEntryType = ShopEntryType.CASH_BUY,
    val bookId: String = "",
    val bookEntryType: BookEntryType = BookEntryType.CASH_OUT,
    val loanDirection: LoanDirection = LoanDirection.LENT,
    val dueDaysFromNow: Int = 7,
    val savingsCategory: SavingsCategory = SavingsCategory.BANK,
    val institution: String = "",
    val goldQuantity: Double = 0.0,
    val goldUnit: GoldUnit = GoldUnit.NONE,
    val detectedLanguage: String = "EN / বাংলা",
    val detectedSummary: String = "",
    val note: String = ""
)

data class RawScannedItem(
    val name: String,
    val quantity: String,
    val price: Double,
    val category: String
)

object PhotoScanAnalyzer {

    private val banglaDigits = mapOf(
        '০' to '0', '১' to '1', '২' to '2', '৩' to '3', '৪' to '4',
        '৫' to '5', '৬' to '6', '৭' to '7', '৮' to '8', '৯' to '9'
    )

    private val scanSchema = Schema.obj(
        properties = mapOf(
            "targetKind" to Schema.enumeration(
                values = listOf("EXPENSE", "INCOME", "BUDGET", "SHOP", "BOOK_ENTRY", "LOAN", "SAVINGS"),
                description = "Best matching financial record type for this image"
            ),
            "amount" to Schema.double(
                description = "Total monetary figure in the detected currency (0 if unclear)"
            ),
            "currencyCode" to Schema.enumeration(
                values = listOf("BDT", "USD", "EUR", "GBP", "INR", "SAR", "AED", "MYR", "SGD"),
                description = "Currency found in image; default BDT for Taka/৳/টাকা"
            ),
            "channel" to Schema.enumeration(
                values = listOf("CASH", "BANK", "MFS"),
                description = "CASH, BANK (bank/card/transfer), or MFS (bKash/Nagad/Rocket/Upay)"
            ),
            "category" to Schema.string(
                description = "Concise category label (e.g. Grocery, Food, Bills, Transport, Health, Shopping, Salary, Business, Other)"
            ),
            "titleOrPerson" to Schema.string(
                description = "Merchant/shop name, budget title, customer/person name, or savings/bank title"
            ),
            "phone" to Schema.string(
                description = "Phone number if visible on receipt/note, otherwise empty string"
            ),
            "itemSummary" to Schema.string(
                description = "Short summary of products, items, or purpose"
            ),
            "subType" to Schema.string(
                description = "Sub-type matching targetKind: SHOPPING/MONTHLY/OTHER for BUDGET; CASH_SALE/CASH_BUY/DUE for SHOP; CASH_IN/CASH_OUT/DUE_GIVEN/PAYMENT_RECEIVED for BOOK_ENTRY; LENT/BORROWED for LOAN; BANK/DPS_FDR/GOLD/MFS/CASH/INVESTMENT/OTHER for SAVINGS"
            ),
            "institution" to Schema.string(
                description = "Bank, MFS provider, or jeweler name if visible, else empty string"
            ),
            "goldQuantity" to Schema.double(
                description = "Gold weight number if gold memo/receipt, else 0"
            ),
            "goldUnit" to Schema.enumeration(
                values = listOf("NONE", "VORI", "ANA", "GRAM"),
                description = "Gold weight unit if gold savings, else NONE"
            ),
            "dueDaysFromNow" to Schema.integer(
                description = "Days until due date if mentioned, else 7"
            ),
            "detectedLanguage" to Schema.string(
                description = "Language detected on image such as Bangla, English, or Bangla & English"
            ),
            "detectedSummary" to Schema.string(
                description = "Concise 1-line summary of the scanned document"
            ),
            "note" to Schema.string(
                description = "Additional note such as date, invoice/receipt number, or remarks"
            ),
            "items" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "name" to Schema.string(description = "Item name in original Bangla or English"),
                        "quantity" to Schema.string(description = "Quantity/weight such as 2 kg, 5 pcs, ১ কেজি, or empty"),
                        "price" to Schema.double(description = "Line price in detected currency (0 if missing)"),
                        "category" to Schema.string(description = "Item category such as Grocery, Food, Bills")
                    ),
                    optionalProperties = listOf("quantity", "category")
                ),
                description = "Line items from receipts, shopping lists, handwritten bazar notes, or ledgers"
            )
        ),
        optionalProperties = listOf(
            "phone",
            "itemSummary",
            "subType",
            "institution",
            "goldQuantity",
            "goldUnit",
            "dueDaysFromNow",
            "detectedSummary",
            "note",
            "items"
        )
    )

    private val model by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = scanSchema
                temperature = 0.15f
            }
        )
    }

    suspend fun decodeBitmapForScan(
        context: Context,
        uri: Uri,
        maxDimPx: Int = 1400
    ): Bitmap = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                val source = ImageDecoder.createSource(resolver, uri)
                return@withContext ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val w = info.size.width
                    val h = info.size.height
                    val largest = max(w, h)
                    if (largest > maxDimPx && w > 0 && h > 0) {
                        val scale = maxDimPx.toFloat() / largest.toFloat()
                        decoder.setTargetSize(
                            (w * scale).toInt().coerceAtLeast(1),
                            (h * scale).toInt().coerceAtLeast(1)
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "ImageDecoder path failed, falling back to BitmapFactory", e)
            }
        }

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        val opened = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
            true
        } ?: false
        if (!opened) {
            throw IOException("Unable to open selected image.")
        }

        val srcWidth = bounds.outWidth
        val srcHeight = bounds.outHeight
        if (srcWidth <= 0 || srcHeight <= 0) {
            throw IOException("Selected file is not a readable image.")
        }

        var inSampleSize = 1
        while ((srcWidth / inSampleSize) > maxDimPx * 2 || (srcHeight / inSampleSize) > maxDimPx * 2) {
            inSampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            this.inSampleSize = inSampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: throw IOException("Failed to decode image.")

        val rotationDeg = try {
            resolver.openInputStream(uri)?.use { exifStream ->
                when (ExifInterface(exifStream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
        } catch (_: Exception) {
            0f
        }

        val rotated = if (rotationDeg != 0f) {
            val matrix = Matrix().apply { postRotate(rotationDeg) }
            val result = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
            if (result != decoded) decoded.recycle()
            result
        } else {
            decoded
        }

        val largest = max(rotated.width, rotated.height)
        if (largest <= maxDimPx) {
            rotated
        } else {
            val scale = maxDimPx.toFloat() / largest.toFloat()
            val targetW = (rotated.width * scale).toInt().coerceAtLeast(1)
            val targetH = (rotated.height * scale).toInt().coerceAtLeast(1)
            val scaled = Bitmap.createScaledBitmap(rotated, targetW, targetH, true)
            if (scaled != rotated) rotated.recycle()
            scaled
        }
    }

    suspend fun analyzeImage(
        bitmap: Bitmap,
        activeCurrency: CurrencyCode,
        language: AppLanguage,
        categories: List<CategoryItem>,
        targetHint: ScannedTargetKind? = null,
        defaultBookId: String = ""
    ): Result<ScannedEntryDraft> = withContext(Dispatchers.IO) {
        try {
            val categoryNames = categories.map { it.name }.distinct().take(20).joinToString(", ")
            val hintText = if (targetHint != null) {
                "User opened the scanner from the '${targetHint.name}' section, so prefer '${targetHint.name}' if the image matches it or is ambiguous."
            } else {
                "Choose the most accurate targetKind among EXPENSE, INCOME, BUDGET, SHOP, BOOK_ENTRY, LOAN, SAVINGS."
            }
            val prompt = buildString {
                appendLine("You are an expert bilingual Bangla (বাংলা) and English financial document scanner for the Amar Hishab app.")
                appendLine("Carefully read ALL printed or handwritten text in BOTH Bangla (including Bangla digits ০-৯ and words like টাকা, বাকি, জমা, খরচ, আয়, বাজার, ভরি, স্বর্ণ, বিকাশ, নগদ) and English.")
                appendLine("Document types you may see: store receipts, cash memos, handwritten bazar/shopping lists, Talikhata/shop due pages (বাকি খাতা), loan IOUs, salary slips, bKash/Nagad/bank SMS or app screenshots, gold jewelry memos, or DPS/FDR/bank statements.")
                appendLine(hintText)
                appendLine("User's active currency: ${activeCurrency.code}. User's preferred UI language: ${language.label}.")
                if (categoryNames.isNotBlank()) {
                    appendLine("Existing categories in user's app: $categoryNames.")
                }
                appendLine("Rules:")
                appendLine("- Convert all Bangla numerals (০১২৩৪৫৬৭৮৯) into standard numeric values for 'amount', 'price', 'goldQuantity', and 'dueDaysFromNow'.")
                appendLine("- Preserve natural item/person/title text cleanly in Bangla or English as written on the image.")
                appendLine("- If the image is a shopping/bazar list or multi-item receipt, extract every line item into 'items' with item name, quantity (if any), and price.")
                appendLine("- If the image mentions customer due / বাকি / baki / receivable / payable, classify as SHOP (subType=DUE), BOOK_ENTRY (subType=DUE_GIVEN), or LOAN (subType=LENT/BORROWED) as appropriate.")
                appendLine("- If the image mentions bank balance, DPS, FDR, Sanchaypatra, or Gold (ভরি/আনা/গ্রাম), classify as SAVINGS.")
            }

            val response = withTimeout(60_000L) {
                model.generateContent(
                    content {
                        image(bitmap)
                        text(prompt)
                    }
                )
            }
            val jsonText = response.text
                ?: return@withContext Result.failure(IllegalStateException("Gemini returned an empty response."))

            val draft = parseResponseJson(
                jsonText = jsonText,
                fallbackCurrency = activeCurrency,
                language = language,
                categories = categories,
                targetHint = targetHint,
                defaultBookId = defaultBookId
            )
            Result.success(draft)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Image analysis timed out after 60s", e)
            val msg = if (language == AppLanguage.BN) {
                "ছবি বিশ্লেষণে সময় বেশি লাগছে (৬০ সেকেন্ড শেষ)। অনুগ্রহ করে আবার চেষ্টা করুন।"
            } else {
                "Scanning timed out after 60 seconds. Please check connection and try again."
            }
            Result.failure(IllegalStateException(msg, e))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI image scan failed", e)
            Result.failure(e)
        }
    }

    fun parseResponseJson(
        jsonText: String,
        fallbackCurrency: CurrencyCode,
        language: AppLanguage,
        categories: List<CategoryItem>,
        targetHint: ScannedTargetKind? = null,
        defaultBookId: String = ""
    ): ScannedEntryDraft {
        val json = JSONObject(jsonText)
        val itemsList = mutableListOf<RawScannedItem>()
        val itemsArray = json.optJSONArray("items")
        if (itemsArray != null) {
            for (i in 0 until itemsArray.length()) {
                val obj = itemsArray.optJSONObject(i) ?: continue
                val name = obj.optString("name", "").trim()
                if (name.isBlank() && obj.optDouble("price", 0.0) <= 0.0) continue
                itemsList.add(
                    RawScannedItem(
                        name = name,
                        quantity = obj.optString("quantity", "").trim(),
                        price = obj.optDouble("price", 0.0).let { if (it.isNaN() || it < 0.0) 0.0 else it },
                        category = obj.optString("category", "Grocery").trim().ifBlank { "Grocery" }
                    )
                )
            }
        }

        return mapRawFieldsToDraft(
            rawTargetKind = json.optString("targetKind", ""),
            rawAmount = json.optDouble("amount", 0.0).let { if (it.isNaN() || it < 0.0) 0.0 else it },
            rawCurrencyCode = json.optString("currencyCode", fallbackCurrency.code),
            rawChannel = json.optString("channel", PaymentChannel.CASH.name),
            rawCategory = json.optString("category", ""),
            rawTitleOrPerson = json.optString("titleOrPerson", ""),
            rawPhone = json.optString("phone", ""),
            rawItemSummary = json.optString("itemSummary", ""),
            rawSubType = json.optString("subType", ""),
            rawInstitution = json.optString("institution", ""),
            rawGoldQty = json.optDouble("goldQuantity", 0.0).let { if (it.isNaN() || it < 0.0) 0.0 else it },
            rawGoldUnit = json.optString("goldUnit", GoldUnit.NONE.name),
            rawDueDays = json.optInt("dueDaysFromNow", 7),
            rawDetectedLanguage = json.optString("detectedLanguage", ""),
            rawDetectedSummary = json.optString("detectedSummary", ""),
            rawNote = json.optString("note", ""),
            rawItems = itemsList,
            fallbackCurrency = fallbackCurrency,
            language = language,
            categories = categories,
            targetHint = targetHint,
            defaultBookId = defaultBookId
        )
    }

    fun normalizeBanglaDigits(input: String): String =
        input.map { banglaDigits[it] ?: it }.joinToString("")

    fun mapRawFieldsToDraft(
        rawTargetKind: String,
        rawAmount: Double,
        rawCurrencyCode: String,
        rawChannel: String,
        rawCategory: String,
        rawTitleOrPerson: String,
        rawPhone: String,
        rawItemSummary: String,
        rawSubType: String,
        rawInstitution: String,
        rawGoldQty: Double,
        rawGoldUnit: String,
        rawDueDays: Int,
        rawDetectedLanguage: String,
        rawDetectedSummary: String,
        rawNote: String,
        rawItems: List<RawScannedItem>,
        fallbackCurrency: CurrencyCode,
        language: AppLanguage,
        categories: List<CategoryItem> = emptyList(),
        targetHint: ScannedTargetKind? = null,
        defaultBookId: String = ""
    ): ScannedEntryDraft {
        val detectedCurrency = enumSafe(rawCurrencyCode.trim().uppercase(), fallbackCurrency)
        val parsedTarget = enumSafe(
            rawTargetKind.trim().uppercase(),
            targetHint ?: ScannedTargetKind.EXPENSE
        )
        val channel = enumSafe(rawChannel.trim().uppercase(), PaymentChannel.CASH)
        val subUpper = rawSubType.trim().uppercase()

        val budgetRows = rawItems.map { item ->
            ScannedBudgetRow(
                name = item.name.ifBlank { if (language == AppLanguage.BN) "আইটেম" else "Item" }.take(60),
                quantity = item.quantity.take(30),
                approxPriceBdt = CurrencyFormatter.toBdt(item.price, detectedCurrency),
                category = item.category.ifBlank { "Grocery" }.take(30)
            )
        }

        val itemsSumBdt = budgetRows.sumOf { it.approxPriceBdt }
        val amountBdt = CurrencyFormatter.toBdt(rawAmount.coerceAtLeast(0.0), detectedCurrency).let {
            if (it > 0.0) it else itemsSumBdt
        }

        val txTypeForCat = if (parsedTarget == ScannedTargetKind.INCOME) TxType.INCOME else TxType.EXPENSE
        val matchedCategory = categories
            .firstOrNull { it.txTypeEnum() == txTypeForCat && it.name.equals(rawCategory.trim(), ignoreCase = true) }
            ?.name
            ?: rawCategory.trim().ifBlank {
                categories.firstOrNull { it.txTypeEnum() == txTypeForCat }?.name
                    ?: if (language == AppLanguage.BN) {
                        if (parsedTarget == ScannedTargetKind.INCOME) "আয়" else "বাজার"
                    } else {
                        if (parsedTarget == ScannedTargetKind.INCOME) "Salary" else "General"
                    }
            }

        val budgetType = enumSafe(subUpper, if (budgetRows.size >= 2) BudgetType.SHOPPING else BudgetType.OTHER)
        val shopEntryType = enumSafe(subUpper, ShopEntryType.CASH_BUY)
        val bookEntryType = enumSafe(subUpper, BookEntryType.CASH_OUT)
        val loanDirection = enumSafe(subUpper, LoanDirection.LENT)
        val savingsCategory = enumSafe(subUpper, SavingsCategory.BANK)
        val goldUnit = enumSafe(rawGoldUnit.trim().uppercase(), GoldUnit.NONE)

        val cleanTitle = rawTitleOrPerson.trim().ifBlank {
            when (parsedTarget) {
                ScannedTargetKind.BUDGET -> if (language == AppLanguage.BN) "স্ক্যান করা বাজেট" else "Scanned Budget"
                ScannedTargetKind.SHOP -> if (language == AppLanguage.BN) "ক্রেতা / দোকান" else "Shop Entry"
                ScannedTargetKind.BOOK_ENTRY -> if (language == AppLanguage.BN) "বই এন্ট্রি" else "Book Entry"
                ScannedTargetKind.LOAN -> if (language == AppLanguage.BN) "ব্যক্তি" else "Contact"
                ScannedTargetKind.SAVINGS -> if (language == AppLanguage.BN) {
                    savingsCategory.labelBn
                } else {
                    savingsCategory.labelEn
                }
                else -> matchedCategory
            }
        }

        val cleanItemSummary = rawItemSummary.trim().ifBlank {
            budgetRows.take(5).joinToString(", ") { it.name }.take(80)
        }

        val cleanNote = buildString {
            if (rawNote.isNotBlank()) append(rawNote.trim())
            if (cleanItemSummary.isNotBlank() && !rawNote.contains(cleanItemSummary)) {
                if (isNotEmpty()) append(" • ")
                append(cleanItemSummary)
            }
        }.take(240)

        return ScannedEntryDraft(
            targetKind = parsedTarget,
            amountBdt = amountBdt,
            channel = channel,
            category = matchedCategory,
            titleOrPerson = cleanTitle.take(80),
            phone = rawPhone.trim().take(25),
            itemSummary = cleanItemSummary.take(120),
            budgetType = budgetType,
            budgetItems = budgetRows,
            shopEntryType = shopEntryType,
            bookId = defaultBookId,
            bookEntryType = bookEntryType,
            loanDirection = loanDirection,
            dueDaysFromNow = rawDueDays.coerceIn(1, 3650),
            savingsCategory = savingsCategory,
            institution = rawInstitution.trim().take(60),
            goldQuantity = rawGoldQty.coerceAtLeast(0.0),
            goldUnit = goldUnit,
            detectedLanguage = rawDetectedLanguage.trim().ifBlank { "EN / বাংলা" },
            detectedSummary = rawDetectedSummary.trim().ifBlank { cleanTitle },
            note = cleanNote
        )
    }
}
