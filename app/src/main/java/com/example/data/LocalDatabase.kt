package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.model.AccountBook
import com.example.model.AccountHistoryEntry
import com.example.model.BookEntry
import com.example.model.BudgetItem
import com.example.model.BudgetPlan
import com.example.model.CategoryItem
import com.example.model.FinanceTransaction
import com.example.model.LoanRecord
import com.example.model.PaymentChannel
import com.example.model.SavedItemPreset
import com.example.model.SavingsAccount
import com.example.model.ShopEntry
import com.example.model.TxType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey val id: String,
    val type: String,
    val amountBdt: Double,
    val category: String,
    val channel: String,
    val accountLabel: String?,
    val note: String,
    val txTimeMillis: Long,
    val linkedBudgetId: String?
)

@Entity(tableName = "budgets")
data class BudgetEntity(
    @PrimaryKey val id: String,
    val title: String,
    val budgetType: String,
    val channel: String,
    val settled: Boolean,
    val linkedTxId: String?,
    val itemsJson: String,
    val note: String,
    val updatedMillis: Long
)

@Entity(tableName = "loans")
data class LoanEntity(
    @PrimaryKey val id: String,
    val direction: String,
    val personName: String,
    val personPhone: String?,
    val amountBdt: Double,
    val paidAmountBdt: Double,
    val channel: String,
    val settled: Boolean,
    val dueTimeMillis: Long,
    val reminderMinutesBefore: Long,
    val reminderEnabled: Boolean,
    val note: String,
    val historyJson: String = "[]"
)

@Entity(tableName = "shop_entries")
data class ShopEntryEntity(
    @PrimaryKey val id: String,
    val entryType: String,
    val customerName: String,
    val customerPhone: String?,
    val itemSummary: String,
    val amountBdt: Double,
    val paidAmountBdt: Double,
    val channel: String,
    val settled: Boolean,
    val dueTimeMillis: Long,
    val reminderMinutesBefore: Long,
    val reminderEnabled: Boolean,
    val note: String,
    val historyJson: String = "[]"
)

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val txType: String
)

@Entity(tableName = "saved_items")
data class SavedItemEntity(
    @PrimaryKey val id: String,
    val name: String,
    val defaultCategory: String,
    val lastPriceBdt: Double
)

@Entity(tableName = "account_books")
data class AccountBookEntity(
    @PrimaryKey val id: String,
    val name: String,
    val bookType: String,
    val description: String,
    val archived: Boolean,
    val updatedMillis: Long
)

@Entity(tableName = "book_entries")
data class BookEntryEntity(
    @PrimaryKey val id: String,
    val bookId: String,
    val entryType: String,
    val titleOrPerson: String,
    val phone: String?,
    val amountBdt: Double,
    val paidAmountBdt: Double,
    val settled: Boolean,
    val channel: String,
    val note: String,
    val entryTimeMillis: Long,
    val historyJson: String
)

@Entity(tableName = "savings_accounts")
data class SavingsAccountEntity(
    @PrimaryKey val id: String,
    val title: String,
    val category: String,
    val institution: String,
    val accountNumber: String,
    val balanceBdt: Double,
    val targetBdt: Double,
    val goldQuantity: Double,
    val goldUnit: String,
    val interestRateNote: String,
    val note: String,
    val updatedMillis: Long,
    val historyJson: String
)

@Dao
interface FinanceDao {
    @Query("SELECT * FROM transactions ORDER BY txTimeMillis DESC")
    fun observeTransactions(): Flow<List<TransactionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTransaction(item: TransactionEntity)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteTransaction(id: String)

    @Query("SELECT * FROM budgets ORDER BY updatedMillis DESC")
    fun observeBudgets(): Flow<List<BudgetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBudget(item: BudgetEntity)

    @Query("DELETE FROM budgets WHERE id = :id")
    suspend fun deleteBudget(id: String)

    @Query("SELECT * FROM loans ORDER BY settled ASC, dueTimeMillis ASC")
    fun observeLoans(): Flow<List<LoanEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLoan(item: LoanEntity)

    @Query("DELETE FROM loans WHERE id = :id")
    suspend fun deleteLoan(id: String)

    @Query("SELECT * FROM shop_entries ORDER BY settled ASC, dueTimeMillis DESC")
    fun observeShopEntries(): Flow<List<ShopEntryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertShopEntry(item: ShopEntryEntity)

    @Query("DELETE FROM shop_entries WHERE id = :id")
    suspend fun deleteShopEntry(id: String)

