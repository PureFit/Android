package com.purefit.app.ui.screens.plan

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.purefit.app.data.api.models.PlanStatusDto
import com.purefit.app.data.api.models.PlanType
import com.purefit.app.data.api.models.PlanWeekSkeletonDto
import com.purefit.app.ui.theme.Lime
import com.purefit.app.ui.theme.SofiaSansFamily
import kotlin.math.roundToInt

// ── Шаги сборки ──────────────────────────────────────────────────────────────

private val phases = listOf(
    "Анализируем запрос",
    "Строим структуру плана",
    "Подбираем упражнения",
    "Финальная проверка"
)

/**
 * Возвращает индекс текущего активного этапа (0–3), или 4 когда план готов.
 *
 * | isAnalyzing | status           | phase | Активный этап            |
 * |-------------|------------------|-------|--------------------------|
 * | true        | любой            | 0     | Анализируем запрос       |
 * | false       | Generating/null  | 1     | Строим структуру плана   |
 * | false       | SkeletonReady    | 2     | Подбираем упражнения     |
 * | false       | ExercisesReady   | 3     | Финальная проверка       |
 * | false       | Active           | 4     | — (этапы скрыты)         |
 */
private fun computedPhase(isAnalyzing: Boolean, isGenerating: Boolean, status: String?): Int = when {
    isAnalyzing              -> 0
    status == "ExercisesReady" -> 3
    status == "SkeletonReady"  -> 2
    isGenerating             -> 1
    status == "Active"       -> 4
    else                     -> 0
}

// ── Вспомогательные функции ───────────────────────────────────────────────────

private val MONTHS_RU = listOf(
    "января", "февраля", "марта", "апреля", "мая", "июня",
    "июля", "августа", "сентября", "октября", "ноября", "декабря"
)

private fun formatDateShort(isoDate: String): String = try {
    val parts = isoDate.split("-")
    val day   = parts[2].trimStart('0')
    val month = MONTHS_RU[parts[1].toInt() - 1]
    "$day $month"
} catch (_: Exception) { isoDate.orEmpty() }

private fun barDateLabel(startDate: String, endDate: String): String = try {
    val s = startDate.split("-")[2].trimStart('0')
    val e = endDate.split("-")[2].trimStart('0')
    "$s–$e"
} catch (_: Exception) { "" }

private fun weeksLabel(n: Int): String = when {
    n % 10 == 1 && n % 100 != 11               -> "$n неделя"
    n % 10 in 2..4 && n % 100 !in 12..14       -> "$n недели"
    else                                         -> "$n недель"
}

// ── Главный экран сборки ──────────────────────────────────────────────────────

@Composable
fun BuildingScreen(
    planStatus: PlanStatusDto?,
    isGenerating: Boolean,
    isAnalyzing: Boolean,
    isFailed: Boolean,
    cachedSkeletonWeeks: List<PlanWeekSkeletonDto>?,
    onPlanReady: () -> Unit,
    onRetry: () -> Unit,
    onMinimize: () -> Unit,
    onBuildingOpened: () -> Unit = {},
    onBuildingClosed: () -> Unit = {},
    planAnswers: String? = null
) {
    DisposableEffect(Unit) {
        onBuildingOpened()
        onDispose { onBuildingClosed() }
    }

    BackHandler { onMinimize() }

    if (isFailed) {
        BuildingErrorContent(planAnswers, onRetry, onMinimize)
        return
    }

    val status  = planStatus?.status
    val isReady = status == "Active"
    val phase   = computedPhase(isAnalyzing, isGenerating, status)

    // Данные недель: актуальные или кэшированные (не пропадают при переходе в Active)
    val weeks = planStatus?.skeletonWeeks?.takeIf { it.isNotEmpty() }
        ?: cachedSkeletonWeeks?.takeIf { it.isNotEmpty() }
    val known = weeks != null

    // Текст под заголовком в состоянии «готово»
    val readyText = remember(planStatus, weeks) {
        if (planStatus == null) return@remember ""
        val total = planStatus.planDurationWeeks * planStatus.sessionsPerWeek
        if (weeks != null) {
            val start = formatDateShort(weeks.first().startDate)
            val end   = formatDateShort(weeks.last().endDate)
            "$start – $end, $total тренировок"
        } else {
            "$total тренировок"
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0C0E0A))
    ) {
        Column(modifier = Modifier.fillMaxSize()) {

            // ── Прокручиваемый контент ────────────────────────────────────────
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .statusBarsPadding()
                    .padding(top = 54.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {

                // ── Заголовок ────────────────────────────────────────────────
                Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                    if (isReady) {
                        DoneCheckmarkCircle()
                        Spacer(Modifier.height(20.dp))
                    }
                    Text(
                        text = if (isReady) "План готов" else "Собираем план",
                        fontFamily = SofiaSansFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 62.sp,
                        lineHeight = 54.sp,  // 62 × 0.88
                        color = Color(0xFFF2F4EC)
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = if (isReady)
                            readyText
                        else
                            "Обычно 2–3 минуты. Можно свернуть, пришлём уведомление.",
                        fontSize = 16.sp,
                        lineHeight = 22.sp,
                        color = Color(0xFFCDD2C2)
                    )
                }

                // ── Этапы (скрыты когда готово) ───────────────────────────────
                if (!isReady) {
                    PhaseCircles(
                        phase = phase,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }

                // ── Диаграмма недель ─────────────────────────────────────────
                WeekDiagramSection(
                    known  = known,
                    weeks  = weeks,
                    isReady = isReady
                )
            }

            // ── Карточка параметров (не прокручивается) ───────────────────────
            if (planStatus != null) {
                BuildingSummaryCard(
                    dto = planStatus,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }

            // ── Кнопки ───────────────────────────────────────────────────────
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 26.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isReady) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(58.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(Lime)
                            .clickable { onPlanReady() },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "Открыть план",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF12160A)
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(58.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color(0xFF1F231B))
                            .clickable { onMinimize() },
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ChevronDownIcon()
                            Text(
                                "Свернуть",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFF2F4EC)
                            )
                        }
                    }
                }
            }
        }
    }
}

