# CI summary

Gradle build + unit tests exit code: `0`

## JVM unit tests


| Suite | Tests | Failed |
|---|---:|---:|
| BackupCodecTest | 6 | 0 |
| LedgerTest | 11 | 0 |
| LocalizationTest | 4 | 0 |
| MoneyFormatterTest | 10 | 0 |
| RecurrenceTest | 3 | 0 |
| ReportsTest | 9 | 0 |
| SmartEntryTest | 5 | 0 |

**48/48 passed**

## Device tests (Android emulator)

| Suite | Result | Detail |
|---|---|---|
| repository | PASS | 9 passed, 0 failed |
| recurring_and_upgrade | PASS | 6 passed, 0 failed |
| ui_flows | PASS | 10 passed, 0 failed |
| ui_regressions | PASS | 10 passed, 0 failed |
| language_first_launch | PASS | 1 passed, 0 failed |
| language_switch | PASS | 1 passed, 0 failed |
| arabic_flows | PASS | 4 passed, 0 failed |
| screens_phone | PASS | 1 passed, 0 failed |
| screens_phone_ar | PASS | 1 passed, 0 failed |
| screens_small | PASS | 1 passed, 0 failed |
| screens_small_ar | PASS | 1 passed, 0 failed |
| screens_tablet | PASS | 1 passed, 0 failed |
| persist_write | PASS | 1 passed, 0 failed |
| persist_after_force_stop | PASS | 1 passed, 0 failed |
| persist_after_reboot | PASS | 1 passed, 0 failed |
| release_apk_smoke | PASS | 20 passed, 0 failed |

<details><summary>android-version.txt</summary>

```
14

```
</details>

<details><summary>arabic_flows.txt</summary>

```
PASS   ArabicFlowTest#arabicStatisticsAndSettingsRender
PASS   ArabicFlowTest#incomeAllocateSpendInArabic
PASS   ArabicFlowTest#arabicCurrencySymbolAndRepeatingTransactions
PASS   ArabicFlowTest#arabicValidationMessages
4 passed, 0 failed

```
</details>

<details><summary>boot_after_reboot.txt</summary>

```
1

```
</details>

<details><summary>install.txt</summary>

```
Performing Streamed Install
Success
Performing Streamed Install
Success

```
</details>

<details><summary>language_first_launch.txt</summary>

```
PASS   FirstLaunchLanguageTest#pickerAppearsAndChoosingArabicApplies
1 passed, 0 failed

```
</details>

<details><summary>language_switch.txt</summary>

```
PASS   LanguageSwitchTest#switchEnglishToArabicAndBack
1 passed, 0 failed

```
</details>

<details><summary>persist_after_force_stop.txt</summary>

```
PASS   PersistenceVerifyTest#dataIsStillThere
1 passed, 0 failed

```
</details>

<details><summary>persist_after_reboot.txt</summary>

```
PASS   PersistenceVerifyTest#dataIsStillThere
1 passed, 0 failed

```
</details>

<details><summary>persist_write.txt</summary>

```
PASS   PersistenceWriteTest#writeKnownData
1 passed, 0 failed

```
</details>

<details><summary>recurring_and_upgrade.txt</summary>

```
PASS   RecurringRepositoryTest#pauseSkipAndDeletedCategory
PASS   RecurringRepositoryTest#moneyNeverStaysHiddenInADeletedCategoryAndUndoRestoresExactly
PASS   RecurringRepositoryTest#paymentWaitsUntilThereIsEnoughMoney
PASS   RecurringRepositoryTest#databaseFromVersion1IsUpgradedWithoutLosingData
PASS   RecurringRepositoryTest#missedOccurrencesAreAddedOnceWithTheirOwnDates
PASS   RecurringRepositoryTest#laterSalaryCoversEarlierRentInTheSameCheck
6 passed, 0 failed

```
</details>

<details><summary>release-install.txt</summary>

```
Performing Streamed Install
Success

```
</details>

<details><summary>release_smoke.txt</summary>

