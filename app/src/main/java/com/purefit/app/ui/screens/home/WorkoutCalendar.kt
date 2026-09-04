package com.purefit.app.ui.screens.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.purefit.app.ui.theme.*
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

private val EVENT_COLORS = mapOf(
    WorkoutEventType.PLANNED to Lime,
    WorkoutEventType.CUSTOM_EXTERNAL to Color(0xFFE8A44C),
    WorkoutEventType.CUSTOM_INTERNAL to Color(0xFF4C9BE8),
    WorkoutEventType.GOOGLE_CALENDAR to Color(0xFF9C6FE8)
)

private const val GRID_START_HOUR = 6
private const val GRID_END_HOUR = 23
private val HOUR_HEIGHT = 56.dp
private val TIME_COL_WIDTH = 44.dp
private val GRID_VISIBLE_HEIGHT = 280.dp

enum class CalendarMode { MONTH, WEEK }

@Composable
fun WorkoutCalendar(
    events: List<WorkoutEvent> = emptyList(),
    onTrainingClick: (setId: String, planTrainingId: String?) -> Unit = { _, _ -> },
    onTrainingReschedule: (String, LocalDateTime) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    var mode by remember { mutableStateOf(CalendarMode.WEEK) }
    var selectedDate by remember { mutableStateOf(LocalDate.now()) }
    var displayedMonth by remember { mutableStateOf(YearMonth.now()) }

    Column(modifier = modifier.fillMaxWidth()) {
        ModeToggle(mode = mode, onModeChange = {
            mode = it
            if (it == CalendarMode.MONTH) displayedMonth = YearMonth.from(selectedDate)
        })

        Spacer(Modifier.height(16.dp))

        when (mode) {
            CalendarMode.MONTH -> {
                MonthView(
                    yearMonth = displayedMonth,
                    selectedDate = selectedDate,
                    events = events,
                    onDateSelected = { selectedDate = it },
                    onMonthChange = { displayedMonth = it }
                )

                Spacer(Modifier.height(16.dp))

                val dayEvents = events.filter { it.startTime.toLocalDate() == selectedDate }
                if (dayEvents.isNotEmpty()) {
                    DayEventList(
                        date = selectedDate,
                        events = dayEvents,
                        onTrainingClick = onTrainingClick
                    )
                } else {
                    EmptyDayHint(date = selectedDate)
                }
            }

            CalendarMode.WEEK -> {
                WeekGridView(
                    selectedDate = selectedDate,
                    events = events,
                    onWeekChange = { selectedDate = it },
                    onTrainingClick = onTrainingClick,
                    onTrainingReschedule = onTrainingReschedule
                )
            }
        }
    }
}

// ── Mode toggle ───────────────────────────────────────────────────────────────

@Composable
private fun ModeToggle(mode: CalendarMode, onModeChange: (CalendarMode) -> Unit) {
    val colors = LocalAppColors.current
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(colors.card)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        CalendarMode.entries.forEach { m ->
            val isSelected = m == mode
            val bgColor by animateColorAsState(
                targetValue = if (isSelected) Lime else Color.Transparent,
                animationSpec = tween(200), label = "tab_bg"
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(bgColor)
                    .clickable { onModeChange(m) }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = m.name.lowercase().replaceFirstChar { it.uppercase() },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isSelected) colors.background else colors.textSecondary,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                )
            }
        }
    }
}

// ── Month view ────────────────────────────────────────────────────────────────

