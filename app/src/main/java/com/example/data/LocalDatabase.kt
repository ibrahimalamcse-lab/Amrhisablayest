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
import com.example.model.BudgetItem
import com.example.model.BudgetPlan
import com.example.model.CategoryItem
import com.example.model.FinanceTransaction
import com.example.model.LoanRecord
import com.example.model.PaymentChannel
import com.example.model.SavedItemPreset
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
    val note: String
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
    val note: String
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
}

@Database(
    entities = [
        TransactionEntity::class,
        BudgetEntity::class,
        LoanEntity::class,
        ShopEntryEntity::class,
        CategoryEntity::class,
        SavedItemEntity::class
    ],
    version = 2,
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

        fun getInstance(context: Context): AmarHishabDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AmarHishabDatabase::class.java,
                    "amar_hishab_local.db"
                )
                    .addMigrations(MIGRATION_1_2)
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

    suspend fun addCategory(name: String, txType: TxType) {
        val clean = name.trim().take(64)
        if (clean.isBlank()) return
        val existing = dao.getAllCategoriesOnce().firstOrNull {
            it.name.equals(clean, ignoreCase = true) && it.txType == txType.name
        }
        if (existing == null) {
            dao.upsertCategory(CategoryEntity(UUID.randomUUID().toString(), clean, txType.name))
        }
    }

    suspend fun deleteCategory(id: String) {
        dao.deleteCategory(id)
    }

    fun observeSavedItems(): Flow<List<SavedItemPreset>> =
        dao.observeSavedItems().map { list ->
            list.map { SavedItemPreset(it.id, it.name, it.defaultCategory, it.lastPriceBdt) }
        }

    suspend fun saveItemPreset(name: String, defaultCategory: String, lastPriceBdt: Double) {
        val cleanName = name.trim().take(80)
        if (cleanName.isBlank()) return
        val cleanCat = defaultCategory.trim().ifBlank { "General" }.take(64)
        val existing = dao.getAllSavedItemsOnce().firstOrNull {
            it.name.equals(cleanName, ignoreCase = true)
        }
        val id = existing?.id ?: UUID.randomUUID().toString()
        val resolvedPrice = if (lastPriceBdt > 0.0) lastPriceBdt else (existing?.lastPriceBdt ?: 0.0)
        dao.upsertSavedItem(
            SavedItemEntity(
                id = id,
                name = existing?.name ?: cleanName,
                defaultCategory = cleanCat,
                lastPriceBdt = resolvedPrice
            )
        )
    }

    suspend fun upsertSavedItemPreset(preset: SavedItemPreset) {
        val cleanName = preset.name.trim().take(80)
        if (cleanName.isBlank()) return
        val cleanCat = preset.defaultCategory.trim().ifBlank { "General" }.take(64)
        val id = preset.id.ifBlank {
            dao.getAllSavedItemsOnce().firstOrNull {
                it.name.equals(cleanName, ignoreCase = true)
            }?.id ?: UUID.randomUUID().toString()
        }
        dao.upsertSavedItem(
            SavedItemEntity(
                id = id,
                name = cleanName,
                defaultCategory = cleanCat,
                lastPriceBdt = preset.lastPriceBdt.coerceAtLeast(0.0)
            )
        )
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

    suspend fun settleBudgetToExpense(
        budget: BudgetPlan,
        actualAmountBdt: Double,
        channel: PaymentChannel
    ): Pair<String, String> {
        val txId = saveTransaction(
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
                    note = it.note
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
                amountBdt = loan.amountBdt,
                paidAmountBdt = loan.paidAmountBdt,
                channel = loan.channel,
                settled = loan.settled,
                dueTimeMillis = loan.dueTimeMillis,
                reminderMinutesBefore = loan.reminderMinutesBefore,
                reminderEnabled = loan.reminderEnabled,
                note = loan.note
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
                    note = it.note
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
                amountBdt = entry.amountBdt,
                paidAmountBdt = entry.paidAmountBdt,
                channel = entry.channel,
                settled = entry.settled,
                dueTimeMillis = entry.dueTimeMillis,
                reminderMinutesBefore = entry.reminderMinutesBefore,
                reminderEnabled = entry.reminderEnabled,
                note = entry.note
            )
        )
        return id
    }

    suspend fun deleteShopEntry(id: String) = dao.deleteShopEntry(id)

    private fun serializeItemsJson(items: List<BudgetItem>): String {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(JSONObject().apply {
                put("name", item.name)
                put("quantity", item.quantity)
                put("approxPriceBdt", item.approxPriceBdt)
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
            BudgetItem(
                name = o.optString("name", "Item"),
                quantity = o.optString("quantity", ""),
                approxPriceBdt = o.optDouble("approxPriceBdt", 0.0),
                category = o.optString("category", "General"),
                purchased = o.optBoolean("purchased", false)
            )
        }
    }
}
