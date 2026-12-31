package com.personal.daymoney.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import com.personal.daymoney.data.local.entity.CategoryEntity
import com.personal.daymoney.data.local.entity.MonthlyCarryoverEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY name COLLATE NOCASE ASC, id ASC")
    fun observeAllCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY name COLLATE NOCASE ASC, id ASC")
    suspend fun getAllCategoriesOnce(): List<CategoryEntity>

    @Query("SELECT * FROM categories WHERE id = :id LIMIT 1")
    suspend fun getCategoryById(id: Long): CategoryEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertCategory(category: CategoryEntity): Long

    @Update
    suspend fun updateCategory(category: CategoryEntity)

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun deleteCategoryById(id: Long)
}

@Dao
interface CarryoverDao {
    @Query("SELECT * FROM monthly_carryovers ORDER BY yearMonth DESC")
    fun observeAllCarryovers(): Flow<List<MonthlyCarryoverEntity>>

    @Query("SELECT * FROM monthly_carryovers WHERE yearMonth = :yearMonth LIMIT 1")
    fun observeCarryoverForMonth(yearMonth: String): Flow<MonthlyCarryoverEntity?>

    @Query("SELECT * FROM monthly_carryovers WHERE yearMonth = :yearMonth LIMIT 1")
    suspend fun getCarryoverForMonth(yearMonth: String): MonthlyCarryoverEntity?

    @Query("SELECT * FROM monthly_carryovers")
    suspend fun getAllCarryoversOnce(): List<MonthlyCarryoverEntity>

    @Upsert
    suspend fun upsertCarryover(carryover: MonthlyCarryoverEntity)

    @Query("DELETE FROM monthly_carryovers WHERE yearMonth = :yearMonth")
    suspend fun deleteCarryoverForMonth(yearMonth: String)
}