    @Query("SELECT * FROM categories ORDER BY txType ASC, name ASC")
    fun observeCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun countCategories(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCategory(item: CategoryEntity)

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun deleteCategory(id: String)

    @Query("SELECT * FROM categories")
    suspend fun getAllCategoriesOnce(): List<CategoryEntity>

    @Query("SELECT * FROM saved_items ORDER BY name ASC")
    fun observeSavedItems(): Flow<List<SavedItemEntity>>

    @Query("SELECT * FROM saved_items")
    suspend fun getAllSavedItemsOnce(): List<SavedItemEntity>

    @Query("SELECT COUNT(*) FROM saved_items")
    suspend fun countSavedItems(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSavedItem(item: SavedItemEntity)

    @Query("DELETE FROM saved_items WHERE id = :id")
    suspend fun deleteSavedItem(id: String)

    @Query("SELECT * FROM account_books ORDER BY archived ASC, updatedMillis DESC")
    fun observeBooks(): Flow<List<AccountBookEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBook(item: AccountBookEntity)

    @Query("DELETE FROM account_books WHERE id = :id")
    suspend fun deleteBook(id: String)

    @Query("SELECT * FROM book_entries ORDER BY entryTimeMillis DESC")
    fun observeBookEntries(): Flow<List<BookEntryEntity>>

    @Query("SELECT * FROM book_entries WHERE bookId = :bookId")
    suspend fun getBookEntriesByBook(bookId: String): List<BookEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBookEntry(item: BookEntryEntity)

    @Query("DELETE FROM book_entries WHERE id = :id")
    suspend fun deleteBookEntry(id: String)

    @Query("DELETE FROM book_entries WHERE bookId = :bookId")
    suspend fun deleteBookEntriesForBook(bookId: String)

    @Query("SELECT * FROM savings_accounts ORDER BY updatedMillis DESC")
    fun observeSavings(): Flow<List<SavingsAccountEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSavings(item: SavingsAccountEntity)

    @Query("DELETE FROM savings_accounts WHERE id = :id")
    suspend fun deleteSavings(id: String)
}

@Database(
    entities = [
        TransactionEntity::class,
        BudgetEntity::class,
        LoanEntity::class,
        ShopEntryEntity::class,
        CategoryEntity::class,
        SavedItemEntity::class,
        AccountBookEntity::class,
        BookEntryEntity::class,
        SavingsAccountEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class AmarHishabDatabase : RoomDatabase() {
    abstract fun financeDao(): FinanceDao

    companion object {
        @Volatile
        private var INSTANCE: AmarHishabDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `saved_items` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `defaultCategory` TEXT NOT NULL,
                        `lastPriceBdt` REAL NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `loans` ADD COLUMN `historyJson` TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE `shop_entries` ADD COLUMN `historyJson` TEXT NOT NULL DEFAULT '[]'")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `account_books` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `bookType` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `archived` INTEGER NOT NULL,
                        `updatedMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `book_entries` (
                        `id` TEXT NOT NULL,
                        `bookId` TEXT NOT NULL,
                        `entryType` TEXT NOT NULL,
                        `titleOrPerson` TEXT NOT NULL,
                        `phone` TEXT,
                        `amountBdt` REAL NOT NULL,
                        `paidAmountBdt` REAL NOT NULL,
                        `settled` INTEGER NOT NULL,
                        `channel` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `entryTimeMillis` INTEGER NOT NULL,
                        `historyJson` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `savings_accounts` (
                        `id` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `institution` TEXT NOT NULL,
                        `accountNumber` TEXT NOT NULL,
                        `balanceBdt` REAL NOT NULL,
                        `targetBdt` REAL NOT NULL,
                        `goldQuantity` REAL NOT NULL,
                        `goldUnit` TEXT NOT NULL,
                        `interestRateNote` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `updatedMillis` INTEGER NOT NULL,
                        `historyJson` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): AmarHishabDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AmarHishabDatabase::class.java,
                    "amar_hishab_local.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

class LocalFinanceRepository(private val dao: FinanceDao) {

    suspend fun ensureDefaultCategories() {
        if (dao.countCategories() == 0) {
            val defaults = listOf(
                CategoryEntity("cat_food", "Food", TxType.EXPENSE.name),
                CategoryEntity("cat_grocery", "Grocery", TxType.EXPENSE.name),
                CategoryEntity("cat_transport", "Transport", TxType.EXPENSE.name),
                CategoryEntity("cat_bills", "Bills", TxType.EXPENSE.name),
                CategoryEntity("cat_shopping", "Shopping", TxType.EXPENSE.name),
                CategoryEntity("cat_health", "Health", TxType.EXPENSE.name),
                CategoryEntity("cat_rent", "Rent", TxType.EXPENSE.name),
                CategoryEntity("cat_salary", "Salary", TxType.INCOME.name),
                CategoryEntity("cat_business", "Business", TxType.INCOME.name),
                CategoryEntity("cat_freelance", "Freelance", TxType.INCOME.name),
                CategoryEntity("cat_gift", "Gift / Bonus", TxType.INCOME.name)
            )
            defaults.forEach { dao.upsertCategory(it) }
        }
        if (dao.countSavedItems() == 0) {
            val defaultItems = listOf(
                SavedItemEntity("item_rice", "Rice (চাল)", "Grocery", 400.0),
                SavedItemEntity("item_oil", "Cooking Oil (তেল)", "Grocery", 350.0),
                SavedItemEntity("item_lentils", "Lentils (ডাল)", "Grocery", 140.0),
                SavedItemEntity("item_eggs", "Eggs (ডিম)", "Food", 150.0),
                SavedItemEntity("item_milk", "Milk (দুধ)", "Food", 100.0),
                SavedItemEntity("item_chicken", "Chicken (মুরগি)", "Food", 320.0),
                SavedItemEntity("item_veg", "Vegetables (সবজি)", "Grocery", 200.0),
                SavedItemEntity("item_sugar", "Sugar (চিনি)", "Grocery", 130.0),
                SavedItemEntity("item_electricity", "Electricity Bill", "Bills", 1200.0),
                SavedItemEntity("item_internet", "Internet Bill", "Bills", 1000.0),
                SavedItemEntity("item_medicine", "Medicine", "Health", 500.0)
            )
            defaultItems.forEach { dao.upsertSavedItem(it) }
        }
    }

    fun observeCategories(): Flow<List<CategoryItem>> =
        dao.observeCategories().map { list ->
            list.map { CategoryItem(it.id, it.name, it.txType) }
        }

    suspend fun addCategory(name: String, txType: TxType): CategoryItem? {
        val clean = name.trim().take(64)
        if (clean.isBlank()) return null
        val existing = dao.getAllCategoriesOnce().firstOrNull {
            it.name.equals(clean, ignoreCase = true) && it.txType == txType.name
        }
        if (existing != null) {
            return CategoryItem(existing.id, existing.name, existing.txType)
        }
        val entity = CategoryEntity(UUID.randomUUID().toString(), clean, txType.name)
        dao.upsertCategory(entity)
        return CategoryItem(entity.id, entity.name, entity.txType)
    }

    suspend fun upsertCategoryExact(cat: CategoryItem) {
        val cleanName = cat.name.trim().take(64)
        if (cleanName.isBlank()) return
        val id = cat.id.ifBlank { UUID.randomUUID().toString() }
        dao.upsertCategory(CategoryEntity(id, cleanName, cat.txType))
    }

    suspend fun deleteCategory(id: String) {
        dao.deleteCategory(id)
    }

    fun observeSavedItems(): Flow<List<SavedItemPreset>> =
        dao.observeSavedItems().map { list ->
            list.map { SavedItemPreset(it.id, it.name, it.defaultCategory, it.lastPriceBdt) }
        }

    suspend fun saveItemPreset(name: String, defaultCategory: String, lastPriceBdt: Double): SavedItemPreset? {
        val cleanName = name.trim().take(80)
        if (cleanName.isBlank()) return null
        val cleanCat = defaultCategory.trim().ifBlank { "General" }.take(64)
        val existing = dao.getAllSavedItemsOnce().firstOrNull {
            it.name.equals(cleanName, ignoreCase = true)
        }
        val id = existing?.id ?: UUID.randomUUID().toString()
        val resolvedPrice = if (lastPriceBdt > 0.0) lastPriceBdt else (existing?.lastPriceBdt ?: 0.0)
        val resolvedName = existing?.name ?: cleanName
        dao.upsertSavedItem(
            SavedItemEntity(
                id = id,
                name = resolvedName,
                defaultCategory = cleanCat,
                lastPriceBdt = resolvedPrice
            )
        )
        return SavedItemPreset(id, resolvedName, cleanCat, resolvedPrice)
    }

    suspend fun upsertSavedItemPreset(preset: SavedItemPreset): SavedItemPreset? {
        val cleanName = preset.name.trim().take(80)
        if (cleanName.isBlank()) return null
        val cleanCat = preset.defaultCategory.trim().ifBlank { "General" }.take(64)
        val id = preset.id.ifBlank {
            dao.getAllSavedItemsOnce().firstOrNull {
                it.name.equals(cleanName, ignoreCase = true)
            }?.id ?: UUID.randomUUID().toString()
        }
        val price = preset.lastPriceBdt.coerceAtLeast(0.0)
        dao.upsertSavedItem(
            SavedItemEntity(
                id = id,
                name = cleanName,
                defaultCategory = cleanCat,
                lastPriceBdt = price
            )
        )
        return SavedItemPreset(id, cleanName, cleanCat, price)
    }

    suspend fun deleteSavedItem(id: String) {
        dao.deleteSavedItem(id)
    }

    fun observeTransactions(): Flow<List<FinanceTransaction>> =
        dao.observeTransactions().map { list ->
            list.map {
                FinanceTransaction(
                    id = it.id,
                    type = it.type,
                    amountBdt = it.amountBdt,
                    category = it.category,
                    channel = it.channel,
                    accountLabel = it.accountLabel,
                    note = it.note,
                    txTimeMillis = it.txTimeMillis,
                    linkedBudgetId = it.linkedBudgetId
                )
            }
        }

    suspend fun saveTransaction(tx: FinanceTransaction): String {
        val id = tx.id.ifBlank { UUID.randomUUID().toString() }
        dao.upsertTransaction(
            TransactionEntity(
                id = id,
                type = tx.type,
                amountBdt = tx.amountBdt.coerceAtLeast(0.0),
                category = tx.category.ifBlank { "General" },
                channel = tx.channel,
                accountLabel = tx.accountLabel,
                note = tx.note,
                txTimeMillis = tx.txTimeMillis,
                linkedBudgetId = tx.linkedBudgetId
            )
        )
        return id
    }

    suspend fun deleteTransaction(id: String) = dao.deleteTransaction(id)

    fun observeBudgets(): Flow<List<BudgetPlan>> =
        dao.observeBudgets().map { list ->
            list.map {
                BudgetPlan(
                    id = it.id,
                    title = it.title,
                    budgetType = it.budgetType,
                    channel = it.channel,
                    settled = it.settled,
                    linkedTxId = it.linkedTxId,
                    items = parseItemsJson(it.itemsJson),
                    note = it.note
                )
            }
        }

    suspend fun saveBudget(budget: BudgetPlan): String {
        val id = budget.id.ifBlank { UUID.randomUUID().toString() }
        dao.upsertBudget(
            BudgetEntity(
                id = id,
                title = budget.title.ifBlank { "Budget" },
                budgetType = budget.budgetType,
                channel = budget.channel,
                settled = budget.settled,
                linkedTxId = budget.linkedTxId,
                itemsJson = serializeItemsJson(budget.items),
                note = budget.note,
                updatedMillis = System.currentTimeMillis()
            )
        )
        return id
    }

    suspend fun settleBudget(
        budget: BudgetPlan,
        actualAmountBdt: Double,
        channel: PaymentChannel,
        addToMainAccount: Boolean = true
    ): Pair<String, String?> {
        val txId = if (addToMainAccount) {
            saveTransaction(
                FinanceTransaction(
                    type = TxType.EXPENSE.name,
                    amountBdt = actualAmountBdt,
                    category = budget.budgetTypeEnum().labelEn,
                    channel = channel.name,
                    note = "${budget.title} (${budget.items.size} items)",
                    txTimeMillis = System.currentTimeMillis(),
                    linkedBudgetId = budget.id
                )
            )
        } else null
        val updatedItems = budget.items.map { it.copy(purchased = true) }
        val budgetId = saveBudget(
            budget.copy(
                channel = channel.name,
                settled = true,
                linkedTxId = txId,
                items = updatedItems
            )
        )
        return budgetId to txId
    }

    suspend fun deleteBudget(id: String) = dao.deleteBudget(id)

    fun observeLoans(): Flow<List<LoanRecord>> =
        dao.observeLoans().map { list ->
            list.map {
                LoanRecord(
                    id = it.id,
                    direction = it.direction,
                    personName = it.personName,
                    personPhone = it.personPhone,
                    amountBdt = it.amountBdt,
                    paidAmountBdt = it.paidAmountBdt,
                    channel = it.channel,
                    settled = it.settled,
                    dueTimeMillis = it.dueTimeMillis,
                    reminderMinutesBefore = it.reminderMinutesBefore,
                    reminderEnabled = it.reminderEnabled,
                    note = it.note,
                    history = parseHistoryJson(it.historyJson)
                )
            }
        }

    suspend fun saveLoan(loan: LoanRecord): String {
        val id = loan.id.ifBlank { UUID.randomUUID().toString() }
        dao.upsertLoan(
            LoanEntity(
                id = id,
                direction = loan.direction,
                personName = loan.personName,
                personPhone = loan.personPhone,
                amountBdt = loan.amountBdt.coerceAtLeast(0.0),
                paidAmountBdt = loan.paidAmountBdt.coerceAtLeast(0.0),
                channel = loan.channel,
                settled = loan.settled,
                dueTimeMillis = loan.dueTimeMillis,
                reminderMinutesBefore = loan.reminderMinutesBefore,
                reminderEnabled = loan.reminderEnabled,
                note = loan.note,
                historyJson = serializeHistoryJson(loan.history)
            )
        )
        return id
    }

    suspend fun deleteLoan(id: String) = dao.deleteLoan(id)

    fun observeShopEntries(): Flow<List<ShopEntry>> =
        dao.observeShopEntries().map { list ->
            list.map {
                ShopEntry(
                    id = it.id,
                    entryType = it.entryType,
                    customerName = it.customerName,
                    customerPhone = it.customerPhone,
                    itemSummary = it.itemSummary,
                    amountBdt = it.amountBdt,
                    paidAmountBdt = it.paidAmountBdt,
                    channel = it.channel,
                    settled = it.settled,
                    dueTimeMillis = it.dueTimeMillis,
                    reminderMinutesBefore = it.reminderMinutesBefore,
                    reminderEnabled = it.reminderEnabled,
                    note = it.note,
                    history = parseHistoryJson(it.historyJson)
                )
            }
        }

    suspend fun saveShopEntry(entry: ShopEntry): String {
        val id = entry.id.ifBlank { UUID.randomUUID().toString() }
        dao.upsertShopEntry(
            ShopEntryEntity(
                id = id,
                entryType = entry.entryType,
                customerName = entry.customerName,
                customerPhone = entry.customerPhone,
                itemSummary = entry.itemSummary,
                amountBdt = entry.amountBdt.coerceAtLeast(0.0),
                paidAmountBdt = entry.paidAmountBdt.coerceAtLeast(0.0),
                channel = entry.channel,
                settled = entry.settled,
                dueTimeMillis = entry.dueTimeMillis,
                reminderMinutesBefore = entry.reminderMinutesBefore,
                reminderEnabled = entry.reminderEnabled,
                note = entry.note,
                historyJson = serializeHistoryJson(entry.history)
            )
        )
        return id
    }

    suspend fun deleteShopEntry(id: String) = dao.deleteShopEntry(id)

    fun observeBooks(): Flow<List<AccountBook>> =
        dao.observeBooks().map { list ->
            list.map {
                AccountBook(
                    id = it.id,
                    name = it.name,
                    bookType = it.bookType,
                    description = it.description,
                    archived = it.archived,
                    updatedMillis = it.updatedMillis
                )
            }
        }

    suspend fun saveBook(book: AccountBook): String {
        val id = book.id.ifBlank { UUID.randomUUID().toString() }
        dao.upsertBook(
            AccountBookEntity(
                id = id,
                name = book.name.trim().ifBlank { "My Book" },
                bookType = book.bookType,
                description = book.description.trim(),
                archived = book.archived,
                updatedMillis = book.updatedMillis.takeIf { it > 0L } ?: System.currentTimeMillis()
            )
        )
        return id
    }

    suspend fun deleteBookAndEntries(bookId: String): List<String> {
        val childIds = dao.getBookEntriesByBook(bookId).map { it.id }
        dao.deleteBookEntriesForBook(bookId)
        dao.deleteBook(bookId)
        return childIds
    }

    fun observeBookEntries(): Flow<List<BookEntry>> =
        dao.observeBookEntries().map { list ->
            list.map {
                BookEntry(
                    id = it.id,
                    bookId = it.bookId,
                    entryType = it.entryType,
                    titleOrPerson = it.titleOrPerson,
                    phone = it.phone,
                    amountBdt = it.amountBdt,
                    paidAmountBdt = it.paidAmountBdt,
                    settled = it.settled,
                    channel = it.channel,
                    note = it.note,
                    entryTimeMillis = it.entryTimeMillis,
                    history = parseHistoryJson(it.historyJson)
                )
            }
        }

    suspend fun saveBookEntry(entry: BookEntry): String {
        val id = entry.id.ifBlank { UUID.randomUUID().toString() }
        dao.upsertBookEntry(
            BookEntryEntity(
                id = id,
                bookId = entry.bookId,
                entryType = entry.entryType,
                titleOrPerson = entry.titleOrPerson.trim().ifBlank { "Entry" },
                phone = entry.phone?.trim()?.takeIf { it.isNotBlank() },
                amountBdt = entry.amountBdt.coerceAtLeast(0.0),
                paidAmountBdt = entry.paidAmountBdt.coerceAtLeast(0.0),
                settled = entry.settled,
                channel = entry.channel,
                note = entry.note,
                entryTimeMillis = entry.entryTimeMillis,
                historyJson = serializeHistoryJson(entry.history)
            )
        )
        return id
    }

    suspend fun deleteBookEntry(entryId: String) = dao.deleteBookEntry(entryId)

    fun observeSavings(): Flow<List<SavingsAccount>> =
        dao.observeSavings().map { list ->
            list.map {
                SavingsAccount(
                    id = it.id,
                    title = it.title,
                    category = it.category,
                    institution = it.institution,
                    accountNumber = it.accountNumber,
                    balanceBdt = it.balanceBdt,
                    targetBdt = it.targetBdt,
                    goldQuantity = it.goldQuantity,
                    goldUnit = it.goldUnit,
                    interestRateNote = it.interestRateNote,
                    note = it.note,
                    updatedMillis = it.updatedMillis,
                    history = parseHistoryJson(it.historyJson)
                )
            }
        }

    suspend fun saveSavings(account: SavingsAccount): String {
        val id = account.id.ifBlank { UUID.randomUUID().toString() }
        dao.upsertSavings(
            SavingsAccountEntity(
                id = id,
                title = account.title.trim().ifBlank { "Savings" },
                category = account.category,
                institution = account.institution.trim(),
                accountNumber = account.accountNumber.trim(),
                balanceBdt = account.balanceBdt.coerceAtLeast(0.0),
                targetBdt = account.targetBdt.coerceAtLeast(0.0),
                goldQuantity = account.goldQuantity.coerceAtLeast(0.0),
                goldUnit = account.goldUnit,
                interestRateNote = account.interestRateNote.trim(),
                note = account.note.trim(),
                updatedMillis = account.updatedMillis.takeIf { it > 0L } ?: System.currentTimeMillis(),
                historyJson = serializeHistoryJson(account.history)
            )
        )
        return id
    }

    suspend fun deleteSavings(id: String) = dao.deleteSavings(id)

    private fun serializeItemsJson(items: List<BudgetItem>): String {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(JSONObject().apply {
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
        return arr.toString()
    }

    private fun parseItemsJson(raw: String): List<BudgetItem> {
        val arr = try { JSONArray(raw) } catch (_: Exception) { return emptyList() }
        return (0 until arr.length()).mapNotNull { idx ->
            val o = arr.optJSONObject(idx) ?: return@mapNotNull null
            val actualPrice = if (o.has("actualPriceBdt") && !o.isNull("actualPriceBdt")) {
                o.optDouble("actualPriceBdt", 0.0).coerceAtLeast(0.0)
            } else null
            BudgetItem(
                name = o.optString("name", "Item"),
                quantity = o.optString("quantity", ""),
                approxPriceBdt = o.optDouble("approxPriceBdt", 0.0),
                actualPriceBdt = actualPrice,
                category = o.optString("category", "General"),
                purchased = o.optBoolean("purchased", false)
            )
        }
    }

    companion object {
        fun serializeHistoryJson(history: List<AccountHistoryEntry>): String {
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
            return arr.toString()
        }

        fun parseHistoryJson(raw: String): List<AccountHistoryEntry> {
            val arr = try { JSONArray(raw) } catch (_: Exception) { return emptyList() }
            return (0 until arr.length()).mapNotNull { idx ->
                val o = arr.optJSONObject(idx) ?: return@mapNotNull null
                AccountHistoryEntry(
                    id = o.optString("id", ""),
                    deltaType = o.optString("deltaType", "INITIAL"),
                    amountBdt = o.optDouble("amountBdt", 0.0),
                    channel = o.optString("channel", PaymentChannel.CASH.name),
                    note = o.optString("note", ""),
                    timeMillis = o.optLong("timeMillis", System.currentTimeMillis())
                )
            }
        }
    }
}
