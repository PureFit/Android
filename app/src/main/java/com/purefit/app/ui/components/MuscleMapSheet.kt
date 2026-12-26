package com.purefit.app.ui.components

import android.annotation.SuppressLint
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.purefit.app.data.api.models.WorkloadStatDto
import com.purefit.app.ui.screens.catalog.MuscleSvgMap
import com.purefit.app.ui.theme.*
import kotlinx.coroutines.launch

// ── Public sealed data class ─────────────────────────────────────────────────

sealed class MuscleMapData {
    data class Recovery(
        val stats: List<WorkloadStatDto>,
        val svg: String?
    ) : MuscleMapData()

    data class Load(
        val percentages: Map<String, Float>, // muscleName (en, lowercase) → 0–100
        val subtitle: String,
        val svg: String?
    ) : MuscleMapData()
}

// ── Internal model ───────────────────────────────────────────────────────────

private data class GroupEntry(
    val groupName: String,
    val displayPercent: Int,
    val barFraction: Float,
    val barColor: Color,
    val svgIds: List<String>,
    val statusText: String = "",
    val statusColor: Color = Color.Transparent,
    val children: List<Pair<String, Int>>? = null   // name → percent
)

// ── Muscle group mapping ─────────────────────────────────────────────────────

internal val GROUP_TO_SVG_IDS: Map<String, List<String>> = mapOf(
    "Грудь"                   to listOf("chest"),
    "Плечи"                   to listOf("frontDelts", "sideDelts", "rearDelts"),
    "Трицепс"                 to listOf("triceps"),
    "Бицепс"                  to listOf("biceps"),
    "Предплечья"              to listOf("forearms"),
    "Трапеции"                to listOf("traps"),
    "Спина"                   to listOf("lats", "rotatorCuffs"),
    "Поясница"                to listOf("lowerBack", "neck"),
    "Пресс"                   to listOf("abs"),
    "Косые"                   to listOf("obliques"),
    "Ягодицы"                 to listOf("glutes"),
    "Квадрицепс"              to listOf("quads"),
    "Задняя часть бедра"      to listOf("hamstrings"),
    "Внутренняя часть бедра"  to listOf("adductors", "abductors"),
    "Икры"                    to listOf("calves", "shins")
)

private val SVG_ID_TO_GROUP: Map<String, String> =
    GROUP_TO_SVG_IDS.flatMap { (g, ids) -> ids.map { it to g } }.toMap()

private val ALL_SVG_IDS = listOf(
    "abductors", "abs", "adductors", "biceps", "calves", "chest",
    "forearms", "frontDelts", "glutes", "hamstrings", "lats", "lowerBack",
    "neck", "obliques", "quads", "rearDelts", "rotatorCuffs", "shins",
    "sideDelts", "traps", "triceps"
)

// ── Public helper: compute SVG colors for recovery mode ──────────────────────

fun buildRecoverySvgColors(stats: List<WorkloadStatDto>): Map<String, String> {
    val grouped = stats.groupBy { MuscleSvgMap.getGroup(it.name) }
    return buildMap {
        for ((group, groupStats) in grouped) {
            val worst = groupStats.minByOrNull { RecoveryCalculator.readiness(it) } ?: continue
            val pct = RecoveryCalculator.readiness(worst)
            val color = RecoveryCalculator.svgColor(pct)
            GROUP_TO_SVG_IDS[group]?.forEach { put(it, color) }
        }
    }
}

// ── Helpers ──────────────────────────────────────────────────────────────────

