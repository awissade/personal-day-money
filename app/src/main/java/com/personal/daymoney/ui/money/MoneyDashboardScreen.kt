package com.personal.daymoney.ui.money

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.SubdirectoryArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.personal.daymoney.data.local.entity.BillEntity
import com.personal.daymoney.data.local.entity.CategoryEntity
import com.personal.daymoney.data.local.entity.TransactionEntity
import com.personal.daymoney.domain.logic.CurrencyFormatter
import com.personal.daymoney.domain.model.BillAmountType
import com.personal.daymoney.domain.model.BillStatus
import com.personal.daymoney.domain.model.MonthlyMoneySummary
import com.personal.daymoney.domain.model.QuickAddTab
import com.personal.daymoney.domain.model.ResolvedBill
import com.personal.daymoney.domain.model.TransactionType
import com.personal.daymoney.ui.components.ColorUtils
import com.personal.daymoney.ui.theme.LocalFinanceColors
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MoneyDashboardScreen(
    summary: MonthlyMoneySummary,
    allBills: List<BillEntity>,
    allCategories: List<CategoryEntity>,
    currencySymbol: String,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectYearMonth: (YearMonth) -> Unit,
    onOpenQuickAdd: (QuickAddTab) -> Unit,
    onOpenManageCategories: () -> Unit,
    onSetCarryoverIntoMonth: (targetMonth: YearMonth, enabled: Boolean, amount: Double) -> Unit,
    onMarkBillPaidClick: (ResolvedBill) -> Unit,
    onMarkBillUnpaidClick: (ResolvedBill) -> Unit,
    onEditBillClick: (ResolvedBill) -> Unit,
    onEditTransactionClick: (TransactionEntity) -> Unit
) {
    val financeColors = LocalFinanceColors.current
    val monthFormatter = remember { DateTimeFormatter.ofPattern("MMMM yyyy") }
    val shortMonthFormatter = remember { DateTimeFormatter.ofPattern("MMM yyyy") }
    val dayShortFormatter = remember { DateTimeFormatter.ofPattern("dd MMM") }
    var showMonthYearPicker by remember { mutableStateOf(false) }

    val billTitleById = remember(allBills) { allBills.associate { it.id to it.title } }
    val categoryById = remember(allCategories) { allCategories.associateBy { it.id } }
    val prevMonthLabel = summary.yearMonth.minusMonths(1).format(shortMonthFormatter)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Month / Year Filter Header
        item(key = "money_month_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onPreviousMonth) {
                    Icon(Icons.Outlined.ChevronLeft, contentDescription = "Previous month")
                }

                OutlinedButton(onClick = { showMonthYearPicker = true }) {
                    Icon(
                        Icons.Outlined.CalendarMonth,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = summary.yearMonth.format(monthFormatter),
                        style = MaterialTheme.typography.titleMedium
                    )
                }

                IconButton(onClick = onNextMonth) {
                    Icon(Icons.Outlined.ChevronRight, contentDescription = "Next month")
                }
            }
        }

        // Explicit Carryover Toggle Banner ("Rest from Previous Month")
        if (summary.previousMonthRemaining > 0.0 || summary.carryoverEnabled) {
            item(key = "carryover_banner") {
                val carryAmount = if (summary.carryoverEnabled) {
                    summary.carryoverIn
                } else {
                    summary.previousMonthRemaining
                }
                if (summary.carryoverEnabled) {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    Icons.Outlined.CheckCircle,
                                    contentDescription = null,
                                    tint = ColorUtils.parseHexColor("#0284C7"),
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Carryover from $prevMonthLabel: +${CurrencyFormatter.format(carryAmount, currencySymbol)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            TextButton(
                                onClick = {
                                    onSetCarryoverIntoMonth(summary.yearMonth, false, 0.0)
                                }
                            ) {
                                Text("Remove")
                            }
                        }
                    }
                } else {
                    OutlinedButton(
                        onClick = {
                            onSetCarryoverIntoMonth(summary.yearMonth, true, carryAmount)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            Icons.Outlined.SubdirectoryArrowRight,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Carry over ${CurrencyFormatter.format(carryAmount, currencySymbol)} from $prevMonthLabel")
                    }
                }
            }
        }

        // Hero Net Balance + Total Available / Income / Expenses Card
        item(key = "hero_balance_card") {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Remaining Net Balance",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                            Text(
                                text = CurrencyFormatter.format(
                                    amount = summary.netBalance,
                                    currency = currencySymbol,
                                    showPlusForPositive = summary.netBalance > 0
                                ),
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }

                        if (summary.carryoverEnabled) {
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "Total Available",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                )
                                Text(
                                    text = CurrencyFormatter.format(summary.totalAvailable, currencySymbol),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Income Pill
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Outlined.ArrowDownward,
                                        contentDescription = null,
                                        tint = financeColors.income,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "New Income",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = CurrencyFormatter.format(summary.totalIncome, currencySymbol),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = financeColors.income,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        // Expenses Pill
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Outlined.ArrowUpward,
                                        contentDescription = null,
                                        tint = financeColors.expense,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "Total Expenses",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = CurrencyFormatter.format(summary.totalExpenses, currencySymbol),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = financeColors.expense,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        // Pending Bills Range & Paid Bills Cards
        item(key = "bills_summary_row") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = financeColors.pendingBillContainer),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Pending Bills (${summary.pendingBillsCount})",
                            style = MaterialTheme.typography.labelMedium,
                            color = financeColors.pendingBill
                        )
                        Text(
                            text = if (summary.pendingBillsCount == 0) {
                                CurrencyFormatter.format(0.0, currencySymbol)
                            } else {
                                CurrencyFormatter.formatRange(
                                    summary.pendingBillsMin,
                                    summary.pendingBillsMax,
                                    currencySymbol
                                )
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = financeColors.pendingBill
                        )
                    }
                }

                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = financeColors.paidBillContainer),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Paid Bills (${summary.paidBillsCount})",
                            style = MaterialTheme.typography.labelMedium,
                            color = financeColors.paidBill
                        )
                        Text(
                            text = CurrencyFormatter.format(summary.paidBillsTotal, currencySymbol),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = financeColors.paidBill
                        )
                    }
                }
            }
        }

        // Quick Add & Categories Row
        item(key = "quick_actions_row") {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AssistChip(
                    onClick = { onOpenQuickAdd(QuickAddTab.INCOME) },
                    leadingIcon = { Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Income") }
                )
                AssistChip(
                    onClick = { onOpenQuickAdd(QuickAddTab.EXPENSE) },
                    leadingIcon = { Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Expense") }
                )
                AssistChip(
                    onClick = { onOpenQuickAdd(QuickAddTab.BILL) },
                    leadingIcon = { Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Bill") }
                )
                AssistChip(
                    onClick = onOpenManageCategories,
                    leadingIcon = { Icon(Icons.Outlined.Category, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Categories (${allCategories.size})") }
                )
            }
        }

        // Linked Bills in Selected Month (Starts clean on fresh installs — no hardcoded bills)
        item(key = "section_monthly_bills") {
            Text(
                text = "Linked Bills This Month",
                style = MaterialTheme.typography.titleMedium
            )
        }

        if (summary.billsForMonth.isEmpty()) {
            item(key = "empty_bills") {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "No bills scheduled in ${summary.yearMonth.format(monthFormatter)}",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Add your own Fixed or Range bills linked directly to your calendar dates and custom categories.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(onClick = { onOpenQuickAdd(QuickAddTab.BILL) }) {
                                Text("Add Bill")
                            }
                            OutlinedButton(onClick = onOpenManageCategories) {
                                Text("Manage Categories")
                            }
                        }
                    }
                }
            }
        } else {
            items(
                items = summary.billsForMonth,
                key = { "month_bill_${it.billId}_${it.dueDate.toEpochDay()}" }
            ) { bill ->
                val isPaid = bill.status == BillStatus.PAID
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onEditBillClick(bill) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (isPaid) Icons.Outlined.CheckCircle else Icons.Outlined.Payments,
                                    contentDescription = null,
                                    tint = if (isPaid) financeColors.paidBill else financeColors.pendingBill,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = bill.title,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                if (bill.categoryName != null) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant)
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(ColorUtils.parseHexColor(bill.categoryColorHex))
                                        )
                                        Text(
                                            text = bill.categoryName,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                }
                            }

                            Text(
                                text = "Due ${bill.dueDate.format(dayShortFormatter)} • ${
                                    if (bill.amountType == BillAmountType.RANGE) "Range" else "Fixed"
                                } • ${CurrencyFormatter.formatBillDisplay(bill, currencySymbol)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isPaid) financeColors.paidBill else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (isPaid) FontWeight.Medium else FontWeight.Normal
                            )
                        }

                        if (!isPaid) {
                            FilledTonalButton(onClick = { onMarkBillPaidClick(bill) }) {
                                Text("Mark Paid")
                            }
                        } else {
                            TextButton(onClick = { onMarkBillUnpaidClick(bill) }) {
                                Text("Undo")
                            }
                        }
                    }
                }
            }
        }

        // Recent Transactions Section (with Category chip & Balance Left snapshot)
        item(key = "section_recent_transactions") {
            Text(
                text = "Recent Transactions (${summary.transactionsForMonth.size})",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 6.dp)
            )
        }

        if (summary.transactionsForMonth.isEmpty()) {
            item(key = "empty_transactions") {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "No transactions recorded this month",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Record income or categorized expenses with your custom notes, or mark a bill paid.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(
                items = summary.transactionsForMonth,
                key = { "tx_${it.id}" }
            ) { tx ->
                val isIncome = tx.type == TransactionType.INCOME
                val txDate = LocalDate.ofEpochDay(tx.dateEpochDay)
                val linkedBillName = tx.linkedBillId?.let { billTitleById[it] }
                val category = tx.categoryId?.let { categoryById[it] }

                Card(
                    shape = RoundedCornerShape(15.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onEditTransactionClick(tx) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isIncome) financeColors.incomeContainer
                                        else financeColors.expenseContainer
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (!isIncome && category != null) {
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .background(ColorUtils.parseHexColor(category.colorHex))
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (isIncome) Icons.Outlined.ArrowDownward
                                        else Icons.Outlined.ArrowUpward,
                                        contentDescription = null,
                                        tint = if (isIncome) financeColors.income else financeColors.expense,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = tx.description,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val metaParts = buildList {
                                    add(txDate.format(dayShortFormatter))
                                    if (category != null) add(category.name)
                                    if (linkedBillName != null) add("Bill: $linkedBillName")
                                }
                                Text(
                                    text = metaParts.joinToString(" • "),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = CurrencyFormatter.format(
                                    amount = if (isIncome) tx.amount else -tx.amount,
                                    currency = currencySymbol,
                                    showPlusForPositive = true
                                ),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isIncome) financeColors.income else financeColors.expense
                            )
                            if (tx.balanceAfter != null) {
                                Text(
                                    text = "Left: ${CurrencyFormatter.format(tx.balanceAfter, currencySymbol)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showMonthYearPicker) {
        var pickedYear by remember(summary.yearMonth) { mutableIntStateOf(summary.yearMonth.year) }
        var pickedMonth by remember(summary.yearMonth) { mutableIntStateOf(summary.yearMonth.monthValue) }

        AlertDialog(
            onDismissRequest = { showMonthYearPicker = false },
            title = { Text("Filter by Month & Year") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { pickedYear-- }) {
                            Icon(Icons.Outlined.ChevronLeft, contentDescription = "Previous year")
                        }
                        Text(
                            text = pickedYear.toString(),
                            style = MaterialTheme.typography.titleLarge
                        )
                        IconButton(onClick = { pickedYear++ }) {
                            Icon(Icons.Outlined.ChevronRight, contentDescription = "Next year")
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Month.entries.forEach { m ->
                            FilterChip(
                                selected = pickedMonth == m.value,
                                onClick = { pickedMonth = m.value },
                                label = {
                                    Text(m.getDisplayName(TextStyle.SHORT, Locale.US))
                                }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSelectYearMonth(YearMonth.of(pickedYear, pickedMonth))
                        showMonthYearPicker = false
                    }
                ) {
                    Text("Apply")
                }
            },
            dismissButton = {
                TextButton(onClick = { showMonthYearPicker = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
