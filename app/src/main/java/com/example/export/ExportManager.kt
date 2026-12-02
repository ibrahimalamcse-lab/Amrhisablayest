package com.example.export

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.model.AccountBook
import com.example.model.AccountHistoryEntry
import com.example.model.BookEntry
import com.example.model.BudgetItem
import com.example.model.BudgetPlan
import com.example.model.CurrencyCode
import com.example.model.FinanceTransaction
import com.example.model.LoanRecord
import com.example.model.SavingsAccount
import com.example.model.ShopEntry
import com.example.util.CurrencyFormatter
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class BackupPayload(
    val transactions: List<FinanceTransaction>,
    val budgets: List<BudgetPlan>,
    val loans: List<LoanRecord>,
    val shopEntries: List<ShopEntry>,
    val books: List<AccountBook> = emptyList(),
    val bookEntries: List<BookEntry> = emptyList(),
    val savings: List<SavingsAccount> = emptyList()
)

data class SavedExportResult(
    val displayPath: String,
    val uri: Uri,
    val mimeType: String
)

object ExportManager {

    const val XLSX_MIME = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"

    private fun stripInvalidXmlChars(text: String): String = buildString(text.length) {
        for (ch in text) {
            val code = ch.code
            if (code == 0x9 || code == 0xA || code == 0xD || (code >= 0x20 && code <= 0xD7FF) || (code >= 0xE000 && code <= 0xFFFD)) {
                append(ch)
            }
        }
    }

    private fun xmlEscape(text: String): String =
        stripInvalidXmlChars(text)
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")

