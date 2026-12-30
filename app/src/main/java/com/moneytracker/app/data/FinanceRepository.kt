package com.moneytracker.app.data

import androidx.room.withTransaction
import com.moneytracker.app.core.Dates
import com.moneytracker.app.core.MoneyFormatter
import com.moneytracker.app.core.MoneyMath
import com.moneytracker.app.data.db.AppDatabase
import com.moneytracker.app.data.db.Category
import com.moneytracker.app.data.db.MoneyTransaction
import com.moneytracker.app.data.db.RecurringRule
import com.moneytracker.app.data.db.RepeatEvery
import com.moneytracker.app.data.db.TxType
import com.moneytracker.app.domain.Balances
import com.moneytracker.app.domain.FinanceException
import com.moneytracker.app.domain.Ledger
import com.moneytracker.app.domain.Recurrence
import com.moneytracker.app.domain.Validation
import com.moneytracker.app.i18n.EnStrings
import com.moneytracker.app.i18n.ArStrings
import com.moneytracker.app.i18n.S
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.time.LocalTime

/** Everything the UI needs, emitted again after every change in the database. */
data class FinanceSnapshot(
    val categories: List<Category>,
    val transactions: List<MoneyTransaction>,
    val recurring: List<RecurringRule> = emptyList(),
) {
    val balances: Balances by lazy { Ledger.balances(transactions) }
    val activeCategories: List<Category> by lazy { categories.filter { !it.archived } }
    private val byId: Map<Long, Category> by lazy { categories.associateBy { it.id } }
    fun category(id: Long?): Category? = id?.let { byId[it] }

    companion object {
        val EMPTY = FinanceSnapshot(emptyList(), emptyList())
    }
}

/** What the user entered in a transaction form. */
data class TxDraft(
    val type: TxType,
    val amount: Long,
    /** INCOME: destination, EXPENSE: source, TRANSFER: source. null = Available. */
    val categoryId: Long?,
    /** TRANSFER destination. null = Available. */
    val toCategoryId: Long? = null,
    val description: String = "",
    val note: String = "",
    val timestamp: Long,
)

data class CategoryInput(
    val name: String,
    val icon: String,
    val color: Int,
    val monthlyLimit: Long? = null,
    val targetAmount: Long? = null,
    val targetDate: LocalDate? = null,
)

/** Everything needed to put a deleted transaction back exactly as it was. */
data class DeletedTransaction(val transaction: MoneyTransaction, val autoReturnIds: List<Long>)

sealed interface DeleteCategoryResult {
    data object Deleted : DeleteCategoryResult
    data class Archived(val returnedToAvailable: Long) : DeleteCategoryResult
}

/**
 * Single entry point for every change to financial data.
 * Each operation runs inside one SQLite transaction and re-validates the whole ledger
 * before committing, so a failed check rolls everything back (atomic and consistent).
 */
