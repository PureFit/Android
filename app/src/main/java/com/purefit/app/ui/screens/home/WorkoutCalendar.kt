package com.purefit.app.ui.screens.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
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

private enum class DayStatus { FREE, PLANNED, TODAY_PLANNED, COMPLETED, MISSED }

private val MISSED_BORDER = Color(0xFFFF9560)
private val PLANNED_TILE  = Color(0xFF2B2F27)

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

    // Fresh grouping — no remember() so it always reflects current events list.
    // Avoids stale cache when events load after MonthView first renders.
    val eventsByDate: Map<LocalDate, List<WorkoutEvent>> =
        events.groupBy { it.startTime.toLocalDate() }

    Column {
        // ── Month navigation header ──────────────────────────────────────────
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

        // ── Weekday headers ──────────────────────────────────────────────────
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

        // ── Day grid ─────────────────────────────────────────────────────────
        val firstDayOfMonth = yearMonth.atDay(1)
        val startOffset = firstDayOfMonth.dayOfWeek.value - 1
        val daysInMonth = yearMonth.lengthOfMonth()
        val rows = (startOffset + daysInMonth + 6) / 7

        repeat(rows) { row ->
            Row(modifier = Modifier.fillMaxWidth()) {
                repeat(7) { col ->
                    val dayNum = row * 7 + col - startOffset + 1
                    if (dayNum < 1 || dayNum > daysInMonth) {
                        Box(modifier = Modifier.weight(1f).height(48.dp))
                    } else {
                        val date = yearMonth.atDay(dayNum)
                        val isSelected = date == selectedDate
                        val dayEvents = eventsByDate[date] ?: emptyList()
                        val plannedEvents = dayEvents.filter { it.type == WorkoutEventType.PLANNED }
                        val status: DayStatus = when {
                            plannedEvents.any { it.isCompleted }                              -> DayStatus.COMPLETED
                            plannedEvents.isNotEmpty() && date == today                       -> DayStatus.TODAY_PLANNED
                            plannedEvents.isNotEmpty() && date < today                        -> DayStatus.MISSED
                            plannedEvents.isNotEmpty()                                        -> DayStatus.PLANNED
                            else                                                              -> DayStatus.FREE
                        }

                        val tileColor = when (status) {
                            DayStatus.COMPLETED     -> Lime
                            DayStatus.TODAY_PLANNED -> Color.White
                            DayStatus.PLANNED       -> PLANNED_TILE
                            DayStatus.MISSED        -> PLANNED_TILE
                            DayStatus.FREE          -> Color.Transparent
                        }
                        val numberColor = when (status) {
                            DayStatus.COMPLETED     -> Color(0xFF12160A)
                            DayStatus.TODAY_PLANNED -> Color(0xFF12160A)
                            DayStatus.PLANNED       -> Color.White
                            DayStatus.MISSED        -> MISSED_BORDER
                            DayStatus.FREE          -> if (date == today) Lime else colors.onBackground
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .padding(2.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(tileColor)
                                .then(
                                    if (status == DayStatus.MISSED)
                                        Modifier.border(1.5.dp, MISSED_BORDER, RoundedCornerShape(8.dp))
                                    else Modifier
                                )
                                .then(
                                    if (isSelected && status != DayStatus.FREE)
                                        Modifier.border(2.dp, Lime, RoundedCornerShape(8.dp))
                                    else if (isSelected)
                                        Modifier.border(2.dp, colors.textSecondary, RoundedCornerShape(8.dp))
                                    else Modifier
                                )
                                .clickable { onDateSelected(date) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = dayNum.toString(),
                                fontSize = 13.sp,
                                fontWeight = if (status != DayStatus.FREE || date == today) FontWeight.Bold else FontWeight.Normal,
                                color = numberColor
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(2.dp))
        }

        Spacer(Modifier.height(10.dp))

        // ── Legend ───────────────────────────────────────────────────────────
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LegendItem(color = Lime, label = "Выполнено", colors = colors)
            LegendItem(color = Color.White, label = "Сегодня", colors = colors)
            LegendItem(color = PLANNED_TILE, label = "План", colors = colors)
            LegendItem(color = MISSED_BORDER, label = "Пропущено", colors = colors, isBorder = true)
        }
    }
}

@Composable
private fun LegendItem(
    color: Color,
    label: String,
    colors: AppColors,
    isBorder: Boolean = false
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(if (isBorder) Color(0xFF2B2F27) else color)
                .then(if (isBorder) Modifier.border(1.dp, color, RoundedCornerShape(3.dp)) else Modifier)
        )
        Text(
            text = label,
            fontSize = 10.sp,
            color = colors.textHint
        )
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
    val timeFmt = DateTimeFormatter.ofPattern("H:mm")
    val today = LocalDate.now()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        events.sortedBy { it.startTime }.forEach { event ->
            val isPlanned = event.type == WorkoutEventType.PLANNED
            val isPast = event.startTime.toLocalDate() < today && !event.isCompleted
            val accentColor = when {
                event.isCompleted -> Lime
                isPast            -> MISSED_BORDER
                else              -> EVENT_COLORS[event.type] ?: Lime
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.card)
                    .then(if (isPlanned)
                        Modifier.clickable { event.trainingSetId?.let { onTrainingClick(it, event.planTrainingId) } }
                    else Modifier)
            ) {
                // Training image (gif / cover)
                Box(
                    modifier = Modifier
                        .width(80.dp)
                        .height(80.dp)
                        .clip(RoundedCornerShape(topStart = 14.dp, bottomStart = 14.dp))
                        .background(colors.surfaceVariant)
                ) {
                    if (!event.imageUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = event.imageUrl,
                            contentDescription = event.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(accentColor.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(accentColor)
                            )
                        }
                    }
                }

                // Info column
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .height(80.dp)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = event.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.onBackground,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = event.startTime.format(timeFmt),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
                        Box(
                            modifier = Modifier
                                .size(3.dp)
                                .clip(CircleShape)
                                .background(colors.textHint)
                        )
                        Text(
                            text = "${event.durationMinutes} мин",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
                        if (event.isCompleted) {
                            Spacer(Modifier.width(2.dp))
                            Text("✓", fontSize = 10.sp, color = Lime, fontWeight = FontWeight.Bold)
                        }
                    }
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
