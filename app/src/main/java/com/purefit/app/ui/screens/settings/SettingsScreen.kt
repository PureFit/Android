package com.purefit.app.ui.screens.settings

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBackIosNew
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.common.api.ApiException
import com.purefit.app.data.local.LangDataStore
import com.purefit.app.ui.screens.auth.getCalendarConnectIntent
import com.purefit.app.ui.screens.profile.CalendarState
import com.purefit.app.ui.screens.profile.ProfileViewModel
import com.purefit.app.data.local.TokenDataStore
import com.purefit.app.ui.theme.Lime
import com.purefit.app.ui.theme.LocalAppColors
import com.purefit.app.ui.theme.ThemeManager
import com.purefit.app.ui.theme.ThemeMode
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(onBack: () -> Unit = {}) {
    val colors = LocalAppColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val langDataStore = remember { LangDataStore(context) }
    val currentLang by langDataStore.langFlow.collectAsState(initial = LangDataStore.DEFAULT_LANG)
    val themeMode by ThemeManager.mode.collectAsState()
    val vibration by ThemeManager.vibrationEnabled.collectAsState()

    val vm: ProfileViewModel = viewModel(factory = ProfileViewModel.Factory(context))
    val calendarState by vm.calendarState.collectAsState()
    LaunchedEffect(Unit) { vm.loadCalendarStatus() }

    val calendarLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        try {
            val account = GoogleSignIn.getSignedInAccountFromIntent(result.data)
                .getResult(ApiException::class.java)
            val code = account.serverAuthCode
            if (code != null) vm.connectGoogleCalendar(code)
        } catch (e: ApiException) { }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.screenBackground)
            .statusBarsPadding()
    ) {
        // ── Шапка ──────────────────────────────────────────────────────────────
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBackIosNew, contentDescription = "Назад", tint = colors.onBackground, modifier = Modifier.size(20.dp))
            }
            Text(
                "Настройки",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = colors.onBackground
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Spacer(Modifier.height(4.dp))

            // ── Тема ───────────────────────────────────────────────────────────
            SettingsSection(label = "Тема") {
                ThreeWayToggle(
                    options = listOf("Тёмная", "Светлая", "Системная"),
                    selected = when (themeMode) {
                        ThemeMode.DARK     -> 0
                        ThemeMode.LIGHT    -> 1
                        ThemeMode.SYSTEM   -> 2
                        ThemeMode.GRADIENT -> 0  // falls back to dark highlight when gradient is on
                    },
                    onSelect = { idx ->
                        val mode = when (idx) {
                            0 -> ThemeMode.DARK
                            1 -> ThemeMode.LIGHT
                            else -> ThemeMode.SYSTEM
                        }
                        ThemeManager.setMode(mode)
                        scope.launch { TokenDataStore(context).saveThemeMode(mode.name) }
                    },
                    colors = colors
                )
            }

            // ── Градиентный фон ────────────────────────────────────────────────
            ToggleCard(
                title = "Градиентный фон (проба)",
                subtitle = "Зелёно-фиолетовые круги на главных вкладках",
                checked = themeMode == ThemeMode.GRADIENT,
                onChecked = { on ->
                    val mode = if (on) ThemeMode.GRADIENT else ThemeMode.DARK
                    ThemeManager.setMode(mode)
                    scope.launch { TokenDataStore(context).saveThemeMode(mode.name) }
                },
                colors = colors
            )

            // ── Язык ───────────────────────────────────────────────────────────
            SettingsSection(label = "Язык") {
                ThreeWayToggle(
                    options = listOf("Русский", "English", "Системный"),
                    selected = when (currentLang) {
                        LangDataStore.LANG_RU -> 0
                        LangDataStore.LANG_EN -> 1
                        else -> 2
                    },
                    onSelect = { idx ->
                        scope.launch {
                            val code = when (idx) { 0 -> LangDataStore.LANG_RU; 1 -> LangDataStore.LANG_EN; else -> LangDataStore.LANG_SYSTEM }
                            langDataStore.setLang(code)
                            (context as? Activity)?.recreate()
                        }
                    },
                    colors = colors
                )
            }

            // ── О тебе ─────────────────────────────────────────────────────────
            SettingsSection(label = "О тебе") {
                val profileVm: ProfileViewModel = vm
                val profileState by profileVm.profileState.collectAsState()
                LaunchedEffect(Unit) { profileVm.loadProfile() }
                val profile = profileState.profile

                var showWeightSheet by remember { mutableStateOf(false) }
                var showHeightSheet by remember { mutableStateOf(false) }
                var showLevelSheet by remember { mutableStateOf(false) }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.card)
                ) {
                    if (profile != null) {
                        ProfileNavRow("Пол", profile.sex, colors, onClick = {})
                        RowDivider(colors)
                        ProfileNavRow("Рост", "${profile.heightCm} см", colors, onClick = { showHeightSheet = true })
                        RowDivider(colors)
                        ProfileNavRow("Вес", "${"%.1f".format(profile.weightKg)} кг", colors, onClick = { showWeightSheet = true })
                        RowDivider(colors)
                        ProfileNavRow("Уровень", profile.fitnessLevel, colors, onClick = { showLevelSheet = true })
                    } else {
                        Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = Lime, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        }
                    }
                }

                if (profile != null && showWeightSheet) {
                    WeightEditSheet(
                        initialWeight = profile.weightKg,
                        onDismiss = { showWeightSheet = false },
                        onSave = { kg ->
                            showWeightSheet = false
                            profileVm.updateWeight(kg)
                        }
                    )
                }
                if (profile != null && showHeightSheet) {
                    HeightEditSheet(
                        initialHeight = profile.heightCm,
                        onDismiss = { showHeightSheet = false },
                        onSave = { cm ->
                            showHeightSheet = false
                            profileVm.updateHeight(cm)
                        }
                    )
                }
                if (showLevelSheet) {
                    LevelPickerSheet(
                        current = profile?.fitnessLevel ?: "",
                        onDismiss = { showLevelSheet = false },
                        onSave = { level ->
                            showLevelSheet = false
                            profileVm.updateFitnessLevel(level)
                        }
                    )
                }
            }

            // ── Google Календарь ───────────────────────────────────────────────
            GoogleCalendarToggleCard(
                state = calendarState,
                colors = colors,
                onConnect = { calendarLauncher.launch(getCalendarConnectIntent(context)) },
                onToggle = { vm.toggleCalendar(it) }
            )

            // ── Вибрация ───────────────────────────────────────────────────────
            ToggleCard(
                title = "Вибрация в тренировке",
                subtitle = "Подход, конец отдыха, рекорд",
                checked = vibration,
                onChecked = { ThemeManager.setVibration(it) },
                colors = colors
            )

            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun SettingsSection(label: String, content: @Composable ColumnScope.() -> Unit) {
    val colors = LocalAppColors.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = colors.onBackground, fontWeight = FontWeight.SemiBold)
        content()
    }
}

