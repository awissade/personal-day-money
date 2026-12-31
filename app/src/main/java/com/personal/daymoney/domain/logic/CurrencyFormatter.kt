package com.personal.daymoney.domain.logic

import com.personal.daymoney.domain.model.BillAmountType
import com.personal.daymoney.domain.model.BillStatus
import com.personal.daymoney.domain.model.ResolvedBill
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs

object CurrencyFormatter {

    private val wholeFormatter = DecimalFormat("#,##0", DecimalFormatSymbols(Locale.US))
    private val decimalFormatter = DecimalFormat("#,##0.00", DecimalFormatSymbols(Locale.US))

    private fun isPrefixSymbol(currency: String): Boolean {
        val trimmed = currency.trim()
        return trimmed.length == 1 && !trimmed[0].isLetterOrDigit()
    }

    fun formatNumber(amount: Double): String {
        val absVal = abs(amount)
        val isWhole = abs(absVal - kotlin.math.round(absVal)) < 0.005
        return if (isWhole) {
            wholeFormatter.format(kotlin.math.round(absVal))
        } else {
            decimalFormatter.format(absVal)
        }
    }

    fun format(amount: Double, currency: String, showPlusForPositive: Boolean = false): String {
        val cleanCurrency = currency.trim().ifEmpty { "THB" }
        val sign = when {
            amount < -0.004 -> "-"
            showPlusForPositive && amount > 0.004 -> "+"
            else -> ""
        }
        val numStr = formatNumber(amount)
        return if (isPrefixSymbol(cleanCurrency)) {
            "$sign$cleanCurrency$numStr"
        } else {
            "$sign$numStr $cleanCurrency"
        }
    }

    fun formatRange(minAmount: Double, maxAmount: Double, currency: String): String {
        val cleanCurrency = currency.trim().ifEmpty { "THB" }
        if (abs(maxAmount - minAmount) < 0.005) {
            return format(minAmount, cleanCurrency)
        }
        val minStr = formatNumber(minAmount)
        val maxStr = formatNumber(maxAmount)
        return if (isPrefixSymbol(cleanCurrency)) {
            "$cleanCurrency$minStr – $cleanCurrency$maxStr"
        } else {
            "$minStr – $maxStr $cleanCurrency"
        }
    }

    fun formatBillDisplay(bill: ResolvedBill, currency: String): String {
        if (bill.status == BillStatus.PAID && bill.actualPaid != null) {
            return format(bill.actualPaid, currency)
        }
        return when (bill.amountType) {
            BillAmountType.FIXED -> format(bill.amountMin, currency)
            BillAmountType.RANGE -> formatRange(bill.amountMin, bill.amountMax, currency)
        }
    }

    fun badgeLabel(currency: String): String {
        val trimmed = currency.trim().ifEmpty { "THB" }
        return when (trimmed.uppercase(Locale.US)) {
            "THB", "THB (฿)" -> "฿"
            "USD" -> "$"
            "EUR" -> "€"
            "GBP" -> "£"
            "JPY" -> "¥"
            else -> if (trimmed.length <= 3) trimmed else trimmed.take(3)
        }
    }
}