class FinanceRepository(
    private val db: AppDatabase,
    private val formatter: () -> MoneyFormatter,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val categoryDao = db.categoryDao()
    private val txDao = db.transactionDao()
    private val recurringDao = db.recurringDao()
    private val recurringLock = Mutex()

    val snapshot: Flow<FinanceSnapshot> =
        combine(categoryDao.observeAll(), txDao.observeAll(), recurringDao.observeAll()) { c, t, r -> FinanceSnapshot(c, t, r) }

    suspend fun currentSnapshot(): FinanceSnapshot =
        FinanceSnapshot(categoryDao.getAll(), txDao.getAll(), recurringDao.getAll())

    suspend fun getTransaction(id: Long): MoneyTransaction? = txDao.get(id)

    suspend fun getCategory(id: Long): Category? = categoryDao.get(id)

    // ---------------------------------------------------------------- transactions

    suspend fun addTransaction(draft: TxDraft): Long = db.withTransaction {
        val normalized = validateDraft(draft, existing = null)
        val now = clock()
        val id = txDao.insert(
            MoneyTransaction(
                type = normalized.type,
                amount = normalized.amount,
                categoryId = normalized.categoryId,
                toCategoryId = normalized.toCategoryId,
                description = normalized.description,
                note = normalized.note,
                timestamp = normalized.timestamp,
                createdAt = now,
                updatedAt = now,
            )
        )
        ensureConsistent()
        id
    }

    suspend fun updateTransaction(id: Long, draft: TxDraft) = db.withTransaction {
        val existing = txDao.get(id) ?: throw FinanceException(S.txNotExists)
        val n = validateDraft(draft, existing)
        txDao.update(
            existing.copy(
                type = n.type,
                amount = n.amount,
                categoryId = n.categoryId,
                toCategoryId = n.toCategoryId,
                description = n.description,
                note = n.note,
                timestamp = n.timestamp,
                updatedAt = clock(),
            )
        )
        returnMoneyFromDeletedCategories()
        ensureConsistent()
    }

    suspend fun deleteTransaction(id: Long): DeletedTransaction = db.withTransaction {
        val existing = txDao.get(id) ?: throw FinanceException(S.txNotExists)
        txDao.delete(id)
        val returned = returnMoneyFromDeletedCategories()
        ensureConsistent()
        DeletedTransaction(existing, returned)
    }

    /** Undo of [deleteTransaction]. Refused if the money has been used in the meantime. */
    suspend fun restoreTransaction(deleted: DeletedTransaction) = db.withTransaction {
        deleted.autoReturnIds.forEach { txDao.delete(it) }
        for (cid in listOfNotNull(deleted.transaction.categoryId, deleted.transaction.toCategoryId)) {
            categoryDao.get(cid) ?: throw FinanceException(S.categoryNotExists)
        }
        txDao.insert(deleted.transaction)
        ensureConsistent()
    }

    /**
     * Editing or deleting an old transaction of a deleted category can leave money in it, where the
     * user could no longer see or use it. Any such money goes back to Available.
     */
    private suspend fun returnMoneyFromDeletedCategories(): List<Long> {
        val balances = Ledger.balances(txDao.getAll())
        val now = clock()
        return categoryDao.getAll().filter { it.archived && balances.of(it.id) > 0 }.map { c ->
            txDao.insert(
                MoneyTransaction(
                    type = TxType.TRANSFER,
                    amount = balances.of(c.id),
                    categoryId = c.id,
                    toCategoryId = null,
                    description = S.returnedFrom(c.name),
                    timestamp = now,
                    createdAt = now,
                    updatedAt = now,
                )
            )
        }
    }

    // ---------------------------------------------------------------- repeating transactions

    /** Records [draft] now and repeats it from its date on. */
    suspend fun addRepeatingTransaction(draft: TxDraft, every: RepeatEvery): Long = db.withTransaction {
        val txId = addTransaction(draft)
        val saved = txDao.get(txId)!!
        val anchor = Dates.localDate(saved.timestamp)
        recurringDao.insert(
            RecurringRule(
                type = saved.type,
                amount = saved.amount,
                categoryId = saved.categoryId,
                toCategoryId = saved.toCategoryId,
                description = saved.description,
                note = saved.note,
                frequency = every,
                anchorDate = anchor.toEpochDay(),
                nextDate = Recurrence.nextAfter(anchor, every, anchor).toEpochDay(),
                createdAt = clock(),
            )
        )
    }

    /**
     * Records every occurrence that is due up to [today] and returns how many were added.
     * An occurrence that would overdraw a place stays due and is tried again next time
     * (also later in the same run: a salary may arrive after the rent was due).
     */
    suspend fun applyDueRecurring(today: LocalDate = LocalDate.now()): Int = recurringLock.withLock {
        db.withTransaction { returnMoneyFromDeletedCategories() }
        var added = 0
        do {
            var progressed = false
            val blocked = HashSet<Long>()
            while (added < MAX_DUE_PER_RUN) {
                val rule = recurringDao.getAll()
                    .filter { it.active && it.nextDate <= today.toEpochDay() && it.id !in blocked }
                    .minWithOrNull(
                        compareBy<RecurringRule> { it.nextDate }
                            .thenBy { if (it.type == TxType.INCOME) 0 else if (it.type == TxType.TRANSFER) 1 else 2 }
                            .thenBy { it.id }
                    ) ?: break
                if (recordOccurrence(rule)) {
                    added++
                    progressed = true
                } else {
                    blocked += rule.id
                }
            }
        } while (progressed && blocked.isNotEmpty() && added < MAX_DUE_PER_RUN)
        added
    }

    private suspend fun recordOccurrence(rule: RecurringRule): Boolean = try {
        db.withTransaction {
            val date = LocalDate.ofEpochDay(rule.nextDate)
            val at = minOf(clock(), Dates.toMillis(date.atTime(LocalTime.of(9, 0))))
            addTransaction(
                TxDraft(rule.type, rule.amount, rule.categoryId, rule.toCategoryId, rule.description, rule.note, at)
            )
            recurringDao.update(rule.copy(nextDate = following(rule, date)))
        }
        true
    } catch (e: FinanceException) {
        false
    }

    private fun following(rule: RecurringRule, after: LocalDate): Long =
        Recurrence.nextAfter(LocalDate.ofEpochDay(rule.anchorDate), rule.frequency, after).toEpochDay()

    private suspend fun rule(id: Long): RecurringRule =
        recurringDao.get(id) ?: throw FinanceException(S.recurringNotExists)

    /** Pauses or resumes. Occurrences missed while paused are not added afterwards. */
    suspend fun setRecurringActive(id: Long, active: Boolean) = db.withTransaction {
        val r = rule(id)
        if (!active) {
            recurringDao.update(r.copy(active = false))
        } else {
            for (cid in listOfNotNull(r.categoryId, r.toCategoryId)) {
                val c = categoryDao.get(cid) ?: throw FinanceException(S.categoryNotExists)
                if (c.archived) throw FinanceException(S.recurringCategoryDeleted(c.name))
            }
            val yesterday = LocalDate.now().minusDays(1)
            val next = if (r.nextDate <= yesterday.toEpochDay()) following(r, yesterday) else r.nextDate
            recurringDao.update(r.copy(active = true, nextDate = next))
        }
    }

    suspend fun setRecurringAmount(id: Long, amount: Long) = db.withTransaction {
        if (amount <= 0) throw FinanceException(S.amountGtZero)
        if (amount > MoneyMath.MAX_AMOUNT) throw FinanceException(S.amountTooLarge)
        recurringDao.update(rule(id).copy(amount = amount))
    }

    /** Leaves out the next occurrence only. */
    suspend fun skipRecurring(id: Long) = db.withTransaction {
        val r = rule(id)
        recurringDao.update(r.copy(nextDate = following(r, LocalDate.ofEpochDay(r.nextDate))))
    }

    suspend fun deleteRecurring(id: Long) = recurringDao.delete(id)

    private suspend fun validateDraft(draft: TxDraft, existing: MoneyTransaction?): TxDraft {
        if (draft.amount <= 0) throw FinanceException(S.amountGtZero)
        if (draft.amount > MoneyMath.MAX_AMOUNT) throw FinanceException(S.amountTooLarge)
        val endOfToday = Dates.startOfDay(LocalDate.now().plusDays(1))
        if (draft.timestamp >= endOfToday) throw FinanceException(S.futureDate)
        if (draft.description.length > 80) throw FinanceException(S.descTooLong)
        if (draft.note.length > 500) throw FinanceException(S.noteTooLong)

        val normalized = when (draft.type) {
            TxType.INCOME, TxType.EXPENSE -> draft.copy(toCategoryId = null)
            TxType.TRANSFER -> {
                if (draft.categoryId == draft.toCategoryId) {
                    throw FinanceException(S.chooseTwoPlaces)
                }
                draft
            }
        }.copy(description = draft.description.trim(), note = draft.note.trim())

        for (cid in listOfNotNull(normalized.categoryId, normalized.toCategoryId)) {
            val c = categoryDao.get(cid) ?: throw FinanceException(S.categoryNotExists)
            val alreadyLinked = existing != null && (existing.categoryId == cid || existing.toCategoryId == cid)
            if (c.archived && !alreadyLinked) {
                throw FinanceException(S.categoryWasDeleted(c.name))
            }
        }
        return normalized
    }

    private suspend fun ensureConsistent() {
        val problem = Validation.balanceProblem(categoryDao.getAll(), txDao.getAll(), formatter())
        if (problem != null) throw FinanceException(problem)
    }

    // ---------------------------------------------------------------- categories

    suspend fun createCategory(input: CategoryInput, initialAllocation: Long = 0): Long = db.withTransaction {
        val clean = validateCategory(input, excludeId = 0)
        val now = clock()
        val id = categoryDao.insert(
            Category(
                name = clean.name,
                icon = clean.icon,
                color = clean.color,
                monthlyLimit = clean.monthlyLimit,
                targetAmount = clean.targetAmount,
                targetDate = clean.targetDate?.toEpochDay(),
                sortOrder = categoryDao.maxSortOrder() + 1,
                createdAt = now,
            )
        )
        if (initialAllocation > 0) {
            if (initialAllocation > MoneyMath.MAX_AMOUNT) throw FinanceException(S.amountTooLarge)
            txDao.insert(
                MoneyTransaction(
                    type = TxType.TRANSFER,
                    amount = initialAllocation,
                    categoryId = null,
                    toCategoryId = id,
                    description = S.allocatedTo(clean.name),
                    timestamp = now,
                    createdAt = now,
                    updatedAt = now,
                )
            )
        }
        ensureConsistent()
        id
    }

    suspend fun updateCategory(id: Long, input: CategoryInput) = db.withTransaction {
        val existing = categoryDao.get(id) ?: throw FinanceException(S.categoryNotExists)
        val clean = validateCategory(input, excludeId = id)
        categoryDao.update(
            existing.copy(
                name = clean.name,
                icon = clean.icon,
                color = clean.color,
                monthlyLimit = clean.monthlyLimit,
                targetAmount = clean.targetAmount,
                targetDate = clean.targetDate?.toEpochDay(),
            )
        )
    }

    private suspend fun validateCategory(input: CategoryInput, excludeId: Long): CategoryInput {
        val name = input.name.trim().replace(Regex("\\s+"), " ")
        if (name.isEmpty()) throw FinanceException(S.enterName)
        if (name.length > 40) throw FinanceException(S.nameTooLong)
        if (name.equals(EnStrings.available, ignoreCase = true) || name == ArStrings.available) {
            throw FinanceException(S.availableReserved)
        }
        if (categoryDao.countActiveWithName(name, excludeId) > 0) {
            throw FinanceException(S.categoryExists(name))
        }
        if (input.monthlyLimit != null && input.monthlyLimit <= 0) {
            throw FinanceException(S.limitGtZero)
        }
        if (input.targetAmount != null && input.targetAmount <= 0) {
            throw FinanceException(S.targetGtZero)
        }
        return input.copy(name = name)
    }

    /**
     * Categories without history are removed completely. Categories with history are archived:
     * their remaining balance is returned to Available (recorded as a transfer) and their
     * past transactions stay intact so historical reports remain correct.
     */
    suspend fun deleteCategory(id: Long): DeleteCategoryResult = db.withTransaction {
        val c = categoryDao.get(id) ?: throw FinanceException(S.categoryNotExists)
        if (txDao.countForCategory(id) == 0) {
            recurringDao.deleteForCategory(id)
            categoryDao.delete(id)
            return@withTransaction DeleteCategoryResult.Deleted
        }
        val balance = Ledger.balances(txDao.getAll()).of(id)
        if (balance > 0) {
            val now = clock()
            txDao.insert(
                MoneyTransaction(
                    type = TxType.TRANSFER,
                    amount = balance,
                    categoryId = id,
                    toCategoryId = null,
                    description = S.returnedFrom(c.name),
                    timestamp = now,
                    createdAt = now,
                    updatedAt = now,
                )
            )
        }
        categoryDao.update(c.copy(archived = true))
        recurringDao.pauseForCategory(id)
        ensureConsistent()
        DeleteCategoryResult.Archived(balance.coerceAtLeast(0))
    }

    suspend fun restoreCategory(id: Long) = db.withTransaction {
        val c = categoryDao.get(id) ?: throw FinanceException(S.categoryNotExists)
        if (categoryDao.countActiveWithName(c.name, id) > 0) {
            throw FinanceException(S.activeExists(c.name))
        }
        categoryDao.update(c.copy(archived = false, sortOrder = categoryDao.maxSortOrder() + 1))
    }

    // ---------------------------------------------------------------- bulk

    suspend fun resetAll() = db.withTransaction {
        recurringDao.deleteAll()
        txDao.deleteAll()
        categoryDao.deleteAll()
    }

    /** Replaces all data atomically (used by restore). Validated before anything is deleted. */
    suspend fun replaceAll(
        categories: List<Category>,
        transactions: List<MoneyTransaction>,
        recurring: List<RecurringRule> = emptyList(),
    ) {
        Validation.balanceProblem(categories, transactions, formatter())?.let {
            throw FinanceException(S.backupInconsistent(it))
        }
        db.withTransaction {
            recurringDao.deleteAll()
            txDao.deleteAll()
            categoryDao.deleteAll()
            categoryDao.insertAll(categories)
            txDao.insertAll(transactions)
            recurringDao.insertAll(recurring)
            ensureConsistent()
        }
    }

    private companion object {
        /** Safety net against a runaway catch-up (e.g. the phone's clock was far in the future). */
        const val MAX_DUE_PER_RUN = 500
    }
}