// ── Иконка шеврона вниз ───────────────────────────────────────────────────────

@Composable
private fun ChevronDownIcon() {
    Canvas(modifier = Modifier.size(20.dp)) {
        val path = Path()
        val sx = size.width / 24f
        val sy = size.height / 24f
        path.moveTo(5f * sx,  9f * sy)
        path.lineTo(12f * sx, 16f * sy)
        path.lineTo(19f * sx, 9f * sy)
        drawPath(path, Color(0xFFF2F4EC), style = Stroke(2f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

// ── Круглая галочка «готово» с pop-анимацией ─────────────────────────────────

@Composable
private fun DoneCheckmarkCircle() {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    AnimatedVisibility(
        visible = visible,
        enter = scaleIn(
            initialScale = 0.3f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness    = Spring.StiffnessMedium
            )
        ) + fadeIn(tween(350))
    ) {
        Box(
            modifier = Modifier
                .size(76.dp)
                .clip(CircleShape)
                .background(Lime),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(44.dp)) {
                val path = Path()
                val sx = size.width / 24f
                val sy = size.height / 24f
                path.moveTo(5f * sx,  12.5f * sy)
                path.lineTo(9.5f * sx, 17f * sy)
                path.lineTo(19f * sx,  7.5f * sy)
                drawPath(
                    path, Color(0xFF12160A),
                    style = Stroke(2f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        }
    }
}

// ── Список этапов с кружками ──────────────────────────────────────────────────

@Composable
private fun PhaseCircles(phase: Int, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        phases.forEachIndexed { i, label ->
            val isDone    = i < phase
            val isCurrent = i == phase
            val textWeight = if (isCurrent) FontWeight.Bold else FontWeight(500)
            val textColor  = if (i > phase) Color(0xFFA5AB99) else Color(0xFFF2F4EC)

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when {
                    isDone    -> PhaseCircleDone()
                    isCurrent -> PhaseCircleSpin()
                    else      -> PhaseCircleEmpty()
                }
                Text(
                    text = label,
                    fontSize = 16.sp,
                    fontWeight = textWeight,
                    color = textColor
                )
            }
        }
    }
}

@Composable
private fun PhaseCircleDone() {
    Canvas(modifier = Modifier.size(24.dp)) {
        drawCircle(Color(0xFFCCF71A))
        val path = Path()
        val sx = size.width / 24f
        val sy = size.height / 24f
        path.moveTo(5f * sx,  12.5f * sy)
        path.lineTo(9.5f * sx, 17f * sy)
        path.lineTo(19f * sx,  7.5f * sy)
        drawPath(
            path, Color(0xFF12160A),
            style = Stroke(2f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
private fun PhaseCircleSpin() {
    val angle by rememberInfiniteTransition(label = "spin").animateFloat(
        initialValue = 0f,
        targetValue  = 360f,
        animationSpec = infiniteRepeatable(
            tween(1000, easing = LinearEasing),
            RepeatMode.Restart
        ),
        label = "spinAngle"
    )
    Canvas(modifier = Modifier.size(24.dp)) {
        val stroke = 3.dp.toPx()
        val r = size.minDimension / 2f - stroke / 2f
        // Серое кольцо
        drawCircle(Color(0xFF3A3F34), radius = r, style = Stroke(stroke))
        // Лаймовая дуга, вращается
        rotate(angle) {
            drawArc(
                color     = Color(0xFFCCF71A),
                startAngle = -90f,
                sweepAngle = 90f,
                useCenter  = false,
                topLeft    = Offset(stroke / 2f, stroke / 2f),
                size       = Size(size.width - stroke, size.height - stroke),
                style      = Stroke(stroke)
            )
        }
    }
}

@Composable
private fun PhaseCircleEmpty() {
    Canvas(modifier = Modifier.size(24.dp)) {
        val stroke = 3.dp.toPx()
        val r = size.minDimension / 2f - stroke / 2f
        drawCircle(Color(0xFF2B2F27), radius = r, style = Stroke(stroke))
    }
}

// ── Секция диаграммы недель ───────────────────────────────────────────────────

@Composable
private fun WeekDiagramSection(
    known: Boolean,
    weeks: List<PlanWeekSkeletonDto>?,
    isReady: Boolean
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(
            text = if (known) "Нагрузка по неделям" else "Здесь появятся недели",
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.17).sp,
            color = Color(0xFFF2F4EC),
            modifier = Modifier.padding(horizontal = 20.dp)
        )

        if (known && !weeks.isNullOrEmpty()) {
            if (weeks.size > 4) {
                // Прокрутка вбок до края экрана
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    itemsIndexed(weeks) { i, week ->
                        WeekBarColumn(
                            week = week,
                            modifier = Modifier.width(76.dp),
                            isFirstDone = isReady && i == 0
                        )
                    }
                }
            } else {
                // Столбики занимают всю ширину поровну
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    weeks.forEachIndexed { i, week ->
                        WeekBarColumn(
                            week = week,
                            modifier = Modifier.weight(1f),
                            isFirstDone = isReady && i == 0
                        )
                    }
                }
            }
        } else {
            BuildingPlaceholderBars()
        }
    }
}

// ── Один столбик диаграммы ────────────────────────────────────────────────────

@Composable
private fun WeekBarColumn(
    week: PlanWeekSkeletonDto,
    modifier: Modifier,
    isFirstDone: Boolean
) {
    val barHeight = (week.loadPercent * 1.35f).roundToInt().dp
    val barColor  = if (isFirstDone) Lime else Color(0xFF3A3F34)
    val name      = week.alias?.ifBlank { "Нед. ${week.weekNumber}" } ?: "Нед. ${week.weekNumber}"
    val dateLabel = barDateLabel(week.startDate, week.endDate)

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Процент над столбиком (Sofia Sans 24sp 800)
        Text(
            text = "${week.loadPercent}%",
            fontFamily = SofiaSansFamily,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 24.sp,
            lineHeight = 24.sp,
            color = Color(0xFFF2F4EC),
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        // Столбик
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeight)
                .clip(RoundedCornerShape(16.dp))
                .background(barColor)
        )
        Spacer(Modifier.height(8.dp))
        // Название под столбиком
        Text(
            text = name,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 17.sp,
            color = Color(0xFFF2F4EC),
            textAlign = TextAlign.Center,
            maxLines = 1
        )
        // Дата
        Text(
            text = dateLabel,
            fontSize = 12.sp,
            lineHeight = 17.sp,
            color = Color(0xFFA5AB99),
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}

// ── Заглушка: анимированные пустые столбики ───────────────────────────────────

@Composable
private fun BuildingPlaceholderBars() {
    val alpha by rememberInfiniteTransition(label = "grow").animateFloat(
        initialValue = 0.45f,
        targetValue  = 1f,
        animationSpec = infiniteRepeatable(
            tween(800, easing = FastOutSlowInEasing),
            RepeatMode.Reverse
        ),
        label = "growAlpha"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        repeat(4) {
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(Modifier.height(24.dp)) // место под процент
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF1F231B).copy(alpha = alpha))
                )
                Spacer(Modifier.height(8.dp))
                Spacer(Modifier.height(17.dp)) // место под название
                Spacer(Modifier.height(17.dp)) // место под дату
            }
        }
    }
}

