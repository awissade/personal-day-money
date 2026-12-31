package com.personal.daymoney.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import com.personal.daymoney.data.local.entity.TaskCompletionEntity
import com.personal.daymoney.data.local.entity.TaskEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks ORDER BY startTimeMinutes ASC, id ASC")
    fun observeAllTasks(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks ORDER BY startTimeMinutes ASC, id ASC")
    suspend fun getAllTasksOnce(): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE id = :id LIMIT 1")
    suspend fun getTaskById(id: Long): TaskEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTask(task: TaskEntity): Long

    @Update
    suspend fun updateTask(task: TaskEntity)

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun deleteTaskById(id: Long)

    @Query("SELECT * FROM task_completions WHERE dateEpochDay BETWEEN :startEpochDay AND :endEpochDay")
    fun observeCompletionsInRange(startEpochDay: Long, endEpochDay: Long): Flow<List<TaskCompletionEntity>>

    @Query("SELECT * FROM task_completions WHERE dateEpochDay = :dateEpochDay")
    fun observeCompletionsForDate(dateEpochDay: Long): Flow<List<TaskCompletionEntity>>

    @Query("SELECT * FROM task_completions WHERE taskId = :taskId AND dateEpochDay = :dateEpochDay LIMIT 1")
    suspend fun getCompletion(taskId: Long, dateEpochDay: Long): TaskCompletionEntity?

    @Upsert
    suspend fun upsertCompletion(completion: TaskCompletionEntity)

    @Query("DELETE FROM task_completions WHERE taskId = :taskId AND dateEpochDay = :dateEpochDay")
    suspend fun deleteCompletion(taskId: Long, dateEpochDay: Long)
}
