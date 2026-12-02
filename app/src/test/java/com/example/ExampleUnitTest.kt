package com.example

import com.example.data.VoiceActionTarget
import com.example.data.VoiceCommandParser
import com.example.export.ExportManager
import com.example.model.AppLanguage
import com.example.model.BudgetItem
import com.example.model.BudgetPlan
import com.example.model.CurrencyCode
import com.example.model.PaymentChannel
import com.example.model.SavedItemPreset
import com.example.model.ShopEntryType
import com.example.model.TxType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.util.Locale
import java.util.zip.ZipInputStream

class ExampleUnitTest {
    @Test
    fun voiceParser_parsesBanglaExpenseWithMfs() {
        val result = VoiceCommandParser.parse(
            transcript = "৫০০ টাকা বাজার বিকাশে",
            activeCurrency = CurrencyCode.BDT,
            language = AppLanguage.BN
        )
        assertTrue(result.isSuccess)
        val action = result.getOrThrow() as VoiceActionTarget.TransactionAction
        assertEquals(TxType.EXPENSE, action.txType)
        assertEquals(PaymentChannel.MFS, action.channel)
        assertEquals(500.0, action.amountBdt, 0.01)
    }

    @Test
    fun voiceParser_parsesShoppingListWithOptionalQuantity() {
        val result = VoiceCommandParser.parse(
            transcript = "Shopping list rice 400, oil 2 liter 350",
            activeCurrency = CurrencyCode.BDT,
            language = AppLanguage.EN
        )
        assertTrue(result.isSuccess)
        val action = result.getOrThrow() as VoiceActionTarget.BudgetAction
        assertEquals(2, action.items.size)
        assertEquals("", action.items[0].quantity)
        assertEquals(400.0, action.items[0].approxPriceBdt, 0.01)
        assertEquals("2 liter", action.items[1].quantity)
        assertEquals(350.0, action.items[1].approxPriceBdt, 0.01)
    }

    @Test
    fun voiceParser_parsesShopDue() {
        val result = VoiceCommandParser.parse(
            transcript = "Shop due Rahim 1200",
            activeCurrency = CurrencyCode.BDT,
            language = AppLanguage.EN
        )
        assertTrue(result.isSuccess)
        val action = result.getOrThrow() as VoiceActionTarget.ShopAction
        assertEquals(ShopEntryType.DUE, action.entryType)
        assertEquals(1200.0, action.amountBdt, 0.01)
    }

    @Test
    fun budgetItem_defaultsQuantityToEmpty() {
        val item = BudgetItem(name = "Milk", approxPriceBdt = 90.0)
        assertEquals("", item.quantity)
    }

    @Test
    fun savedItemPreset_hasGroceryDefaultCategory() {
        val preset = SavedItemPreset(name = "Rice", lastPriceBdt = 400.0)
        assertEquals("Grocery", preset.defaultCategory)
        assertEquals(400.0, preset.lastPriceBdt, 0.01)
    }

    @Test
    fun exportManager_buildsValidXlsxWithStandardNamespacesAndUsNumbers() {
        val prevLocale = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("bn-BD"))
            val plan = BudgetPlan(
                title = "Weekly: [Bazar]/Test?",
                items = listOf(BudgetItem(name = "Rice", quantity = "5kg", approxPriceBdt = 450.5, category = "Grocery"))
            )
            val bytes = ExportManager.buildBudgetXlsx(plan, CurrencyCode.BDT)
            val entries = mutableMapOf<String, String>()
            ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    entries[entry.name] = zis.readBytes().toString(Charsets.UTF_8)
                    entry = zis.nextEntry
                }
            }
            assertTrue(entries.containsKey("[Content_Types].xml"))
            assertTrue(entries.containsKey("xl/workbook.xml"))
            assertTrue(entries.containsKey("xl/styles.xml"))
            assertTrue(entries.containsKey("xl/worksheets/sheet1.xml"))
            val workbookXml = entries.getValue("xl/workbook.xml")
            assertTrue(workbookXml.contains("http://schemas.openxmlformats.org/spreadsheetml/2006/main"))
            assertFalse(workbookXml.contains("["))
            val sheetXml = entries.getValue("xl/worksheets/sheet1.xml")
            assertTrue(sheetXml.contains("<v>450.50</v>"))
            assertFalse(sheetXml.contains("Category"))

            val monthlyPlan = BudgetPlan(
                title = "Monthly Plan",
                budgetType = com.example.model.BudgetType.MONTHLY.name,
                items = listOf(BudgetItem(name = "Rent", approxPriceBdt = 12000.0, category = "Bills"))
            )
            val monthlyBytes = ExportManager.buildBudgetXlsx(monthlyPlan, CurrencyCode.BDT)
            val monthlyEntries = mutableMapOf<String, String>()
            ZipInputStream(ByteArrayInputStream(monthlyBytes)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    monthlyEntries[entry.name] = zis.readBytes().toString(Charsets.UTF_8)
                    entry = zis.nextEntry
                }
            }
            assertTrue(monthlyEntries.getValue("xl/worksheets/sheet1.xml").contains("Category"))
        } finally {
            Locale.setDefault(prevLocale)
        }
    }
}