// ── Карточка параметров (вертикальная) ───────────────────────────────────────

@Composable
fun BuildingSummaryCard(dto: PlanStatusDto, modifier: Modifier = Modifier) {
    val goalLabel     = try { PlanType.valueOf(dto.planType).label } catch (_: Exception) { dto.planType.orEmpty() }
    val sessionsLabel = "${dto.sessionsPerWeek} в неделю по ${dto.sessionDurationMinutes} минут"
    val durationLabel = weeksLabel(dto.planDurationWeeks)

    val rows = listOf(
        "Цель"         to goalLabel,
        "Тренировки"   to sessionsLabel,
        "Длительность" to durationLabel
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0xFF171A14))
            .padding(horizontal = 18.dp, vertical = 6.dp)
    ) {
        rows.forEachIndexed { i, (key, value) ->
            if (i > 0) {
                // Разделитель между строками
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Color(0xFF2B2F27))
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = key,
                    fontSize = 15.sp,
                    lineHeight = 20.sp,
                    color = Color(0xFFA5AB99)
                )
                Spacer(Modifier.width(16.dp))
                Text(
                    text = value,
                    fontSize = 15.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFF2F4EC),
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

// ── Экран ошибки ──────────────────────────────────────────────────────────────

@Composable
private fun BuildingErrorContent(
    planAnswers: String?,
    onRetry: () -> Unit,
    onMinimize: () -> Unit
) {
    var showAnswersDialog by remember { mutableStateOf(false) }

    if (showAnswersDialog && planAnswers != null) {
        AnswersDialog(requestJson = planAnswers, onDismiss = { showAnswersDialog = false })
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0C0E0A))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Верхний заголовок
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 20.dp, top = 54.dp, end = 20.dp)
        ) {
            Text(
                text = "Не получилось",
                fontFamily = SofiaSansFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 62.sp,
                lineHeight = 54.sp,
                color = Color(0xFFF2F4EC)
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Сервер не ответил. Ответы сохранены, заново заполнять не нужно.",
                fontSize = 16.sp,
                lineHeight = 22.sp,
                color = Color(0xFFCDD2C2)
            )
        }

        // Кнопки внизу
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 26.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (planAnswers != null) {
                Box(
                    modifier = Modifier
                        .height(58.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFF1F231B))
                        .clickable { showAnswersDialog = true }
                        .padding(horizontal = 20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "Ответы",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFF2F4EC)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(58.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Lime)
                    .clickable { onRetry() },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "Повторить",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF12160A)
                )
            }
        }
    }
}

