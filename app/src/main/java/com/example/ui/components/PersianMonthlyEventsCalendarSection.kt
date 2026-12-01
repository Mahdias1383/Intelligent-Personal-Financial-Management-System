package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.EventRepeat
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.CurrencyUnit
import com.example.core.JalaliCalendarEngine
import com.example.core.JalaliDate
import com.example.core.PersianCurrencyEngine
import com.example.data.CounterpartyEntity
import com.example.data.EventEntity
import com.example.data.EventType
import com.example.data.InstallmentEntity
import com.example.data.ObligationEntity
import com.example.data.RecurringBillEntity
import com.example.domain.MonthlyCalendarEventItem
import com.example.domain.MonthlyEventFilter
import com.example.domain.PersianCalendarDayCell
import com.example.domain.PersianMonthlyCalendarModel
import com.example.domain.PersianMonthlyEventsEngine
import com.example.ui.animation.LocalAnimationController
import com.example.ui.animation.standardAnimateItem
import com.example.ui.theme.LocalTarazinoColors

/**
 * Interactive Compose Monthly Payment & Events Calendar View supporting the Persian (Solar Hijri / Jalali)
 * calendar system. Marks upcoming payment due dates for loans (`InstallmentEntity` & `LOAN_DUE_DATE`),
 * recurring monthly bills (`RecurringBillEntity` — rent, subscriptions, HOA, utilities), payment
 * milestones, Sayadi check maturities, and custom reminders so users can visualize their month at a glance.
 */
