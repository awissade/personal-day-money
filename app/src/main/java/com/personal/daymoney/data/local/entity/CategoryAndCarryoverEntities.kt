package com.personal.daymoney.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.personal.daymoney.domain.model.RepeatRule

@Entity(
    tableName = "categories",
    indices = [Index(value = ["name"])]
)
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val colorHex: String,
    val defaultRecurrence: RepeatRule = RepeatRule.NONE, // ONCE by default; no budget cap per spec
    val defaultCustomIntervalDays: Int? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "monthly_carryovers")
data class MonthlyCarryoverEntity(
    @PrimaryKey
    val yearMonth: String,        // Target month receiving carryover (e.g., "2026-04")
    val sourceYearMonth: String,  // Previous month providing carryover (e.g., "2026-03")
    val amount: Double,
    val enabled: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis()
)
