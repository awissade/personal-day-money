package com.personal.daymoney.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.personal.daymoney.domain.model.BillAmountType
import com.personal.daymoney.domain.model.BillStatus
import com.personal.daymoney.domain.model.RepeatRule

@Entity(
    tableName = "bills",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["anchorDueDateEpochDay"]),
        Index(value = ["categoryId"])
    ]
)
data class BillEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val description: String = "",
    val anchorDueDateEpochDay: Long,
    val dueDayOfMonth: Int,
    val amountType: BillAmountType = BillAmountType.FIXED,
    val amountMin: Double,
    val amountMax: Double,
    val actualPaid: Double? = null,
    val status: BillStatus = BillStatus.PENDING,
    val categoryId: Long? = null,
    val recurrenceRule: RepeatRule = RepeatRule.MONTHLY,
    val customIntervalDays: Int? = null,
    val notifyEnabled: Boolean = true,
    val notifyDaysBefore: Int = 1,
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "bill_occurrences",
    foreignKeys = [
        ForeignKey(
            entity = BillEntity::class,
            parentColumns = ["id"],
            childColumns = ["billId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["billId", "dueDateEpochDay"], unique = true),
        Index(value = ["dueDateEpochDay"])
    ]
)
data class BillOccurrenceEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val billId: Long,
    val dueDateEpochDay: Long,
    val status: BillStatus = BillStatus.PENDING,
    val actualPaid: Double? = null,
    val paidDateEpochDay: Long? = null,
    val linkedTransactionId: Long? = null
)