private fun computeRecoveryRows(stats: List<WorkloadStatDto>): List<GroupEntry> {
    val grouped = stats.groupBy { MuscleSvgMap.getGroup(it.name) }
    return GROUP_TO_SVG_IDS.keys.mapNotNull { group ->
        val gs = grouped[group] ?: return@mapNotNull null
        // Group value = worst (most tired) part
        val worst = gs.minByOrNull { RecoveryCalculator.readiness(it) } ?: return@mapNotNull null
        val pct = RecoveryCalculator.readiness(worst)
        val (statusText, statusColor, barColor) = when {
            pct >= RecoveryCalculator.Config.READY_THRESHOLD    -> Triple("готово",   MuscleReady,  MuscleReady)
            pct >= RecoveryCalculator.Config.PARTIAL_THRESHOLD  -> Triple("почти",    MuscleMedium, MuscleMedium)
            else                                                 -> Triple("отдыхает", MuscleRest,   MuscleRest)
        }
        val kids = if (gs.size > 1) {
            gs.map { s ->
                val cp = RecoveryCalculator.readiness(s)
                MuscleSvgMap.getRuName(s.name) to cp.toInt()
            }.sortedBy { it.second }
        } else null
        GroupEntry(
            groupName = group, displayPercent = pct.toInt(),
            barFraction = pct / 100f, barColor = barColor,
            svgIds = GROUP_TO_SVG_IDS[group] ?: emptyList(),
            statusText = statusText, statusColor = statusColor, children = kids
        )
    }.sortedBy { it.displayPercent }
}

/** Compute load bar color relative to the most-loaded group (max = red always). */
private fun loadColor(fraction: Float): Color = when {
    fraction >= 0.75f -> LoadHigh
    fraction >= 0.4f  -> LoadMedium
    else              -> LoadLow
}

/** Same as loadColor but returns hex string for SVG injection. */
private fun loadHex(fraction: Float): String = when {
    fraction >= 0.75f -> "#F23A2E"
    fraction >= 0.4f  -> "#FF8A2A"
    else              -> "#FFD84A"
}

private fun computeLoadRows(percentages: Map<String, Float>): List<GroupEntry> {
    val grouped = mutableMapOf<String, MutableList<Pair<String, Float>>>()
    for ((muscleName, pct) in percentages) {
        val group = MuscleSvgMap.getGroup(muscleName)
        if (group == "Прочее") continue
        grouped.getOrPut(group) { mutableListOf() }.add(muscleName to pct)
    }
    data class Row(val group: String, val maxPct: Float, val svgIds: List<String>, val kids: List<Pair<String, Int>>?)
    val rows = grouped.entries.mapNotNull { (group, musclePcts) ->
        // Group value = MAX of its parts (not sum/average)
        val maxVal = musclePcts.maxOf { it.second }
        if (maxVal < 0.5f) return@mapNotNull null
        val svgIds = GROUP_TO_SVG_IDS[group] ?: emptyList()
        val kids = if (musclePcts.size > 1)
            musclePcts.sortedByDescending { it.second }.map { (n, p) -> MuscleSvgMap.getRuName(n) to p.toInt() }
        else null
        Row(group, maxVal, svgIds, kids)
    }.sortedByDescending { it.maxPct }
    val globalMax = rows.firstOrNull()?.maxPct ?: return emptyList()
    return rows.map { r ->
        val fraction = if (globalMax > 0) r.maxPct / globalMax else 0f
        val barColor = loadColor(fraction)
        GroupEntry(
            groupName = r.group, displayPercent = r.maxPct.toInt(),
            barFraction = (r.maxPct / 100f).coerceIn(0f, 1f), barColor = barColor,
            svgIds = r.svgIds, children = r.kids
        )
    }
}

