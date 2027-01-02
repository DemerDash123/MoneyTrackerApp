## Money Tracker 1.2.0

**Updating from 1.0.0 or 1.1.0 (one time only):** those versions were signed with temporary keys, so Android will not install this one over them. To keep your data:
1. In the old app: Settings → Back up, and save the file in Downloads.
2. Uninstall the old app, then install the APK below.
3. In the new app: Settings → Restore, and choose that file.

From 1.2.0 on, updates install directly and keep your data.

**New**
- Repeating transactions (weekly, monthly, yearly) for salary, rent and subscriptions
- Undo after deleting a transaction, and "Add again" to copy one
- Daily allowance on Home, suggestions from descriptions used before
- Everything above in Arabic and English; Arabic app name on the launcher and an Arabic currency symbol (ر.ع.)
- Add a transaction on a chosen calendar day; "Add expense" / "Add income" when you long-press the app icon

**Fixed**
- Updates can be installed over the previous version (permanent signing key)
- Home and Settings tabs could reopen another page instead of their own
- Quickly tapping back or save twice could leave a blank page or record a transaction twice
- `0,500` was read as 500 instead of 0.500
- Money could stay hidden in a deleted category after editing one of its old transactions
- Buying something from a savings goal no longer lowers the daily allowance twice
- Arabic search now finds different spellings, Arabic digits and transaction types
- Changing the number of decimals no longer rounds an amount when you edit something else
- Tapping a selected chart slice clears it; amounts shrink instead of being cut off

---

## Money Tracker — personal money management for Android

**Install:** download `MoneyTracker-*.apk` below on your Android phone (Android 8.0+), open it, and allow "Install unknown apps" for your browser/files app when asked.

What's inside:
- Dashboard with total, available and allocated money, this month's summary, spending donut and budget alerts
- My Money: unlimited custom categories/funds with icon, colour, budget and savings target; add, remove, spend and transfer money
- Income, expenses and transfers with edit/delete, search and filters; calendar view
- Statistics: interactive donut, income vs expenses, daily/weekly/monthly/yearly trends, savings growth, insights
- Monthly reports for any month with comparisons, plus PDF and CSV export
- Goals and monthly budgets with warnings
- Backup/restore (JSON), CSV export, safe reset; light and dark themes; works fully offline, no permissions

Every build is tested on an Android emulator (unit, database, end-to-end UI, persistence across app kill and device reboot, and a smoke test of this exact release APK). See `docs/TESTING.md` in the repository.