```
PASS first launch shows the language picker (English / Arabic)
PASS release app launches and shows the dashboard
PASS quick 'Income' action found
PASS add transaction screen opens
PASS save button found
PASS income saved through release build (dashboard shows 250.000 OMR)
PASS tab 'Activity' opens and app is alive
PASS tab 'My Money' opens and app is alive
PASS tab 'Statistics' opens and app is alive
PASS tab 'Settings' opens and app is alive
PASS tab 'Home' opens and app is alive
PASS data still there after force-stop + relaunch
PASS language picker not shown again
PASS Arabic option present in Settings
PASS interface switched to Arabic (الإعدادات / الرئيسية)
PASS Arabic dashboard shows the balance
PASS Arabic is remembered after restart
PASS switched back to English
PASS still alive after language switches
PASS no crash recorded in logcat
20 passed, 0 failed

```
</details>

<details><summary>repository.txt</summary>

```
PASS   FinanceRepositoryTest#editRecalculatesAndDeleteReverses
PASS   FinanceRepositoryTest#backupRoundTripAndInvalidRestoreKeepsData
PASS   FinanceRepositoryTest#fileDatabaseSurvivesReopen
PASS   FinanceRepositoryTest#categoryLifecycle
PASS   FinanceRepositoryTest#noDuplicates
PASS   FinanceRepositoryTest#deletingAllocatedIncomeIsRejected
PASS   FinanceRepositoryTest#specScenario
PASS   FinanceRepositoryTest#backupManagerFilesCsvAndPdf
PASS   FinanceRepositoryTest#rejectsInvalidOperationsAtomically
9 passed, 0 failed

```
</details>

<details><summary>screen.txt</summary>

```
Physical size: 1080x2400

```
</details>

<details><summary>screens_phone.txt</summary>

```
PASS   ScreenshotTour#tour
1 passed, 0 failed

```
</details>

<details><summary>screens_phone_ar.txt</summary>

```
PASS   ScreenshotTour#tour
1 passed, 0 failed

```
</details>

<details><summary>screens_small.txt</summary>

```
PASS   ScreenshotTour#tour
1 passed, 0 failed

```
</details>

<details><summary>screens_small_ar.txt</summary>

```
PASS   ScreenshotTour#tour
1 passed, 0 failed

```
</details>

<details><summary>screens_tablet.txt</summary>

```
PASS   ScreenshotTour#tour
1 passed, 0 failed

```
</details>

<details><summary>ui_flows.txt</summary>

```
PASS   UiFlowTest#calendarShowsTransactionsOfSelectedDay
PASS   UiFlowTest#monthlyReportShowsTheSelectedMonthOnly
PASS   UiFlowTest#searchAndFilterTransactions
PASS   UiFlowTest#transferBudgetAndGoalFlows
PASS   UiFlowTest#currentMoneyAddAndSubtract
PASS   UiFlowTest#addIncomeAllocateAndSpendThroughUi
PASS   UiFlowTest#deletingCategoryReturnsMoneyAndKeepsHistory
PASS   UiFlowTest#themeAndCurrencySettings
PASS   UiFlowTest#editAndDeleteTransactionFromHistory
PASS   UiFlowTest#invalidInputsAreRejectedAndNothingIsSaved
10 passed, 0 failed

```
</details>

<details><summary>ui_regressions.txt</summary>

```
PASS   RegressionUiTest#doubleTappingSaveRecordsOnce
PASS   RegressionUiTest#launcherShortcutOpensTheForm
PASS   RegressionUiTest#calendarAddsOnTheChosenDay
PASS   RegressionUiTest#repeatingTransactionFromStartToFinish
PASS   RegressionUiTest#searchUnderstandsArabicSpelling
PASS   RegressionUiTest#doubleTappingBackNeverLeavesABlankScreen
PASS   RegressionUiTest#deletedTransactionCanBeUndoneAndAddedAgain
PASS   RegressionUiTest#suggestionFillsDescriptionAndCategory
PASS   RegressionUiTest#homeTabReturnsHomeAfterOpeningAnotherTabFromACard
PASS   RegressionUiTest#deletingACategoryTellsWhereTheMoneyWent
10 passed, 0 failed

```
</details>

## Screenshots (78)