    private fun sanitizeSheetName(raw: String): String {
        val cleaned = stripInvalidXmlChars(raw)
            .replace(Regex("""[\\/?*\[\]:']"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .take(31)
            .trim()
            .ifBlank { "Report" }
        return xmlEscape(cleaned)
    }

    private fun colName(colIndex: Int): String {
        var n = colIndex + 1
        val sb = StringBuilder()
        while (n > 0) {
            val rem = (n - 1) % 26
            sb.insert(0, ('A'.code + rem).toChar())
            n = (n - 1) / 26
        }
        return sb.toString()
    }

    /**
     * Builds a standards-compliant OOXML (.xlsx) workbook compatible with Microsoft Excel,
     * Google Sheets, LibreOffice, and Android spreadsheet viewers.
     */
    fun buildXlsxBytes(sheetTitle: String, rows: List<List<String>>): ByteArray {
        val baos = ByteArrayOutputStream()
        val safeTitle = sanitizeSheetName(sheetTitle)
        val maxCols = (rows.maxOfOrNull { it.size } ?: 1).coerceAtLeast(1)
        val maxRows = rows.size.coerceAtLeast(1)
        val dimensionRef = "A1:${colName(maxCols - 1)}$maxRows"

        val sheetXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
            append("""<dimension ref="$dimensionRef"/>""")
            append("""<sheetViews><sheetView workbookViewId="0"/></sheetViews>""")
            append("""<sheetFormatPr defaultRowHeight="18"/>""")
            append("<cols>")
            for (c in 0 until maxCols) {
                val maxLen = rows.maxOfOrNull { it.getOrNull(c)?.length ?: 0 } ?: 10
                val width = (maxLen + 5).coerceIn(12, 42)
                val colNum = c + 1
                append("""<col min="$colNum" max="$colNum" width="$width" customWidth="1"/>""")
            }
            append("</cols>")
            append("<sheetData>")
            rows.forEachIndexed { rIdx, row ->
                val rowNum = rIdx + 1
                append("""<row r="$rowNum">""")
                row.forEachIndexed { cIdx, cellVal ->
                    val ref = "${colName(cIdx)}$rowNum"
                    val styleAttr = if (rIdx == 0) """ s="1"""" else """ s="0""""
                    val trimmed = cellVal.trim()
                    val asNumber = if (rIdx > 0 && trimmed.isNotEmpty()) trimmed.toDoubleOrNull() else null
                    if (asNumber != null && !asNumber.isNaN() && !asNumber.isInfinite()) {
                        val numericStr = String.format(Locale.US, "%.2f", asNumber)
                        append("""<c r="$ref"$styleAttr t="n"><v>$numericStr</v></c>""")
                    } else {
                        append("""<c r="$ref"$styleAttr t="inlineStr"><is><t xml:space="preserve">${xmlEscape(cellVal)}</t></is></c>""")
                    }
                }
                append("</row>")
            }
            append("</sheetData></worksheet>")
        }

        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>"""

        val rootRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

        val workbook = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets><sheet name="$safeTitle" sheetId="1" r:id="rId1"/></sheets>
</workbook>"""

        val workbookRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""

        val stylesXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <fonts count="2">
    <font><sz val="11"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
  </fonts>
  <fills count="3">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FF145C46"/><bgColor indexed="64"/></patternFill></fill>
  </fills>
  <borders count="1">
    <border><left/><right/><top/><bottom/><diagonal/></border>
  </borders>
  <cellStyleXfs count="1">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0"/>
  </cellStyleXfs>
  <cellXfs count="2">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
    <xf numFmtId="0" fontId="1" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1"/>
  </cellXfs>
</styleSheet>"""

        ZipOutputStream(baos).use { zos ->
            fun addEntry(name: String, content: String) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            addEntry("[Content_Types].xml", contentTypes)
            addEntry("_rels/.rels", rootRels)
            addEntry("xl/workbook.xml", workbook)
            addEntry("xl/_rels/workbook.xml.rels", workbookRels)
            addEntry("xl/styles.xml", stylesXml)
            addEntry("xl/worksheets/sheet1.xml", sheetXml)
        }
        return baos.toByteArray()
    }

    /**
     * Renders a crisp high-resolution PNG summary / report / budget screenshot card.
     */
    fun buildReportScreenshotPng(
        title: String,
        subtitle: String,
        highlights: List<Pair<String, String>>,
        bodyLines: List<String>,
        darkTheme: Boolean = false
    ): ByteArray {
        val width = 1080
        val padding = 64
        val bgColor = if (darkTheme) Color.parseColor("#0D1B18") else Color.parseColor("#F5FAF7")
        val cardColor = if (darkTheme) Color.parseColor("#162A25") else Color.WHITE
        val accentColor = Color.parseColor("#0F6B54")
        val goldColor = Color.parseColor("#D4A017")
        val primaryText = if (darkTheme) Color.parseColor("#ECFDF5") else Color.parseColor("#0F241E")
        val secondaryText = if (darkTheme) Color.parseColor("#A7D7C5") else Color.parseColor("#4A635B")

        val bodyText = bodyLines.joinToString("\n")
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryText
            textSize = 30f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val bodyLayout = StaticLayout.Builder
            .obtain(bodyText, 0, bodyText.length, bodyPaint, width - padding * 2 - 48)
            .setLineSpacing(12f, 1.0f)
            .build()

        val highlightsRows = (highlights.size + 1) / 2
        val headerHeight = 250
        val highlightsHeight = highlightsRows * 165
        val totalHeight = (headerHeight + highlightsHeight + bodyLayout.height + 220).coerceIn(720, 4200)

        val bitmap = Bitmap.createBitmap(width, totalHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(bgColor)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = accentColor
        canvas.drawRoundRect(
            RectF(40f, 40f, width - 40f, 220f),
            36f, 36f, paint
        )

        paint.color = goldColor
        paint.textSize = 26f
        paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        canvas.drawText("AMAR HISHAB", 80f, 102f, paint)

        paint.color = Color.WHITE
        paint.textSize = 44f
        canvas.drawText(title.take(36), 80f, 158f, paint)

        paint.color = Color.parseColor("#D1FAE5")
        paint.textSize = 24f
        paint.typeface = Typeface.DEFAULT
        canvas.drawText(subtitle.take(60), 80f, 198f, paint)

        var y = 250f
        highlights.chunked(2).forEach { pair ->
            val cardW = (width - padding * 2 - 24) / 2f
            pair.forEachIndexed { idx, (label, value) ->
                val left = padding + idx * (cardW + 24f)
                paint.color = cardColor
                canvas.drawRoundRect(RectF(left, y, left + cardW, y + 140f), 28f, 28f, paint)
                paint.color = secondaryText
                paint.textSize = 24f
                paint.typeface = Typeface.DEFAULT
                canvas.drawText(label.take(24), left + 28f, y + 52f, paint)
                paint.color = primaryText
                paint.textSize = 36f
                paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                canvas.drawText(value.take(20), left + 28f, y + 106f, paint)
            }
            y += 165f
        }

        paint.color = cardColor
        canvas.drawRoundRect(
            RectF(40f, y + 10f, width - 40f, totalHeight - 70f),
            32f, 32f, paint
        )
        canvas.save()
        canvas.translate(padding + 24f, y + 48f)
        bodyLayout.draw(canvas)
        canvas.restore()

        paint.color = secondaryText
        paint.textSize = 22f
        paint.typeface = Typeface.DEFAULT
        canvas.drawText("Generated by Amar Hishab", 64f, totalHeight - 28f, paint)

        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        bitmap.recycle()
        return out.toByteArray()
    }

    fun saveToDownloads(
        context: Context,
        fileName: String,
        mimeType: String,
        bytes: ByteArray
    ): Result<String> = saveToDownloadsWithUri(context, fileName, mimeType, bytes).map { it.displayPath }

    fun saveToDownloadsWithUri(
        context: Context,
        fileName: String,
        mimeType: String,
        bytes: ByteArray
    ): Result<SavedExportResult> {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, mimeType)
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/AmarHishab")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("Could not create MediaStore entry")
                context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                    ?: throw IllegalStateException("Could not open output stream")
                val doneValues = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
                context.contentResolver.update(uri, doneValues, null, null)
                Result.success(SavedExportResult("Downloads/AmarHishab/$fileName", uri, mimeType))
            } else {
                val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "AmarHishab")
                if (!dir.exists()) dir.mkdirs()
                val file = File(dir, fileName)
                FileOutputStream(file).use { it.write(bytes) }
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                Result.success(SavedExportResult(file.absolutePath, uri, mimeType))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Writes an export file to cache and launches an ACTION_VIEW intent via FileProvider so
     * Excel / Google Sheets / WPS / any installed viewer can open it cleanly.
     */
    fun openGeneratedFile(
        context: Context,
        fileName: String,
        mimeType: String,
        bytes: ByteArray,
        chooserTitle: String = "Open File"
    ): Result<Unit> {
        return try {
            val dir = File(context.cacheDir, "exports")
            if (!dir.exists()) dir.mkdirs()
            val safeName = fileName.replace(Regex("""[^a-zA-Z0-9._-]"""), "_")
            val file = File(dir, safeName)
            FileOutputStream(file).use { it.write(bytes) }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            openUri(context, uri, mimeType, chooserTitle)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun openUri(
        context: Context,
        uri: Uri,
        mimeType: String,
        chooserTitle: String = "Open File"
    ): Result<Unit> {
        return try {
            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mimeType)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(viewIntent, chooserTitle).apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun shareFile(
        context: Context,
        fileName: String,
        mimeType: String,
        bytes: ByteArray,
        chooserTitle: String
    ) {
        val dir = File(context.cacheDir, "exports")
        if (!dir.exists()) dir.mkdirs()
        val safeName = fileName.replace(Regex("""[^a-zA-Z0-9._-]"""), "_")
        val file = File(dir, safeName)
        FileOutputStream(file).use { it.write(bytes) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }

    fun shareToGoogleDriveApp(
        context: Context,
        fileName: String,
        jsonContent: String
    ): Result<Boolean> {
        return try {
            val dir = File(context.cacheDir, "exports")
            if (!dir.exists()) dir.mkdirs()
            val file = File(dir, fileName)
            FileOutputStream(file).use { it.write(jsonContent.toByteArray(Charsets.UTF_8)) }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

            val driveIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, fileName)
                setPackage("com.google.android.apps.docs")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val canLaunchDrive = driveIntent.resolveActivity(context.packageManager) != null
            if (canLaunchDrive) {
                context.startActivity(driveIntent)
                Result.success(true)
            } else {
                val chooser = Intent(Intent.ACTION_SEND).apply {
                    type = "application/json"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, fileName)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(chooser, "Save Backup to Google Drive"))
                Result.success(false)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun buildBudgetXlsx(budget: BudgetPlan, currency: CurrencyCode): ByteArray {
        val includeCategory = budget.budgetTypeEnum() == com.example.model.BudgetType.MONTHLY
        val rows = mutableListOf<List<String>>()
        rows.add(listOf("Budget Title", "Type", "Channel", "Status", "Total (${currency.code})"))
        rows.add(
            listOf(
                budget.title,
                budget.budgetType,
                budget.channel,
                if (budget.settled) "Settled" else "Active",
                String.format(Locale.US, "%.2f", CurrencyFormatter.fromBdt(budget.totalEffectiveBdt(), currency))
            )
        )
        rows.add(if (includeCategory) listOf("", "", "", "", "", "") else listOf("", "", "", "", ""))
        if (includeCategory) {
            rows.add(listOf("Item / Product", "Quantity", "Category", "Approx Price (${currency.code})", "Actual Paid (${currency.code})", "Purchased"))
            budget.items.forEach { item ->
                rows.add(
                    listOf(
                        item.name,
                        item.quantity.ifBlank { "-" },
                        item.category,
                        String.format(Locale.US, "%.2f", CurrencyFormatter.fromBdt(item.approxPriceBdt, currency)),
                        item.actualPriceBdt?.let { String.format(Locale.US, "%.2f", CurrencyFormatter.fromBdt(it, currency)) } ?: "-",
                        if (item.purchased) "Yes" else "No"
                    )
                )
            }
        } else {
            rows.add(listOf("Item / Product", "Quantity", "Approx Price (${currency.code})", "Actual Paid (${currency.code})", "Purchased"))
            budget.items.forEach { item ->
                rows.add(
                    listOf(
                        item.name,
                        item.quantity.ifBlank { "-" },
                        String.format(Locale.US, "%.2f", CurrencyFormatter.fromBdt(item.approxPriceBdt, currency)),
                        item.actualPriceBdt?.let { String.format(Locale.US, "%.2f", CurrencyFormatter.fromBdt(it, currency)) } ?: "-",
                        if (item.purchased) "Yes" else "No"
                    )
                )
            }
        }
        return buildXlsxBytes(budget.title, rows)
    }

    fun buildTransactionsXlsx(
        title: String,
        transactions: List<FinanceTransaction>,
        currency: CurrencyCode
    ): ByteArray {
        val rows = mutableListOf<List<String>>()
        rows.add(listOf("Date", "Type", "Category", "Channel", "Amount (${currency.code})", "Note"))
        transactions.forEach { tx ->
            rows.add(
                listOf(
                    CurrencyFormatter.formatDateTime(tx.txTimeMillis, com.example.model.AppLanguage.EN),
                    tx.type,
                    tx.category,
                    tx.channel,
                    String.format(Locale.US, "%.2f", CurrencyFormatter.fromBdt(tx.amountBdt, currency)),
                    tx.note
                )
            )
        }
        return buildXlsxBytes(title, rows)
    }

    private fun historyToJsonArray(history: List<AccountHistoryEntry>): JSONArray {
        val arr = JSONArray()
        history.takeLast(200).forEach { h ->
            arr.put(JSONObject().apply {
                put("id", h.id)
                put("deltaType", h.deltaType)
                put("amountBdt", h.amountBdt)
                put("channel", h.channel)
                put("note", h.note)
                put("timeMillis", h.timeMillis)
            })
        }
        return arr
    }

    private fun parseHistoryJsonArray(arr: JSONArray?): List<AccountHistoryEntry> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            AccountHistoryEntry(
                id = o.optString("id", ""),
                deltaType = o.optString("deltaType", "INITIAL"),
                amountBdt = o.optDouble("amountBdt", 0.0),
                channel = o.optString("channel", "CASH"),
                note = o.optString("note", ""),
                timeMillis = o.optLong("timeMillis", System.currentTimeMillis())
            )
        }
    }

    fun exportBackupJson(
        transactions: List<FinanceTransaction>,
        budgets: List<BudgetPlan>,
        loans: List<LoanRecord>,
        shopEntries: List<ShopEntry>,
        books: List<AccountBook> = emptyList(),
        bookEntries: List<BookEntry> = emptyList(),
        savings: List<SavingsAccount> = emptyList()
    ): String {
        val root = JSONObject()
        root.put("version", 2)
        root.put("exportedAt", System.currentTimeMillis())

        val txArr = JSONArray()
        transactions.forEach { tx ->
            txArr.put(JSONObject().apply {
                put("type", tx.type)
                put("amountBdt", tx.amountBdt)
                put("category", tx.category)
                put("channel", tx.channel)
                put("accountLabel", tx.accountLabel ?: "")
                put("note", tx.note)
                put("txTimeMillis", tx.txTimeMillis)
            })
        }
        root.put("transactions", txArr)

        val budgetArr = JSONArray()
        budgets.forEach { b ->
            val itemsArr = JSONArray()
            b.items.forEach { item ->
                itemsArr.put(JSONObject().apply {
                    put("name", item.name)
                    put("quantity", item.quantity)
                    put("approxPriceBdt", item.approxPriceBdt)
                    if (item.actualPriceBdt != null) {
                        put("actualPriceBdt", item.actualPriceBdt)
                    }
                    put("category", item.category)
                    put("purchased", item.purchased)
                })
            }
            budgetArr.put(JSONObject().apply {
                put("title", b.title)
                put("budgetType", b.budgetType)
                put("channel", b.channel)
                put("settled", b.settled)
                put("note", b.note)
                put("items", itemsArr)
            })
        }
        root.put("budgets", budgetArr)

        val loanArr = JSONArray()
        loans.forEach { l ->
            loanArr.put(JSONObject().apply {
                put("direction", l.direction)
                put("personName", l.personName)
                put("personPhone", l.personPhone ?: "")
                put("amountBdt", l.amountBdt)
                put("paidAmountBdt", l.paidAmountBdt)
                put("channel", l.channel)
                put("settled", l.settled)
                put("dueTimeMillis", l.dueTimeMillis)
                put("reminderMinutesBefore", l.reminderMinutesBefore)
                put("reminderEnabled", l.reminderEnabled)
                put("note", l.note)
                put("history", historyToJsonArray(l.history))
            })
        }
        root.put("loans", loanArr)

        val shopArr = JSONArray()
        shopEntries.forEach { s ->
            shopArr.put(JSONObject().apply {
                put("entryType", s.entryType)
                put("customerName", s.customerName)
                put("customerPhone", s.customerPhone ?: "")
                put("itemSummary", s.itemSummary)
                put("amountBdt", s.amountBdt)
                put("paidAmountBdt", s.paidAmountBdt)
                put("channel", s.channel)
                put("settled", s.settled)
                put("dueTimeMillis", s.dueTimeMillis)
                put("reminderMinutesBefore", s.reminderMinutesBefore)
                put("reminderEnabled", s.reminderEnabled)
                put("note", s.note)
                put("history", historyToJsonArray(s.history))
            })
        }
        root.put("shopEntries", shopArr)

        val booksArr = JSONArray()
        books.forEach { bk ->
            booksArr.put(JSONObject().apply {
                put("id", bk.id)
                put("name", bk.name)
                put("bookType", bk.bookType)
                put("description", bk.description)
                put("archived", bk.archived)
                put("updatedMillis", bk.updatedMillis)
            })
        }
        root.put("books", booksArr)

        val bookEntriesArr = JSONArray()
        bookEntries.forEach { be ->
            bookEntriesArr.put(JSONObject().apply {
                put("id", be.id)
                put("bookId", be.bookId)
                put("entryType", be.entryType)
                put("titleOrPerson", be.titleOrPerson)
                put("phone", be.phone ?: "")
                put("amountBdt", be.amountBdt)
                put("paidAmountBdt", be.paidAmountBdt)
                put("settled", be.settled)
                put("channel", be.channel)
                put("note", be.note)
                put("entryTimeMillis", be.entryTimeMillis)
                put("history", historyToJsonArray(be.history))
            })
        }
        root.put("bookEntries", bookEntriesArr)

        val savingsArr = JSONArray()
        savings.forEach { sv ->
            savingsArr.put(JSONObject().apply {
                put("id", sv.id)
                put("title", sv.title)
                put("category", sv.category)
                put("institution", sv.institution)
                put("accountNumber", sv.accountNumber)
                put("balanceBdt", sv.balanceBdt)
                put("targetBdt", sv.targetBdt)
                put("goldQuantity", sv.goldQuantity)
                put("goldUnit", sv.goldUnit)
                put("interestRateNote", sv.interestRateNote)
                put("note", sv.note)
                put("updatedMillis", sv.updatedMillis)
                put("history", historyToJsonArray(sv.history))
            })
        }
        root.put("savings", savingsArr)

        return root.toString(2)
    }

    fun parseBackupJson(jsonString: String): Result<BackupPayload> {
        return try {
            val root = JSONObject(jsonString)
            val txs = mutableListOf<FinanceTransaction>()
            val txArr = root.optJSONArray("transactions") ?: JSONArray()
            for (i in 0 until txArr.length()) {
                val o = txArr.getJSONObject(i)
                txs.add(
                    FinanceTransaction(
                        type = o.optString("type", "EXPENSE"),
                        amountBdt = o.optDouble("amountBdt", 0.0),
                        category = o.optString("category", "General"),
                        channel = o.optString("channel", "CASH"),
                        accountLabel = o.optString("accountLabel").takeIf { it.isNotBlank() },
                        note = o.optString("note", ""),
                        txTimeMillis = o.optLong("txTimeMillis", System.currentTimeMillis())
                    )
                )
            }

            val budgets = mutableListOf<BudgetPlan>()
            val bArr = root.optJSONArray("budgets") ?: JSONArray()
            for (i in 0 until bArr.length()) {
                val o = bArr.getJSONObject(i)
                val items = mutableListOf<BudgetItem>()
                val iArr = o.optJSONArray("items") ?: JSONArray()
                for (j in 0 until iArr.length()) {
                    val io = iArr.getJSONObject(j)
                    val actualPrice = if (io.has("actualPriceBdt") && !io.isNull("actualPriceBdt")) {
                        io.optDouble("actualPriceBdt", 0.0).coerceAtLeast(0.0)
                    } else null
                    items.add(
                        BudgetItem(
                            name = io.optString("name", "Item"),
                            quantity = io.optString("quantity", ""),
                            approxPriceBdt = io.optDouble("approxPriceBdt", 0.0),
                            actualPriceBdt = actualPrice,
                            category = io.optString("category", "General"),
                            purchased = io.optBoolean("purchased", false)
                        )
                    )
                }
                budgets.add(
                    BudgetPlan(
                        title = o.optString("title", "Budget"),
                        budgetType = o.optString("budgetType", "SHOPPING"),
                        channel = o.optString("channel", "CASH"),
                        settled = o.optBoolean("settled", false),
                        note = o.optString("note", ""),
                        items = items
                    )
                )
            }

            val loans = mutableListOf<LoanRecord>()
            val lArr = root.optJSONArray("loans") ?: JSONArray()
            for (i in 0 until lArr.length()) {
                val o = lArr.getJSONObject(i)
                loans.add(
                    LoanRecord(
                        direction = o.optString("direction", "LENT"),
                        personName = o.optString("personName", "Contact"),
                        personPhone = o.optString("personPhone").takeIf { it.isNotBlank() },
                        amountBdt = o.optDouble("amountBdt", 0.0),
                        paidAmountBdt = o.optDouble("paidAmountBdt", 0.0),
                        channel = o.optString("channel", "CASH"),
                        settled = o.optBoolean("settled", false),
                        dueTimeMillis = o.optLong("dueTimeMillis", System.currentTimeMillis()),
                        reminderMinutesBefore = o.optLong("reminderMinutesBefore", 60L),
                        reminderEnabled = o.optBoolean("reminderEnabled", true),
                        note = o.optString("note", ""),
                        history = parseHistoryJsonArray(o.optJSONArray("history"))
                    )
                )
            }

            val shops = mutableListOf<ShopEntry>()
            val sArr = root.optJSONArray("shopEntries") ?: JSONArray()
            for (i in 0 until sArr.length()) {
                val o = sArr.getJSONObject(i)
                shops.add(
                    ShopEntry(
                        entryType = o.optString("entryType", "DUE"),
                        customerName = o.optString("customerName", "Customer"),
                        customerPhone = o.optString("customerPhone").takeIf { it.isNotBlank() },
                        itemSummary = o.optString("itemSummary", ""),
                        amountBdt = o.optDouble("amountBdt", 0.0),
                        paidAmountBdt = o.optDouble("paidAmountBdt", 0.0),
                        channel = o.optString("channel", "CASH"),
                        settled = o.optBoolean("settled", false),
                        dueTimeMillis = o.optLong("dueTimeMillis", System.currentTimeMillis()),
                        reminderMinutesBefore = o.optLong("reminderMinutesBefore", 60L),
                        reminderEnabled = o.optBoolean("reminderEnabled", true),
                        note = o.optString("note", ""),
                        history = parseHistoryJsonArray(o.optJSONArray("history"))
                    )
                )
            }

            val books = mutableListOf<AccountBook>()
            val bkArr = root.optJSONArray("books") ?: JSONArray()
            for (i in 0 until bkArr.length()) {
                val o = bkArr.getJSONObject(i)
                books.add(
                    AccountBook(
                        id = o.optString("id", ""),
                        name = o.optString("name", "My Book"),
                        bookType = o.optString("bookType", "BUSINESS"),
                        description = o.optString("description", ""),
                        archived = o.optBoolean("archived", false),
                        updatedMillis = o.optLong("updatedMillis", System.currentTimeMillis())
                    )
                )
            }

            val bookEntries = mutableListOf<BookEntry>()
            val beArr = root.optJSONArray("bookEntries") ?: JSONArray()
            for (i in 0 until beArr.length()) {
                val o = beArr.getJSONObject(i)
                bookEntries.add(
                    BookEntry(
                        id = o.optString("id", ""),
                        bookId = o.optString("bookId", ""),
                        entryType = o.optString("entryType", "CASH_IN"),
                        titleOrPerson = o.optString("titleOrPerson", "Entry"),
                        phone = o.optString("phone").takeIf { it.isNotBlank() },
                        amountBdt = o.optDouble("amountBdt", 0.0),
                        paidAmountBdt = o.optDouble("paidAmountBdt", 0.0),
                        settled = o.optBoolean("settled", false),
                        channel = o.optString("channel", "CASH"),
                        note = o.optString("note", ""),
                        entryTimeMillis = o.optLong("entryTimeMillis", System.currentTimeMillis()),
                        history = parseHistoryJsonArray(o.optJSONArray("history"))
                    )
                )
            }

            val savings = mutableListOf<SavingsAccount>()
            val svArr = root.optJSONArray("savings") ?: JSONArray()
            for (i in 0 until svArr.length()) {
                val o = svArr.getJSONObject(i)
                savings.add(
                    SavingsAccount(
                        id = o.optString("id", ""),
                        title = o.optString("title", "Savings"),
                        category = o.optString("category", "BANK"),
                        institution = o.optString("institution", ""),
                        accountNumber = o.optString("accountNumber", ""),
                        balanceBdt = o.optDouble("balanceBdt", 0.0),
                        targetBdt = o.optDouble("targetBdt", 0.0),
                        goldQuantity = o.optDouble("goldQuantity", 0.0),
                        goldUnit = o.optString("goldUnit", "NONE"),
                        interestRateNote = o.optString("interestRateNote", ""),
                        note = o.optString("note", ""),
                        updatedMillis = o.optLong("updatedMillis", System.currentTimeMillis()),
                        history = parseHistoryJsonArray(o.optJSONArray("history"))
                    )
                )
            }

            Result.success(BackupPayload(txs, budgets, loans, shops, books, bookEntries, savings))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
