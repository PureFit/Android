package com.purefit.app.ui.screens.ai

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.purefit.app.data.api.models.ChatMessage
import com.purefit.app.ui.theme.Lime
import com.purefit.app.ui.theme.LocalAppColors
import kotlinx.coroutines.launch
import androidx.compose.ui.res.stringResource
import com.purefit.app.R

@Composable
fun AiTrainerScreen() {
    val context = LocalContext.current
    val vm: AiTrainerViewModel = viewModel(factory = AiTrainerViewModel.Factory(context))
    val messages by vm.messages.collectAsState()
    val isTyping by vm.isTyping.collectAsState()
    val error by vm.error.collectAsState()

    val colors = LocalAppColors.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var inputText by remember { mutableStateOf("") }
    val keyboard = LocalSoftwareKeyboardController.current

    // Auto-scroll on new message
    LaunchedEffect(messages.size, isTyping) {
        if (messages.isNotEmpty() || isTyping) {
            scope.launch {
                listState.animateScrollToItem(
                    index = messages.size + (if (isTyping) 1 else 0)
                )
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        // ── Top bar ──────────────────────────────────────────────────────
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Avatar
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(listOf(Lime, Color(0xFF7AAE00)))
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text("⚡", fontSize = 18.sp)
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.ai_title),
                    color = colors.onBackground,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp
                )
                Text(
                    stringResource(R.string.ai_subtitle),
                    color = colors.textSecondary,
                    fontSize = 12.sp
                )
            }

            if (messages.isNotEmpty()) {
                IconButton(onClick = { vm.clearHistory() }) {
                    Icon(
                        Icons.Default.DeleteOutline,
                        contentDescription = stringResource(R.string.ai_clear_chat),
                        tint = colors.textSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        HorizontalDivider(color = colors.surfaceVariant, thickness = 0.5.dp)

        // ── Messages ─────────────────────────────────────────────────────
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Welcome state
            if (messages.isEmpty() && !isTyping) {
                item {
                    WelcomePlaceholder(
                        textSecondary = colors.textSecondary,
                        surfaceVariant = colors.surfaceVariant,
                        onSuggestionClick = { suggestion ->
                            inputText = suggestion
                        }
                    )
                }
            }

            items(messages, key = { it.id }) { msg ->
                AnimatedVisibility(
                    visible = true,
                    enter = fadeIn(tween(200)) + slideInVertically(
                        tween(250),
                        initialOffsetY = { it / 3 }
                    )
                ) {
                    MessageBubble(msg)
                }
            }

            // Typing indicator
            if (isTyping) {
                item(key = "typing") {
                    AnimatedVisibility(
                        visible = true,
                        enter = fadeIn(tween(150)) + slideInVertically(tween(200)) { it / 3 }
                    ) {
                        TypingIndicator()
                    }
                }
            }

            // Bottom padding for keyboard
            item { Spacer(Modifier.height(4.dp)) }
        }

        // ── Error snackbar ───────────────────────────────────────────────
        AnimatedVisibility(
            visible = error != null,
            enter = slideInVertically { it },
            exit = slideOutVertically { it }
        ) {
            error?.let { msg ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF3A1A1A))
                        .clickable { vm.dismissError() }
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Text(msg, color = Color(0xFFFF6B6B), fontSize = 13.sp)
                }
            }
        }

        // ── Input bar ────────────────────────────────────────────────────
        ChatInputBar(
            value = inputText,
            onValueChange = { inputText = it },
            enabled = !isTyping,
            onSend = {
                if (inputText.isNotBlank()) {
                    vm.sendMessage(inputText)
                    inputText = ""
                    keyboard?.hide()
                }
            }
        )
    }
}

// ── Message bubble ────────────────────────────────────────────────────────────

@Composable
private fun MessageBubble(msg: ChatMessage) {
    val isUser = msg.role == "user"
    val colors = LocalAppColors.current

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        if (!isUser) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Brush.radialGradient(listOf(Lime, Color(0xFF7AAE00)))),
                contentAlignment = Alignment.Center
            ) {
                Text("⚡", fontSize = 13.sp)
            }
            Spacer(Modifier.width(8.dp))
        }

        Box(
            modifier = Modifier
                .widthIn(max = 280.dp)
                .clip(
                    RoundedCornerShape(
                        topStart = if (isUser) 20.dp else 4.dp,
                        topEnd = if (isUser) 4.dp else 20.dp,
                        bottomStart = 20.dp,
                        bottomEnd = 20.dp
                    )
                )
                .background(
                    if (isUser) Lime
                    else colors.surfaceVariant
                )
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Text(
                text = msg.content,
                color = if (isUser) Color.Black else colors.onBackground,
                fontSize = 15.sp,
                lineHeight = 22.sp
            )
        }

        if (isUser) {
            Spacer(Modifier.width(8.dp))
            Spacer(Modifier.size(30.dp)) // align with AI avatar
        }
    }
}

