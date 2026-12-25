package com.purefit.app.ui.screens.auth

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FitnessCenter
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
import com.purefit.app.ui.components.PureFitButton
import com.purefit.app.ui.components.PureFitTextField
import com.purefit.app.ui.theme.Error
import com.purefit.app.ui.theme.Lime
import com.purefit.app.ui.theme.LocalAppColors

@Composable
fun LoginScreen(
    onNavigateToRegister: () -> Unit = {},
    onLoggedIn: () -> Unit = {},
    onNeedsProfile: () -> Unit = {}
) {
    val colors = LocalAppColors.current
    val context = LocalContext.current
    val viewModel: AuthViewModel = viewModel(factory = AuthViewModel.Factory(context))
    val uiState by viewModel.uiState.collectAsState()

    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var emailError by remember { mutableStateOf<String?>(null) }
    var passwordError by remember { mutableStateOf<String?>(null) }
    var serverError by remember { mutableStateOf<String?>(null) }

    val googleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        try {
            val account = GoogleSignIn.getSignedInAccountFromIntent(result.data)
                .getResult(ApiException::class.java)
            val idToken = account.idToken
            if (idToken != null) viewModel.googleLogin(idToken)
            else serverError = "Не удалось получить токен Google"
        } catch (e: ApiException) {
            serverError = "Google sign-in failed (${e.statusCode})"
        }
    }

    LaunchedEffect(uiState) {
        when (uiState) {
            is AuthUiState.Success -> onLoggedIn()
            is AuthUiState.SuccessNeedsProfile -> onNeedsProfile()
            is AuthUiState.Error -> {
                serverError = (uiState as AuthUiState.Error).message
                viewModel.resetState()
            }
            else -> {}
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .imePadding()
            .verticalScroll(rememberScrollState())
    ) {
        // ── Лайм-шапка ──────────────────────────────────────────────────────────
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
                .background(Lime)
                .statusBarsPadding()
                .height(300.dp)
        ) {
            Icon(
                imageVector = Icons.Default.FitnessCenter,
                contentDescription = null,
                tint = Color.Black.copy(alpha = 0.15f),
                modifier = Modifier
                    .size(180.dp)
                    .align(Alignment.Center)
                    .offset(y = (-16).dp)
            )
            Text(
                text = "С возвращением",
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 36.sp,
                    color = Color.Black
                ),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 24.dp, bottom = 24.dp)
            )
        }

        // ── Форма ────────────────────────────────────────────────────────────────
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Spacer(Modifier.height(24.dp))

            // Email
            Text(
                text = "Почта",
                style = MaterialTheme.typography.labelLarge,
                color = colors.onBackground
            )
            PureFitTextField(
                value = email,
                onValueChange = { email = it; emailError = null; serverError = null },
                label = "",
                isError = emailError != null,
                errorMessage = emailError,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
            )

            Spacer(Modifier.height(4.dp))

            // Password header row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Пароль",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.onBackground
                )
                Text(
                    text = "Забыли пароль?",
                    style = MaterialTheme.typography.labelMedium,
                    color = Lime,
                    fontWeight = FontWeight.Medium
                )
            }
            PureFitTextField(
                value = password,
                onValueChange = { password = it; passwordError = null; serverError = null },
                label = "",
                isPassword = true,
                isError = passwordError != null,
                errorMessage = passwordError
            )

            if (serverError != null) {
                Text(serverError!!, color = Error, style = MaterialTheme.typography.bodySmall)
            }

            Spacer(Modifier.height(16.dp))

            // Войти
            PureFitButton(
                text = "Войти",
                isLoading = uiState is AuthUiState.Loading,
                enabled = email.isNotEmpty() && password.isNotEmpty() && uiState !is AuthUiState.Loading,
                onClick = {
                    emailError = if (!email.contains("@")) "Неверный формат почты" else null
                    passwordError = if (password.length < 8) "Не меньше 8 символов" else null
                    if (emailError == null && passwordError == null) viewModel.login(email, password)
                }
            )

            Spacer(Modifier.height(8.dp))

            // Войти через Google
            GoogleSignInButton(
                isLoading = uiState is AuthUiState.Loading,
                onClick = {
                    buildGoogleSignInClient(context).signOut().addOnCompleteListener {
                        googleLauncher.launch(getSignInIntent(context))
                    }
                }
            )

            Spacer(Modifier.height(24.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Нет аккаунта? ", color = colors.textSecondary, style = MaterialTheme.typography.bodyMedium)
                Text(
                    text = "Создать",
                    color = Lime,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable(onClick = onNavigateToRegister)
                )
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
internal fun GoogleSignInButton(isLoading: Boolean = false, onClick: () -> Unit) {
    val colors = LocalAppColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFFF5F5F0))
            .clickable(enabled = !isLoading, onClick = onClick)
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Google G (цветные буквы)
            Text(
                text = "G",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF4285F4)
            )
            Text(
                text = "Войти через Google",
                style = MaterialTheme.typography.titleSmall,
                color = Color.Black,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
internal fun OrDivider() {
    val colors = LocalAppColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(Modifier.weight(1f).height(1.dp).background(colors.textHint.copy(alpha = 0.3f)))
        Text("или", style = MaterialTheme.typography.bodySmall, color = colors.textHint)
        Box(Modifier.weight(1f).height(1.dp).background(colors.textHint.copy(alpha = 0.3f)))
    }
}
