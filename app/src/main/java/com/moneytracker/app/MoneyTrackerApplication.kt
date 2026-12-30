package com.moneytracker.app

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteException
import android.util.Log
import com.moneytracker.app.data.BackupManager
import com.moneytracker.app.data.FinanceRepository
import com.moneytracker.app.data.SettingsRepository
import com.moneytracker.app.data.db.AppDatabase
import com.moneytracker.app.domain.FinanceException
import com.moneytracker.app.i18n.S
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Manual dependency container: one database, one repository for the whole app. */
class AppContainer(context: Context) {
    val database: AppDatabase = AppDatabase.build(context)
    val settings = SettingsRepository(context)
    val finance = FinanceRepository(database, { settings.settings.value.formatter })
    val backup = BackupManager(context, finance, settings)
    val notices = Notices()

    /** For work that must finish even if the screen that started it is closed. */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** Records repeating transactions that are due and tells the user if any were added. */
    fun applyDueRecurring() {
        scope.launch {
            try {
                val added = finance.applyDueRecurring()
                if (added > 0) notices.show(Notice(S.recurringAdded(added)))
            } catch (e: SQLiteException) {
                Log.e("MoneyTracker", "Repeating transactions could not be recorded", e)
            }
        }
    }

    /** Deletes a transaction and offers "Undo" in a snackbar that outlives the current screen. */
    suspend fun deleteTransactionWithUndo(id: Long) {
        val deleted = finance.deleteTransaction(id)
        notices.show(Notice(S.transactionDeleted, S.undo) {
            scope.launch {
                try {
                    finance.restoreTransaction(deleted)
                } catch (e: FinanceException) {
                    notices.show(Notice(e.message ?: S.txNotExists))
                }
            }
        })
    }
}

/** A short message shown at the bottom of whatever screen is open. */
class Notice(val text: String, val actionLabel: String? = null, val action: () -> Unit = {})

class Notices {
    private val state = MutableStateFlow<Notice?>(null)
    val current: StateFlow<Notice?> = state.asStateFlow()

    fun show(notice: Notice) {
        state.value = notice
    }

    /** Clears [notice] unless a newer one has replaced it. */
    fun done(notice: Notice) {
        state.compareAndSet(notice, null)
    }

    fun clear() {
        state.value = null
    }
}

class MoneyTrackerApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        com.moneytracker.app.i18n.I18n.language = SettingsRepository.readLanguage(this)
        container = AppContainer(this)
    }
}
