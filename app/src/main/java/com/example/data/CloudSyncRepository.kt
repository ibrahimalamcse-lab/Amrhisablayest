package com.example.data

import android.content.Context
import android.util.Log
import com.example.R
import com.example.model.AccountBook
import com.example.model.AccountDeltaType
import com.example.model.AccountHistoryEntry
import com.example.model.AppLanguage
import com.example.model.BookEntry
import com.example.model.BookEntryType
import com.example.model.BookType
import com.example.model.BudgetItem
import com.example.model.BudgetPlan
import com.example.model.BudgetType
import com.example.model.CategoryItem
import com.example.model.CurrencyCode
import com.example.model.DarkModeOption
import com.example.model.FinanceTransaction
import com.example.model.FontChoice
import com.example.model.GoldUnit
import com.example.model.LoanDirection
import com.example.model.LoanRecord
import com.example.model.PaymentChannel
import com.example.model.SavedItemPreset
import com.example.model.SavingsAccount
import com.example.model.SavingsCategory
import com.example.model.ShopEntry
import com.example.model.ShopEntryType
import com.example.model.ThemeStyle
import com.example.model.TxType
import com.example.model.UserPreferences
import com.example.model.enumSafe
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.firestore.persistentCacheSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

data class CloudSyncSummary(
    val uploadedCount: Int,
    val downloadedCount: Int,
    val syncedAtMillis: Long
)

class CloudSyncRepository(private val appContext: Context) {

    private val db: FirebaseFirestore by lazy {
        val dbId = appContext.getString(R.string.firestore_database_id)
        FirebaseFirestore.getInstance(dbId).apply {
            try {
                firestoreSettings = firestoreSettings {
                    setLocalCacheSettings(persistentCacheSettings {})
                }
            } catch (_: Exception) {
                // Settings already frozen on existing instance
            }
        }
    }

    private val knownRemoteKeys = ConcurrentHashMap.newKeySet<String>()
    private val activeListeners = mutableListOf<ListenerRegistration>()

    fun currentUserId(): String? {
        val user = FirebaseAuth.getInstance().currentUser ?: return null
        if (user.isAnonymous || user.uid.isBlank()) return null
        return user.uid
    }

    fun currentUserEmail(): String? {
        val user = FirebaseAuth.getInstance().currentUser ?: return null
        if (user.isAnonymous) return null
        return user.email
    }

    private fun userRoot(uid: String): DocumentReference =
        db.collection("users").document(uid)

    private fun sanitizeId(raw: String): String {
        val cleaned = raw.trim().replace(Regex("""[^a-zA-Z0-9_\-]"""), "_")
        return if (cleaned.isBlank()) UUID.randomUUID().toString() else cleaned.take(128)
    }