@Composable
fun PersianMonthlyEventsCalendarSection(
    events: List<EventEntity>,
    installments: List<InstallmentEntity>,
    obligations: List<ObligationEntity>,
    counterparties: List<CounterpartyEntity>,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onAddEvent: (
        title: String,
        eventType: EventType,
        dateJalali: String,
        amountToman: Long,
        obligationId: Long?,
        counterpartyName: String,
        notes: String
    ) -> Unit,
    onToggleEventCompleted: (eventId: Long, completed: Boolean) -> Unit,
    onDeleteEvent: (eventId: Long) -> Unit,
    onQuickPayInstallment: (InstallmentEntity) -> Unit,
    recurringBills: List<RecurringBillEntity> = emptyList(),
    onToggleRecurringBillPaidForMonth: (billId: Long, yearMonthJalali: String, markPaid: Boolean) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier
) {
    val ext = LocalTarazinoColors.current
    val animController = LocalAnimationController.current
    val todayStr = remember { JalaliCalendarEngine.todayJalali() }
    val todayParsed = remember(todayStr) { JalaliCalendarEngine.parseJalali(todayStr) }

    var activeYear by remember { mutableIntStateOf(todayParsed.year) }
    var activeMonth by remember { mutableIntStateOf(todayParsed.month) }
    var activeFilter by remember { mutableStateOf(MonthlyEventFilter.ALL) }
    var selectedDayNumber by remember(activeYear, activeMonth) { mutableStateOf<Int?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    val model: PersianMonthlyCalendarModel = remember(
        activeYear,
        activeMonth,
        events,
        installments,
        obligations,
        counterparties,
        recurringBills,
        activeFilter,
        todayStr
    ) {
        PersianMonthlyEventsEngine.buildMonthModel(
            year = activeYear,
            month = activeMonth,
            events = events,
            installments = installments,
            obligations = obligations,
            counterparties = counterparties,
            recurringBills = recurringBills,
            filter = activeFilter,
            todayJalali = todayStr
        )
    }

    val selectedCell: PersianCalendarDayCell? = remember(selectedDayNumber, model) {
        selectedDayNumber?.let { d -> model.cells.firstOrNull { it.dayOfMonth == d } }
    }
    val displayedEvents: List<MonthlyCalendarEventItem> = remember(selectedCell, model) {
        selectedCell?.events ?: model.allMonthEvents
    }

    val initialDialogDate = remember(selectedCell, activeYear, activeMonth, todayParsed) {
        selectedCell?.dateJalali ?: run {
            val defaultDay = if (activeYear == todayParsed.year && activeMonth == todayParsed.month) {
                todayParsed.day
            } else {
                1
            }
            JalaliDate(activeYear, activeMonth, defaultDay).formatCanonical()
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("persian_monthly_events_calendar"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Calendar Card (Header + Month-at-a-Glance KPIs + Filters + 7-Column Persian Month Grid)
        TarazinoGlassCard(
            cornerRadius = 26.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TarazinoSectionHeader(
                    title = "تقویم ماهانه سررسید وام‌ها و قبوض ثابت",
                    subtitle = "نمایش در یک نگاه اقساط وام، قبوض ماهانه و نقاط عطف پرداخت شمسی",
                    icon = Icons.Default.CalendarMonth,
                    accentColor = ext.positive,
                    trailing = {
                        Button(
                            onClick = { showAddDialog = true },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ext.positive,
                                contentColor = ext.onPositive
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("calendar_add_event_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "افزودن رویداد",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "رویداد جدید",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                )

                // Month Switcher Strip
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, ext.cardBorderTop.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(
                            onClick = {
                                val (prevY, prevM) = JalaliCalendarEngine.shiftJalaliYearMonth(activeYear, activeMonth, -1)
                                activeYear = prevY
                                activeMonth = prevM
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("calendar_prev_month_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "ماه قبل",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = model.monthTitleFa,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.testTag("calendar_month_title")
                            )
                            val daysFa = PersianCurrencyEngine.toPersianDigits(model.daysInMonth.toString())
                            val leapSuffix = if (model.month == 12 && model.isLeapYear) " • سال کبیسه" else ""
                            Text(
                                text = "${model.seasonNameFa} • $daysFa روزه$leapSuffix",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (activeYear != todayParsed.year || activeMonth != todayParsed.month || selectedDayNumber != null) {
                                TextButton(
                                    onClick = {
                                        activeYear = todayParsed.year
                                        activeMonth = todayParsed.month
                                        selectedDayNumber = todayParsed.day
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("calendar_today_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Today,
                                        contentDescription = "امروز",
                                        tint = ext.positive,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = "امروز",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = ext.positive
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    val (nextY, nextM) = JalaliCalendarEngine.shiftJalaliYearMonth(activeYear, activeMonth, 1)
                                    activeYear = nextY
                                    activeMonth = nextM
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("calendar_next_month_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                    contentDescription = "ماه بعد",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                // Month-at-a-Glance Summary KPI Pills (Loans Due, Recurring Bills, Total Month Commitments)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CalendarKpiPill(
                        label = "سررسید وام",
                        value = PersianCurrencyEngine.toPersianDigits(model.loanDueCount.toString()),
                        subtitle = if (privacyMasked) "•••" else if (model.loanDueTotalAmountToman > 0L) {
                            formatCompactPersianToman(model.loanDueTotalAmountToman, false)
                        } else "۰",
                        accentColor = Color(EventType.LOAN_DUE_DATE.colorHex),
                        modifier = Modifier.weight(1f)
                    )
                    CalendarKpiPill(
                        label = "قبوض و اشتراک",
                        value = PersianCurrencyEngine.toPersianDigits(model.recurringBillCount.toString()),
                        subtitle = if (privacyMasked) "•••" else if (model.recurringBillTotalAmountToman > 0L) {
                            formatCompactPersianToman(model.recurringBillTotalAmountToman, false)
                        } else "۰",
                        accentColor = Color(EventType.RECURRING_BILL.colorHex),
                        modifier = Modifier.weight(1f)
                    )
                    CalendarKpiPill(
                        label = "در انتظار پرداخت",
                        value = PersianCurrencyEngine.toPersianDigits(model.pendingCount.toString()),
                        subtitle = if (privacyMasked) "•••" else if (model.upcomingPaymentAmountToman > 0L) {
                            formatCompactPersianToman(model.upcomingPaymentAmountToman, false)
                        } else "تسویه کامل",
                        accentColor = if (model.pendingCount > 0) ext.warning else ext.positive,
                        modifier = Modifier.weight(1.1f)
                    )
                }

                // Month Settled vs. Upcoming Progress Bar
                if (model.totalMonthAmountToman > 0L) {
                    val settledRatio = (model.settledPaymentAmountToman.toFloat() / model.totalMonthAmountToman.toFloat())
                        .coerceIn(0f, 1f)
                    val settledPct = (settledRatio * 100f).toInt().coerceIn(0, 100)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (privacyMasked) {
                                    "جمع تعهدات ماه: ••••"
                                } else {
                                    "جمع تعهدات ماه: ${PersianCurrencyEngine.formatAmount(model.totalMonthAmountToman, currencyUnit)}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "تسویه‌شده: ${PersianCurrencyEngine.toPersianDigits(settledPct.toString())}٪",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = ext.positive
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        ) {
                            if (settledRatio > 0f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(settledRatio.coerceAtLeast(0.03f))
                                        .clip(CircleShape)
                                        .background(ext.positive)
                                )
                            }
                        }
                    }
                }

                // Event Type Filter Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MonthlyEventFilter.entries.forEach { filter ->
                        val selected = activeFilter == filter
                        FilterChip(
                            selected = selected,
                            onClick = { activeFilter = filter },
                            label = {
                                Text(
                                    text = filter.labelFa,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ext.positive.copy(alpha = 0.2f),
                                selectedLabelColor = ext.positive
                            ),
                            modifier = Modifier.testTag("calendar_filter_${filter.name.lowercase()}")
                        )
                    }
                }

                // Weekday Header Row (شنبه .. جمعه)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    JalaliCalendarEngine.WEEKDAY_SHORT.forEachIndexed { idx, shortDay ->
                        val isFriday = idx == 6
                        Text(
                            text = shortDay,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isFriday) ext.danger else MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // 7-Column Persian Month Calendar Grid
                val totalSlots = model.leadingEmptySlots + model.cells.size
                val rowCount = (totalSlots + 6) / 7
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (row in 0 until rowCount) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            for (col in 0 until 7) {
                                val slotIdx = (row * 7) + col
                                val dayIdx = slotIdx - model.leadingEmptySlots
                                if (dayIdx in model.cells.indices) {
                                    val cell = model.cells[dayIdx]
                                    val isSelected = selectedDayNumber == cell.dayOfMonth
                                    PersianDayGridCell(
                                        cell = cell,
                                        isSelected = isSelected,
                                        onClick = {
                                            selectedDayNumber = if (isSelected) null else cell.dayOfMonth
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                } else {
                                    Spacer(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(0.95f)
                                    )
                                }
                            }
                        }
                    }
                }

                // Legend Row (Loan Due Date, Recurring Bill, Milestone, Check, Reminder)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(top = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CalendarLegendDot("سررسید وام", Color(EventType.LOAN_DUE_DATE.colorHex))
                    CalendarLegendDot("قبض و اشتراک", Color(EventType.RECURRING_BILL.colorHex))
                    CalendarLegendDot("نقطه عطف", Color(EventType.PAYMENT_MILESTONE.colorHex))
                    CalendarLegendDot("چک صیادی", Color(EventType.CHECK_MATURITY.colorHex))
                    CalendarLegendDot("یادآور", Color(EventType.REMINDER.colorHex))
                }
            }
        }

        // 2. Selected Day / Month Agenda Card with Keyed LazyColumn
        TarazinoGlassCard(
            cornerRadius = 24.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        val heading = if (selectedCell != null) {
                            JalaliCalendarEngine.formatJalaliVerbose(selectedCell.dateJalali)
                        } else {
                            "فهرست سررسیدهای وام، قبوض و رویدادهای ${model.monthTitleFa}"
                        }
                        Text(
                            text = heading,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val countFa = PersianCurrencyEngine.toPersianDigits(displayedEvents.size.toString())
                        Text(
                            text = "$countFa مورد ثبت‌شده در تقویم",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (selectedCell != null) {
                        TextButton(
                            onClick = { selectedDayNumber = null },
                            modifier = Modifier.testTag("calendar_show_all_month_button")
                        ) {
                            Text(
                                text = "نمایش کل ماه",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = ext.positive
                            )
                        }
                    }
                }

                HorizontalDivider(color = ext.cardBorderBottom.copy(alpha = 0.4f))

                if (displayedEvents.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.EventAvailable,
                            contentDescription = "بدون رویداد",
                            tint = ext.positive.copy(alpha = 0.7f),
                            modifier = Modifier.size(34.dp)
                        )
                        Text(
                            text = if (selectedCell != null) {
                                "در این روز شمسی سررسید وام یا قبضی ثبت نشده است."
                            } else {
                                "در ماه ${model.monthTitleFa} هیچ سررسید وام، قبض یا نقطه عطفی ثبت نشده است."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        TextButton(
                            onClick = { showAddDialog = true },
                            modifier = Modifier.testTag("calendar_empty_add_event_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                tint = ext.positive,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "افزودن سررسید یا نقطه عطف جدید",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = ext.positive
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 380.dp)
                            .testTag("calendar_events_agenda_list"),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(
                            items = displayedEvents,
                            key = { it.stableKey },
                            contentType = { it.eventType.name }
                        ) { item ->
                            PersianCalendarEventRow(
                                item = item,
                                currencyUnit = currencyUnit,
                                privacyMasked = privacyMasked,
                                onToggleCompleted = {
                                    when {
                                        item.persistedEventId != null ->
                                            onToggleEventCompleted(item.persistedEventId, !item.isCompleted)
                                        item.linkedInstallment != null && !item.isCompleted ->
                                            onQuickPayInstallment(item.linkedInstallment)
                                        item.linkedRecurringBill != null ->
                                            onToggleRecurringBillPaidForMonth(
                                                item.linkedRecurringBill.id,
                                                item.yearMonthJalali,
                                                !item.isCompleted
                                            )
                                    }
                                },
                                onDelete = item.persistedEventId?.let { id ->
                                    { onDeleteEvent(id) }
                                },
                                modifier = standardAnimateItem(animController)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddPersianEventDialog(
            initialDateJalali = initialDialogDate,
            obligations = obligations,
            counterparties = counterparties,
            onDismiss = { showAddDialog = false },
            onSave = { title, type, dateJalali, amountToman, obligationId, counterpartyName, notes ->
                onAddEvent(title, type, dateJalali, amountToman, obligationId, counterpartyName, notes)
                val savedParsed = JalaliCalendarEngine.parseJalali(dateJalali)
                activeYear = savedParsed.year
                activeMonth = savedParsed.month
                selectedDayNumber = savedParsed.day
                showAddDialog = false
            }
        )
    }
}

/**
 * Compact "Month at a Glance" Payment Calendar Card that can be embedded on the Dashboard Overview
 * or Monthly Budget screen to visualize upcoming loan installment and recurring bill due dates at a glance.
 */
@Composable
fun MonthAtAGlancePaymentCalendarCard(
    events: List<EventEntity>,
    installments: List<InstallmentEntity>,
    obligations: List<ObligationEntity>,
    counterparties: List<CounterpartyEntity>,
    recurringBills: List<RecurringBillEntity>,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onOpenFullCalendar: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val ext = LocalTarazinoColors.current
    val todayStr = remember { JalaliCalendarEngine.todayJalali() }
    val todayParsed = remember(todayStr) { JalaliCalendarEngine.parseJalali(todayStr) }

    var previewYear by remember { mutableIntStateOf(todayParsed.year) }
    var previewMonth by remember { mutableIntStateOf(todayParsed.month) }
    var selectedDay by remember(previewYear, previewMonth) { mutableStateOf<Int?>(null) }

    val model = remember(
        previewYear,
        previewMonth,
        events,
        installments,
        obligations,
        counterparties,
        recurringBills,
        todayStr
    ) {
        PersianMonthlyEventsEngine.buildMonthModel(
            year = previewYear,
            month = previewMonth,
            events = events,
            installments = installments,
            obligations = obligations,
            counterparties = counterparties,
            recurringBills = recurringBills,
            filter = MonthlyEventFilter.ALL,
            todayJalali = todayStr
        )
    }

    val selectedCell = remember(selectedDay, model) {
        selectedDay?.let { day -> model.cells.firstOrNull { it.dayOfMonth == day } }
    }

    val previewItems = remember(selectedCell, model) {
        if (selectedCell != null) {
            selectedCell.events
        } else {
            model.allMonthEvents.filter { !it.isCompleted }.take(4)
                .ifEmpty { model.allMonthEvents.take(3) }
        }
    }

    TarazinoGlassCard(
        cornerRadius = 24.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("month_at_a_glance_payment_calendar_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TarazinoSectionHeader(
                title = "تقویم سررسید وام‌ها و قبوض ماه در یک نگاه",
                subtitle = "نشانه‌گذاری روزهای پرداخت اقساط وام و قبوض دوره‌ای در ${model.monthTitleFa}",
                icon = Icons.Default.CalendarMonth,
                accentColor = ext.positive,
                trailing = if (onOpenFullCalendar != null) {
                    {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ext.positive.copy(alpha = 0.14f),
                            border = BorderStroke(0.8.dp, ext.positive.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onOpenFullCalendar() }
                                .testTag("open_full_payment_calendar_btn")
                        ) {
                            Text(
                                text = "تقویم کامل",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = ext.positive,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                } else null
            )

            // Compact Month Switcher & Summary Pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = {
                            val (pY, pM) = JalaliCalendarEngine.shiftJalaliYearMonth(previewYear, previewMonth, -1)
                            previewYear = pY
                            previewMonth = pM
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "ماه قبل",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = model.monthTitleFa,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    IconButton(
                        onClick = {
                            val (nY, nM) = JalaliCalendarEngine.shiftJalaliYearMonth(previewYear, previewMonth, 1)
                            previewYear = nY
                            previewMonth = nM
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "ماه بعد",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CalendarLegendDot(
                        label = "${PersianCurrencyEngine.toPersianDigits(model.loanDueCount.toString())} قسط وام",
                        color = Color(EventType.LOAN_DUE_DATE.colorHex)
                    )
                    CalendarLegendDot(
                        label = "${PersianCurrencyEngine.toPersianDigits(model.recurringBillCount.toString())} قبض ثابت",
                        color = Color(EventType.RECURRING_BILL.colorHex)
                    )
                }
            }

            // Weekday Header Row (ش .. ج)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                JalaliCalendarEngine.WEEKDAY_SHORT.forEachIndexed { idx, shortDay ->
                    Text(
                        text = shortDay,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (idx == 6) ext.danger else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 7-Column Month Grid
            val totalSlots = model.leadingEmptySlots + model.cells.size
            val rowCount = (totalSlots + 6) / 7
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                for (row in 0 until rowCount) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        for (col in 0 until 7) {
                            val slotIdx = (row * 7) + col
                            val dayIdx = slotIdx - model.leadingEmptySlots
                            if (dayIdx in model.cells.indices) {
                                val cell = model.cells[dayIdx]
                                val isSelected = selectedDay == cell.dayOfMonth
                                PersianDayGridCell(
                                    cell = cell,
                                    isSelected = isSelected,
                                    onClick = {
                                        selectedDay = if (isSelected) null else cell.dayOfMonth
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            } else {
                                Spacer(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(0.95f)
                                )
                            }
                        }
                    }
                }
            }

            // Upcoming / Selected Day Due Dates Strip
            if (previewItems.isNotEmpty()) {
                HorizontalDivider(color = ext.cardBorderBottom.copy(alpha = 0.35f))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (selectedCell != null) {
                            "سررسیدهای روز ${PersianCurrencyEngine.toPersianDigits(selectedCell.dayOfMonth.toString())} ${JalaliCalendarEngine.getMonthName(model.month)}:"
                        } else {
                            "نزدیک‌ترین سررسیدهای وام و قبوض ماه:"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    previewItems.forEach { item ->
                        val accent = Color(item.eventType.colorHex)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = accent.copy(alpha = 0.10f),
                            border = BorderStroke(0.8.dp, accent.copy(alpha = 0.30f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(accent)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.title,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${item.eventType.badgeFa} • ${JalaliCalendarEngine.formatJalaliShortText(item.dateJalali)} (${item.relativeStatusFa})",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Text(
                                    text = if (privacyMasked) {
                                        "••••"
                                    } else {
                                        PersianCurrencyEngine.formatAmount(item.amountToman, currencyUnit)
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = accent
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarKpiPill(
    label: String,
    value: String,
    subtitle: String? = null,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accentColor.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.30f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 9.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun PersianDayGridCell(
    cell: PersianCalendarDayCell,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalTarazinoColors.current
    val animController = LocalAnimationController.current
    val scaleAnim = rememberSpringFloatAnimatable(
        targetValue = if (isSelected) 1.06f else 1f,
        initialValue = 1f,
        springSpec = animController.pressScaleSpringSpec
    )

    val bgColor = when {
        isSelected -> ext.positive.copy(alpha = 0.24f)
        cell.isToday -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        cell.hasOverdueEvent -> ext.danger.copy(alpha = 0.12f)
        cell.hasUpcomingPayment -> Color(EventType.LOAN_DUE_DATE.colorHex).copy(alpha = 0.13f)
        cell.allEventsCompleted -> ext.positive.copy(alpha = 0.10f)
        cell.hasEvents -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f)
        else -> MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.45f)
    }
    val borderColor = when {
        isSelected -> ext.positive
        cell.isToday -> MaterialTheme.colorScheme.primary
        cell.hasOverdueEvent -> ext.danger.copy(alpha = 0.65f)
        cell.hasUpcomingPayment -> Color(EventType.LOAN_DUE_DATE.colorHex).copy(alpha = 0.55f)
        cell.allEventsCompleted -> ext.positive.copy(alpha = 0.45f)
        cell.hasEvents -> ext.cardBorderTop.copy(alpha = 0.65f)
        else -> Color.Transparent
    }

    Box(
        modifier = modifier
            .aspectRatio(0.92f)
            .graphicsLayer {
                scaleX = scaleAnim.value
                scaleY = scaleAnim.value
            }
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .border(
                width = if (isSelected || cell.isToday || cell.hasUpcomingPayment) 1.5.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .testTag("calendar_day_cell_${cell.dayOfMonth}"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(vertical = 3.dp, horizontal = 2.dp)
        ) {
            Text(
                text = PersianCurrencyEngine.toPersianDigits(cell.dayOfMonth.toString()),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (cell.isToday || isSelected || cell.hasEvents) FontWeight.ExtraBold else FontWeight.Medium,
                color = when {
                    isSelected -> ext.positive
                    cell.isFriday -> ext.danger
                    else -> MaterialTheme.colorScheme.onSurface
                }
            )
            if (cell.hasEvents) {
                Spacer(modifier = Modifier.height(3.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (cell.loanDueCount > 0) {
                        Box(
                            modifier = Modifier
                                .size(5.5.dp)
                                .clip(CircleShape)
                                .background(Color(EventType.LOAN_DUE_DATE.colorHex))
                        )
                    }
                    if (cell.recurringBillCount > 0) {
                        Box(
                            modifier = Modifier
                                .size(5.5.dp)
                                .clip(CircleShape)
                                .background(Color(EventType.RECURRING_BILL.colorHex))
                        )
                    }
                    if (cell.milestoneCount > 0) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(Color(EventType.PAYMENT_MILESTONE.colorHex))
                        )
                    }
                    if (cell.checkOrReminderCount > 0) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(Color(EventType.CHECK_MATURITY.colorHex))
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarLegendDot(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun PersianCalendarEventRow(
    item: MonthlyCalendarEventItem,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onToggleCompleted: () -> Unit,
    onDelete: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val ext = LocalTarazinoColors.current
    val accent = Color(item.eventType.colorHex)
    val typeIcon = when (item.eventType) {
        EventType.LOAN_DUE_DATE -> Icons.Default.AccountBalanceWallet
        EventType.RECURRING_BILL -> Icons.Default.EventRepeat
        EventType.PAYMENT_MILESTONE -> Icons.Default.Flag
        EventType.CHECK_MATURITY -> Icons.AutoMirrored.Filled.ReceiptLong
        EventType.REMINDER -> Icons.Default.NotificationsActive
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (item.isCompleted) {
            ext.positive.copy(alpha = 0.08f)
        } else if (item.isOverdue) {
            ext.danger.copy(alpha = 0.10f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f)
        },
        border = BorderStroke(
            1.dp,
            if (item.isCompleted) ext.positive.copy(alpha = 0.35f)
            else if (item.isOverdue) ext.danger.copy(alpha = 0.45f)
            else accent.copy(alpha = 0.30f)
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("calendar_event_card_${item.stableKey}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            IconButton(
                onClick = onToggleCompleted,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("calendar_event_toggle_${item.stableKey}")
            ) {
                Icon(
                    imageVector = if (item.isCompleted) {
                        Icons.Default.CheckCircle
                    } else {
                        Icons.Default.RadioButtonUnchecked
                    },
                    contentDescription = if (item.isCompleted) "تکمیل‌شده" else "علامت‌گذاری به عنوان تکمیل‌شده",
                    tint = if (item.isCompleted) ext.positive else accent,
                    modifier = Modifier.size(24.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = typeIcon,
                        contentDescription = item.eventType.badgeFa,
                        tint = accent,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = item.eventType.badgeFa,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = accent
                    )
                    Text(
                        text = "• ${JalaliCalendarEngine.formatJalaliShortText(item.dateJalali)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Text(
                    text = item.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textDecoration = if (item.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (item.counterpartyName.isNotBlank()) {
                        Text(
                            text = item.counterpartyName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = item.relativeStatusFa,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = when {
                            item.isCompleted -> ext.positive
                            item.isOverdue -> ext.danger
                            else -> MaterialTheme.colorScheme.secondary
                        }
                    )
                }

                if (item.notes.isNotBlank()) {
                    Text(
                        text = item.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                if (item.amountToman > 0L) {
                    Text(
                        text = if (privacyMasked) {
                            "••••"
                        } else {
                            PersianCurrencyEngine.formatAmount(item.amountToman, currencyUnit)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (item.isCompleted) ext.positive else MaterialTheme.colorScheme.onSurface
                    )
                }
                if (onDelete != null) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("calendar_event_delete_${item.stableKey}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "حذف رویداد",
                            tint = ext.danger.copy(alpha = 0.85f),
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }
    }
}