private fun buildLoadSvgColors(percentages: Map<String, Float>): Map<String, String> {
    // Use mergeToGroups (MAX per group) instead of SUM
    val grouped = MuscleSvgMap.mergeToGroups(percentages)
    val globalMax = grouped.values.maxOrNull() ?: 0f
    return buildMap {
        for ((group, pct) in grouped) {
            val fraction = if (globalMax > 0) pct / globalMax else 0f
            // 0 value -> gray, not colored
            val hex = if (pct < 0.5f) "#555555" else loadHex(fraction)
            GROUP_TO_SVG_IDS[group]?.forEach { put(it, hex) }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun buildMuscleMapHtml(svgContent: String, isDark: Boolean, muscleColors: Map<String, String>): String {
    val svg = if (isDark) svgContent.replace("fill=\"#e0e0e0\"", "fill=\"#2d2d3a\"") else svgContent
    val colorsJson = muscleColors.entries.joinToString(",", "{", "}") { (k, v) -> "\"$k\":\"$v\"" }
    val allIdsJs = ALL_SVG_IDS.joinToString(",") { "'$it'" }
    return """<!DOCTYPE html><html><head>
<meta name="viewport" content="width=device-width,initial-scale=1.0,maximum-scale=1.0">
<style>*{-webkit-user-select:none;box-sizing:border-box;}html,body{margin:0;padding:0;background:transparent;}svg{width:100%;height:auto;display:block;}</style>
<script>
var IDS=[$allIdsJs];
var COLORS=$colorsJson;
function init(){IDS.forEach(function(id){var el=document.getElementById(id);if(!el)return;var c=COLORS[id];if(c)el.setAttribute('fill',c);el.style.cursor='pointer';el.addEventListener('click',function(e){e.stopPropagation();if(window.AndroidBridge)AndroidBridge.onMuscleClick(id);});});}
function highlightMuscle(ids){IDS.forEach(function(id){var el=document.getElementById(id);if(el)el.style.opacity=(ids.length===0||ids.indexOf(id)>=0)?'1':'0.15';});}
function clearHighlight(){IDS.forEach(function(id){var el=document.getElementById(id);if(el)el.style.opacity='1';});}
document.addEventListener('DOMContentLoaded',init);
</script>
</head><body>$svg</body></html>"""
}

// ── JS Bridge ────────────────────────────────────────────────────────────────

private class MuscleClickBridge(private val onMuscleClick: (String) -> Unit) {
    @JavascriptInterface
    fun onMuscleClick(svgId: String) {
        Handler(Looper.getMainLooper()).post { onMuscleClick(svgId) }
    }
}

// ── Main composable ──────────────────────────────────────────────────────────

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun MuscleMapSheet(data: MuscleMapData, onDismiss: () -> Unit) {
    val colors = LocalAppColors.current

    val title = when (data) {
        is MuscleMapData.Recovery -> "Восстановление"
        is MuscleMapData.Load     -> "Нагрузка"
    }
    val subtitle = when (data) {
        is MuscleMapData.Recovery -> "Насколько мышцы отдохнули"
        is MuscleMapData.Load     -> data.subtitle
    }
    val svg = when (data) {
        is MuscleMapData.Recovery -> data.svg
        is MuscleMapData.Load     -> data.svg
    }
    val rows = remember(data) {
        when (data) {
            is MuscleMapData.Recovery -> computeRecoveryRows(data.stats)
            is MuscleMapData.Load     -> computeLoadRows(data.percentages)
        }
    }
    val muscleColors = remember(data) {
        when (data) {
            is MuscleMapData.Recovery -> buildRecoverySvgColors(data.stats)
            is MuscleMapData.Load     -> buildLoadSvgColors(data.percentages)
        }
    }
    val footnote = when (data) {
        is MuscleMapData.Recovery ->
            "Оценка по нагрузке последних тренировок. Если что-то болит, ориентируйся на самочувствие."
        is MuscleMapData.Load -> "Доля каждой группы в общей нагрузке."
    }

    var selectedGroup by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    // Keep WebView ref for JS calls
    val webViewRef = remember { mutableStateOf<WebView?>(null) }

    LaunchedEffect(selectedGroup) {
        val wv = webViewRef.value ?: return@LaunchedEffect
        if (selectedGroup == null) {
            wv.evaluateJavascript("clearHighlight()", null)
        } else {
            val ids = GROUP_TO_SVG_IDS[selectedGroup] ?: return@LaunchedEffect
            val idsJs = ids.joinToString(",", "[", "]") { "'$it'" }
            wv.evaluateJavascript("highlightMuscle($idsJs)", null)
        }
    }

    // JS → Android: tap on SVG muscle region
    val onSvgMuscleClick: (String) -> Unit = remember {
        { svgId ->
            val group = SVG_ID_TO_GROUP[svgId]
            if (group != null) {
                selectedGroup = if (selectedGroup == group) null else group
                // Scroll list to that group
                val idx = rows.indexOfFirst { it.groupName == group }
                if (idx >= 0) scope.launch { listState.animateScrollToItem(idx) }
            }
        }
    }

    val bridge = remember { MuscleClickBridge(onSvgMuscleClick) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background)
                .statusBarsPadding()
        ) {
            // ── Header ───────────────────────────────────────────────────────
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = colors.onBackground,
                        lineHeight = 30.sp
                    )
                    Text(
                        text = subtitle,
                        fontSize = 14.sp,
                        color = colors.textSecondary
                    )
                }
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(colors.card)
                        .clickable { onDismiss() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = "Закрыть", tint = colors.onBackground)
                }
            }

            // ── SVG body figure ──────────────────────────────────────────────
            if (svg != null) {
                val html = remember(svg, colors.isDark, muscleColors) {
                    buildMuscleMapHtml(svg, colors.isDark, muscleColors)
                }
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.loadWithOverviewMode = true
                            settings.useWideViewPort = true
                            setBackgroundColor(android.graphics.Color.TRANSPARENT)
                            isHorizontalScrollBarEnabled = false
                            isVerticalScrollBarEnabled = false
                            addJavascriptInterface(bridge, "AndroidBridge")
                            webViewRef.value = this
                        }
                    },
                    update = { wv ->
                        wv.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .height(300.dp)
                )
            } else {
                Spacer(Modifier.height(16.dp))
            }

            // ── Muscle list ──────────────────────────────────────────────────
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                itemsIndexed(rows, key = { _, r -> r.groupName }) { _, row ->
                    val isSelected = selectedGroup == row.groupName
                    GroupRow(
                        entry = row,
                        isSelected = isSelected,
                        colors = colors,
                        onClick = {
                            selectedGroup = if (isSelected) null else row.groupName
                        }
                    )
                }
                item {
                    Text(
                        text = footnote,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        color = colors.textHint,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
            }
        }
    }
}