    private suspend fun upsertDoc(
        uid: String,
        collection: String,
        rawId: String,
        fields: Map<String, Any>
    ): Result<Unit> {
        val id = sanitizeId(rawId)
        val key = "$uid/$collection/$id"
        val docRef = userRoot(uid).collection(collection).document(id)

        val updateMap = LinkedHashMap<String, Any>(fields.size + 1).apply {
            putAll(fields)
            put("updatedAt", FieldValue.serverTimestamp())
        }
        val createMap = LinkedHashMap<String, Any>(fields.size + 3).apply {
            putAll(fields)
            put("userId", uid)
            put("createdAt", FieldValue.serverTimestamp())
            put("updatedAt", FieldValue.serverTimestamp())
        }

        val existsLocally = knownRemoteKeys.contains(key) ||
            runCatching { docRef.get(Source.CACHE).await().exists() }.getOrDefault(false)

        return try {
            if (existsLocally) {
                try {
                    docRef.update(updateMap).await()
                } catch (e: FirebaseFirestoreException) {
                    if (e.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                        docRef.set(createMap).await()
                    } else {
                        throw e
                    }
                }
            } else {
                try {
                    docRef.set(createMap).await()
                } catch (e: FirebaseFirestoreException) {
                    if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                        docRef.update(updateMap).await()
                    } else {
                        throw e
                    }
                }
            }
            knownRemoteKeys.add(key)
            Result.success(Unit)
        } catch (e: Exception) {
            handleFirestoreError("upsert:$collection/$id", uid, e)
        }
    }

    private suspend fun deleteDoc(uid: String, collection: String, rawId: String): Result<Unit> {
        val id = sanitizeId(rawId)
        val key = "$uid/$collection/$id"
        return try {
            userRoot(uid).collection(collection).document(id).delete().await()
            knownRemoteKeys.remove(key)
            Result.success(Unit)
        } catch (e: Exception) {
            handleFirestoreError("delete:$collection/$id", uid, e)
        }
    }

    private fun <T> handleFirestoreError(op: String, uid: String?, e: Exception): Result<T> {
        val msg = when (e) {
            is FirebaseFirestoreException -> when (e.code) {
                FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                    "Cloud sync permission denied. Please sign in with Google again."
                FirebaseFirestoreException.Code.UNAVAILABLE ->
                    "Offline — changes saved locally and will auto-sync when online."
                FirebaseFirestoreException.Code.UNAUTHENTICATED ->
                    "Please sign in with Google to sync to cloud."
                else -> e.localizedMessage ?: "Cloud sync error (${e.code})"
            }
            else -> e.localizedMessage ?: "Cloud sync error"
        }
        Log.e("CloudSyncRepo", "op=$op uid=$uid failed: ${e.message}", e)
        return Result.failure(IllegalStateException(msg, e))
    }

    // --- Single Document Upserts / Deletes ---

    suspend fun upsertPreferences(prefs: UserPreferences, syncTimestampMillis: Long = System.currentTimeMillis()): Result<Unit> {
        val uid = currentUserId() ?: return Result.failure(IllegalStateException("Not signed in"))
        val fields = mapOf<String, Any>(
            "language" to enumSafe(prefs.language, AppLanguage.EN).name,
            "themeStyle" to enumSafe(prefs.themeStyle, ThemeStyle.EMERALD).name,
            "darkMode" to enumSafe(prefs.darkMode, DarkModeOption.SYSTEM).name,
            "fontChoice" to enumSafe(prefs.fontChoice, FontChoice.PLUS_JAKARTA).name,
            "fontScale" to prefs.fontScale.coerceIn(0.85f, 1.35f).toDouble(),
            "currency" to enumSafe(prefs.currency, CurrencyCode.BDT).name,
            "biometricEnabled" to prefs.biometricEnabled,
            "swipeToDeleteEnabled" to prefs.swipeToDeleteEnabled,
            "autoSyncEnabled" to prefs.autoSyncEnabled,
            "hideHomeAmounts" to prefs.hideHomeAmounts,
            "hideScreenshotAmounts" to prefs.hideScreenshotAmounts,
            "homeBlurLevelDp" to prefs.homeBlurLevelDp.coerceIn(0f, 30f).toDouble(),
            "lastBackupAt" to prefs.lastBackupAt.coerceAtLeast(0L),
            "lastDriveBackupAt" to prefs.lastDriveBackupAt.coerceAtLeast(0L),
            "lastCloudSyncAt" to syncTimestampMillis.coerceAtLeast(0L)
        )
        return upsertDoc(uid, "settings", "preferences", fields)
    }

    suspend fun upsertTransaction(tx: FinanceTransaction): Result<Unit> {
        val uid = currentUserId() ?: return Result.failure(IllegalStateException("Not signed in"))
        if (tx.id.isBlank()) return Result.success(Unit)
        return upsertDoc(uid, "transactions", tx.id, txToMap(tx))
    }

    suspend fun deleteTransaction(txId: String): Result<Unit> {
        val uid = currentUserId() ?: return Result.success(Unit)
        if (txId.isBlank()) return Result.success(Unit)
        return deleteDoc(uid, "transactions", txId)
    }

    suspend fun upsertBudget(budget: BudgetPlan): Result<Unit> {
        val uid = currentUserId() ?: return Result.failure(IllegalStateException("Not signed in"))
        if (budget.id.isBlank()) return Result.success(Unit)
        return upsertDoc(uid, "budgets", budget.id, budgetToMap(budget))
    }

    suspend fun deleteBudget(budgetId: String): Result<Unit> {
        val uid = currentUserId() ?: return Result.success(Unit)
        if (budgetId.isBlank()) return Result.success(Unit)
        return deleteDoc(uid, "budgets", budgetId)
    }

    suspend fun upsertLoan(loan: LoanRecord): Result<Unit> {
        val uid = currentUserId() ?: return Result.failure(IllegalStateException("Not signed in"))
        if (loan.id.isBlank()) return Result.success(Unit)
        return upsertDoc(uid, "loans", loan.id, loanToMap(loan))
    }

    suspend fun deleteLoan(loanId: String): Result<Unit> {
        val uid = currentUserId() ?: return Result.success(Unit)
        if (loanId.isBlank()) return Result.success(Unit)
        return deleteDoc(uid, "loans", loanId)
    }

    suspend fun upsertShopEntry(entry: ShopEntry): Result<Unit> {
        val uid = currentUserId() ?: return Result.failure(IllegalStateException("Not signed in"))
        if (entry.id.isBlank()) return Result.success(Unit)
        return upsertDoc(uid, "shopEntries", entry.id, shopToMap(entry))
    }

    suspend fun deleteShopEntry(entryId: String): Result<Unit> {
        val uid = currentUserId() ?: return Result.success(Unit)
        if (entryId.isBlank()) return Result.success(Unit)
        return deleteDoc(uid, "shopEntries", entryId)
    }

    suspend fun upsertBook(book: AccountBook): Result<Unit> {
        val uid = currentUserId() ?: return Result.failure(IllegalStateException("Not signed in"))
        if (book.id.isBlank()) return Result.success(Unit)
        return upsertDoc(uid, "books", book.id, bookToMap(book))
    }

    suspend fun deleteBook(bookId: String, childEntryIds: List<String>): Result<Unit> {
        val uid = currentUserId() ?: return Result.success(Unit)
        if (bookId.isBlank()) return Result.success(Unit)
        childEntryIds.forEach { deleteDoc(uid, "bookEntries", it) }
        return deleteDoc(uid, "books", bookId)
    }

    suspend fun upsertBookEntry(entry: BookEntry): Result<Unit> {
        val uid = currentUserId() ?: return Result.failure(IllegalStateException("Not signed in"))
        if (entry.id.isBlank()) return Result.success(Unit)
        return upsertDoc(uid, "bookEntries", entry.id, bookEntryToMap(entry))
    }

    suspend fun deleteBookEntry(entryId: String): Result<Unit> {
        val uid = currentUserId() ?: return Result.success(Unit)
        if (entryId.isBlank()) return Result.success(Unit)
        return deleteDoc(uid, "bookEntries", entryId)
    }

    suspend fun upsertSavings(account: SavingsAccount): Result<Unit> {
        val uid = currentUserId() ?: return Result.failure(IllegalStateException("Not signed in"))
        if (account.id.isBlank()) return Result.success(Unit)
        return upsertDoc(uid, "savings", account.id, savingsToMap(account))
    }

    suspend fun deleteSavings(savingId: String): Result<Unit> {
        val uid = currentUserId() ?: return Result.success(Unit)
        if (savingId.isBlank()) return Result.success(Unit)
        return deleteDoc(uid, "savings", savingId)
    }

    suspend fun upsertCategory(cat: CategoryItem): Result<Unit> {
        val uid = currentUserId() ?: return Result.failure(IllegalStateException("Not signed in"))
        if (cat.id.isBlank()) return Result.success(Unit)
        val fields = mapOf<String, Any>(
            "name" to cat.name.trim().ifBlank { "General" }.take(64),
            "txType" to enumSafe(cat.txType, TxType.EXPENSE).name
        )
        return upsertDoc(uid, "categories", cat.id, fields)
    }

    suspend fun deleteCategory(catId: String): Result<Unit> {
        val uid = currentUserId() ?: return Result.success(Unit)
        if (catId.isBlank()) return Result.success(Unit)
        return deleteDoc(uid, "categories", catId)
    }

    suspend fun upsertSavedItem(item: SavedItemPreset): Result<Unit> {
        val uid = currentUserId() ?: return Result.failure(IllegalStateException("Not signed in"))
        if (item.id.isBlank()) return Result.success(Unit)
        val fields = mapOf<String, Any>(
            "name" to item.name.trim().ifBlank { "Item" }.take(80),
            "defaultCategory" to item.defaultCategory.trim().ifBlank { "General" }.take(64),
            "lastPriceBdt" to item.lastPriceBdt.coerceAtLeast(0.0)
        )
        return upsertDoc(uid, "savedItems", item.id, fields)
    }

    suspend fun deleteSavedItem(itemId: String): Result<Unit> {
        val uid = currentUserId() ?: return Result.success(Unit)
        if (itemId.isBlank()) return Result.success(Unit)
        return deleteDoc(uid, "savedItems", itemId)
    }

    // --- Full Two-Way Sync (Push Local + Pull Remote) ---

    suspend fun syncAll(
        localRepository: LocalFinanceRepository,
        localPrefsStore: LocalPrefsStore,
        currentPrefs: UserPreferences,
        preferRemoteOnConflict: Boolean = false
    ): Result<CloudSyncSummary> {
        val uid = currentUserId()
            ?: return Result.failure(IllegalStateException("Please sign in with Google first."))
        return try {
            var pushed = 0
            var pulled = 0
            val root = userRoot(uid)

            // 1. Transactions
            val localTxs = localRepository.observeTransactions().first()
            val remoteTxs = root.collection("transactions").get().await().documents.mapNotNull { doc ->
                knownRemoteKeys.add("$uid/transactions/${doc.id}")
                docToTransaction(doc)
            }
            val remoteTxIds = remoteTxs.map { it.id }.toHashSet()
            val localTxIds = localTxs.map { sanitizeId(it.id) }.toHashSet()
            localTxs.forEach { tx ->
                val cleanId = sanitizeId(tx.id)
                if (!remoteTxIds.contains(cleanId) || !preferRemoteOnConflict) {
                    if (upsertDoc(uid, "transactions", cleanId, txToMap(tx)).isSuccess) pushed++
                }
            }
            remoteTxs.forEach { rtx ->
                if (!localTxIds.contains(rtx.id) || preferRemoteOnConflict) {
                    localRepository.saveTransaction(rtx)
                    pulled++
                }
            }

            // 2. Budgets
            val localBudgets = localRepository.observeBudgets().first()
            val remoteBudgets = root.collection("budgets").get().await().documents.mapNotNull { doc ->
                knownRemoteKeys.add("$uid/budgets/${doc.id}")
                docToBudget(doc)
            }
            val remoteBudgetIds = remoteBudgets.map { it.id }.toHashSet()
            val localBudgetIds = localBudgets.map { sanitizeId(it.id) }.toHashSet()
            localBudgets.forEach { b ->
                val cleanId = sanitizeId(b.id)
                if (!remoteBudgetIds.contains(cleanId) || !preferRemoteOnConflict) {
                    if (upsertDoc(uid, "budgets", cleanId, budgetToMap(b)).isSuccess) pushed++
                }
            }
            remoteBudgets.forEach { rb ->
                if (!localBudgetIds.contains(rb.id) || preferRemoteOnConflict) {
                    localRepository.saveBudget(rb)
                    pulled++
                }
            }

            // 3. Loans
            val localLoans = localRepository.observeLoans().first()
            val remoteLoans = root.collection("loans").get().await().documents.mapNotNull { doc ->
                knownRemoteKeys.add("$uid/loans/${doc.id}")
                docToLoan(doc)
            }
            val remoteLoanIds = remoteLoans.map { it.id }.toHashSet()
            val localLoanIds = localLoans.map { sanitizeId(it.id) }.toHashSet()
            localLoans.forEach { l ->
                val cleanId = sanitizeId(l.id)
                if (!remoteLoanIds.contains(cleanId) || !preferRemoteOnConflict) {
                    if (upsertDoc(uid, "loans", cleanId, loanToMap(l)).isSuccess) pushed++
                }
            }
            remoteLoans.forEach { rl ->
                if (!localLoanIds.contains(rl.id) || preferRemoteOnConflict) {
                    localRepository.saveLoan(rl)
                    pulled++
                }
            }

            // 4. Shop Entries
            val localShops = localRepository.observeShopEntries().first()
            val remoteShops = root.collection("shopEntries").get().await().documents.mapNotNull { doc ->
                knownRemoteKeys.add("$uid/shopEntries/${doc.id}")
                docToShopEntry(doc)
            }
            val remoteShopIds = remoteShops.map { it.id }.toHashSet()
            val localShopIds = localShops.map { sanitizeId(it.id) }.toHashSet()
            localShops.forEach { s ->
                val cleanId = sanitizeId(s.id)
                if (!remoteShopIds.contains(cleanId) || !preferRemoteOnConflict) {
                    if (upsertDoc(uid, "shopEntries", cleanId, shopToMap(s)).isSuccess) pushed++
                }
            }
            remoteShops.forEach { rs ->
                if (!localShopIds.contains(rs.id) || preferRemoteOnConflict) {
                    localRepository.saveShopEntry(rs)
                    pulled++
                }
            }

            // 5. Books & Book Entries
            val localBooks = localRepository.observeBooks().first()
            val remoteBooks = root.collection("books").get().await().documents.mapNotNull { doc ->
                knownRemoteKeys.add("$uid/books/${doc.id}")
                docToBook(doc)
            }
            val remoteBookIds = remoteBooks.map { it.id }.toHashSet()
            val localBookIds = localBooks.map { sanitizeId(it.id) }.toHashSet()
            localBooks.forEach { bk ->
                val cleanId = sanitizeId(bk.id)
                if (!remoteBookIds.contains(cleanId) || !preferRemoteOnConflict) {
                    if (upsertDoc(uid, "books", cleanId, bookToMap(bk)).isSuccess) pushed++
                }
            }
            remoteBooks.forEach { rbk ->
                if (!localBookIds.contains(rbk.id) || preferRemoteOnConflict) {
                    localRepository.saveBook(rbk)
                    pulled++
                }
            }

            val localBookEntries = localRepository.observeBookEntries().first()
            val remoteBookEntries = root.collection("bookEntries").get().await().documents.mapNotNull { doc ->
                knownRemoteKeys.add("$uid/bookEntries/${doc.id}")
                docToBookEntry(doc)
            }
            val remoteBeIds = remoteBookEntries.map { it.id }.toHashSet()
            val localBeIds = localBookEntries.map { sanitizeId(it.id) }.toHashSet()
            localBookEntries.forEach { be ->
                val cleanId = sanitizeId(be.id)
                if (!remoteBeIds.contains(cleanId) || !preferRemoteOnConflict) {
                    if (upsertDoc(uid, "bookEntries", cleanId, bookEntryToMap(be)).isSuccess) pushed++
                }
            }
            remoteBookEntries.forEach { rbe ->
                if (!localBeIds.contains(rbe.id) || preferRemoteOnConflict) {
                    localRepository.saveBookEntry(rbe)
                    pulled++
                }
            }

            // 6. Savings Vault Accounts
            val localSavings = localRepository.observeSavings().first()
            val remoteSavings = root.collection("savings").get().await().documents.mapNotNull { doc ->
                knownRemoteKeys.add("$uid/savings/${doc.id}")
                docToSavings(doc)
            }
            val remoteSavingsIds = remoteSavings.map { it.id }.toHashSet()
            val localSavingsIds = localSavings.map { sanitizeId(it.id) }.toHashSet()
            localSavings.forEach { sv ->
                val cleanId = sanitizeId(sv.id)
                if (!remoteSavingsIds.contains(cleanId) || !preferRemoteOnConflict) {
                    if (upsertDoc(uid, "savings", cleanId, savingsToMap(sv)).isSuccess) pushed++
                }
            }
            remoteSavings.forEach { rsv ->
                if (!localSavingsIds.contains(rsv.id) || preferRemoteOnConflict) {
                    localRepository.saveSavings(rsv)
                    pulled++
                }
            }

            // 7. Categories & Saved Items
            val localCats = localRepository.observeCategories().first()
            val remoteCats = root.collection("categories").get().await().documents.mapNotNull { doc ->
                knownRemoteKeys.add("$uid/categories/${doc.id}")
                docToCategory(doc)
            }
            val remoteCatIds = remoteCats.map { it.id }.toHashSet()
            val localCatIds = localCats.map { sanitizeId(it.id) }.toHashSet()
            localCats.forEach { c ->
                val cleanId = sanitizeId(c.id)
                if (!remoteCatIds.contains(cleanId)) {
                    if (upsertCategory(c.copy(id = cleanId)).isSuccess) pushed++
                }
            }
            remoteCats.forEach { rc ->
                if (!localCatIds.contains(rc.id)) {
                    localRepository.upsertCategoryExact(rc)
                    pulled++
                }
            }

            val localSaved = localRepository.observeSavedItems().first()
            val remoteSaved = root.collection("savedItems").get().await().documents.mapNotNull { doc ->
                knownRemoteKeys.add("$uid/savedItems/${doc.id}")
                docToSavedItem(doc)
            }
            val remoteSavedIds = remoteSaved.map { it.id }.toHashSet()
            val localSavedIds = localSaved.map { sanitizeId(it.id) }.toHashSet()
            localSaved.forEach { item ->
                val cleanId = sanitizeId(item.id)
                if (!remoteSavedIds.contains(cleanId)) {
                    if (upsertSavedItem(item.copy(id = cleanId)).isSuccess) pushed++
                }
            }
            remoteSaved.forEach { rItem ->
                if (!localSavedIds.contains(rItem.id)) {
                    localRepository.upsertSavedItemPreset(rItem)
                    pulled++
                }
            }

            // 8. Preferences
            val now = System.currentTimeMillis()
            val prefSnap = root.collection("settings").document("preferences").get().await()
            if (prefSnap.exists()) {
                knownRemoteKeys.add("$uid/settings/preferences")
                if (preferRemoteOnConflict) {
                    val merged = mergeRemotePrefs(prefSnap, currentPrefs).copy(lastCloudSyncAt = now)
                    localPrefsStore.save(merged)
                } else {
                    upsertPreferences(currentPrefs, now)
                }
            } else {
                upsertPreferences(currentPrefs, now)
            }

            val finalPrefs = localPrefsStore.localPrefsFlow.first().copy(
                driveAccountEmail = currentUserEmail() ?: currentPrefs.driveAccountEmail,
                lastCloudSyncAt = now
            )
            localPrefsStore.save(finalPrefs)

            Result.success(CloudSyncSummary(pushed, pulled, now))
        } catch (e: Exception) {
            handleFirestoreError("syncAll", uid, e)
        }
    }

    // --- Real-Time Listeners for Multi-Device Auto-Sync ---

    fun attachRealtimeListeners(
        scope: CoroutineScope,
        localRepository: LocalFinanceRepository,
        onRemoteSyncApplied: (Long) -> Unit
    ) {
        detachListeners()
        val uid = currentUserId() ?: return
        val root = userRoot(uid)

        activeListeners += root.collection("transactions")
            .addSnapshotListener(MetadataChanges.EXCLUDE) { snap, err ->
                if (err != null || snap == null || snap.metadata.hasPendingWrites()) return@addSnapshotListener
                scope.launch(Dispatchers.IO) {
                    snap.documents.forEach { doc ->
                        knownRemoteKeys.add("$uid/transactions/${doc.id}")
                        docToTransaction(doc)?.let { localRepository.saveTransaction(it) }
                    }
                    onRemoteSyncApplied(System.currentTimeMillis())
                }
            }

        activeListeners += root.collection("budgets")
            .addSnapshotListener(MetadataChanges.EXCLUDE) { snap, err ->
                if (err != null || snap == null || snap.metadata.hasPendingWrites()) return@addSnapshotListener
                scope.launch(Dispatchers.IO) {
                    snap.documents.forEach { doc ->
                        knownRemoteKeys.add("$uid/budgets/${doc.id}")
                        docToBudget(doc)?.let { localRepository.saveBudget(it) }
                    }
                    onRemoteSyncApplied(System.currentTimeMillis())
                }
            }

        activeListeners += root.collection("loans")
            .addSnapshotListener(MetadataChanges.EXCLUDE) { snap, err ->
                if (err != null || snap == null || snap.metadata.hasPendingWrites()) return@addSnapshotListener
                scope.launch(Dispatchers.IO) {
                    snap.documents.forEach { doc ->
                        knownRemoteKeys.add("$uid/loans/${doc.id}")
                        docToLoan(doc)?.let { localRepository.saveLoan(it) }
                    }
                    onRemoteSyncApplied(System.currentTimeMillis())
                }
            }

        activeListeners += root.collection("shopEntries")
            .addSnapshotListener(MetadataChanges.EXCLUDE) { snap, err ->
                if (err != null || snap == null || snap.metadata.hasPendingWrites()) return@addSnapshotListener
                scope.launch(Dispatchers.IO) {
                    snap.documents.forEach { doc ->
                        knownRemoteKeys.add("$uid/shopEntries/${doc.id}")
                        docToShopEntry(doc)?.let { localRepository.saveShopEntry(it) }
                    }
                    onRemoteSyncApplied(System.currentTimeMillis())
                }
            }

        activeListeners += root.collection("books")
            .addSnapshotListener(MetadataChanges.EXCLUDE) { snap, err ->
                if (err != null || snap == null || snap.metadata.hasPendingWrites()) return@addSnapshotListener
                scope.launch(Dispatchers.IO) {
                    snap.documents.forEach { doc ->
                        knownRemoteKeys.add("$uid/books/${doc.id}")
                        docToBook(doc)?.let { localRepository.saveBook(it) }
                    }
                    onRemoteSyncApplied(System.currentTimeMillis())
                }
            }

        activeListeners += root.collection("bookEntries")
            .addSnapshotListener(MetadataChanges.EXCLUDE) { snap, err ->
                if (err != null || snap == null || snap.metadata.hasPendingWrites()) return@addSnapshotListener
                scope.launch(Dispatchers.IO) {
                    snap.documents.forEach { doc ->
                        knownRemoteKeys.add("$uid/bookEntries/${doc.id}")
                        docToBookEntry(doc)?.let { localRepository.saveBookEntry(it) }
                    }
                    onRemoteSyncApplied(System.currentTimeMillis())
                }
            }

        activeListeners += root.collection("savings")
            .addSnapshotListener(MetadataChanges.EXCLUDE) { snap, err ->
                if (err != null || snap == null || snap.metadata.hasPendingWrites()) return@addSnapshotListener
                scope.launch(Dispatchers.IO) {
                    snap.documents.forEach { doc ->
                        knownRemoteKeys.add("$uid/savings/${doc.id}")
                        docToSavings(doc)?.let { localRepository.saveSavings(it) }
                    }
                    onRemoteSyncApplied(System.currentTimeMillis())
                }
            }

        activeListeners += root.collection("categories")
            .addSnapshotListener(MetadataChanges.EXCLUDE) { snap, err ->
                if (err != null || snap == null || snap.metadata.hasPendingWrites()) return@addSnapshotListener
                scope.launch(Dispatchers.IO) {
                    snap.documents.forEach { doc ->
                        knownRemoteKeys.add("$uid/categories/${doc.id}")
                        docToCategory(doc)?.let { localRepository.upsertCategoryExact(it) }
                    }
                }
            }

        activeListeners += root.collection("savedItems")
            .addSnapshotListener(MetadataChanges.EXCLUDE) { snap, err ->
                if (err != null || snap == null || snap.metadata.hasPendingWrites()) return@addSnapshotListener
                scope.launch(Dispatchers.IO) {
                    snap.documents.forEach { doc ->
                        knownRemoteKeys.add("$uid/savedItems/${doc.id}")
                        docToSavedItem(doc)?.let { localRepository.upsertSavedItemPreset(it) }
                    }
                }
            }
    }

    fun detachListeners() {
        activeListeners.forEach { runCatching { it.remove() } }
        activeListeners.clear()
    }

    // --- Serialization Helpers (Strict Rule Compliance: No null optional fields, no @DocumentId 'id') ---

    private fun historyListToMaps(history: List<AccountHistoryEntry>): List<Map<String, Any>> =
        history.takeLast(200).map { h ->
            mapOf(
                "id" to h.id,
                "deltaType" to enumSafe(h.deltaType, AccountDeltaType.INITIAL).name,
                "amountBdt" to h.amountBdt.coerceAtLeast(0.0),
                "channel" to enumSafe(h.channel, PaymentChannel.CASH).name,
                "note" to h.note.take(200),
                "timeMillis" to h.timeMillis.coerceAtLeast(0L)
            )
        }

    @Suppress("UNCHECKED_CAST")
    private fun docToHistoryList(doc: DocumentSnapshot): List<AccountHistoryEntry> {
        val rawList = doc.get("history") as? List<Map<String, Any?>> ?: return emptyList()
        return rawList.map { map ->
            AccountHistoryEntry(
                id = (map["id"] as? String).orEmpty(),
                deltaType = enumSafe(map["deltaType"] as? String, AccountDeltaType.INITIAL).name,
                amountBdt = (map["amountBdt"] as? Number)?.toDouble()?.coerceAtLeast(0.0) ?: 0.0,
                channel = enumSafe(map["channel"] as? String, PaymentChannel.CASH).name,
                note = (map["note"] as? String).orEmpty(),
                timeMillis = (map["timeMillis"] as? Number)?.toLong() ?: System.currentTimeMillis()
            )
        }
    }

    private fun txToMap(tx: FinanceTransaction): Map<String, Any> = buildMap {
        put("type", enumSafe(tx.type, TxType.EXPENSE).name)
        put("amountBdt", tx.amountBdt.coerceAtLeast(0.0))
        put("category", tx.category.trim().ifBlank { "General" }.take(64))
        put("channel", enumSafe(tx.channel, PaymentChannel.CASH).name)
        tx.accountLabel?.trim()?.takeIf { it.isNotBlank() }?.let { put("accountLabel", it.take(64)) }
        put("note", tx.note.take(500))
        put("txTimeMillis", tx.txTimeMillis.coerceAtLeast(0L))
        tx.linkedBudgetId?.trim()?.takeIf { it.isNotBlank() }?.let { put("linkedBudgetId", it.take(128)) }
    }

    private fun budgetToMap(b: BudgetPlan): Map<String, Any> = buildMap {
        put("title", b.title.trim().ifBlank { "Budget" }.take(120))
        put("budgetType", enumSafe(b.budgetType, BudgetType.SHOPPING).name)
        put("channel", enumSafe(b.channel, PaymentChannel.CASH).name)
        put("settled", b.settled)
        b.linkedTxId?.trim()?.takeIf { it.isNotBlank() }?.let { put("linkedTxId", it.take(128)) }
        put("items", b.items.take(100).map { item ->
            buildMap {
                put("name", item.name)
                put("quantity", item.quantity)
                put("approxPriceBdt", item.approxPriceBdt.coerceAtLeast(0.0))
                item.actualPriceBdt?.let { put("actualPriceBdt", it.coerceAtLeast(0.0)) }
                put("category", item.category)
                put("purchased", item.purchased)
            }
        })
        put("note", b.note.take(500))
    }

    private fun loanToMap(l: LoanRecord): Map<String, Any> = buildMap {
        put("direction", enumSafe(l.direction, LoanDirection.LENT).name)
        put("personName", l.personName.trim().ifBlank { "Contact" }.take(120))
        l.personPhone?.trim()?.takeIf { it.isNotBlank() }?.let { put("personPhone", it.take(32)) }
        put("amountBdt", l.amountBdt.coerceAtLeast(0.0))
        put("paidAmountBdt", l.paidAmountBdt.coerceAtLeast(0.0))
        put("channel", enumSafe(l.channel, PaymentChannel.CASH).name)
        put("settled", l.settled)
        put("dueTimeMillis", l.dueTimeMillis.coerceAtLeast(0L))
        put("reminderMinutesBefore", l.reminderMinutesBefore.coerceAtLeast(0L))
        put("reminderEnabled", l.reminderEnabled)
        put("note", l.note.take(500))
        put("history", historyListToMaps(l.history))
    }

    private fun shopToMap(s: ShopEntry): Map<String, Any> = buildMap {
        put("entryType", enumSafe(s.entryType, ShopEntryType.DUE).name)
        put("customerName", s.customerName.trim().ifBlank { "Customer" }.take(120))
        s.customerPhone?.trim()?.takeIf { it.isNotBlank() }?.let { put("customerPhone", it.take(32)) }
        put("itemSummary", s.itemSummary.take(300))
        put("amountBdt", s.amountBdt.coerceAtLeast(0.0))
        put("paidAmountBdt", s.paidAmountBdt.coerceAtLeast(0.0))
        put("channel", enumSafe(s.channel, PaymentChannel.CASH).name)
        put("settled", s.settled)
        put("dueTimeMillis", s.dueTimeMillis.coerceAtLeast(0L))
        put("reminderMinutesBefore", s.reminderMinutesBefore.coerceAtLeast(0L))
        put("reminderEnabled", s.reminderEnabled)
        put("note", s.note.take(500))
        put("history", historyListToMaps(s.history))
    }

    private fun bookToMap(b: AccountBook): Map<String, Any> = mapOf(
        "name" to b.name.trim().ifBlank { "Book" }.take(120),
        "bookType" to enumSafe(b.bookType, BookType.BUSINESS).name,
        "description" to b.description.take(300),
        "archived" to b.archived,
        "updatedMillis" to b.updatedMillis.coerceAtLeast(0L)
    )

    private fun bookEntryToMap(e: BookEntry): Map<String, Any> = buildMap {
        put("bookId", e.bookId.take(128))
        put("entryType", enumSafe(e.entryType, BookEntryType.CASH_IN).name)
        put("titleOrPerson", e.titleOrPerson.trim().ifBlank { "Entry" }.take(120))
        e.phone?.trim()?.takeIf { it.isNotBlank() }?.let { put("phone", it.take(32)) }
        put("amountBdt", e.amountBdt.coerceAtLeast(0.0))
        put("paidAmountBdt", e.paidAmountBdt.coerceAtLeast(0.0))
        put("settled", e.settled)
        put("channel", enumSafe(e.channel, PaymentChannel.CASH).name)
        put("note", e.note.take(500))
        put("entryTimeMillis", e.entryTimeMillis.coerceAtLeast(0L))
        put("history", historyListToMaps(e.history))
    }

    private fun savingsToMap(s: SavingsAccount): Map<String, Any> = mapOf(
        "title" to s.title.trim().ifBlank { "Savings" }.take(120),
        "category" to enumSafe(s.category, SavingsCategory.BANK).name,
        "institution" to s.institution.take(120),
        "accountNumber" to s.accountNumber.take(80),
        "balanceBdt" to s.balanceBdt.coerceAtLeast(0.0),
        "targetBdt" to s.targetBdt.coerceAtLeast(0.0),
        "goldQuantity" to s.goldQuantity.coerceAtLeast(0.0),
        "goldUnit" to enumSafe(s.goldUnit, GoldUnit.NONE).name,
        "interestRateNote" to s.interestRateNote.take(120),
        "note" to s.note.take(500),
        "updatedMillis" to s.updatedMillis.coerceAtLeast(0L),
        "history" to historyListToMaps(s.history)
    )

    private fun docToTransaction(doc: DocumentSnapshot): FinanceTransaction? {
        if (!doc.exists()) return null
        return FinanceTransaction(
            id = doc.id,
            type = enumSafe(doc.getString("type"), TxType.EXPENSE).name,
            amountBdt = (doc.getDouble("amountBdt") ?: 0.0).coerceAtLeast(0.0),
            category = doc.getString("category")?.takeIf { it.isNotBlank() } ?: "General",
            channel = enumSafe(doc.getString("channel"), PaymentChannel.CASH).name,
            accountLabel = doc.getString("accountLabel")?.takeIf { it.isNotBlank() },
            note = doc.getString("note").orEmpty(),
            txTimeMillis = doc.getLong("txTimeMillis") ?: System.currentTimeMillis(),
            linkedBudgetId = doc.getString("linkedBudgetId")?.takeIf { it.isNotBlank() }
        )
    }

    @Suppress("UNCHECKED_CAST")
    private fun docToBudget(doc: DocumentSnapshot): BudgetPlan? {
        if (!doc.exists()) return null
        val rawItems = doc.get("items") as? List<Map<String, Any?>> ?: emptyList()
        val parsedItems = rawItems.map { map ->
            BudgetItem(
                name = (map["name"] as? String).orEmpty().ifBlank { "Item" },
                quantity = (map["quantity"] as? String).orEmpty(),
                approxPriceBdt = (map["approxPriceBdt"] as? Number)?.toDouble()?.coerceAtLeast(0.0) ?: 0.0,
                actualPriceBdt = (map["actualPriceBdt"] as? Number)?.toDouble()?.coerceAtLeast(0.0),
                category = (map["category"] as? String).orEmpty().ifBlank { "General" },
                purchased = (map["purchased"] as? Boolean) ?: false
            )
        }
        return BudgetPlan(
            id = doc.id,
            title = doc.getString("title")?.takeIf { it.isNotBlank() } ?: "Budget",
            budgetType = enumSafe(doc.getString("budgetType"), BudgetType.SHOPPING).name,
            channel = enumSafe(doc.getString("channel"), PaymentChannel.CASH).name,
            settled = doc.getBoolean("settled") ?: false,
            linkedTxId = doc.getString("linkedTxId")?.takeIf { it.isNotBlank() },
            items = parsedItems,
            note = doc.getString("note").orEmpty()
        )
    }

    private fun docToLoan(doc: DocumentSnapshot): LoanRecord? {
        if (!doc.exists()) return null
        return LoanRecord(
            id = doc.id,
            direction = enumSafe(doc.getString("direction"), LoanDirection.LENT).name,
            personName = doc.getString("personName")?.takeIf { it.isNotBlank() } ?: "Contact",
            personPhone = doc.getString("personPhone")?.takeIf { it.isNotBlank() },
            amountBdt = (doc.getDouble("amountBdt") ?: 0.0).coerceAtLeast(0.0),
            paidAmountBdt = (doc.getDouble("paidAmountBdt") ?: 0.0).coerceAtLeast(0.0),
            channel = enumSafe(doc.getString("channel"), PaymentChannel.CASH).name,
            settled = doc.getBoolean("settled") ?: false,
            dueTimeMillis = doc.getLong("dueTimeMillis") ?: System.currentTimeMillis(),
            reminderMinutesBefore = doc.getLong("reminderMinutesBefore") ?: 60L,
            reminderEnabled = doc.getBoolean("reminderEnabled") ?: true,
            note = doc.getString("note").orEmpty(),
            history = docToHistoryList(doc)
        )
    }

    private fun docToShopEntry(doc: DocumentSnapshot): ShopEntry? {
        if (!doc.exists()) return null
        return ShopEntry(
            id = doc.id,
            entryType = enumSafe(doc.getString("entryType"), ShopEntryType.DUE).name,
            customerName = doc.getString("customerName")?.takeIf { it.isNotBlank() } ?: "Customer",
            customerPhone = doc.getString("customerPhone")?.takeIf { it.isNotBlank() },
            itemSummary = doc.getString("itemSummary").orEmpty(),
            amountBdt = (doc.getDouble("amountBdt") ?: 0.0).coerceAtLeast(0.0),
            paidAmountBdt = (doc.getDouble("paidAmountBdt") ?: 0.0).coerceAtLeast(0.0),
            channel = enumSafe(doc.getString("channel"), PaymentChannel.CASH).name,
            settled = doc.getBoolean("settled") ?: false,
            dueTimeMillis = doc.getLong("dueTimeMillis") ?: System.currentTimeMillis(),
            reminderMinutesBefore = doc.getLong("reminderMinutesBefore") ?: 60L,
            reminderEnabled = doc.getBoolean("reminderEnabled") ?: true,
            note = doc.getString("note").orEmpty(),
            history = docToHistoryList(doc)
        )
    }

    private fun docToBook(doc: DocumentSnapshot): AccountBook? {
        if (!doc.exists()) return null
        val name = doc.getString("name")?.takeIf { it.isNotBlank() } ?: return null
        return AccountBook(
            id = doc.id,
            name = name,
            bookType = enumSafe(doc.getString("bookType"), BookType.BUSINESS).name,
            description = doc.getString("description").orEmpty(),
            archived = doc.getBoolean("archived") ?: false,
            updatedMillis = doc.getLong("updatedMillis") ?: System.currentTimeMillis()
        )
    }

    private fun docToBookEntry(doc: DocumentSnapshot): BookEntry? {
        if (!doc.exists()) return null
        val bookId = doc.getString("bookId")?.takeIf { it.isNotBlank() } ?: return null
        return BookEntry(
            id = doc.id,
            bookId = bookId,
            entryType = enumSafe(doc.getString("entryType"), BookEntryType.CASH_IN).name,
            titleOrPerson = doc.getString("titleOrPerson")?.takeIf { it.isNotBlank() } ?: "Entry",
            phone = doc.getString("phone")?.takeIf { it.isNotBlank() },
            amountBdt = (doc.getDouble("amountBdt") ?: 0.0).coerceAtLeast(0.0),
            paidAmountBdt = (doc.getDouble("paidAmountBdt") ?: 0.0).coerceAtLeast(0.0),
            settled = doc.getBoolean("settled") ?: false,
            channel = enumSafe(doc.getString("channel"), PaymentChannel.CASH).name,
            note = doc.getString("note").orEmpty(),
            entryTimeMillis = doc.getLong("entryTimeMillis") ?: System.currentTimeMillis(),
            history = docToHistoryList(doc)
        )
    }

    private fun docToSavings(doc: DocumentSnapshot): SavingsAccount? {
        if (!doc.exists()) return null
        val title = doc.getString("title")?.takeIf { it.isNotBlank() } ?: return null
        return SavingsAccount(
            id = doc.id,
            title = title,
            category = enumSafe(doc.getString("category"), SavingsCategory.BANK).name,
            institution = doc.getString("institution").orEmpty(),
            accountNumber = doc.getString("accountNumber").orEmpty(),
            balanceBdt = (doc.getDouble("balanceBdt") ?: 0.0).coerceAtLeast(0.0),
            targetBdt = (doc.getDouble("targetBdt") ?: 0.0).coerceAtLeast(0.0),
            goldQuantity = (doc.getDouble("goldQuantity") ?: 0.0).coerceAtLeast(0.0),
            goldUnit = enumSafe(doc.getString("goldUnit"), GoldUnit.NONE).name,
            interestRateNote = doc.getString("interestRateNote").orEmpty(),
            note = doc.getString("note").orEmpty(),
            updatedMillis = doc.getLong("updatedMillis") ?: System.currentTimeMillis(),
            history = docToHistoryList(doc)
        )
    }

    private fun docToCategory(doc: DocumentSnapshot): CategoryItem? {
        if (!doc.exists()) return null
        val name = doc.getString("name")?.takeIf { it.isNotBlank() } ?: return null
        return CategoryItem(
            id = doc.id,
            name = name,
            txType = enumSafe(doc.getString("txType"), TxType.EXPENSE).name
        )
    }

    private fun docToSavedItem(doc: DocumentSnapshot): SavedItemPreset? {
        if (!doc.exists()) return null
        val name = doc.getString("name")?.takeIf { it.isNotBlank() } ?: return null
        return SavedItemPreset(
            id = doc.id,
            name = name,
            defaultCategory = doc.getString("defaultCategory")?.takeIf { it.isNotBlank() } ?: "Grocery",
            lastPriceBdt = (doc.getDouble("lastPriceBdt") ?: 0.0).coerceAtLeast(0.0)
        )
    }

    private fun mergeRemotePrefs(doc: DocumentSnapshot, local: UserPreferences): UserPreferences {
        return local.copy(
            language = enumSafe(doc.getString("language"), local.langEnum()).name,
            themeStyle = enumSafe(doc.getString("themeStyle"), local.themeEnum()).name,
            darkMode = enumSafe(doc.getString("darkMode"), local.darkModeEnum()).name,
            fontChoice = enumSafe(doc.getString("fontChoice"), local.fontEnum()).name,
            fontScale = (doc.getDouble("fontScale")?.toFloat() ?: local.fontScale).coerceIn(0.85f, 1.35f),
            currency = enumSafe(doc.getString("currency"), local.currencyEnum()).name,
            biometricEnabled = doc.getBoolean("biometricEnabled") ?: local.biometricEnabled,
            swipeToDeleteEnabled = doc.getBoolean("swipeToDeleteEnabled") ?: local.swipeToDeleteEnabled,
            autoSyncEnabled = doc.getBoolean("autoSyncEnabled") ?: local.autoSyncEnabled,
            hideHomeAmounts = doc.getBoolean("hideHomeAmounts") ?: local.hideHomeAmounts,
            hideScreenshotAmounts = doc.getBoolean("hideScreenshotAmounts") ?: local.hideScreenshotAmounts,
            homeBlurLevelDp = (doc.getDouble("homeBlurLevelDp")?.toFloat() ?: local.homeBlurLevelDp).coerceIn(0f, 30f),
            lastBackupAt = maxOf(local.lastBackupAt, doc.getLong("lastBackupAt") ?: 0L),
            lastDriveBackupAt = maxOf(local.lastDriveBackupAt, doc.getLong("lastDriveBackupAt") ?: 0L),
            lastCloudSyncAt = maxOf(local.lastCloudSyncAt, doc.getLong("lastCloudSyncAt") ?: 0L)
        )
    }
}
