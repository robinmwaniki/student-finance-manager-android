package com.robinmwaniki.studentfinance.data.local

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [LocalTransactionEntity::class, LocalBudgetEntity::class],
    version = 2,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2)]
)
abstract class StudentFinanceDatabase : RoomDatabase() {
    abstract fun localTransactionDao(): LocalTransactionDao
    abstract fun localBudgetDao(): LocalBudgetDao

    companion object {
        @Volatile
        private var instance: StudentFinanceDatabase? = null

        fun getInstance(context: Context): StudentFinanceDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    StudentFinanceDatabase::class.java,
                    "student-finance-local.db"
                ).build().also { instance = it }
            }
    }
}
