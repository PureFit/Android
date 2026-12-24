package com.purefit.app.ui.screens.auth

import android.app.Activity
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.common.api.ApiException
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.purefit.app.ui.components.PureFitButton
import com.purefit.app.ui.components.PureFitTextField
import com.purefit.app.ui.theme.Error
import com.purefit.app.ui.theme.Lime
import androidx.compose.ui.res.stringResource
import com.purefit.app.R
import com.purefit.app.ui.theme.LocalAppColors
import kotlinx.coroutines.delay

@Composable
fun RegisterScreen(
    onNavigateToLogin: () -> Unit = {},
    onRegistered: () -> Unit = {}
) {
    val colors = LocalAppColors.current
    val context = LocalContext.current
    val viewModel: AuthViewModel = viewModel(factory = AuthViewModel.Factory(context))
    val uiState by viewModel.uiState.collectAsState()

    var username by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordConfirm by remember { mutableStateOf("") }
    var avatarUri by remember { mutableStateOf<Uri?>(null) }

    var usernameError by remember { mutableStateOf<String?>(null) }
    var emailError by remember { mutableStateOf<String?>(null) }
    var passwordError by remember { mutableStateOf<String?>(null) }
    var passwordConfirmError by remember { mutableStateOf<String?>(null) }
    var serverError by remember { mutableStateOf<String?>(null) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri -> avatarUri = uri }

    val googleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        try {
            val account = GoogleSignIn.getSignedInAccountFromIntent(result.data)
                .getResult(ApiException::class.java)
            val idToken = account.idToken
            if (idToken != null) viewModel.googleLogin(idToken)
            else serverError = context.getString(R.string.login_google_failed)
        } catch (e: ApiException) {
            serverError = "Google sign-in failed (${e.statusCode})"
        }
    }

    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(100)
        visible = true
    }

    LaunchedEffect(uiState) {
        when (uiState) {
            is AuthUiState.Success,
            is AuthUiState.SuccessNeedsProfile -> onRegistered()
            is AuthUiState.Error -> {
                serverError = (uiState as AuthUiState.Error).message
                viewModel.resetState()
            }
            else -> {}
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 24.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(tween(600)) + slideInVertically(tween(600)) { -40 }
            ) {
                Column {
                    Text(
                        text = buildAnnotatedString {
                            append(stringResource(R.string.register_title_plain))
                            withStyle(SpanStyle(color = Lime)) { append("PureFit") }
                        },
                        style = MaterialTheme.typography.headlineLarge,
                        color = colors.onBackground
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.register_tagline),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }
            }

            Spacer(Modifier.height(32.dp))

            // Avatar picker
            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(tween(600, delayMillis = 50))
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(96.dp)
                            .clip(CircleShape)
                            .background(colors.card)
                            .border(2.dp, if (avatarUri != null) Lime else colors.textHint, CircleShape)
                            .clickable { imagePicker.launch("image/*") },
                        contentAlignment = Alignment.Center
                    ) {
                        if (avatarUri != null) {
                            AsyncImage(
                                model = avatarUri,
                                contentDescription = "Avatar",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("📷", style = MaterialTheme.typography.titleLarge)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    stringResource(R.string.register_add_photo),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))

            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(tween(600, delayMillis = 100)) + slideInVertically(tween(600, delayMillis = 100)) { 40 }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    PureFitTextField(
                        value = username,
                        onValueChange = { username = it; usernameError = null; serverError = null },
                        label = stringResource(R.string.register_username_label),
                        isError = usernameError != null,
                        errorMessage = usernameError
                    )
                    PureFitTextField(
                        value = email,
                        onValueChange = { email = it; emailError = null; serverError = null },
                        label = stringResource(R.string.register_email_label),
                        isError = emailError != null,
                        errorMessage = emailError,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
                    )
                    PureFitTextField(
                        value = password,
                        onValueChange = { password = it; passwordError = null; serverError = null },
                        label = stringResource(R.string.register_password_label),
                        isPassword = true,
                        isError = passwordError != null,
                        errorMessage = passwordError
                    )
                    PureFitTextField(
                        value = passwordConfirm,
                        onValueChange = { passwordConfirm = it; passwordConfirmError = null; serverError = null },
                        label = stringResource(R.string.register_confirm_password_label),
                        isPassword = true,
                        isError = passwordConfirmError != null,
                        errorMessage = passwordConfirmError
                    )

                    if (serverError != null) {
                        Text(
                            text = serverError!!,
                            color = Error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            Spacer(Modifier.height(32.dp))

            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(tween(600, delayMillis = 200)) + slideInVertically(tween(600, delayMillis = 200)) { 40 }
            ) {
                Column {
                    GoogleSignInButton(
                        isLoading = uiState is AuthUiState.Loading,
                        onClick = { googleLauncher.launch(getSignInIntent(context)) }
                    )

                    Spacer(Modifier.height(12.dp))
                    OrDivider()
                    Spacer(Modifier.height(12.dp))

                    PureFitButton(
                        text = stringResource(R.string.register_create_button),
                        isLoading = uiState is AuthUiState.Loading,
                        enabled = username.isNotEmpty() && email.isNotEmpty() &&
                                password.isNotEmpty() && passwordConfirm.isNotEmpty() &&
                                uiState !is AuthUiState.Loading,
                        onClick = {
                            usernameError = if (username.length < 3) context.getString(R.string.register_min_username) else null
                            emailError = if (!email.contains("@")) context.getString(R.string.register_invalid_email) else null
                            passwordError = if (password.length < 6) context.getString(R.string.register_min_password) else null
                            passwordConfirmError = if (password != passwordConfirm) context.getString(R.string.register_passwords_not_match) else null

                            if (usernameError == null && emailError == null &&
                                passwordError == null && passwordConfirmError == null) {
                                viewModel.register(username, email, password, passwordConfirm, avatarUri, context)
                            }
                        }
                    )

                    Spacer(Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            stringResource(R.string.register_have_account) + " ",
                            color = colors.textSecondary,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        TextButton(onClick = onNavigateToLogin) {
                            Text(stringResource(R.string.register_sign_in), color = Lime)
                        }
                    }
                }
            }
        }
    }
}