@Composable
private fun MonthView(
    yearMonth: YearMonth,
    selectedDate: LocalDate,
    events: List<WorkoutEvent>,
    onDateSelected: (LocalDate) -> Unit,
    onMonthChange: (YearMonth) -> Unit
) {
    val colors = LocalAppColors.current
    val today = LocalDate.now()
    val eventDates = remember(events) { events.map { it.startTime.toLocalDate() }.toSet() }

    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = { onMonthChange(yearMonth.minusMonths(1)) }) {
                Icon(Icons.Default.ChevronLeft, contentDescription = null, tint = colors.textSecondary)
            }
            Text(
                text = yearMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)),
                style = MaterialTheme.typography.titleMedium,
                color = colors.onBackground
            )
            IconButton(onClick = { onMonthChange(yearMonth.plusMonths(1)) }) {
                Icon(Icons.Default.ChevronRight, contentDescription = null, tint = colors.textSecondary)
            }
        }

        Spacer(Modifier.height(8.dp))

        Row(modifier = Modifier.fillMaxWidth()) {
            listOf("Mo", "Tu", "We", "Th", "Fr", "Sa", "Su").forEach { d ->
                Text(
                    text = d,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textHint
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        val firstDayOfMonth = yearMonth.atDay(1)
        val startOffset = firstDayOfMonth.dayOfWeek.value - 1
        val daysInMonth = yearMonth.lengthOfMonth()
        val rows = (startOffset + daysInMonth + 6) / 7

        repeat(rows) { row ->
            Row(modifier = Modifier.fillMaxWidth()) {
                repeat(7) { col ->
                    val dayNum = row * 7 + col - startOffset + 1
                    if (dayNum < 1 || dayNum > daysInMonth) {
                        Box(modifier = Modifier.weight(1f).height(44.dp))
                    } else {
                        val date = yearMonth.atDay(dayNum)
                        val isSelected = date == selectedDate
                        val isToday = date == today
                        val hasEvent = date in eventDates
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .padding(2.dp)
                                .clip(CircleShape)
                                .background(when {
                                    isSelected -> Lime
                                    isToday -> colors.surfaceVariant
                                    else -> Color.Transparent
                                })
                                .clickable { onDateSelected(date) },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = dayNum.toString(),
                                    fontSize = 14.sp,
                                    fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal,
                                    color = when {
                                        isSelected -> colors.background
                                        isToday -> Lime
                                        else -> colors.onBackground
                                    }
                                )
                                if (hasEvent) {
                                    Spacer(Modifier.height(2.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(4.dp)
                                            .clip(CircleShape)
                                            .background(if (isSelected) colors.background else Lime)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ── Week grid view (Google Calendar style) ────────────────────────────────────

@Composable
private fun WeekGridView(
    selectedDate: LocalDate,
    events: List<WorkoutEvent>,
    onWeekChange: (LocalDate) -> Unit,
    onTrainingClick: (setId: String, planTrainingId: String?) -> Unit = { _, _ -> },
    onTrainingReschedule: (String, LocalDateTime) -> Unit = { _, _ -> }
) {
    val colors = LocalAppColors.current
    val today = LocalDate.now()
    val monday = selectedDate.with(DayOfWeek.MONDAY)
    val weekDates = (0..6).map { monday.plusDays(it.toLong()) }

    val totalHours = GRID_END_HOUR - GRID_START_HOUR + 1
    val density = LocalDensity.current
    val hourHeightPx = with(density) { HOUR_HEIGHT.toPx() }
    val totalHeightDp: Dp = HOUR_HEIGHT * totalHours

    val now = LocalTime.now()
    val initialScrollOffset = remember {
        val hoursFromStart = (now.hour - GRID_START_HOUR - 1).coerceAtLeast(0)
        (hoursFromStart * hourHeightPx).roundToInt()
    }
    val scrollState = rememberScrollState(initial = initialScrollOffset)
    var anyDragging by remember { mutableStateOf(false) }

    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = { onWeekChange(selectedDate.minusWeeks(1)) }) {
                Icon(Icons.Default.ChevronLeft, contentDescription = null, tint = colors.textSecondary)
            }
            Text(
                text = buildWeekLabel(monday),
                style = MaterialTheme.typography.titleSmall,
                color = colors.onBackground
            )
            IconButton(onClick = { onWeekChange(selectedDate.plusWeeks(1)) }) {
                Icon(Icons.Default.ChevronRight, contentDescription = null, tint = colors.textSecondary)
            }
        }

        Spacer(Modifier.height(4.dp))

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val colWidth = (maxWidth - TIME_COL_WIDTH) / 7
            val colWidthPx = with(density) { colWidth.toPx() }

            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surface)
                        .padding(bottom = 4.dp)
                ) {
                    Spacer(Modifier.width(TIME_COL_WIDTH))
                    weekDates.forEach { date ->
                        val isToday = date == today
                        Column(
                            modifier = Modifier.width(colWidth),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = date.dayOfWeek
                                    .getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
                                    .take(2)
                                    .uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isToday) Lime else colors.textHint,
                                fontSize = 9.sp
                            )
                            Spacer(Modifier.height(2.dp))
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(if (isToday) Lime else Color.Transparent),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = date.dayOfMonth.toString(),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isToday) colors.background else colors.onBackground
                                )
                            }
                        }
                    }
                }

                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(colors.textHint.copy(alpha = 0.2f))
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(GRID_VISIBLE_HEIGHT)
                        .verticalScroll(scrollState, enabled = !anyDragging)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(totalHeightDp)
                    ) {
                        Column(modifier = Modifier.width(TIME_COL_WIDTH)) {
                            repeat(totalHours) { i ->
                                val hour = GRID_START_HOUR + i
                                Box(
                                    modifier = Modifier
                                        .width(TIME_COL_WIDTH)
                                        .height(HOUR_HEIGHT),
                                    contentAlignment = Alignment.TopEnd
                                ) {
                                    Text(
                                        text = "%02d:00".format(hour),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textHint,
                                        fontSize = 9.sp,
                                        modifier = Modifier.padding(end = 6.dp, top = 4.dp)
                                    )
                                }
                            }
                        }

                        Box(
                            Modifier
                                .width(1.dp)
                                .height(totalHeightDp)
                                .background(colors.textHint.copy(alpha = 0.15f))
                        )

                        weekDates.forEach { date ->
                            val dayEvents = events
                                .filter { it.startTime.toLocalDate() == date }

                            Box(
                                modifier = Modifier
                                    .width(colWidth)
                                    .height(totalHeightDp)
                            ) {
                                repeat(totalHours) { i ->
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(1.dp)
                                            .offset(y = HOUR_HEIGHT * i)
                                            .background(colors.textHint.copy(alpha = 0.08f))
                                    )
                                }

                                dayEvents.forEach { event ->
                                    val startHourOffset = event.startTime.hour - GRID_START_HOUR
                                    val startMinOffset = event.startTime.minute
                                    val yOffsetDp = HOUR_HEIGHT * startHourOffset +
                                            HOUR_HEIGHT * (startMinOffset / 60f)
                                    val heightDp = (HOUR_HEIGHT * (event.durationMinutes / 60f))
                                        .coerceAtLeast(20.dp)
                                    val color = EVENT_COLORS[event.type] ?: Lime
                                    val isPlanned = event.type == WorkoutEventType.PLANNED

                                    var dragOffsetX by remember(event.id) { mutableStateOf(0f) }
                                    var dragOffsetY by remember(event.id) { mutableStateOf(0f) }
                                    var isDragging by remember(event.id) { mutableStateOf(false) }

                                    Box(
                                        modifier = Modifier
                                            .padding(horizontal = 1.dp)
                                            .width(colWidth - 2.dp)
                                            .height(heightDp)
                                            .offset {
                                                IntOffset(
                                                    dragOffsetX.roundToInt(),
                                                    (with(density) { yOffsetDp.toPx() } + dragOffsetY).roundToInt()
                                                )
                                            }
                                            .zIndex(if (isDragging) 10f else 1f)
                                            .shadow(if (isDragging) 8.dp else 0.dp, RoundedCornerShape(4.dp))
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(color.copy(alpha = if (isDragging) 0.6f else 0.25f))
                                            .then(if (isPlanned) Modifier.pointerInput(event.id) {
                                                coroutineScope {
                                                    launch {
                                                        detectDragGesturesAfterLongPress(
                                                            onDragStart = { isDragging = true; anyDragging = true },
                                                            onDrag = { change, delta ->
                                                                change.consume()
                                                                dragOffsetX += delta.x
                                                                dragOffsetY += delta.y
                                                            },
                                                            onDragEnd = {
                                                                val dayDelta = (dragOffsetX / colWidthPx).roundToInt()
                                                                val deltaMinutes = (dragOffsetY / hourHeightPx * 60).roundToInt()
                                                                val snapped = (deltaMinutes / 15) * 15
                                                                val newDate = date.plusDays(dayDelta.toLong())
                                                                val newTime = java.time.LocalDateTime.of(
                                                                    newDate,
                                                                    event.startTime.toLocalTime()
                                                                ).plusMinutes(snapped.toLong())
                                                                event.planTrainingId?.let { onTrainingReschedule(it, newTime) }
                                                                dragOffsetX = 0f
                                                                dragOffsetY = 0f
                                                                isDragging = false
                                                                anyDragging = false
                                                            },
                                                            onDragCancel = {
                                                                dragOffsetX = 0f
                                                                dragOffsetY = 0f
                                                                isDragging = false
                                                                anyDragging = false
                                                            }
                                                        )
                                                    }
                                                    launch {
                                                        detectTapGestures(onTap = {
                                                            event.trainingSetId?.let { onTrainingClick(it, event.planTrainingId) }
                                                        })
                                                    }
                                                }
                                            } else Modifier)
                                            .padding(start = 3.dp, top = 2.dp, end = 2.dp, bottom = 2.dp)
                                    ) {
                                        Row(verticalAlignment = Alignment.Top) {
                                            Box(
                                                Modifier
                                                    .width(2.dp)
                                                    .fillMaxHeight()
                                                    .clip(RoundedCornerShape(1.dp))
                                                    .background(color)
                                            )
                                            Spacer(Modifier.width(3.dp))
                                            Text(
                                                text = event.title,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontSize = 9.sp,
                                                color = colors.onBackground,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }

                                if (date == today && now.hour in GRID_START_HOUR..GRID_END_HOUR) {
                                    val nowYDp = HOUR_HEIGHT * (now.hour - GRID_START_HOUR) +
                                            HOUR_HEIGHT * (now.minute / 60f)
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(1.5.dp)
                                            .offset(y = nowYDp)
                                            .background(Color(0xFFFF4D4D))
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .offset(x = (-2).dp, y = nowYDp - 2.75.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFFFF4D4D))
                                    )
                                }
                            }

                            Box(
                                Modifier
                                    .width(1.dp)
                                    .height(totalHeightDp)
                                    .background(colors.textHint.copy(alpha = 0.08f))
                            )
                        }
                    }
                }
            }
        }
    }
}

