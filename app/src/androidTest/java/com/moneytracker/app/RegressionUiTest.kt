package com.moneytracker.app

import android.content.Intent
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.moneytracker.app.TestSupport.u
import com.moneytracker.app.core.Dates
import com.moneytracker.app.data.CategoryInput
import com.moneytracker.app.data.TxDraft
import com.moneytracker.app.data.db.RepeatEvery
import com.moneytracker.app.data.db.TxType
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import java.time.LocalDate

/** One test per bug fixed in 1.2.0, plus the new features, driven through the real UI. */
@RunWith(AndroidJUnit4::class)
class RegressionUiTest {
    private val rule = createAndroidComposeRule<MainActivity>()

    @get:Rule val chain: RuleChain = RuleChain
        .outerRule(RetryHarnessRace())
        .around(BeforeLaunch { TestSupport.resetApp() })
        .around(ScreenshotOnFailure())
        .around(rule)

    private val fin get() = TestSupport.container.finance
    private val now get() = System.currentTimeMillis() - 60_000
    private fun snapshot() = runBlocking { fin.currentSnapshot() }
    private fun add(type: TxType, x: Double, cat: Long? = null, desc: String = "") =
        runBlocking { fin.addTransaction(TxDraft(type, u(x), cat, null, desc, "", now)) }

    @Before fun setUp() = rule.waitForIdle()
    @After fun tearDown() = TestSupport.resetData()

    private fun click(tag: String) {
        rule.waitForTag(tag)
        rule.onNodeWithTag(tag, useUnmergedTree = true).performClick()
        rule.waitForIdle()
    }

    private fun scrollHome(tag: String) {
        rule.waitForTag("homeList")
        rule.waitUntil(10_000) {
            runCatching { rule.onNodeWithTag("homeList").performScrollToNode(hasTestTag(tag)) }.isSuccess
        }
    }

    @Test fun homeTabReturnsHomeAfterOpeningAnotherTabFromACard() {
        scrollHome("monthCard")
        click("monthCard")
        rule.waitForTag("monthSummary")
        click("nav_home")
        rule.waitForTag("homeList") // used to jump straight back to Statistics
        rule.waitForTagGone("monthSummary")

        click("nav_settings")
        rule.waitForTag("settingsList")
        rule.onNodeWithTag("settingsList").performScrollToNode(androidx.compose.ui.test.hasText("Monthly PDF report"))
        rule.onNodeWithText("Monthly PDF report").performClick()
        rule.waitForTag("monthSummary")
        click("nav_settings")
        rule.waitForTag("settingsList")
        rule.waitForTagGone("monthSummary")
    }

    @Test fun doubleTappingBackNeverLeavesABlankScreen() {
        click("quickExpense")
        rule.waitForTag("amountField")
        rule.mainClock.autoAdvance = false
        repeat(2) {
            rule.onNodeWithContentDescription("Back").performClick()
            rule.mainClock.advanceTimeByFrame()
        }
        rule.mainClock.autoAdvance = true
        rule.waitForTag("homeList")
        rule.waitForTagGone("amountField")
        rule.waitForTag("totalBalance")
    }

    @Test fun doubleTappingSaveRecordsOnce() {
        click("quickIncome")
        rule.waitForTag("amountField")
        rule.onNodeWithTag("amountField").performTextReplacement("0,500")
        rule.waitForText("= 0.500 OMR")
        rule.onNodeWithTag("saveButton").performScrollTo()
        rule.mainClock.autoAdvance = false
        repeat(3) {
            runCatching { rule.onNodeWithTag("saveButton").performClick() }
            rule.mainClock.advanceTimeByFrame()
        }
        rule.mainClock.autoAdvance = true
        rule.waitForTagGone("amountField")
        rule.waitForTagText("totalBalance", "0.500 OMR")
        assertEquals(1, snapshot().transactions.size)
    }

    @Test fun deletedTransactionCanBeUndoneAndAddedAgain() {
        val id = add(TxType.INCOME, 30.0, desc = "Gift")
        click("nav_activity")
        click("txRow_$id")
        click("detailDelete")
        click("confirmButton")
        rule.waitForText("Undo")
        assertTrue(snapshot().transactions.isEmpty())
        rule.onNodeWithText("Undo").performClick()
        rule.waitUntil(10_000) { snapshot().transactions.singleOrNull()?.id == id }

        click("txRow_$id")
        click("detailDuplicate")
        rule.waitForTagText("amountField", "30")
        rule.onNodeWithTag("saveButton").performScrollTo().performClick()
        rule.waitForTagGone("amountField")
        rule.waitUntil(10_000) { snapshot().transactions.size == 2 }
        assertEquals(u(60.0), snapshot().balances.total)
    }

