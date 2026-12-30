package com.moneytracker.app

import android.database.sqlite.SQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.moneytracker.app.TestSupport.u
import com.moneytracker.app.core.Dates
import com.moneytracker.app.core.MoneyFormatter
import com.moneytracker.app.data.CategoryInput
import com.moneytracker.app.data.FinanceRepository
import com.moneytracker.app.data.TxDraft
import com.moneytracker.app.data.db.AppDatabase
import com.moneytracker.app.data.db.RepeatEvery
import com.moneytracker.app.data.db.TxType
import com.moneytracker.app.domain.FinanceException
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** Repeating transactions, undo, hidden money in deleted categories, and upgrading an existing database. */
@RunWith(AndroidJUnit4::class)
class RecurringRepositoryTest {
    private val ctx = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var db: AppDatabase
    private lateinit var repo: FinanceRepository
    private val today = LocalDate.now()

    @Before fun setUp() {
        db = AppDatabase.inMemory(ctx)
        repo = FinanceRepository(db, { MoneyFormatter("OMR", 3) })
    }

    @After fun tearDown() = db.close()

    private fun at(d: LocalDate) = Dates.toMillis(d.atTime(0, 1))
    private fun draft(type: TxType, x: Double, cat: Long?, d: LocalDate, desc: String = "") =
        TxDraft(type, u(x), cat, null, desc, "", at(d))
    private suspend fun cat(name: String) = repo.createCategory(CategoryInput(name, "category", 1))

    @Test fun missedOccurrencesAreAddedOnceWithTheirOwnDates() = runBlocking<Unit> {
        val start = today.minusWeeks(3)
        repo.addRepeatingTransaction(draft(TxType.INCOME, 10.0, null, start, "Allowance"), RepeatEvery.WEEKLY)
        assertEquals(3, repo.applyDueRecurring())
        assertEquals("a second check adds nothing", 0, repo.applyDueRecurring())
        val s = repo.currentSnapshot()
        assertEquals(u(40.0), s.balances.total)
        assertEquals((0L..3L).map { today.minusWeeks(it) }, s.transactions.map { Dates.localDate(it.timestamp) })
        assertEquals(today.plusWeeks(1).toEpochDay(), s.recurring.single().nextDate)
    }

    @Test fun paymentWaitsUntilThereIsEnoughMoney() = runBlocking<Unit> {
        repo.addTransaction(draft(TxType.INCOME, 50.0, null, today.minusDays(10)))
        repo.addRepeatingTransaction(draft(TxType.EXPENSE, 40.0, null, today.minusDays(7), "Rent"), RepeatEvery.WEEKLY)
        assertEquals(0, repo.applyDueRecurring())
        var s = repo.currentSnapshot()
        assertEquals("nothing overdrawn", u(10.0), s.balances.total)
        assertEquals("still due", today.toEpochDay(), s.recurring.single().nextDate)

        repo.addTransaction(draft(TxType.INCOME, 100.0, null, today))
        assertEquals(1, repo.applyDueRecurring())
        s = repo.currentSnapshot()
        assertEquals(u(70.0), s.balances.total)
    }

    @Test fun laterSalaryCoversEarlierRentInTheSameCheck() = runBlocking<Unit> {
        repo.addTransaction(draft(TxType.INCOME, 30.0, null, today.minusDays(10)))
        repo.addRepeatingTransaction(draft(TxType.EXPENSE, 30.0, null, today.minusDays(8), "Rent"), RepeatEvery.WEEKLY)
        repo.addRepeatingTransaction(draft(TxType.INCOME, 5.0, null, today.minusDays(7), "Salary"), RepeatEvery.WEEKLY)
        val salary = repo.currentSnapshot().recurring.first { it.description == "Salary" }
        repo.setRecurringAmount(salary.id, u(100.0))
        assertEquals(2, repo.applyDueRecurring()) // rent (yesterday) + salary (today)
        assertEquals(u(75.0), repo.currentSnapshot().balances.total)
    }

