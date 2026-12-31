package com.personal.daymoney.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.personal.daymoney.data.local.dao.BillDao
import com.personal.daymoney.data.local.dao.CarryoverDao
import com.personal.daymoney.data.local.dao.CategoryDao
import com.personal.daymoney.data.local.dao.TaskDao
import com.personal.daymoney.data.local.dao.TransactionDao
import com.personal.daymoney.data.local.entity.BillEntity
import com.personal.daymoney.data.local.entity.BillOccurrenceEntity
import com.personal.daymoney.data.local.entity.CategoryEntity
import com.personal.daymoney.data.local.entity.MonthlyCarryoverEntity
import com.personal.daymoney.data.local.entity.TaskCompletionEntity
import com.personal.daymoney.data.local.entity.TaskEntity
import com.personal.daymoney.data.local.entity.TransactionEntity

@Database(
    entities = [
        TaskEntity::class,
        TaskCompletionEntity::class,
        CategoryEntity::class,
        MonthlyCarryoverEntity::class,
        BillEntity::class,
        BillOccurrenceEntity::class,
        TransactionEntity::class
    ],
    version = 2,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun taskDao(): TaskDao
    abstract fun categoryDao(): CategoryDao
    abstract fun carryoverDao(): CarryoverDao
    abstract fun billDao(): BillDao
    abstract fun transactionDao(): TransactionDao

    companion object {
        /**
         * Lossless Room schema migration from v1 (v1.0.0) to v2 (v1.1.0):
         * - Creates `categories` and `monthly_carryovers` tables
         * - Adds `categoryId` FK (ON DELETE SET NULL) to `bills`
         * - Adds `categoryId` FK (ON DELETE SET NULL) and `balanceAfter` snapshot column to `transactions`
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `categories` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `colorHex` TEXT NOT NULL,
                        `defaultRecurrence` TEXT NOT NULL,
                        `defaultCustomIntervalDays` INTEGER,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_categories_name` ON `categories` (`name`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `monthly_carryovers` (
                        `yearMonth` TEXT NOT NULL,
                        `sourceYearMonth` TEXT NOT NULL,
                        `amount` REAL NOT NULL,
                        `enabled` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`yearMonth`)
                    )
                    """.trimIndent()
                )

                // Recreate `bills` with `categoryId` FK + indices while preserving existing rows
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `bills_new` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `anchorDueDateEpochDay` INTEGER NOT NULL,
                        `dueDayOfMonth` INTEGER NOT NULL,
                        `amountType` TEXT NOT NULL,
                        `amountMin` REAL NOT NULL,
                        `amountMax` REAL NOT NULL,
                        `actualPaid` REAL,
                        `status` TEXT NOT NULL,
                        `categoryId` INTEGER,
                        `recurrenceRule` TEXT NOT NULL,
                        `customIntervalDays` INTEGER,
                        `notifyEnabled` INTEGER NOT NULL,
                        `notifyDaysBefore` INTEGER NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO `bills_new` (
                        `id`, `title`, `description`, `anchorDueDateEpochDay`, `dueDayOfMonth`,
                        `amountType`, `amountMin`, `amountMax`, `actualPaid`, `status`, `categoryId`,
                        `recurrenceRule`, `customIntervalDays`, `notifyEnabled`, `notifyDaysBefore`,
                        `isActive`, `createdAt`
                    )
                    SELECT
                        `id`, `title`, `description`, `anchorDueDateEpochDay`, `dueDayOfMonth`,
                        `amountType`, `amountMin`, `amountMax`, `actualPaid`, `status`, NULL,
                        `recurrenceRule`, `customIntervalDays`, `notifyEnabled`, `notifyDaysBefore`,
                        `isActive`, `createdAt`
                    FROM `bills`
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `bills`")
                db.execSQL("ALTER TABLE `bills_new` RENAME TO `bills`")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_bills_anchorDueDateEpochDay` ON `bills` (`anchorDueDateEpochDay`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_bills_categoryId` ON `bills` (`categoryId`)")

                // Recreate `transactions` with `categoryId` FK and `balanceAfter` while preserving existing rows
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `transactions_new` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `type` TEXT NOT NULL,
                        `amount` REAL NOT NULL,
                        `dateEpochDay` INTEGER NOT NULL,
                        `linkedBillId` INTEGER,
                        `categoryId` INTEGER,
                        `description` TEXT NOT NULL,
                        `balanceAfter` REAL,
                        `createdAt` INTEGER NOT NULL,
                        FOREIGN KEY(`linkedBillId`) REFERENCES `bills`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL,
                        FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO `transactions_new` (
                        `id`, `type`, `amount`, `dateEpochDay`, `linkedBillId`,
                        `categoryId`, `description`, `balanceAfter`, `createdAt`
                    )
                    SELECT
                        `id`, `type`, `amount`, `dateEpochDay`, `linkedBillId`,
                        NULL, `description`, NULL, `createdAt`
                    FROM `transactions`
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `transactions`")
                db.execSQL("ALTER TABLE `transactions_new` RENAME TO `transactions`")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_dateEpochDay` ON `transactions` (`dateEpochDay`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_linkedBillId` ON `transactions` (`linkedBillId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_categoryId` ON `transactions` (`categoryId`)")
            }
        }

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "personal_day_money.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
