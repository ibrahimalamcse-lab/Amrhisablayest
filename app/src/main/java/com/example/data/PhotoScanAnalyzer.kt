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
import com.example.firebase.isValidNonSentinelToken
import com.example.firebase.verifyAppCheckToken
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
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import com.google.firebase.appcheck.FirebaseAppCheck
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.tasks.await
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

    data class PhotoScanOutcome(
        val draft: ScannedEntryDraft,
        val ocrResult: LensOcrResult = LensOcrResult(),
        val aiWarning: String? = null
    )

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = scanSchema
                temperature = 0.15f
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            }
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = scanSchema
                temperature = 0.15f
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
        )
    }

    private suspend fun collectStreamedResponse(
        model: GenerativeModel,
        bitmap: Bitmap,
        prompt: String,
        timeoutMs: Long
    ): String = withTimeout(timeoutMs) {
        val sb = StringBuilder()
        model.generateContentStream(
            content {
                image(bitmap)
                text(prompt)
            }
        ).collect { chunk ->
            chunk.text?.let { sb.append(it) }
        }
        sb.toString().trim()
    }

    private fun isTransientAiFailure(e: Throwable): Boolean {
        if (e is TimeoutCancellationException ||
            e is RequestTimeoutException ||
            e is QuotaExceededException
        ) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty()
            return listOf("429", "503", "504", "RESOURCE_EXHAUSTED", "UNAVAILABLE", "DEADLINE_EXCEEDED")
                .any { msg.contains(it, ignoreCase = true) }
        }
        return false
    }

    private fun isAppCheckOrAuthError(e: Throwable): Boolean {
        val msg = e.localizedMessage.orEmpty()
        return msg.contains("App Check", ignoreCase = true) ||
            msg.contains("attestation", ignoreCase = true) ||
            msg.contains("401") ||
            msg.contains("403")
    }

    private fun ensureSoftwareArgb8888(src: Bitmap, recycleSource: Boolean = false): Bitmap {
        if (!src.isRecycled && src.config == Bitmap.Config.ARGB_8888) return src
        val converted = src.copy(Bitmap.Config.ARGB_8888, false)
        if (converted != null) {
            if (recycleSource && converted != src) src.recycle()
            return converted
        }
        return src
    }

    fun computeDocumentCropBoundsFromLuminance(
        luma: IntArray,
        width: Int,
        height: Int
    ): IntArray? {
        if (width < 16 || height < 16 || luma.size < width * height) return null

        val borderMarginX = (width * 0.04f).toInt().coerceIn(1, 6)
        val borderMarginY = (height * 0.04f).toInt().coerceIn(1, 6)
        var borderSum = 0L
        var borderCount = 0
        for (y in 0 until height) {
            for (x in 0 until width) {
                if (x < borderMarginX || x >= width - borderMarginX ||
                    y < borderMarginY || y >= height - borderMarginY
                ) {
                    borderSum += luma[y * width + x]
                    borderCount++
                }
            }
        }
        val bgLum = if (borderCount > 0) (borderSum / borderCount).toInt() else 128

        val rowHits = IntArray(height)
        val colHits = IntArray(width)
        for (y in 0 until height - 1) {
            val rowOffset = y * width
            val nextRowOffset = (y + 1) * width
            for (x in 0 until width - 1) {
                val cur = luma[rowOffset + x]
                val diffBg = kotlin.math.abs(cur - bgLum)
                val edge = kotlin.math.abs(cur - luma[rowOffset + x + 1]) +
                    kotlin.math.abs(cur - luma[nextRowOffset + x])
                if (diffBg > 24 || edge > 28) {
                    rowHits[y]++
                    colHits[x]++
                }
            }
        }

        val minRowHits = (width * 0.06f).toInt().coerceAtLeast(2)
        val minColHits = (height * 0.06f).toInt().coerceAtLeast(2)

        var top = -1
        var bottom = -1
        for (y in 0 until height) {
            if (rowHits[y] >= minRowHits) {
                if (top == -1) top = y
                bottom = y
            }
        }

        var left = -1
        var right = -1
        for (x in 0 until width) {
            if (colHits[x] >= minColHits) {
                if (left == -1) left = x
                right = x
            }
        }

        if (left < 0 || top < 0 || right <= left || bottom <= top) return null

        val padX = (width * 0.04f).toInt().coerceAtLeast(2)
        val padY = (height * 0.04f).toInt().coerceAtLeast(2)
        val cropLeft = (left - padX).coerceAtLeast(0)
        val cropTop = (top - padY).coerceAtLeast(0)
        val cropRight = (right + 1 + padX).coerceAtMost(width)
        val cropBottom = (bottom + 1 + padY).coerceAtMost(height)

        val cropW = cropRight - cropLeft
        val cropH = cropBottom - cropTop
        if (cropW < width * 0.35f || cropH < height * 0.35f) return null
        if (cropW.toLong() * cropH.toLong() >= width.toLong() * height.toLong() * 0.90) return null

        return intArrayOf(cropLeft, cropTop, cropRight, cropBottom)
    }

    fun autoCropDocument(bitmap: Bitmap): Bitmap {
        if (bitmap.isRecycled || bitmap.width < 64 || bitmap.height < 64) return bitmap
        return runCatching {
            val maxSampleDim = 160
            val largest = max(bitmap.width, bitmap.height)
            val scale = maxSampleDim.toFloat() / largest.toFloat()
            val sw = (bitmap.width * scale).toInt().coerceAtLeast(16)
            val sh = (bitmap.height * scale).toInt().coerceAtLeast(16)
            val sampled = Bitmap.createScaledBitmap(bitmap, sw, sh, true)
            val pixels = IntArray(sw * sh)
            sampled.getPixels(pixels, 0, sw, 0, 0, sw, sh)
            if (sampled != bitmap) sampled.recycle()

            val luma = IntArray(pixels.size) { idx ->
                val c = pixels[idx]
                val r = (c shr 16) and 0xFF
                val g = (c shr 8) and 0xFF
                val b = c and 0xFF
                (r * 77 + g * 150 + b * 29) shr 8
            }
            val bounds = computeDocumentCropBoundsFromLuminance(luma, sw, sh) ?: return bitmap
            val scaleX = bitmap.width.toFloat() / sw.toFloat()
            val scaleY = bitmap.height.toFloat() / sh.toFloat()
            val cx = (bounds[0] * scaleX).toInt().coerceIn(0, bitmap.width - 1)
            val cy = (bounds[1] * scaleY).toInt().coerceIn(0, bitmap.height - 1)
            val cw = ((bounds[2] - bounds[0]) * scaleX).toInt().coerceIn(1, bitmap.width - cx)
            val ch = ((bounds[3] - bounds[1]) * scaleY).toInt().coerceIn(1, bitmap.height - cy)
            Bitmap.createBitmap(bitmap, cx, cy, cw, ch)
        }.getOrElse { bitmap }
    }

    suspend fun decodeBitmapForScan(
        context: Context,
        uri: Uri,
        maxDimPx: Int = 1280,
        autoCropDocument: Boolean = false
    ): Bitmap = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                val source = ImageDecoder.createSource(resolver, uri)
                val decoded = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    decoder.isMutableRequired = false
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
                if (decoded.width > 0 && decoded.height > 0) {
                    val prepared = ensureSoftwareArgb8888(decoded, recycleSource = true)
                    return@withContext if (autoCropDocument) autoCropDocument(prepared) else prepared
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
            throw IOException("Selected file is empty or not a readable image.")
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
        val finalBitmap = if (largest <= maxDimPx) {
            rotated
        } else {
            val scale = maxDimPx.toFloat() / largest.toFloat()
            val targetW = (rotated.width * scale).toInt().coerceAtLeast(1)
            val targetH = (rotated.height * scale).toInt().coerceAtLeast(1)
            val scaled = Bitmap.createScaledBitmap(rotated, targetW, targetH, true)
            if (scaled != rotated) rotated.recycle()
            scaled
        }
        val normalized = ensureSoftwareArgb8888(finalBitmap)
        if (autoCropDocument) autoCropDocument(normalized) else normalized
    }

    suspend fun analyzeImage(
        bitmap: Bitmap,
        activeCurrency: CurrencyCode,
        language: AppLanguage,
        categories: List<CategoryItem>,
        targetHint: ScannedTargetKind? = null,
        defaultBookId: String = "",
        context: Context? = null
    ): Result<ScannedEntryDraft> =
        analyzeImageWithLens(
            bitmap = bitmap,
            activeCurrency = activeCurrency,
            language = language,
            categories = categories,
            targetHint = targetHint,
            defaultBookId = defaultBookId,
            context = context
        ).map { it.draft }

    suspend fun analyzeImageWithLens(
        bitmap: Bitmap,
        activeCurrency: CurrencyCode,
        language: AppLanguage,
        categories: List<CategoryItem>,
        targetHint: ScannedTargetKind? = null,
        defaultBookId: String = "",
        context: Context? = null
    ): Result<PhotoScanOutcome> = withContext(Dispatchers.IO) {
        val safeBitmap = ensureSoftwareArgb8888(bitmap)
        val ocrResult = LensOcrEngine.recognizeBitmap(safeBitmap)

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
                if (ocrResult.fullText.isNotBlank()) {
                    appendLine("Auxiliary on-device OCR text detected (verify visually against the image, especially for Bangla script):")
                    appendLine(ocrResult.fullText.take(1500))
                }
                appendLine("Rules:")
                appendLine("- Convert all Bangla numerals (০১২৩৪৫৬৭৮৯) into standard numeric values for 'amount', 'price', 'goldQuantity', and 'dueDaysFromNow'.")
                appendLine("- Preserve natural item/person/title text cleanly in Bangla or English as written on the image.")
                appendLine("- If the image is a shopping/bazar list or multi-item receipt, extract every line item into 'items' with item name, quantity (if any), and price.")
                appendLine("- If the image mentions customer due / বাকি / baki / receivable / payable, classify as SHOP (subType=DUE), BOOK_ENTRY (subType=DUE_GIVEN), or LOAN (subType=LENT/BORROWED) as appropriate.")
                appendLine("- If the image mentions bank balance, DPS, FDR, Sanchaypatra, or Gold (ভরি/আনা/গ্রাম), classify as SAVINGS.")
            }

            // Pre-acquire and validate a genuine App Check token before Firebase AI runs
            verifyAppCheckToken(context).getOrThrow()

            suspend fun runWithAppCheckRetry(model: GenerativeModel, timeoutMs: Long): String {
                return try {
                    collectStreamedResponse(model, safeBitmap, prompt, timeoutMs)
                } catch (firstErr: Exception) {
                    if (firstErr is CancellationException && firstErr !is TimeoutCancellationException) throw firstErr
                    if (!isAppCheckOrAuthError(firstErr)) throw firstErr

                    Log.w(TAG, "App Check error on AI scan (${firstErr.localizedMessage}); refreshing token once")
                    val refreshed = withTimeout(15_000L) {
                        FirebaseAppCheck.getInstance().getAppCheckToken(true).await()
                    }
                    if (!isValidNonSentinelToken(refreshed.token)) {
                        throw firstErr
                    }
                    collectStreamedResponse(model, safeBitmap, prompt, timeoutMs)
                }
            }

            val jsonText = try {
                runWithAppCheckRetry(primaryModel, 25_000L)
            } catch (primaryErr: Exception) {
                if (primaryErr is CancellationException && primaryErr !is TimeoutCancellationException) throw primaryErr
                if (!isTransientAiFailure(primaryErr)) throw primaryErr
                Log.w(TAG, "Primary model failed (${primaryErr.localizedMessage}); failing over to gemini-3.5-flash-lite")
                runWithAppCheckRetry(fallbackModel, 35_000L)
            }
            if (jsonText.isBlank()) {
                throw IllegalStateException("Gemini returned an empty response.")
            }

            val draft = parseResponseJson(
                jsonText = jsonText,
                fallbackCurrency = activeCurrency,
                language = language,
                categories = categories,
                targetHint = targetHint,
                defaultBookId = defaultBookId
            )
            Result.success(PhotoScanOutcome(draft = draft, ocrResult = ocrResult, aiWarning = null))
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException) {
                Log.e(TAG, "Image analysis timed out", e)
                val msg = formatAiFailureMessage(
                    rawMsg = e.localizedMessage ?: "Timed out after 60 seconds",
                    hasOcrFallback = ocrResult.fullText.isNotBlank(),
                    language = language
                )
                return@withContext fallbackOrFailure(msg, ocrResult, activeCurrency, language, categories, targetHint, defaultBookId, e)
            }
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI image scan failed", e)
            val rawMsg = e.localizedMessage ?: e.javaClass.simpleName
            val readable = formatAiFailureMessage(
                rawMsg = rawMsg,
                hasOcrFallback = ocrResult.fullText.isNotBlank(),
                language = language
            )
            fallbackOrFailure(readable, ocrResult, activeCurrency, language, categories, targetHint, defaultBookId, e)
        }
    }

    internal fun formatAiFailureMessage(
        rawMsg: String,
        hasOcrFallback: Boolean,
        language: AppLanguage
    ): String {
        val cleanRaw = rawMsg.trim().ifBlank { "Unknown error" }
        val isAppCheckIssue = cleanRaw.contains("403") ||
            cleanRaw.contains("App Check", ignoreCase = true) ||
            cleanRaw.contains("attestation", ignoreCase = true) ||
            cleanRaw.contains("reCAPTCHA", ignoreCase = true)

        return if (hasOcrFallback) {
            if (language == AppLanguage.BN) {
                if (isAppCheckIssue) {
                    "ক্লাউড AI অনুমোদন পাওয়া যায়নি ($cleanRaw) — অন-ডিভাইস Lens OCR ব্যবহার করা হয়েছে।"
                } else {
                    "ক্লাউড AI ত্রুটি ($cleanRaw) — অন-ডিভাইস Lens OCR ব্যবহার করা হয়েছে।"
                }
            } else {
                "Cloud AI unavailable ($cleanRaw). Showing On-Device Lens OCR results."
            }
        } else {
            if (language == AppLanguage.BN) {
                if (isAppCheckIssue) {
                    "ক্লাউড AI অনুমোদন পাওয়া যায়নি ($cleanRaw)। ইন্টারনেট সংযোগ ও Google Play Services পরীক্ষা করে আবার চেষ্টা করুন।"
                } else {
                    "ক্লাউড AI ত্রুটি: $cleanRaw। পরিষ্কার ছবি দিয়ে আবার চেষ্টা করুন।"
                }
            } else {
                if (isAppCheckIssue) {
                    "Cloud AI unavailable ($cleanRaw). Please verify your internet connection & Google Play Services, then tap Rescan."
                } else {
                    "Cloud AI unavailable: $cleanRaw"
                }
            }
        }
    }

    private fun fallbackOrFailure(
        aiErrorMessage: String,
        ocrResult: LensOcrResult,
        activeCurrency: CurrencyCode,
        language: AppLanguage,
        categories: List<CategoryItem>,
        targetHint: ScannedTargetKind?,
        defaultBookId: String,
        cause: Exception
    ): Result<PhotoScanOutcome> {
        if (ocrResult.fullText.isNotBlank()) {
            val ocrDraft = LensOcrEngine.buildSmartDraftFromOcr(
                ocr = ocrResult,
                fallbackCurrency = activeCurrency,
                language = language,
                categories = categories,
                targetHint = targetHint,
                defaultBookId = defaultBookId
            )
            return Result.success(
                PhotoScanOutcome(
                    draft = ocrDraft,
                    ocrResult = ocrResult,
                    aiWarning = aiErrorMessage
                )
            )
        }
        return Result.failure(IllegalStateException(aiErrorMessage, cause))
    }

    fun parseResponseJson(
        jsonText: String,
        fallbackCurrency: CurrencyCode,
        language: AppLanguage,
        categories: List<CategoryItem>,
        targetHint: ScannedTargetKind? = null,
        defaultBookId: String = ""
    ): ScannedEntryDraft {
        val cleaned = jsonText.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val startIdx = cleaned.indexOf('{')
        val endIdx = cleaned.lastIndexOf('}')
        val normalizedJson = if (startIdx >= 0 && endIdx > startIdx) {
            cleaned.substring(startIdx, endIdx + 1)
        } else {
            cleaned
        }
        val json = JSONObject(normalizedJson)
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