    @Test fun repeatingTransactionFromStartToFinish() {
        click("nav_settings")
        click("recurringSetting")
        click("newRecurringFab")
        rule.waitForTag("amountField")
        click("type_INCOME")
        rule.onNodeWithTag("amountField").performTextReplacement("120")
        rule.onNodeWithTag("descriptionField").performScrollTo().performTextInput("Allowance")
        rule.onNodeWithTag("saveButton").performScrollTo().performClick()
        rule.waitForTagGone("amountField")
        rule.waitForTag("rule_Allowance")
        val r = snapshot().recurring.single()
        assertEquals(RepeatEvery.MONTHLY, r.frequency)
        assertEquals(LocalDate.now().plusMonths(1).toEpochDay(), r.nextDate)
        assertEquals(u(120.0), snapshot().balances.total)

        click("ruleAmount_Allowance")
        rule.waitForTag("ruleAmountField")
        rule.onNodeWithTag("ruleAmountField").performTextReplacement("150")
        click("ruleAmountSave")
        rule.waitUntil(10_000) { snapshot().recurring.single().amount == u(150.0) }
        click("ruleActive_Allowance")
        rule.waitUntil(10_000) { !snapshot().recurring.single().active }
        click("ruleDelete_Allowance")
        click("confirmButton")
        rule.waitUntil(10_000) { snapshot().recurring.isEmpty() }
        assertEquals("history stays", 1, snapshot().transactions.size)
    }

    @Test fun suggestionFillsDescriptionAndCategory() {
        val food = runBlocking { fin.createCategory(CategoryInput("Food", "restaurant", 0xFFF59E0B.toInt())) }
        add(TxType.INCOME, 50.0, food, "Pocket")
        add(TxType.EXPENSE, 2.0, food, "Karak")
        click("quickExpense")
        rule.waitForTag("hint_Karak")
        rule.onNodeWithTag("amountField").performTextReplacement("1")
        rule.onNodeWithTag("hint_Karak").performScrollTo().performClick()
        rule.onNodeWithTag("saveButton").performScrollTo().performClick()
        rule.waitForTagGone("amountField")
        val t = snapshot().transactions.first()
        assertEquals("Karak", t.description)
        assertEquals(food, t.categoryId)
    }

    @Test fun calendarAddsOnTheChosenDay() {
        val first = LocalDate.now().withDayOfMonth(1)
        rule.onNodeWithContentDescription("Calendar").performClick()
        click("day_$first")
        click("addOnDay")
        rule.waitForTag("amountField")
        click("type_INCOME")
        rule.onNodeWithTag("amountField").performTextReplacement("7")
        rule.onNodeWithTag("saveButton").performScrollTo().performClick()
        rule.waitForTagGone("amountField")
        assertEquals(first, Dates.localDate(snapshot().transactions.single().timestamp))
    }

    @Test fun searchUnderstandsArabicSpelling() {
        add(TxType.INCOME, 50.0, desc = "راتب")
        add(TxType.EXPENSE, 3.0, desc = "قهوة الصباح")
        click("nav_activity")
        rule.waitForText("راتب")
        rule.onNodeWithTag("searchField").performTextInput("قهوه")
        rule.waitForTextGone("راتب")
        rule.waitForText("قهوة الصباح")
        rule.onNodeWithTag("searchField").performTextClearance()
        rule.onNodeWithTag("searchField").performTextInput("٥٠")
        rule.waitForTextGone("قهوة الصباح")
        rule.waitForText("راتب")
    }

    @Test fun deletingACategoryTellsWhereTheMoneyWent() {
        val food = runBlocking { fin.createCategory(CategoryInput("Food", "restaurant", 0xFFF59E0B.toInt())) }
        add(TxType.INCOME, 40.0, food)
        click("nav_money")
        rule.waitForTag("suggest_Savings") // remaining suggestions stay after the first category
        click("fund_Food")
        click("deleteCategory")
        click("confirmButton")
        rule.waitForText("40.000 OMR returned to Available", substring = true)
        rule.waitForTag("fundsList")
    }

    @Test fun launcherShortcutOpensTheForm() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        rule.activityRule.scenario.onActivity {
            InstrumentationRegistry.getInstrumentation().callActivityOnNewIntent(
                it, Intent(ctx, MainActivity::class.java).putExtra(MainActivity.EXTRA_QUICK_ADD, "INCOME"),
            )
        }
        rule.waitForTag("amountField")
        rule.waitForText("Salary") // income suggestions
    }
}
