package com.personal.daymoney.ui.quickadd

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.personal.daymoney.domain.logic.CurrencyFormatter
import com.personal.daymoney.domain.model.BillAmountType
import com.personal.daymoney.domain.model.ResolvedBill
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MarkBillPaidDialog(
    bill: ResolvedBill,
    currency: String,
    defaultPaidDate: LocalDate = bill.dueDate,
    onDismiss: () -> Unit,
    onConfirmPaid: (actualAmount: Double, paidDate: LocalDate, note: String) -> Unit
) {
    val initialAmountText = remember(bill) {
        when {
            bill.actualPaid != null -> CurrencyFormatter.formatNumber(bill.actualPaid).replace(",", "")
            bill.amountType == BillAmountType.FIXED -> CurrencyFormatter.formatNumber(bill.amountMin).replace(",", "")
            else -> ""
        }
    }

    var amountInput by remember(bill) { mutableStateOf(initialAmountText) }
    var noteInput by remember(bill) { mutableStateOf("Bill paid: ${bill.title}") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val rangeDescription = if (bill.amountType == BillAmountType.RANGE) {
        "Expected range: ${CurrencyFormatter.formatRange(bill.amountMin, bill.amountMax, currency)}"
    } else {
        "Fixed bill amount: ${CurrencyFormatter.format(bill.amountMin, currency)}"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = "Pay ${bill.title}")
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = rangeDescription,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (bill.amountType == BillAmountType.RANGE) {
                    val mid = (bill.amountMin + bill.amountMax) / 2.0
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        AssistChip(
                            onClick = {
                                amountInput = CurrencyFormatter.formatNumber(bill.amountMin).replace(",", "")
                                errorMessage = null
                            },
                            label = { Text("Min (${CurrencyFormatter.formatNumber(bill.amountMin)})") }
                        )
                        AssistChip(
                            onClick = {
                                amountInput = CurrencyFormatter.formatNumber(mid).replace(",", "")
                                errorMessage = null
                            },
                            label = { Text("Avg (${CurrencyFormatter.formatNumber(mid)})") }
                        )
                        AssistChip(
                            onClick = {
                                amountInput = CurrencyFormatter.formatNumber(bill.amountMax).replace(",", "")
                                errorMessage = null
                            },
                            label = { Text("Max (${CurrencyFormatter.formatNumber(bill.amountMax)})") }
                        )
                    }
                }

                OutlinedTextField(
                    value = amountInput,
                    onValueChange = {
                        amountInput = it
                        errorMessage = null
                    },
                    label = { Text("Actual Paid Amount ($currency)") },
                    placeholder = {
                        Text(
                            if (bill.amountType == BillAmountType.RANGE) {
                                "Enter exact paid amount"
                            } else {
                                CurrencyFormatter.formatNumber(bill.amountMin)
                            }
                        )
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = errorMessage != null,
                    supportingText = {
                        if (errorMessage != null) {
                            Text(errorMessage!!, color = MaterialTheme.colorScheme.error)
                        } else {
                            Text("Automatically records an Expense on $defaultPaidDate")
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = noteInput,
                    onValueChange = { noteInput = it },
                    label = { Text("Transaction Note") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsed = amountInput.replace(",", "").trim().toDoubleOrNull()
                    if (parsed == null || parsed <= 0.0) {
                        errorMessage = "Please enter a valid amount greater than 0"
                    } else {
                        onConfirmPaid(parsed, defaultPaidDate, noteInput)
                    }
                }
            ) {
                Text("Confirm Paid")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
