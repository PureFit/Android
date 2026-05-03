package com.purefit.app.ui.screens.profile

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.common.api.ApiException
import com.purefit.app.ui.screens.auth.getCalendarConnectIntent
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.purefit.app.data.api.models.ProfileDto
import com.purefit.app.ui.theme.*

@Composable
fun ProfileScreen(onLogout: () -> Unit = {}) {
    val context = LocalContext.current
    val viewModel: ProfileViewModel = viewModel(factory = ProfileViewModel.Factory(context))
    val profileState by viewModel.profileState.collectAsState()

    var showLogoutDialog by remember { mutableStateOf(false) }
    val calendarState by viewModel.calendarState.collectAsState()

    val calendarLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        try {
            val account = GoogleSignIn.getSignedInAccountFromIntent(result.data)
                .getResult(ApiException::class.java)
            val serverAuthCode = account.serverAuthCode
            if (serverAuthCode != null) viewModel.connectGoogleCalendar(serverAuthCode)
        } catch (e: ApiException) { /* user cancelled */ }
    }

    LaunchedEffect(Unit) {
        viewModel.loadProfile()
        viewModel.loadCalendarStatus()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Black)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .padding(top = 56.dp, bottom = 32.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Profile", style = MaterialTheme.typography.headlineLarge, color = White)
            IconButton(onClick = { showLogoutDialog = true }) {
                Icon(Icons.Default.Logout, contentDescription = "Logout", tint = TextSecondary)
            }
        }

        Spacer(Modifier.height(28.dp))

        when {
            profileState.isLoading -> {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Lime)
                }
            }

            profileState.error != null -> {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(profileState.error!!, color = Error, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(16.dp))
                        TextButton(onClick = { viewModel.loadProfile() }) {
                            Text("Retry", color = Lime)
                        }
                    }
                }
            }

            profileState.profile != null -> {
                ProfileContent(profile = profileState.profile!!)

                Spacer(Modifier.height(24.dp))

                GoogleCalendarSection(
                    state = calendarState,
                    onConnect = { calendarLauncher.launch(getCalendarConnectIntent(context)) },
                    onDisconnect = { viewModel.disconnectGoogleCalendar() },
                    onToggle = { viewModel.toggleCalendar(it) }
                )
            }
        }
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            containerColor = Surface,
            title = { Text("Log out?", color = White) },
            text = {
                Text(
                    "You will need to sign in again to access your account.",
                    color = TextSecondary,
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutDialog = false
                        viewModel.logout(onDone = onLogout)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Error)
                ) {
                    Text("Log out", color = White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun ProfileContent(profile: ProfileDto) {
    var showAvatarFullscreen by remember { mutableStateOf(false) }

    // Avatar + name
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(100.dp)
                .clip(CircleShape)
                .background(SurfaceVariant)
                .border(2.dp, Lime, CircleShape)
                .then(
                    if (!profile.avatarUrl.isNullOrBlank())
                        Modifier.clickable { showAvatarFullscreen = true }
                    else Modifier
                ),
            contentAlignment = Alignment.Center
        ) {
            if (!profile.avatarUrl.isNullOrBlank()) {
                AsyncImage(
                    model = profile.avatarUrl,
                    contentDescription = "Avatar",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    text = profile.username.firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                    fontSize = 40.sp,
                    fontWeight = FontWeight.Bold,
                    color = Lime
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        Text(
            text = profile.username,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = White
        )

        Spacer(Modifier.height(4.dp))

        Text(
            text = profile.fitnessLevel,
            style = MaterialTheme.typography.bodyMedium,
            color = Lime
        )
    }

    Spacer(Modifier.height(32.dp))

    // Stats grid
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ProfileStatCard(Modifier.weight(1f), "Weight", "%.1f".format(profile.weightKg), "kg")
        ProfileStatCard(Modifier.weight(1f), "Height", profile.heightCm.toString(), "cm")
        ProfileStatCard(Modifier.weight(1f), "Age", profile.age.toString(), "years")
    }

    Spacer(Modifier.height(12.dp))

    // Info rows
    SexRow(profile.sex)
    Spacer(Modifier.height(8.dp))
    FitnessLevelRow(profile.fitnessLevel)
    Spacer(Modifier.height(8.dp))

    val heightM = profile.heightCm / 100.0
    val bmi = profile.weightKg / (heightM * heightM)
    BmiCard(bmi = bmi)

    // Fullscreen avatar dialog
    if (showAvatarFullscreen && !profile.avatarUrl.isNullOrBlank()) {
        Dialog(
            onDismissRequest = { showAvatarFullscreen = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Black.copy(alpha = 0.95f))
                    .clickable { showAvatarFullscreen = false },
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = profile.avatarUrl,
                    contentDescription = "Avatar fullscreen",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp)
                        .clip(RoundedCornerShape(20.dp))
                )
                IconButton(
                    onClick = { showAvatarFullscreen = false },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(16.dp)
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = White)
                }
            }
        }
    }
}

