package com.purefit.app.ui.screens.auth

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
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
import kotlinx.coroutines.delay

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

    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(100); visible = true }

    val googleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        try {
            val account = GoogleSignIn.getSignedInAccountFromIntent(result.data)
                .getResult(ApiException::class.java)
            val idToken = account.idToken
            if (idToken != null) {
                viewModel.googleLogin(idToken)
            } else {
                serverError = "Google sign-in failed: no token"
            }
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

    Box(
        modifier = Modifier.fillMaxSize().background(colors.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 48.dp)
        ) {
            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(tween(600)) + slideInVertically(tween(600)) { -40 }
            ) {
                Column {
                    Text(
                        text = buildAnnotatedString {
                            append("Welcome ")
                            withStyle(SpanStyle(color = Lime)) { append("back") }
                        },
                        style = MaterialTheme.typography.headlineLarge,
                        color = colors.onBackground
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Sign in to continue your journey",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }
            }

            Spacer(Modifier.height(40.dp))

            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(tween(600, 100)) + slideInVertically(tween(600, 100)) { 40 }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    PureFitTextField(
                        value = email,
                        onValueChange = { email = it; emailError = null; serverError = null },
                        label = "Email",
                        isError = emailError != null,
                        errorMessage = emailError,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
                    )
                    PureFitTextField(
                        value = password,
                        onValueChange = { password = it; passwordError = null; serverError = null },
                        label = "Password",
                        isPassword = true,
                        isError = passwordError != null,
                        errorMessage = passwordError
                    )
                    if (serverError != null) {
                        Text(serverError!!, color = Error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            Spacer(Modifier.height(32.dp))

            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(tween(600, 200)) + slideInVertically(tween(600, 200)) { 40 }
            ) {
                Column {
                    PureFitButton(
                        text = "Sign In",
                        isLoading = uiState is AuthUiState.Loading,
                        enabled = email.isNotEmpty() && password.isNotEmpty() && uiState !is AuthUiState.Loading,
                        onClick = {
                            emailError = if (!email.contains("@")) "Invalid email" else null
                            passwordError = if (password.length < 6) "Min 6 characters" else null
                            if (emailError == null && passwordError == null) viewModel.login(email, password)
                        }
                    )

                    Spacer(Modifier.height(16.dp))

                    OrDivider()

                    Spacer(Modifier.height(16.dp))

                    GoogleSignInButton(
                        isLoading = uiState is AuthUiState.Loading,
                        onClick = { googleLauncher.launch(getSignInIntent(context)) }
                    )

                    Spacer(Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Don't have an account? ", color = colors.textSecondary, style = MaterialTheme.typography.bodyMedium)
                        TextButton(onClick = onNavigateToRegister) {
                            Text("Sign Up", color = Lime)
                        }
                    }
                }
            }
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
            .background(colors.surfaceVariant)
            .border(1.dp, colors.textHint, RoundedCornerShape(14.dp))
            .clickable(enabled = !isLoading, onClick = onClick)
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Google "G" logo as text (no image dependency needed)
            Text(
                text = "G",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = Lime
            )
            Text(
                text = "Continue with Google",
                style = MaterialTheme.typography.titleSmall,
                color = colors.onBackground,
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
        Text("or", style = MaterialTheme.typography.bodySmall, color = colors.textHint)
        Box(Modifier.weight(1f).height(1.dp).background(colors.textHint.copy(alpha = 0.3f)))
    }
}
