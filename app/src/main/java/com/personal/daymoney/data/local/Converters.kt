package com.personal.daymoney.data.local

import androidx.room.TypeConverter
import com.personal.daymoney.domain.model.BillAmountType
import com.personal.daymoney.domain.model.BillStatus
import com.personal.daymoney.domain.model.RepeatRule
import com.personal.daymoney.domain.model.TransactionType

class Converters {
    @TypeConverter
    fun fromRepeatRule(value: RepeatRule): String = value.name

    @TypeConverter
    fun toRepeatRule(value: String): RepeatRule =
        runCatching { RepeatRule.valueOf(value) }.getOrDefault(RepeatRule.NONE)

    @TypeConverter
    fun fromBillAmountType(value: BillAmountType): String = value.name

    @TypeConverter
    fun toBillAmountType(value: String): BillAmountType =
        runCatching { BillAmountType.valueOf(value) }.getOrDefault(BillAmountType.FIXED)

    @TypeConverter
    fun fromBillStatus(value: BillStatus): String = value.name

    @TypeConverter
    fun toBillStatus(value: String): BillStatus =
        runCatching { BillStatus.valueOf(value) }.getOrDefault(BillStatus.PENDING)

    @TypeConverter
    fun fromTransactionType(value: TransactionType): String = value.name

    @TypeConverter
    fun toTransactionType(value: String): TransactionType =
        runCatching { TransactionType.valueOf(value) }.getOrDefault(TransactionType.EXPENSE)
}
