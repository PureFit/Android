package com.purefit.app.ui.screens.session

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.FitnessCenter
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

    init { load() }

    fun load() {
        viewModelScope.launch {
            _isLoading.value = true
            val result = sessionRepository.getHistory(page = 1, pageSize = 50)
            _sessions.value = result?.items ?: emptyList()
            _isLoading.value = false
        }
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            SessionHistoryViewModel(SessionRepository(TokenDataStore(context))) as T
    }
}

// ── Screen ────────────────────────────────────────────────────────────────────

@Composable
fun SessionHistoryScreen(onBack: () -> Unit = {}) {
    val context = LocalContext.current
    val viewModel: SessionHistoryViewModel = viewModel(factory = SessionHistoryViewModel.Factory(context))
    val sessions by viewModel.sessions.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val colors = LocalAppColors.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .padding(top = 56.dp)
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = stringResource(R.string.history_title), tint = colors.onBackground)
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
            sessions.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.FitnessCenter, contentDescription = null, tint = colors.textHint, modifier = Modifier.size(48.dp))
                    Text(stringResource(R.string.history_no_sessions), color = colors.textSecondary, style = MaterialTheme.typography.bodyMedium)
                }
            }
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(sessions, key = { it.id }) { session ->
                    SessionHistoryCard(session = session, colors = colors)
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
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(statusColor.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.FitnessCenter, contentDescription = null, tint = statusColor, modifier = Modifier.size(22.dp))
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                session.trainingSetName.ifBlank { stringResource(R.string.history_default_name) },
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = colors.onBackground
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
