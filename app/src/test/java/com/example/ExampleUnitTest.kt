package com.example

import com.example.data.PhotoScanAnalyzer
import com.example.data.RawScannedItem
import com.example.data.ScannedTargetKind
import com.example.data.VoiceActionTarget
import com.example.data.VoiceCommandParser
import com.example.export.ExportManager
import com.example.model.AppLanguage
import com.example.model.BudgetItem
import com.example.model.BudgetPlan
import com.example.model.CurrencyCode
import com.example.model.GoldUnit
import com.example.model.PaymentChannel
import com.example.model.SavedItemPreset
import com.example.model.SavingsCategory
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

    @Test
    fun tagadaSender_normalizesPhoneNumbersForWhatsApp() {
        assertEquals("8801712345678", com.example.util.TagadaSender.normalizePhoneForWhatsApp("01712-345678"))
        assertEquals("8801812345678", com.example.util.TagadaSender.normalizePhoneForWhatsApp("+880 1812-345678"))
        assertEquals("15551234567", com.example.util.TagadaSender.normalizePhoneForWhatsApp("+1 (555) 123-4567"))
        assertEquals("", com.example.util.TagadaSender.normalizePhoneForWhatsApp("123"))
    }

    @Test
    fun voiceParser_parsesBookEntryInEnglishAndBangla() {
        val enResult = VoiceCommandParser.parse(
            transcript = "Book Rahim due 1200",
            activeCurrency = CurrencyCode.BDT,
            language = AppLanguage.EN
        )
        assertTrue(enResult.isSuccess)
        val enAction = enResult.getOrThrow() as VoiceActionTarget.BookEntryAction
        assertEquals(com.example.model.BookEntryType.DUE_GIVEN, enAction.entryType)
        assertEquals("Rahim", enAction.titleOrPerson)
        assertEquals(1200.0, enAction.amountBdt, 0.01)

        val bnResult = VoiceCommandParser.parse(
            transcript = "বই করিম আদায় ৫০০ বিকাশ",
            activeCurrency = CurrencyCode.BDT,
            language = AppLanguage.BN
        )
        assertTrue(bnResult.isSuccess)
        val bnAction = bnResult.getOrThrow() as VoiceActionTarget.BookEntryAction
        assertEquals(com.example.model.BookEntryType.PAYMENT_RECEIVED, bnAction.entryType)
        assertEquals(PaymentChannel.MFS, bnAction.channel)
        assertEquals(500.0, bnAction.amountBdt, 0.01)
    }

    @Test
    fun voiceParser_parsesGoldAndBankSavings() {
        val goldResult = VoiceCommandParser.parse(
            transcript = "2 vori gold 250000",
            activeCurrency = CurrencyCode.BDT,
            language = AppLanguage.EN
        )
        assertTrue(goldResult.isSuccess)
        val goldAction = goldResult.getOrThrow() as VoiceActionTarget.SavingsAction
        assertEquals(com.example.model.SavingsCategory.GOLD, goldAction.category)
        assertEquals(com.example.model.GoldUnit.VORI, goldAction.goldUnit)
        assertEquals(2.0, goldAction.goldQuantity, 0.01)
        assertEquals(250000.0, goldAction.balanceBdt, 0.01)

        val bnSavings = VoiceCommandParser.parse(
            transcript = "সঞ্চয় ব্যাংক ২০০০০",
            activeCurrency = CurrencyCode.BDT,
            language = AppLanguage.BN
        )
        assertTrue(bnSavings.isSuccess)
        val bankAction = bnSavings.getOrThrow() as VoiceActionTarget.SavingsAction
        assertEquals(com.example.model.SavingsCategory.BANK, bankAction.category)
        assertEquals(20000.0, bankAction.balanceBdt, 0.01)
    }

    @Test
    fun hisabAndSavingsModels_computeRemainingAndProgressAccurately() {
        val historyEntry = com.example.model.AccountHistoryEntry(
            id = "h1",
            deltaType = com.example.model.AccountDeltaType.DUE_ADDED.name,
            amountBdt = 500.0,
            channel = PaymentChannel.CASH.name,
            note = "Sugar + Oil",
            timeMillis = 1700000000000L
        )
        val shop = com.example.model.ShopEntry(
            id = "s1",
            entryType = ShopEntryType.DUE.name,
            customerName = "Karim",
            amountBdt = 1500.0,
            paidAmountBdt = 400.0,
            history = listOf(historyEntry)
        )
        assertEquals(1100.0, shop.remainingBdt(), 0.01)
        assertEquals(1, shop.history.size)

        val loan = com.example.model.LoanRecord(
            id = "l1",
            direction = com.example.model.LoanDirection.LENT.name,
            personName = "Nadia",
            amountBdt = 5000.0,
            paidAmountBdt = 2250.0
        )
        assertEquals(2750.0, loan.remainingBdt(), 0.01)

        val bookEntry = com.example.model.BookEntry(
            id = "be1",
            bookId = "b1",
            entryType = com.example.model.BookEntryType.DUE_GIVEN.name,
            titleOrPerson = "Salam",
            amountBdt = 2000.0,
            paidAmountBdt = 600.0,
            history = listOf(historyEntry)
        )
        assertEquals(1400.0, bookEntry.remainingDueBdt(), 0.01)

        val saving = com.example.model.SavingsAccount(
            id = "sv1",
            title = "Gold Necklace",
            category = com.example.model.SavingsCategory.GOLD.name,
            balanceBdt = 180000.0,
            targetBdt = 360000.0,
            goldQuantity = 1.5,
            goldUnit = com.example.model.GoldUnit.VORI.name
        )
        assertEquals(0.5f, saving.progressFraction(), 0.001f)
        assertEquals(1.5, saving.goldQuantity, 0.01)
    }

    @Test
    fun currencyFormatter_masksAmountsWhenHiddenForHomeOrScreenshots() {
        assertEquals("৳ •••••", com.example.util.CurrencyFormatter.maskAmount(CurrencyCode.BDT))
        assertEquals("$ •••••", com.example.util.CurrencyFormatter.maskAmount(CurrencyCode.USD))
        assertEquals(
            "৳ •••••",
            com.example.util.CurrencyFormatter.formatOrMask(2500.0, CurrencyCode.BDT, masked = true)
        )
        assertEquals(
            com.example.util.CurrencyFormatter.format(2500.0, CurrencyCode.BDT),
            com.example.util.CurrencyFormatter.formatOrMask(2500.0, CurrencyCode.BDT, masked = false)
        )
        assertFalse(
            com.example.util.CurrencyFormatter.formatOrMask(2500.0, CurrencyCode.BDT, masked = false).contains("•")
        )

        val defaultPrefs = com.example.model.UserPreferences()
        assertFalse(defaultPrefs.hideHomeAmounts)
        assertFalse(defaultPrefs.hideScreenshotAmounts)
        assertEquals(12f, defaultPrefs.homeBlurLevelDp, 0.01f)
    }

    @Test
    fun budgetPlan_tracksExactItemAmountsAndDuplicatesCleanly() {
        val rice = BudgetItem(name = "Rice", quantity = "5kg", approxPriceBdt = 400.0, actualPriceBdt = 425.0, purchased = true)
        val oil = BudgetItem(name = "Oil", quantity = "2L", approxPriceBdt = 350.0, actualPriceBdt = null, purchased = false)
        val freeMint = BudgetItem(name = "Mint", approxPriceBdt = 20.0, actualPriceBdt = 0.0, purchased = true)

        assertEquals(425.0, rice.effectivePriceBdt(), 0.01)
        assertEquals(350.0, oil.effectivePriceBdt(), 0.01)
        assertEquals(0.0, freeMint.effectivePriceBdt(), 0.01)

        val original = BudgetPlan(
            id = "b_orig",
            title = "Weekly Bazar",
            budgetType = com.example.model.BudgetType.SHOPPING.name,
            channel = PaymentChannel.MFS.name,
            settled = true,
            linkedTxId = "tx_123",
            items = listOf(rice, oil, freeMint),
            note = "Morning market"
        )
        assertEquals(770.0, original.totalApproxBdt(), 0.01)
        assertEquals(775.0, original.totalEffectiveBdt(), 0.01)
        assertEquals(425.0, original.purchasedSpentBdt(), 0.01)
        assertEquals(2, original.purchasedCount())

        val copy = original.duplicateForCopy("(Copy)")
        assertEquals("", copy.id)
        assertEquals("Weekly Bazar (Copy)", copy.title)
        assertFalse(copy.settled)
        assertEquals(null, copy.linkedTxId)
        assertEquals(3, copy.items.size)
        assertTrue(copy.items.none { it.purchased })
        assertTrue(copy.items.all { it.actualPriceBdt == null })
        assertEquals(770.0, copy.totalEffectiveBdt(), 0.01)

        val bytes = ExportManager.buildBudgetXlsx(original, CurrencyCode.BDT)
        val entries = mutableMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                entries[entry.name] = zis.readBytes().toString(Charsets.UTF_8)
                entry = zis.nextEntry
            }
        }
        val sheetXml = entries.getValue("xl/worksheets/sheet1.xml")
        assertTrue(sheetXml.contains("<v>425.00</v>"))
        assertTrue(sheetXml.contains("<v>775.00</v>"))
    }

    @Test
    fun photoScanAnalyzer_normalizesBanglaDigitsAndMapsBilingualReceipts() {
        assertEquals("1250.50", PhotoScanAnalyzer.normalizeBanglaDigits("১২৫০.৫০"))

        val budgetDraft = PhotoScanAnalyzer.mapRawFieldsToDraft(
            rawTargetKind = "BUDGET",
            rawAmount = 0.0,
            rawCurrencyCode = "BDT",
            rawChannel = "MFS",
            rawCategory = "Grocery",
            rawTitleOrPerson = "সাপ্তাহিক বাজার",
            rawPhone = "",
            rawItemSummary = "",
            rawSubType = "SHOPPING",
            rawInstitution = "",
            rawGoldQty = 0.0,
            rawGoldUnit = "NONE",
            rawDueDays = 7,
            rawDetectedLanguage = "Bangla",
            rawDetectedSummary = "বাজারের তালিকা",
            rawNote = "বিকাশে পেমেন্ট",
            rawItems = listOf(
                RawScannedItem("চাল", "৫ কেজি", 350.0, "Grocery"),
                RawScannedItem("সয়াবিন তেল", "২ লিটার", 340.0, "Grocery")
            ),
            fallbackCurrency = CurrencyCode.BDT,
            language = AppLanguage.BN
        )
        assertEquals(ScannedTargetKind.BUDGET, budgetDraft.targetKind)
        assertEquals(PaymentChannel.MFS, budgetDraft.channel)
        assertEquals(2, budgetDraft.budgetItems.size)
        assertEquals(690.0, budgetDraft.amountBdt, 0.01)

        val shopDraft = PhotoScanAnalyzer.mapRawFieldsToDraft(
            rawTargetKind = "SHOP",
            rawAmount = 10.0,
            rawCurrencyCode = "USD",
            rawChannel = "CASH",
            rawCategory = "Business",
            rawTitleOrPerson = "Karim Store",
            rawPhone = "01711000000",
            rawItemSummary = "Sugar & Rice",
            rawSubType = "DUE",
            rawInstitution = "",
            rawGoldQty = 0.0,
            rawGoldUnit = "NONE",
            rawDueDays = 5,
            rawDetectedLanguage = "English",
            rawDetectedSummary = "Shop due memo",
            rawNote = "Invoice #42",
            rawItems = emptyList(),
            fallbackCurrency = CurrencyCode.BDT,
            language = AppLanguage.EN
        )
        assertEquals(ScannedTargetKind.SHOP, shopDraft.targetKind)
        assertEquals(ShopEntryType.DUE, shopDraft.shopEntryType)
        assertEquals(5, shopDraft.dueDaysFromNow)
        assertEquals(com.example.util.CurrencyFormatter.toBdt(10.0, CurrencyCode.USD), shopDraft.amountBdt, 0.01)

        val goldDraft = PhotoScanAnalyzer.mapRawFieldsToDraft(
            rawTargetKind = "SAVINGS",
            rawAmount = 240000.0,
            rawCurrencyCode = "BDT",
            rawChannel = "BANK",
            rawCategory = "Gold",
            rawTitleOrPerson = "স্বর্ণের বালা",
            rawPhone = "",
            rawItemSummary = "",
            rawSubType = "GOLD",
            rawInstitution = "Apan Jewellers",
            rawGoldQty = 2.0,
            rawGoldUnit = "VORI",
            rawDueDays = 7,
            rawDetectedLanguage = "Bangla & English",
            rawDetectedSummary = "Gold receipt",
            rawNote = "22K",
            rawItems = emptyList(),
            fallbackCurrency = CurrencyCode.BDT,
            language = AppLanguage.BN
        )
        assertEquals(ScannedTargetKind.SAVINGS, goldDraft.targetKind)
        assertEquals(SavingsCategory.GOLD, goldDraft.savingsCategory)
        assertEquals(GoldUnit.VORI, goldDraft.goldUnit)
        assertEquals(2.0, goldDraft.goldQuantity, 0.01)
        assertEquals("Apan Jewellers", goldDraft.institution)
    }

    @Test
    fun lensOcrEngine_extractsReceiptAndMfsDraftFromRecognizedText() {
        val receiptOcr = com.example.data.LensOcrResult(
            fullText = "Shwapno Super Shop\nRice 5kg 420\nSoybean Oil 2L 360\nGrand Total Tk 780",
            lines = listOf(
                "Shwapno Super Shop",
                "Rice 5kg 420",
                "Soybean Oil 2L 360",
                "Grand Total Tk 780"
            )
        )
        val draft = com.example.data.LensOcrEngine.buildSmartDraftFromOcr(
            ocr = receiptOcr,
            fallbackCurrency = CurrencyCode.BDT,
            language = AppLanguage.EN,
            categories = emptyList()
        )
        assertEquals(780.0, draft.amountBdt, 0.01)
        assertEquals(ScannedTargetKind.BUDGET, draft.targetKind)
        assertEquals(2, draft.budgetItems.size)
        assertEquals("Shwapno Super Shop", draft.titleOrPerson)

        val bkashOcr = com.example.data.LensOcrResult(
            fullText = "bKash Payment\nPaid Tk 1,250 to Lazz Pharma\n01712345678",
            lines = listOf("bKash Payment", "Paid Tk 1,250 to Lazz Pharma", "01712345678")
        )
        val bkashDraft = com.example.data.LensOcrEngine.buildSmartDraftFromOcr(
            ocr = bkashOcr,
            fallbackCurrency = CurrencyCode.BDT,
            language = AppLanguage.EN,
            categories = emptyList()
        )
        assertEquals(1250.0, bkashDraft.amountBdt, 0.01)
        assertEquals(PaymentChannel.MFS, bkashDraft.channel)
        assertEquals("01712345678", bkashDraft.phone)
    }

    @Test
    fun appCheckAndPhotoScanErrorFormatting_workAccurately() {
        assertFalse(com.example.firebase.isValidNonSentinelToken(null))
        assertFalse(com.example.firebase.isValidNonSentinelToken(""))
        assertFalse(com.example.firebase.isValidNonSentinelToken(com.example.firebase.APP_CHECK_ERROR_SENTINEL_TOKEN))
        assertTrue(com.example.firebase.isValidNonSentinelToken("valid.jwt.token"))

        val withOcr = PhotoScanAnalyzer.formatAiFailureMessage(
            rawMsg = "reCAPTCHA timeout",
            hasOcrFallback = true,
            language = AppLanguage.EN
        )
        assertTrue(withOcr.contains("Showing On-Device Lens OCR results."))

        val withoutOcr = PhotoScanAnalyzer.formatAiFailureMessage(
            rawMsg = "reCAPTCHA timeout",
            hasOcrFallback = false,
            language = AppLanguage.EN
        )
        assertFalse(withoutOcr.contains("Showing On-Device Lens OCR results."))
        assertTrue(withoutOcr.contains("reCAPTCHA timeout"))
    }

    @Test
    fun documentAutoCrop_trimsDarkBorderAroundReceipt() {
        val w = 80
        val h = 100
        val luma = IntArray(w * h) { 24 } // Dark desk background
        for (y in 20 until 80) {
            for (x in 16 until 64) {
                luma[y * w + x] = 235 // Bright paper receipt in center
            }
        }
        val bounds = PhotoScanAnalyzer.computeDocumentCropBoundsFromLuminance(luma, w, h)
        assertTrue(bounds != null)
        val b = bounds!!
        assertTrue(b[0] <= 16 && b[0] >= 10)
        assertTrue(b[1] <= 20 && b[1] >= 14)
        assertTrue(b[2] >= 64 && b[2] <= 70)
        assertTrue(b[3] >= 80 && b[3] <= 86)
    }

    @Test
    fun calculatorEvaluator_handlesPrecedenceParenthesesPercentAndBanglaDigits() {
        assertEquals(14.0, com.example.ui.CalculatorEvaluator.evaluate("2+3×4").getOrThrow(), 0.001)
        assertEquals(20.0, com.example.ui.CalculatorEvaluator.evaluate("(2+3)×4").getOrThrow(), 0.001)
        assertEquals(220.0, com.example.ui.CalculatorEvaluator.evaluate("200+10%").getOrThrow(), 0.001)
        assertEquals(150.0, com.example.ui.CalculatorEvaluator.evaluate("১২৫+২৫").getOrThrow(), 0.001)
        assertEquals("2.5", com.example.ui.CalculatorEvaluator.formatResult(10.0 / 4.0))
        assertTrue(com.example.ui.CalculatorEvaluator.evaluate("10÷0").isFailure)
    }

    @Test
    fun monthlyHomeCarryover_resetsIncomeAndExpenseWhileCarryingBalance() {
        val novCal = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.NOVEMBER, 15, 10, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val decCal = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.DECEMBER, 5, 12, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val txs = listOf(
            com.example.model.FinanceTransaction(
                id = "1",
                type = TxType.INCOME.name,
                amountBdt = 5000.0,
                channel = PaymentChannel.BANK.name,
                txTimeMillis = novCal.timeInMillis
            ),
            com.example.model.FinanceTransaction(
                id = "2",
                type = TxType.EXPENSE.name,
                amountBdt = 2000.0,
                channel = PaymentChannel.CASH.name,
                txTimeMillis = novCal.timeInMillis
            ),
            com.example.model.FinanceTransaction(
                id = "3",
                type = TxType.INCOME.name,
                amountBdt = 1000.0,
                channel = PaymentChannel.CASH.name,
                txTimeMillis = decCal.timeInMillis
            ),
            com.example.model.FinanceTransaction(
                id = "4",
                type = TxType.EXPENSE.name,
                amountBdt = 400.0,
                channel = PaymentChannel.MFS.name,
                txTimeMillis = decCal.timeInMillis
            )
        )
        val decSummary = com.example.viewmodel.computeMonthlyCarryoverMetrics(txs, decCal.timeInMillis)
        assertEquals(3000.0, decSummary.openingBalanceBdt, 0.01)
        assertEquals(1000.0, decSummary.incomeBdt, 0.01)
        assertEquals(400.0, decSummary.expenseBdt, 0.01)
        assertEquals(3600.0, decSummary.savingsBdt, 0.01)
        // Cumulative channel balances across months remain accurate
        assertEquals(5000.0, decSummary.channels.bankNetBdt, 0.01)
        assertEquals(-1000.0, decSummary.channels.cashNetBdt, 0.01)
        assertEquals(-400.0, decSummary.channels.mfsNetBdt, 0.01)

        // All-time report metrics still show combined totals
        val allTime = com.example.viewmodel.computeRawSummaryMetrics(txs)
        assertEquals(6000.0, allTime.incomeBdt, 0.01)
        assertEquals(2400.0, allTime.expenseBdt, 0.01)
        assertEquals(3600.0, allTime.savingsBdt, 0.01)
    }

    @Test
    fun budgetPlan_computesSpentAndRemainingAccuratelyWhenMarkedDone() {
        val plan = BudgetPlan(
            title = "Bazar",
            items = listOf(
                BudgetItem(name = "Rice", approxPriceBdt = 600.0, actualPriceBdt = 580.0, purchased = true),
                BudgetItem(name = "Oil", approxPriceBdt = 400.0, purchased = false)
            )
        )
        assertEquals(980.0, plan.totalEffectiveBdt(), 0.01)
        assertEquals(580.0, plan.purchasedSpentBdt(), 0.01)
        assertEquals(400.0, plan.remainingToSpendBdt(), 0.01)
    }

    @Test
    fun reportCalendar_aggregatesDailyIncomeAndExpenseForSelectedMonth() {
        val d1 = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.DECEMBER, 4, 9, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        val d2 = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.DECEMBER, 4, 18, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        val dOtherMonth = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.NOVEMBER, 4, 12, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis

        val txs = listOf(
            com.example.model.FinanceTransaction(id = "a", type = TxType.INCOME.name, amountBdt = 1500.0, txTimeMillis = d1),
            com.example.model.FinanceTransaction(id = "b", type = TxType.EXPENSE.name, amountBdt = 350.0, txTimeMillis = d2),
            com.example.model.FinanceTransaction(id = "c", type = TxType.EXPENSE.name, amountBdt = 999.0, txTimeMillis = dOtherMonth)
        )
        val map = com.example.ui.aggregateCalendarMonthDays(txs, 2026, java.util.Calendar.DECEMBER)
        assertEquals(1, map.size)
        val dec4 = map[4]!!
        assertEquals(1500.0, dec4.incomeBdt, 0.01)
        assertEquals(350.0, dec4.expenseBdt, 0.01)
        assertEquals(2, dec4.transactions.size)

        assertEquals("৳0", com.example.ui.formatCalendarCompactAmount(0.0, CurrencyCode.BDT))
        assertEquals("৳350", com.example.ui.formatCalendarCompactAmount(350.0, CurrencyCode.BDT))
        assertEquals("৳1.5k", com.example.ui.formatCalendarCompactAmount(1500.0, CurrencyCode.BDT))
        assertEquals("৳125k", com.example.ui.formatCalendarCompactAmount(125000.0, CurrencyCode.BDT))
        assertEquals("৳1.5M", com.example.ui.formatCalendarCompactAmount(1500000.0, CurrencyCode.BDT))
    }
}
