package com.personal.daymoney.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.personal.daymoney.data.local.dao.BillDao
import com.personal.daymoney.data.local.dao.TaskDao
import com.personal.daymoney.data.local.dao.TransactionDao
import com.personal.daymoney.data.local.entity.BillEntity
import com.personal.daymoney.data.local.entity.BillOccurrenceEntity
import com.personal.daymoney.data.local.entity.TaskCompletionEntity
import com.personal.daymoney.data.local.entity.TaskEntity
import com.personal.daymoney.data.local.entity.TransactionEntity

@Database(
    entities = [
        TaskEntity::class,
        TaskCompletionEntity::class,
        BillEntity::class,
        BillOccurrenceEntity::class,
        TransactionEntity::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun taskDao(): TaskDao
    abstract fun billDao(): BillDao
    abstract fun transactionDao(): TransactionDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "personal_day_money.db"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
