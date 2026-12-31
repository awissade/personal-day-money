package com.personal.daymoney.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import com.personal.daymoney.data.local.entity.BillEntity
import com.personal.daymoney.data.local.entity.BillOccurrenceEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BillDao {
    @Query("SELECT * FROM bills WHERE isActive = 1 ORDER BY dueDayOfMonth ASC, id ASC")
    fun observeActiveBills(): Flow<List<BillEntity>>

    @Query("SELECT * FROM bills ORDER BY dueDayOfMonth ASC, id ASC")
    fun observeAllBills(): Flow<List<BillEntity>>

    @Query("SELECT * FROM bills WHERE isActive = 1 ORDER BY dueDayOfMonth ASC, id ASC")
    suspend fun getActiveBillsOnce(): List<BillEntity>

    @Query("SELECT * FROM bills WHERE id = :id LIMIT 1")
    suspend fun getBillById(id: Long): BillEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertBill(bill: BillEntity): Long

    @Update
    suspend fun updateBill(bill: BillEntity)

    @Query("DELETE FROM bills WHERE id = :id")
    suspend fun deleteBillById(id: Long)

    @Query("SELECT * FROM bill_occurrences WHERE dueDateEpochDay BETWEEN :startEpochDay AND :endEpochDay")
    fun observeOccurrencesInRange(startEpochDay: Long, endEpochDay: Long): Flow<List<BillOccurrenceEntity>>

    @Query("SELECT * FROM bill_occurrences WHERE dueDateEpochDay = :dateEpochDay")
    fun observeOccurrencesForDate(dateEpochDay: Long): Flow<List<BillOccurrenceEntity>>

    @Query("SELECT * FROM bill_occurrences WHERE dueDateEpochDay BETWEEN :startEpochDay AND :endEpochDay")
    suspend fun getOccurrencesInRangeOnce(startEpochDay: Long, endEpochDay: Long): List<BillOccurrenceEntity>

    @Query("SELECT * FROM bill_occurrences WHERE billId = :billId AND dueDateEpochDay = :dueDateEpochDay LIMIT 1")
    suspend fun getOccurrence(billId: Long, dueDateEpochDay: Long): BillOccurrenceEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertOccurrence(occurrence: BillOccurrenceEntity): Long

    @Update
    suspend fun updateOccurrence(occurrence: BillOccurrenceEntity)

    @Upsert
    suspend fun upsertOccurrence(occurrence: BillOccurrenceEntity)

    @Query("DELETE FROM bill_occurrences WHERE billId = :billId AND dueDateEpochDay = :dueDateEpochDay")
    suspend fun deleteOccurrence(billId: Long, dueDateEpochDay: Long)
}