// ── Day events list (month mode, below calendar) ──────────────────────────────

@Composable
private fun DayEventList(date: LocalDate, events: List<WorkoutEvent>, onTrainingClick: (setId: String, planTrainingId: String?) -> Unit = { _, _ -> }) {
    val colors = LocalAppColors.current
    val formatter = DateTimeFormatter.ofPattern("HH:mm")
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Schedule · ${date.format(DateTimeFormatter.ofPattern("d MMMM", Locale.ENGLISH))}",
            style = MaterialTheme.typography.labelMedium,
            color = colors.textSecondary
        )
        events.sortedBy { it.startTime }.forEach { event ->
            val color = EVENT_COLORS[event.type] ?: Lime
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.card)
                    .then(if (event.type == WorkoutEventType.PLANNED)
                        Modifier.clickable { event.trainingSetId?.let { onTrainingClick(it, event.planTrainingId) } }
                    else Modifier)
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height(36.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(color)
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = event.title, style = MaterialTheme.typography.titleSmall, color = colors.onBackground)
                    Text(
                        text = "${event.startTime.format(formatter)} · ${event.durationMinutes} min",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(color.copy(alpha = 0.15f))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = event.type.name.lowercase().replace("_", " "),
                        style = MaterialTheme.typography.labelSmall,
                        color = color
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyDayHint(date: LocalDate) {
    val colors = LocalAppColors.current
    val isToday = date == LocalDate.now()
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.card)
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = if (isToday) "No workouts planned today" else "Nothing scheduled",
            style = MaterialTheme.typography.bodySmall,
            color = colors.textHint,
            textAlign = TextAlign.Center
        )
    }
}

private fun buildWeekLabel(monday: LocalDate): String {
    val sunday = monday.plusDays(6)
    val fmt = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
    return "${monday.format(fmt)} – ${sunday.format(fmt)}"
}
