package com.moneytracker.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

class Converters {
    @TypeConverter
    fun typeToString(type: TxType): String = type.name

    @TypeConverter
    fun stringToType(value: String): TxType = TxType.valueOf(value)

    @TypeConverter
    fun repeatToString(every: RepeatEvery): String = every.name

    @TypeConverter
    fun stringToRepeat(value: String): RepeatEvery = RepeatEvery.valueOf(value)
}

@Database(entities = [Category::class, MoneyTransaction::class, RecurringRule::class], version = 2, exportSchema = false)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun categoryDao(): CategoryDao
    abstract fun transactionDao(): TransactionDao
    abstract fun recurringDao(): RecurringDao

    companion object {
        const val NAME = "money_tracker.db"

        /** v2 adds repeating transactions. Existing categories and transactions are not touched. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `recurring` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`type` TEXT NOT NULL, " +
                        "`amount` INTEGER NOT NULL, " +
                        "`categoryId` INTEGER, " +
                        "`toCategoryId` INTEGER, " +
                        "`description` TEXT NOT NULL, " +
                        "`note` TEXT NOT NULL, " +
                        "`frequency` TEXT NOT NULL, " +
                        "`anchorDate` INTEGER NOT NULL, " +
                        "`nextDate` INTEGER NOT NULL, " +
                        "`active` INTEGER NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL)"
                )
            }
        }

        fun build(context: Context, name: String = NAME): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, name)
                .addMigrations(MIGRATION_1_2)
                .build()

        fun inMemory(context: Context): AppDatabase =
            Room.inMemoryDatabaseBuilder(context.applicationContext, AppDatabase::class.java)
                .build()
    }
}