// ── Group row composable ─────────────────────────────────────────────────────

@Composable
private fun GroupRow(
    entry: GroupEntry,
    isSelected: Boolean,
    colors: AppColors,
    onClick: () -> Unit
) {
    val bg = if (isSelected) colors.onBackground else Color.Transparent
    val fg = if (isSelected) colors.background else colors.onBackground
    val trackColor = if (isSelected) colors.surfaceVariant else colors.cardButton

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 9.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = entry.groupName,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = fg,
                modifier = Modifier.weight(1f)
            )
            if (entry.children != null && !isSelected) {
                Icon(
                    Icons.Outlined.KeyboardArrowDown,
                    contentDescription = null,
                    tint = fg.copy(alpha = 0.6f),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(4.dp))
            }
            if (entry.statusText.isNotEmpty()) {
                Text(
                    text = entry.statusText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isSelected) fg.copy(alpha = 0.65f) else entry.statusColor,
                    modifier = Modifier.padding(end = 8.dp)
                )
            }
            Text(
                text = "${entry.displayPercent}%",
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold,
                color = fg,
                modifier = Modifier.width(60.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.End
            )
        }

        Spacer(Modifier.height(7.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(trackColor)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(entry.barFraction)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(3.dp))
                    .background(if (isSelected) fg.copy(alpha = 0.6f) else entry.barColor)
            )
        }

        // Children rows (expanded when selected)
        if (isSelected && entry.children != null) {
            Spacer(Modifier.height(6.dp))
            entry.children.forEach { (name, pct) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(name, fontSize = 15.sp, color = fg.copy(alpha = 0.75f), modifier = Modifier.weight(1f))
                    Text("$pct%", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = fg.copy(alpha = 0.85f))
                }
            }
        }
    }
}