- device/screens/files/screenshots/phone_01_home.png
- device/screens/files/screenshots/phone_02_home_spending.png
- device/screens/files/screenshots/phone_03_add_expense.png
- device/screens/files/screenshots/phone_04_transactions.png
- device/screens/files/screenshots/phone_05_transaction_detail.png
- device/screens/files/screenshots/phone_06_calendar.png
- device/screens/files/screenshots/phone_07_my_money.png
- device/screens/files/screenshots/phone_08_category_detail.png
- device/screens/files/screenshots/phone_09_goals.png
- device/screens/files/screenshots/phone_10_budgets.png
- device/screens/files/screenshots/phone_11_statistics.png
- device/screens/files/screenshots/phone_12_statistics_charts.png
- device/screens/files/screenshots/phone_13_insights.png
- device/screens/files/screenshots/phone_14_monthly.png
- device/screens/files/screenshots/phone_15_monthly_categories.png
- device/screens/files/screenshots/phone_16_settings.png
- device/screens/files/screenshots/phone_17_current_money.png
- device/screens/files/screenshots/phone_18_home_dark.png
- device/screens/files/screenshots/phone_19_statistics_dark.png
- device/screens/files/screenshots/phone_20_my_money_dark.png
- device/screens/files/screenshots/phone_21_recurring.png
- device/screens/files/screenshots/phone_ar_01_home.png
- device/screens/files/screenshots/phone_ar_02_home_spending.png
- device/screens/files/screenshots/phone_ar_03_add_expense.png
- device/screens/files/screenshots/phone_ar_04_transactions.png
- device/screens/files/screenshots/phone_ar_05_transaction_detail.png
- device/screens/files/screenshots/phone_ar_06_calendar.png
- device/screens/files/screenshots/phone_ar_07_my_money.png
- device/screens/files/screenshots/phone_ar_08_category_detail.png
- device/screens/files/screenshots/phone_ar_09_goals.png
- device/screens/files/screenshots/phone_ar_10_budgets.png
- device/screens/files/screenshots/phone_ar_11_statistics.png
- device/screens/files/screenshots/phone_ar_12_statistics_charts.png
- device/screens/files/screenshots/phone_ar_13_insights.png
- device/screens/files/screenshots/phone_ar_14_monthly.png
- device/screens/files/screenshots/phone_ar_15_monthly_categories.png
- device/screens/files/screenshots/phone_ar_16_settings.png
- device/screens/files/screenshots/phone_ar_17_current_money.png
- device/screens/files/screenshots/phone_ar_18_home_dark.png
- device/screens/files/screenshots/phone_ar_19_statistics_dark.png
- device/screens/files/screenshots/phone_ar_20_my_money_dark.png
- device/screens/files/screenshots/phone_ar_21_recurring.png
- device/screens/files/screenshots/small_01_home.png
- device/screens/files/screenshots/small_02_home_spending.png
- device/screens/files/screenshots/small_03_add_expense.png
- device/screens/files/screenshots/small_04_transactions.png
- device/screens/files/screenshots/small_07_my_money.png
- device/screens/files/screenshots/small_09_goals.png
- device/screens/files/screenshots/small_10_budgets.png
- device/screens/files/screenshots/small_11_statistics.png
- device/screens/files/screenshots/small_12_statistics_charts.png
- device/screens/files/screenshots/small_14_monthly.png
- device/screens/files/screenshots/small_15_monthly_categories.png
- device/screens/files/screenshots/small_16_settings.png
- device/screens/files/screenshots/small_ar_01_home.png
- device/screens/files/screenshots/small_ar_02_home_spending.png
- device/screens/files/screenshots/small_ar_03_add_expense.png
- device/screens/files/screenshots/small_ar_04_transactions.png
- device/screens/files/screenshots/small_ar_07_my_money.png
- device/screens/files/screenshots/small_ar_09_goals.png
- device/screens/files/screenshots/small_ar_10_budgets.png
- device/screens/files/screenshots/small_ar_11_statistics.png
- device/screens/files/screenshots/small_ar_12_statistics_charts.png
- device/screens/files/screenshots/small_ar_14_monthly.png
- device/screens/files/screenshots/small_ar_15_monthly_categories.png
- device/screens/files/screenshots/small_ar_16_settings.png
- device/screens/files/screenshots/tablet_01_home.png
- device/screens/files/screenshots/tablet_02_home_spending.png
- device/screens/files/screenshots/tablet_03_add_expense.png
- device/screens/files/screenshots/tablet_04_transactions.png
- device/screens/files/screenshots/tablet_07_my_money.png
- device/screens/files/screenshots/tablet_09_goals.png
- device/screens/files/screenshots/tablet_10_budgets.png
- device/screens/files/screenshots/tablet_11_statistics.png
- device/screens/files/screenshots/tablet_12_statistics_charts.png
- device/screens/files/screenshots/tablet_14_monthly.png
- device/screens/files/screenshots/tablet_15_monthly_categories.png
- device/screens/files/screenshots/tablet_16_settings.png
