package com.robinmwaniki.studentfinance.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [LocalTransactionEntity::class],
    version = 1,
    exportSchema = true
)
abstract class StudentFinanceDatabase : RoomDatabase() {
    abstract fun localTransactionDao(): LocalTransactionDao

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