// ── Диалог «Ответы» ───────────────────────────────────────────────────────────

@Composable
private fun AnswersDialog(requestJson: String, onDismiss: () -> Unit) {
    val fields: List<Pair<String, String>> = remember(requestJson) {
        try {
            val obj = org.json.JSONObject(requestJson)
            buildList {
                obj.optString("planType").takeIf { it.isNotBlank() }?.let {
                    val label = try { PlanType.valueOf(it).label } catch (_: Exception) { it }
                    add("Категория" to label)
                }
                obj.optString("planSubType").takeIf { it.isNotBlank() }?.let {
                    add("Подтип" to it)
                }
                val spw = obj.optInt("sessionsPerWeek", 0)
                val dur = obj.optInt("sessionDurationMinutes", 0)
                if (spw > 0) add("Тренировок в неделю" to "$spw × $dur мин")
                val weeks = obj.optInt("planDurationWeeks", 0)
                if (weeks > 0) add("Длительность" to weeksLabel(weeks))
                obj.optString("freeTextWish").takeIf { it.isNotBlank() }?.let {
                    add("Пожелание" to it)
                }
            }
        } catch (_: Exception) { emptyList() }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF171A14),
        title = {
            Text("Ответы", color = Color(0xFFF2F4EC), fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                fields.forEach { (label, value) ->
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            label,
                            fontSize = 13.sp,
                            color = Color(0xFFA5AB99),
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            value,
                            fontSize = 13.sp,
                            color = Color(0xFFF2F4EC),
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1.5f)
                        )
                    }
                }
                if (fields.isEmpty()) {
                    Text("Данные недоступны", fontSize = 13.sp, color = Color(0xFFA5AB99))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Закрыть", color = Lime)
            }
        }
    )
}