@Composable
private fun ThreeWayToggle(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    colors: com.purefit.app.ui.theme.AppColors
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.card)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEachIndexed { idx, label ->
            val isSelected = selected == idx
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isSelected) colors.onBackground else Color.Transparent)
                    .clickable { onSelect(idx) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label,
                    fontSize = 13.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                    color = if (isSelected) colors.background else colors.textSecondary
                )
            }
        }
    }
}

@Composable
private fun ProfileNavRow(
    label: String,
    value: String,
    colors: com.purefit.app.ui.theme.AppColors,
    onClick: () -> Unit = {}
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = colors.onBackground, fontWeight = FontWeight.Medium)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(value, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(18.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WeightEditSheet(
    initialWeight: Double,
    onDismiss: () -> Unit,
    onSave: (Double) -> Unit
) {
    val colors = LocalAppColors.current
    var value by remember { mutableStateOf(initialWeight) }
    var textInput by remember { mutableStateOf("%.1f".format(initialWeight).replace(',', '.')) }
    var isTextMode by remember { mutableStateOf(false) }
    val isValid = value in 30.0..300.0

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = colors.surface, dragHandle = null) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(20.dp))
            Text("Вес", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = colors.onBackground)
            Spacer(Modifier.height(24.dp))

            if (isTextMode) {
                OutlinedTextField(
                    value = textInput,
                    onValueChange = { s ->
                        textInput = s
                        val parsed = s.replace(',', '.').toDoubleOrNull()
                        if (parsed != null) value = parsed
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    suffix = { Text("кг") },
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                Text(
                    "%.1f кг".format(value),
                    style = MaterialTheme.typography.displayMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.onBackground,
                    modifier = Modifier.clickable { isTextMode = true }
                )
            }

            if (!isValid) {
                Spacer(Modifier.height(4.dp))
                Text("Введи значение от 30 до 300 кг", fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
            }

            Spacer(Modifier.height(20.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier.size(56.dp).clip(RoundedCornerShape(14.dp))
                        .background(colors.card).clickable { value = (value - 0.1).coerceAtLeast(30.0); textInput = "%.1f".format(value) },
                    contentAlignment = Alignment.Center
                ) { Text("−", fontSize = 24.sp, color = colors.onBackground, fontWeight = FontWeight.Bold) }
                Box(modifier = Modifier.weight(1f))
                Box(
                    modifier = Modifier.size(56.dp).clip(RoundedCornerShape(14.dp))
                        .background(colors.card).clickable { value = (value + 0.1).coerceAtMost(300.0); textInput = "%.1f".format(value) },
                    contentAlignment = Alignment.Center
                ) { Text("+", fontSize = 24.sp, color = colors.onBackground, fontWeight = FontWeight.Bold) }
            }

            Spacer(Modifier.height(24.dp))
            Button(
                onClick = { onSave(value) },
                enabled = isValid,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Lime, contentColor = Color(0xFF12160A))
            ) {
                Text("Сохранить", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HeightEditSheet(
    initialHeight: Int,
    onDismiss: () -> Unit,
    onSave: (Int) -> Unit
) {
    val colors = LocalAppColors.current
    var value by remember { mutableIntStateOf(initialHeight) }
    val isValid = value in 100..250

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = colors.surface, dragHandle = null) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(20.dp))
            Text("Рост", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = colors.onBackground)
            Spacer(Modifier.height(24.dp))
            Text(
                "$value см",
                style = MaterialTheme.typography.displayMedium,
                fontWeight = FontWeight.Bold,
                color = colors.onBackground
            )
            if (!isValid) {
                Spacer(Modifier.height(4.dp))
                Text("Введи значение от 100 до 250 см", fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
            }
            Spacer(Modifier.height(20.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier.size(56.dp).clip(RoundedCornerShape(14.dp))
                        .background(colors.card).clickable { value = (value - 1).coerceAtLeast(100) },
                    contentAlignment = Alignment.Center
                ) { Text("−", fontSize = 24.sp, color = colors.onBackground, fontWeight = FontWeight.Bold) }
                Box(modifier = Modifier.weight(1f))
                Box(
                    modifier = Modifier.size(56.dp).clip(RoundedCornerShape(14.dp))
                        .background(colors.card).clickable { value = (value + 1).coerceAtMost(250) },
                    contentAlignment = Alignment.Center
                ) { Text("+", fontSize = 24.sp, color = colors.onBackground, fontWeight = FontWeight.Bold) }
            }
            Spacer(Modifier.height(24.dp))
            Button(
                onClick = { onSave(value) },
                enabled = isValid,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Lime, contentColor = Color(0xFF12160A))
            ) {
                Text("Сохранить", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LevelPickerSheet(
    current: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    val colors = LocalAppColors.current
    val levels = listOf(
        "Beginner" to "Только начинаю, мало опыта",
        "Returning" to "Занимался раньше, возвращаюсь",
        "Intermediate" to "Регулярно тренируюсь",
        "Advanced" to "Серьёзный опыт, сложные программы",
        "Elite" to "Профессиональный уровень"
    )
    var selected by remember { mutableStateOf(current) }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = colors.surface, dragHandle = null) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp)
        ) {
            Spacer(Modifier.height(20.dp))
            Text("Уровень", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = colors.onBackground)
            Spacer(Modifier.height(16.dp))
            levels.forEach { (key, description) ->
                val isSelected = selected == key
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) Lime.copy(alpha = 0.12f) else colors.card)
                        .clickable { selected = key }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(key, fontWeight = FontWeight.SemiBold, color = if (isSelected) Lime else colors.onBackground)
                        Text(description, fontSize = 12.sp, color = colors.textSecondary)
                    }
                    if (isSelected) {
                        Box(
                            modifier = Modifier.size(20.dp).clip(androidx.compose.foundation.shape.CircleShape).background(Lime),
                            contentAlignment = Alignment.Center
                        ) {
                            androidx.compose.material3.Icon(
                                androidx.compose.material.icons.Icons.Default.Check,
                                contentDescription = null,
                                tint = Color.Black,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Новый уровень учтём в следующем плане. Текущий план не изменится.",
                fontSize = 12.sp,
                color = colors.textSecondary
            )
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = { onSave(selected) },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Lime, contentColor = Color(0xFF12160A))
            ) {
                Text("Выбрать", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        }
    }
}

@Composable
private fun RowDivider(colors: com.purefit.app.ui.theme.AppColors) {
    HorizontalDivider(color = colors.surfaceVariant, thickness = 1.dp, modifier = Modifier.padding(horizontal = 16.dp))
}

@Composable
private fun ToggleCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChecked: (Boolean) -> Unit,
    colors: com.purefit.app.ui.theme.AppColors
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.card)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = colors.onBackground)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onChecked,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF0A0A0A),
                checkedTrackColor = Lime,
                uncheckedThumbColor = colors.textSecondary,
                uncheckedTrackColor = colors.surfaceVariant
            )
        )
    }
}

@Composable
private fun GoogleCalendarToggleCard(
    state: CalendarState,
    colors: com.purefit.app.ui.theme.AppColors,
    onConnect: () -> Unit,
    onToggle: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.card)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text("Google Календарь", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = colors.onBackground)
            Text(
                when {
                    state.isLoading -> "Проверяем..."
                    state.isConnected -> state.connectedEmail ?: "Подключён"
                    else -> "Ищем свободное время для тренировок"
                },
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )
        }
        when {
            state.isLoading -> CircularProgressIndicator(modifier = Modifier.size(24.dp), color = Lime, strokeWidth = 2.dp)
            state.isConnected -> Switch(
                checked = state.isActive,
                onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color(0xFF0A0A0A),
                    checkedTrackColor = Lime,
                    uncheckedThumbColor = colors.textSecondary,
                    uncheckedTrackColor = colors.surfaceVariant
                )
            )
            else -> TextButton(onClick = onConnect) {
                Text("Подключить", color = Lime, fontSize = 13.sp)
            }
        }
    }
}
