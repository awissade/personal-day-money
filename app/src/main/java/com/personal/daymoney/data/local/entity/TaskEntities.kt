package com.personal.daymoney.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.personal.daymoney.domain.model.RepeatRule

@Entity(
    tableName = "tasks",
    indices = [Index(value = ["anchorDateEpochDay"])]
)
data class TaskEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val anchorDateEpochDay: Long,
    val startTimeMinutes: Int,
    val durationMinutes: Int? = null,
    val description: String = "",
    val isDone: Boolean = false,
    val repeatRule: RepeatRule = RepeatRule.NONE,
    val customIntervalDays: Int? = null,
    val endDateEpochDay: Long? = null,
    val notifyEnabled: Boolean = true,
    val notifyMinutesBefore: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "task_completions",
    primaryKeys = ["taskId", "dateEpochDay"],
    foreignKeys = [
        ForeignKey(
            entity = TaskEntity::class,
            parentColumns = ["id"],
            childColumns = ["taskId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["taskId"]),
        Index(value = ["dateEpochDay"])
    ]
)
data class TaskCompletionEntity(
    val taskId: Long,
    val dateEpochDay: Long,
    val isCompleted: Boolean
)
