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
        .outerRule(BeforeLaunch { TestSupport.resetApp() })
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

}
