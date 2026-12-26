package com.purefit.app.ui.screens.session

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.purefit.app.R
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.purefit.app.data.api.models.TrainingSessionDto
import com.purefit.app.data.local.TokenDataStore
import com.purefit.app.data.repository.SessionRepository
import com.purefit.app.ui.theme.Lime
import com.purefit.app.ui.theme.LocalAppColors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

// ── ViewModel ─────────────────────────────────────────────────────────────────

class SessionHistoryViewModel(
    private val sessionRepository: SessionRepository
) : ViewModel() {

    private val _sessions = MutableStateFlow<List<TrainingSessionDto>>(emptyList())
    val sessions: StateFlow<List<TrainingSessionDto>> = _sessions

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading

    private val _isLoadingMore = MutableStateFlow(false)
    val isLoadingMore: StateFlow<Boolean> = _isLoadingMore

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    private val _hasMore = MutableStateFlow(true)
    val hasMore: StateFlow<Boolean> = _hasMore

    private var currentPage = 1
    private val pageSize = 20

    init { load() }

    fun load() {
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            currentPage = 1
            try {
                val result = sessionRepository.getHistory(page = currentPage, pageSize = pageSize)
                val items = result?.items ?: emptyList()
                _sessions.value = items.sortedByDescending { it.start }
                _hasMore.value = items.size >= pageSize
            } catch (e: Exception) {
                _error.value = e.message ?: "Ошибка загрузки"
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun loadMore() {
        if (_isLoadingMore.value || !_hasMore.value) return
        viewModelScope.launch {
            _isLoadingMore.value = true
            try {
                val result = sessionRepository.getHistory(page = currentPage + 1, pageSize = pageSize)
                val newItems = result?.items ?: emptyList()
                if (newItems.isNotEmpty()) {
                    currentPage++
                    _sessions.value = (_sessions.value + newItems).sortedByDescending { it.start }
                }
                _hasMore.value = newItems.size >= pageSize
            } catch (_: Exception) {
            } finally {
                _isLoadingMore.value = false
            }
        }
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            SessionHistoryViewModel(SessionRepository(TokenDataStore(context))) as T
    }
}

// ── Screen ────────────────────────────────────────────────────────────────────

private sealed interface HistoryItem {
    data class Header(val label: String) : HistoryItem
    data class Session(val dto: TrainingSessionDto) : HistoryItem
}

@Composable
fun SessionHistoryScreen(onBack: () -> Unit = {}) {
    val context = LocalContext.current
    val viewModel: SessionHistoryViewModel = viewModel(factory = SessionHistoryViewModel.Factory(context))
    val sessions by viewModel.sessions.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val isLoadingMore by viewModel.isLoadingMore.collectAsState()
    val error by viewModel.error.collectAsState()
    val hasMore by viewModel.hasMore.collectAsState()
    val colors = LocalAppColors.current

    // Build grouped list: month headers + items (newest first)
    val listItems: List<HistoryItem> = remember(sessions) {
        val monthFmt = DateTimeFormatter.ofPattern("LLLL yyyy", Locale("ru"))
        sessions.fold(mutableListOf<HistoryItem>() to null as String?) { (acc, lastMonth), session ->
            val monthLabel = try {
                val dt = OffsetDateTime.parse(session.start)
                dt.format(monthFmt).replaceFirstChar { it.uppercase() }
            } catch (_: Exception) { "" }
            if (monthLabel != lastMonth && monthLabel.isNotEmpty()) {
                acc.add(HistoryItem.Header(monthLabel))
            }
            acc.add(HistoryItem.Session(session))
            acc to monthLabel
        }.first
    }

    val listState = rememberLazyListState()

    // Load more when near the end
    val shouldLoadMore by remember {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            lastVisible >= listState.layoutInfo.totalItemsCount - 5
        }
    }
    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore && !isLoading && !isLoadingMore && hasMore) viewModel.loadMore()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.screenBackground)
            .padding(top = 56.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = null, tint = colors.onBackground)
            }
            Text(
                stringResource(R.string.history_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = colors.onBackground
            )
        }

        when {
            isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Lime)
            }
            error != null && sessions.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(error ?: "Ошибка", color = colors.textSecondary, style = MaterialTheme.typography.bodyMedium)
                    Button(onClick = { viewModel.load() }) { Text("Повторить") }
                }
            }
            sessions.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.FitnessCenter, contentDescription = null, tint = colors.textHint, modifier = Modifier.size(48.dp))
                    Text(stringResource(R.string.history_no_sessions), color = colors.textSecondary, style = MaterialTheme.typography.bodyMedium)
                }
            }
            else -> LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listItems.forEach { item ->
                    when (item) {
                        is HistoryItem.Header -> item(key = "header_${item.label}") {
                            Text(
                                item.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.textSecondary,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                            )
                        }
                        is HistoryItem.Session -> item(key = item.dto.id) {
                            SessionHistoryCard(session = item.dto, colors = colors)
                        }
                    }
                }
                if (isLoadingMore) {
                    item(key = "loading_more") {
                        Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp), color = Lime, strokeWidth = 2.dp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SessionHistoryCard(
    session: TrainingSessionDto,
    colors: com.purefit.app.ui.theme.AppColors
) {
    val statusColor = when (session.status) {
        "Completed" -> Lime
        "Abandoned" -> Color(0xFFFF4D4D)
        else -> colors.textSecondary
    }
    val statusLabel = when (session.status) {
        "Completed" -> stringResource(R.string.history_completed)
        "Abandoned" -> stringResource(R.string.history_abandoned)
        else -> session.status
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.card)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(statusColor.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.FitnessCenter, contentDescription = null, tint = statusColor, modifier = Modifier.size(24.dp))
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                session.trainingSetName.ifBlank { stringResource(R.string.history_default_name) },
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = colors.onBackground,
                maxLines = 1
            )
            Text(
                formatSessionDate(session.start),
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )
        }

        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(statusColor.copy(alpha = 0.12f))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(statusLabel, fontSize = 11.sp, color = statusColor, fontWeight = FontWeight.Medium)
            }
            if (session.durationMinutes != null) {
                Text("${session.durationMinutes} мин", fontSize = 11.sp, color = colors.textHint)
            }
        }
    }
}

private fun formatSessionDate(dateString: String): String {
    return try {
        val dt = OffsetDateTime.parse(dateString)
        val formatter = DateTimeFormatter.ofPattern("d MMM, HH:mm", Locale("ru"))
        dt.format(formatter)
    } catch (e: Exception) {
        dateString
    }
}