// ── Typing indicator ──────────────────────────────────────────────────────────

@Composable
private fun TypingIndicator() {
    val colors = LocalAppColors.current
    val infiniteTransition = rememberInfiniteTransition(label = "typing")

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(Lime, Color(0xFF7AAE00)))),
            contentAlignment = Alignment.Center
        ) {
            Text("⚡", fontSize = 13.sp)
        }

        Spacer(Modifier.width(8.dp))

        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 20.dp))
                .background(colors.surfaceVariant)
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(0, 150, 300).forEach { delayMs ->
                    val scale by infiniteTransition.animateFloat(
                        initialValue = 0.6f,
                        targetValue = 1f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(400, easing = EaseInOut),
                            repeatMode = RepeatMode.Reverse,
                            initialStartOffset = StartOffset(delayMs)
                        ),
                        label = "dot_$delayMs"
                    )
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .scale(scale)
                            .clip(CircleShape)
                            .background(Lime.copy(alpha = 0.7f))
                    )
                }
            }
        }
    }
}

// ── Input bar ─────────────────────────────────────────────────────────────────

@Composable
private fun ChatInputBar(
    value: String,
    onValueChange: (String) -> Unit,
    enabled: Boolean,
    onSend: () -> Unit
) {
    val colors = LocalAppColors.current
    val canSend = value.isNotBlank() && enabled

    val sendScale by animateFloatAsState(
        targetValue = if (canSend) 1f else 0.85f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "send_scale"
    )

    Surface(
        color = colors.surface,
        tonalElevation = 0.dp,
        shadowElevation = 8.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.weight(1f),
                placeholder = {
                    Text(
                        stringResource(R.string.ai_input_placeholder),
                        color = colors.textHint,
                        fontSize = 14.sp
                    )
                },
                colors = TextFieldDefaults.colors(
                    focusedContainerColor   = colors.surfaceVariant,
                    unfocusedContainerColor = colors.surfaceVariant,
                    disabledContainerColor  = colors.surfaceVariant,
                    focusedIndicatorColor   = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    focusedTextColor        = colors.onBackground,
                    unfocusedTextColor      = colors.onBackground,
                    cursorColor             = Lime
                ),
                shape = RoundedCornerShape(20.dp),
                maxLines = 4,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Send
                ),
                keyboardActions = KeyboardActions(onSend = { onSend() }),
                enabled = enabled
            )

            Spacer(Modifier.width(10.dp))

            Box(
                modifier = Modifier
                    .size(46.dp)
                    .scale(sendScale)
                    .clip(CircleShape)
                    .background(if (canSend) Lime else colors.surfaceVariant)
                    .clickable(enabled = canSend) { onSend() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.ArrowUpward,
                    contentDescription = stringResource(R.string.ai_send),
                    tint = if (canSend) Color.Black else colors.textHint,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

// ── Welcome placeholder ───────────────────────────────────────────────────────

@Composable
private fun WelcomePlaceholder(textSecondary: Color, surfaceVariant: Color, onSuggestionClick: (String) -> Unit = {}) {
    val suggestions = listOf(
        stringResource(R.string.ai_suggestion_1),
        stringResource(R.string.ai_suggestion_2),
        stringResource(R.string.ai_suggestion_3),
        stringResource(R.string.ai_suggestion_4)
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("⚡", fontSize = 48.sp)
        Spacer(Modifier.height(12.dp))
        Text(
            stringResource(R.string.ai_welcome_title),
            color = textSecondary,
            fontWeight = FontWeight.SemiBold,
            fontSize = 18.sp
        )
        Spacer(Modifier.height(6.dp))
        Text(
            stringResource(R.string.ai_welcome_subtitle),
            color = textSecondary.copy(alpha = 0.6f),
            fontSize = 13.sp,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            lineHeight = 20.sp
        )
        Spacer(Modifier.height(32.dp))

        suggestions.forEach { suggestion ->
            SuggestionChip(
                text = suggestion,
                surfaceVariant = surfaceVariant,
                textColor = textSecondary,
                onClick = { onSuggestionClick(suggestion) }
            )
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun SuggestionChip(
    text: String,
    surfaceVariant: Color,
    textColor: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(surfaceVariant)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Text(text, color = textColor, fontSize = 13.sp)
    }
}