@Composable
private fun BmiCard(bmi: Double) {
    val category = when {
        bmi < 18.5 -> "Underweight"
        bmi < 25.0 -> "Normal"
        bmi < 30.0 -> "Overweight"
        else -> "Obese"
    }
    val categoryColor = when {
        bmi < 18.5 -> Color(0xFF4FC3F7)
        bmi < 25.0 -> Color(0xFF4CAF50)
        bmi < 30.0 -> Color(0xFFFFB300)
        else -> Color(0xFFFF4D4D)
    }

    // Map BMI to 0..1 position within range 10..40
    val position = ((bmi - 10.0) / 30.0).coerceIn(0.0, 1.0).toFloat()

    val gradientColors = listOf(
        Color(0xFF4FC3F7),  // 0%   BMI ~10 underweight
        Color(0xFF81D4FA),  // 15%  BMI ~14
        Color(0xFFFFB300),  // 28%  BMI ~18.5 border
        Color(0xFF4CAF50),  // 38%  BMI ~21
        Color(0xFF4CAF50),  // 50%  BMI ~25 border
        Color(0xFFFFB300),  // 60%  BMI ~28
        Color(0xFFFF7043),  // 70%  BMI ~31
        Color(0xFFFF4D4D),  // 100% BMI ~40
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Card)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("BMI", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "%.1f".format(bmi),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = White
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(categoryColor.copy(alpha = 0.15f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = category,
                        style = MaterialTheme.typography.labelSmall,
                        color = categoryColor,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Gradient bar + indicator
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val barWidth = maxWidth

            Column {
                Box(modifier = Modifier.fillMaxWidth()) {
                    // Gradient bar
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Brush.horizontalGradient(gradientColors))
                    )
                    // Indicator dot
                    Box(
                        modifier = Modifier
                            .offset(x = barWidth * position - 6.dp)
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(White)
                            .border(2.dp, categoryColor, CircleShape)
                    )
                }

                Spacer(Modifier.height(6.dp))

                // Scale labels
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    listOf("10", "18.5", "25", "30", "40").forEach { label ->
                        Text(label, style = MaterialTheme.typography.labelSmall, color = TextHint, fontSize = 9.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileStatCard(modifier: Modifier, label: String, value: String, unit: String) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Card)
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = value, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = White)
        Text(text = unit, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Spacer(Modifier.height(4.dp))
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = TextHint)
    }
}

@Composable
private fun GoogleCalendarSection(
    state: CalendarState,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onToggle: (Boolean) -> Unit
) {
    Column {
        Text("Integrations", style = MaterialTheme.typography.titleMedium, color = White)
        Spacer(Modifier.height(12.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Card)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (state.isConnected) Lime.copy(alpha = 0.15f) else SurfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.CalendarMonth,
                            contentDescription = null,
                            tint = if (state.isConnected) Lime else TextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text("Google Calendar", style = MaterialTheme.typography.titleSmall, color = White)
                        Text(
                            text = when {
                                state.isLoading -> "Checking..."
                                state.isConnected && state.isActive -> state.connectedEmail ?: "Connected"
                                state.isConnected && !state.isActive -> "Paused"
                                else -> "Not connected"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = when {
                                state.isConnected && state.isActive -> Lime
                                state.isConnected && !state.isActive -> TextSecondary
                                else -> TextSecondary
                            }
                        )
                        if (state.connectError != null) {
                            Text(state.connectError, style = MaterialTheme.typography.labelSmall, color = Error)
                        }
                    }
                }

                when {
                    state.isLoading || state.isConnecting -> {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), color = Lime, strokeWidth = 2.dp)
                    }
                    state.isConnected -> {
                        Switch(
                            checked = state.isActive,
                            onCheckedChange = onToggle,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Black,
                                checkedTrackColor = Lime,
                                uncheckedThumbColor = TextSecondary,
                                uncheckedTrackColor = SurfaceVariant
                            )
                        )
                    }
                    else -> {
                        Button(
                            onClick = onConnect,
                            colors = ButtonDefaults.buttonColors(containerColor = Lime),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
                        ) {
                            Text("Connect", color = Black, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            if (state.isConnected && !state.isLoading && !state.isConnecting) {
                TextButton(
                    onClick = onDisconnect,
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text("Disconnect account", color = Error, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun SexRow(sex: String) {
    val isMale = sex.equals("Man", ignoreCase = true)
    val label = if (isMale) "Male" else "Female"
    val color = if (isMale) Color(0xFF4FC3F7) else Color(0xFFFF80AB)
    val icon = if (isMale) "♂" else "♀"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Card)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Sex", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(color.copy(alpha = 0.15f))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(icon, color = color, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text(label, color = color, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
private fun FitnessLevelRow(fitnessLevel: String) {
    val levels = listOf("Beginner", "Returning", "Intermediate", "Advanced", "Elite")
    val currentIndex = levels.indexOfFirst { it.equals(fitnessLevel, ignoreCase = true) }.coerceAtLeast(0)

    val levelColor = when (currentIndex) {
        0 -> Color(0xFF4FC3F7)
        1 -> Color(0xFF4CAF50)
        2 -> Color(0xFFFFB300)
        3 -> Color(0xFFFF7043)
        4 -> Color(0xFFFF4D4D)
        else -> Lime
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Card)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Fitness level", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                levels.forEachIndexed { index, _ ->
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(if (index <= currentIndex) levelColor else SurfaceVariant)
                    )
                }
            }
            Text(
                text = fitnessLevel,
                style = MaterialTheme.typography.bodyMedium,
                color = levelColor,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun ProfileInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Card)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        Text(value, style = MaterialTheme.typography.bodyMedium, color = White, fontWeight = FontWeight.Medium)
    }
}
