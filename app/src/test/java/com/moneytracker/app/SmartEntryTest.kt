package com.moneytracker.app

import com.moneytracker.app.Books.Companion.u
import com.moneytracker.app.core.TextSearch
import com.moneytracker.app.data.db.TxType
import com.moneytracker.app.domain.DailyAllowance
import com.moneytracker.app.domain.Ledger
import com.moneytracker.app.domain.Reports
import com.moneytracker.app.domain.Suggestions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SmartEntryTest {

    @Test fun searchIgnoresArabicSpellingVariantsAndDigits() {
        fun same(a: String, b: String) = assertEquals(TextSearch.normalize(a), TextSearch.normalize(b))
        same("أكل", "اكل")
        same("قهوة", "قهوه")
        same("مُصْرُوف", "مصروف")
        same("٥٠", "50")
        same("Coffee", "cOFFEE")
        assertTrue(TextSearch.normalize("مصروف · طعام").contains(TextSearch.normalize("طعام")))
    }

    @Test fun suggestsPastDescriptionsMostUsedFirst() {
        val b = Books()
        val food = b.cat("Food")
        b.income(100.0)
        fun spend(desc: String, cat: Long?, day: Int) {
            b.expense(1.0, cat, b.ts(2026, 11, day))
            b.txs[b.txs.lastIndex] = b.txs.last().copy(description = desc)
        }
        spend("Fuel", null, 2)
        spend("Coffee", null, 3)
        spend("coffee", food, 4)
        spend("", food, 5)
        val newestFirst = b.txs.sortedByDescending { it.timestamp }
        val all = Suggestions.descriptions(newestFirst, TxType.EXPENSE, "")
        assertEquals(listOf("coffee", "Fuel"), all.map { it.text })
        assertEquals("last place used", food, all[0].categoryId)
        assertEquals(2, all[0].uses)
        assertEquals(listOf("Fuel"), Suggestions.descriptions(newestFirst, TxType.EXPENSE, "fu").map { it.text })
        assertTrue("already typed in full", Suggestions.descriptions(newestFirst, TxType.EXPENSE, "Fuel").isEmpty())
        assertTrue(Suggestions.descriptions(newestFirst, TxType.INCOME, "").isEmpty())
    }

    private fun allowance(b: Books, day: Int): DailyAllowance? =
        Reports.dailyAllowance(b.txs, b.categories, Ledger.balances(b.txs), LocalDate.of(2026, 11, day), b.zone)

    @Test fun dailyAllowanceSharesWhatIsLeftOfTheMonth() {
        val b = Books()
        val goal = b.cat("Phone", target = 300.0)
        assertNull("no income yet", allowance(b, 1))
        b.income(300.0)
        b.transfer(60.0, null, goal)
        b.expense(40.0)
        // 300 - 40 spent - 60 saved = 200, over 20 days (11th..30th)
        assertEquals(DailyAllowance(u(10.0), 20), allowance(b, 11))
        assertEquals(DailyAllowance(u(200.0), 1), allowance(b, 30))
        b.expense(200.0)
        assertNull("nothing left", allowance(b, 11))
    }

    @Test fun dailyAllowanceIgnoresOlderSavings() {
        val b = Books()
        b.income(1000.0, at = b.ts(2026, 10, 1))
        b.income(100.0)
        assertEquals(u(10.0), allowance(b, 21)!!.perDay)
    }

    /** Buying the thing you saved for must not shrink the daily amount a second time. */
    @Test fun dailyAllowanceIsNotReducedByBuyingFromAGoal() {
        val b = Books()
        val phone = b.cat("Phone", target = 300.0)
        b.income(500.0)
        b.transfer(100.0, null, phone)
        b.expense(100.0, from = phone)
        // 500 - 100 set aside = 400, over 20 days; the phone was paid from the 100.
        assertEquals(DailyAllowance(u(20.0), 20), allowance(b, 11))

        val c = Books()
        val laptop = c.cat("Laptop", target = 600.0)
        c.income(600.0, to = laptop, at = c.ts(2026, 9, 1))
        c.income(500.0)
        c.expense(600.0, from = laptop)
        assertEquals(DailyAllowance(u(25.0), 20), allowance(c, 11))
    }
}