    @Test fun pauseSkipAndDeletedCategory() = runBlocking<Unit> {
        val food = cat("Food")
        repo.addTransaction(draft(TxType.INCOME, 100.0, food, today.minusDays(20)))
        repo.addRepeatingTransaction(draft(TxType.EXPENSE, 5.0, food, today.minusWeeks(2), "Milk"), RepeatEvery.WEEKLY)
        val id = repo.currentSnapshot().recurring.single().id
        repo.setRecurringActive(id, false)
        assertEquals(0, repo.applyDueRecurring())
        repo.setRecurringActive(id, true)
        assertEquals("missed while paused is not caught up; today still counts", 1, repo.applyDueRecurring())
        repo.skipRecurring(id)
        assertEquals(today.plusWeeks(2).toEpochDay(), repo.currentSnapshot().recurring.single().nextDate)

        repo.deleteCategory(food)
        assertFalse(repo.currentSnapshot().recurring.single().active)
        try {
            repo.setRecurringActive(id, true)
            fail("cannot resume on a deleted category")
        } catch (e: FinanceException) {
            assertTrue(e.message!!.contains("Food"))
        }
        repo.deleteRecurring(id)
        assertTrue(repo.currentSnapshot().recurring.isEmpty())
    }

    @Test fun moneyNeverStaysHiddenInADeletedCategoryAndUndoRestoresExactly() = runBlocking<Unit> {
        val food = cat("Food")
        repo.addTransaction(draft(TxType.INCOME, 100.0, food, today))
        val lunch = repo.addTransaction(draft(TxType.EXPENSE, 20.0, food, today, "Lunch"))
        repo.deleteCategory(food)
        assertEquals(u(80.0), repo.currentSnapshot().balances.available)

        // Correcting an old expense frees 5: it must reach Available, not stay in the deleted category.
        repo.updateTransaction(lunch, draft(TxType.EXPENSE, 15.0, food, today, "Lunch"))
        var s = repo.currentSnapshot()
        assertEquals(0L, s.balances.of(food))
        assertEquals(u(85.0), s.balances.available)

        val before = s
        val deleted = repo.deleteTransaction(lunch)
        s = repo.currentSnapshot()
        assertEquals(u(100.0), s.balances.available)
        assertEquals(0L, s.balances.of(food))
        repo.restoreTransaction(deleted)
        s = repo.currentSnapshot()
        assertEquals(before.transactions.toSet(), s.transactions.toSet())
        assertEquals(before.balances.total, s.balances.total)
    }

    /** Someone updating from 1.0/1.1 keeps every category and transaction. */
    @Test fun databaseFromVersion1IsUpgradedWithoutLosingData() = runBlocking<Unit> {
        val name = "upgrade-test.db"
        ctx.deleteDatabase(name)
        val file = ctx.getDatabasePath(name).apply { parentFile!!.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { v1 ->
            v1.execSQL("CREATE TABLE `categories` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `icon` TEXT NOT NULL, `color` INTEGER NOT NULL, `monthlyLimit` INTEGER, `targetAmount` INTEGER, `targetDate` INTEGER, `archived` INTEGER NOT NULL, `sortOrder` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)")
            v1.execSQL("CREATE TABLE `transactions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `type` TEXT NOT NULL, `amount` INTEGER NOT NULL, `categoryId` INTEGER, `toCategoryId` INTEGER, `description` TEXT NOT NULL, `note` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT , FOREIGN KEY(`toCategoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )")
            for (c in listOf("categoryId", "toCategoryId", "timestamp")) {
                v1.execSQL("CREATE INDEX `index_transactions_$c` ON `transactions` (`$c`)")
            }
            v1.execSQL("INSERT INTO categories VALUES (1,'Savings','savings',5,NULL,500000,NULL,0,1,0)")
            v1.execSQL("INSERT INTO transactions VALUES (1,'INCOME',200000,NULL,NULL,'Salary','',1000,0,0)")
            v1.execSQL("INSERT INTO transactions VALUES (2,'TRANSFER',50000,NULL,1,'','',2000,0,0)")
            v1.version = 1
        }
        val upgraded = AppDatabase.build(ctx, name)
        val r = FinanceRepository(upgraded, { MoneyFormatter("OMR", 3) })
        val s = r.currentSnapshot()
        assertEquals(2, s.transactions.size)
        assertEquals("Savings", s.categories.single().name)
        assertEquals(u(200.0), s.balances.total)
        assertEquals(u(50.0), s.balances.of(1))
        r.addRepeatingTransaction(draft(TxType.INCOME, 1.0, null, today), RepeatEvery.MONTHLY)
        assertEquals(1, r.currentSnapshot().recurring.size)
        upgraded.close()
        ctx.deleteDatabase(name)
    }
}
