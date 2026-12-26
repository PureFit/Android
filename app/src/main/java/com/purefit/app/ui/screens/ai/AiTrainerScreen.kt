package com.purefit.app.ui.screens.ai

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.purefit.app.data.api.models.ChatMessage
import com.purefit.app.data.api.models.ExerciseSuggestion
import com.purefit.app.data.api.models.ReplaceAction
import com.purefit.app.data.api.models.SuggestAction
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
    val actionState by vm.actionState.collectAsState()
    val pendingActionMsgId by vm.pendingActionMsgId.collectAsState()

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
            .background(colors.screenBackground)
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
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        MessageBubble(msg)
                        if (msg.action != null && msg.id == pendingActionMsgId) {
                            ReplaceActionCard(
                                action = msg.action,
                                actionState = actionState,
                                onConfirm = { vm.confirmReplacement(msg.action) },
                                onDismiss = { vm.dismissAction() }
                            )
                        }
                        if (msg.suggestAction != null && msg.suggestAction.exercises.isNotEmpty()) {
                            SuggestExercisesCard(suggestAction = msg.suggestAction)
                        }
                    }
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

// ── Suggest exercises card ────────────────────────────────────────────────────

@Composable
private fun SuggestExercisesCard(suggestAction: SuggestAction) {
    val colors = LocalAppColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 38.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(end = 4.dp)
        ) {
            items(suggestAction.exercises, key = { it.exerciseId }) { exercise ->
                ExerciseSuggestionCard(exercise = exercise)
            }
        }
    }
}

@Composable
private fun ExerciseSuggestionCard(exercise: ExerciseSuggestion) {
    val colors = LocalAppColors.current
    Column(
        modifier = Modifier
            .width(130.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(colors.card)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // GIF / placeholder
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            if (!exercise.gifUrl.isNullOrBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(exercise.gifUrl)
                        .crossfade(true)
                        .build(),
                    contentDescription = exercise.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    text = (exercise.nameRu ?: exercise.name).firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textSecondary
                )
            }
        }

        // Name
        Text(
            text = exercise.nameRu ?: exercise.name,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.onBackground,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            lineHeight = 16.sp
        )

        // Muscle tags
        val tags = (exercise.primaryMuscles.take(2) + exercise.bodyParts.take(1))
            .distinct()
            .take(2)
        if (tags.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                tags.forEach { tag ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(Lime.copy(alpha = 0.12f))
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = tag.take(8),
                            fontSize = 9.sp,
                            color = Lime,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Equipment
        if (exercise.equipment.isNotEmpty()) {
            Text(
                text = exercise.equipment.first(),
                fontSize = 10.sp,
                color = colors.textHint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// ── Replace action card ───────────────────────────────────────────────────────

@Composable
private fun ReplaceActionCard(
    action: ReplaceAction,
    actionState: ActionState,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalAppColors.current
    val isDone = actionState == ActionState.DONE
    val isApplying = actionState == ActionState.APPLYING

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 38.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(colors.card)
            .padding(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Header
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.SwapHoriz,
                    contentDescription = null,
                    tint = Lime,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    "Замена упражнения",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Lime
                )
            }

            // From → To
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // "From" label
                Column(modifier = Modifier.weight(1f)) {
                    Text("Убрать", fontSize = 10.sp, color = colors.textHint)
                    Text(
                        action.fromName,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    Icons.Default.SwapHoriz,
                    contentDescription = null,
                    tint = colors.textHint,
                    modifier = Modifier.size(16.dp)
                )
                // "To" with optional GIF
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!action.toGifUrl.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.surfaceVariant)
                        ) {
                            AsyncImage(
                                model = ImageRequest.Builder(LocalContext.current)
                                    .data(action.toGifUrl)
                                    .crossfade(true)
                                    .build(),
                                contentDescription = action.toName,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    Column {
                        Text("Добавить", fontSize = 10.sp, color = colors.textHint)
                        Text(
                            action.toName,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onBackground,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Weight info
            val weightLine = buildString {
                append("${action.setsCount} подх. × ${action.reps} повт.")
                action.weightKg?.let { append(" · ${it.toInt()} кг") }
            }
            Text(weightLine, fontSize = 12.sp, color = colors.textSecondary)

            if (!action.weightNote.isNullOrBlank()) {
                Text(action.weightNote, fontSize = 12.sp, color = colors.textHint, lineHeight = 16.sp)
            }

            // Buttons
            if (!isDone) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Dismiss
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.surfaceVariant)
                            .clickable(enabled = !isApplying) { onDismiss() }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Close, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(16.dp))
                    }

                    // Confirm
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isApplying) colors.surfaceVariant else Lime)
                            .clickable(enabled = !isApplying) { onConfirm() }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isApplying) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = Lime,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                                Text("Заменить", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color.Black)
                            }
                        }
                    }
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, tint = Lime, modifier = Modifier.size(16.dp))
                    Text("Упражнение заменено", fontSize = 13.sp, color = Lime, fontWeight = FontWeight.Medium)
                }
            }
        }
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
            if (isUser) {
                Text(
                    text = msg.content,
                    color = Color.Black,
                    fontSize = 15.sp,
                    lineHeight = 22.sp
                )
            } else {
                MarkdownText(
                    text = msg.content,
                    color = colors.onBackground
                )
            }
        }

        if (isUser) {
            Spacer(Modifier.width(8.dp))
            Spacer(Modifier.size(30.dp)) // align with AI avatar
        }
    }
}

// ── Markdown renderer ─────────────────────────────────────────────────────────

@Composable
private fun MarkdownText(text: String, color: Color) {
    val colors = LocalAppColors.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        var inCodeBlock = false
        val codeBlockLines = mutableListOf<String>()

        fun flushCodeBlock() {
            if (codeBlockLines.isNotEmpty()) {
                val code = codeBlockLines.joinToString("\n")
                codeBlockLines.clear()
                // rendered below via remembered state trick — just emit as Text
            }
        }

        val lines = text.lines()
        var i = 0
        while (i < lines.size) {
            val line = lines[i]

            if (line.trimStart().startsWith("```")) {
                if (!inCodeBlock) {
                    inCodeBlock = true
                    i++
                    continue
                } else {
                    val code = codeBlockLines.joinToString("\n")
                    codeBlockLines.clear()
                    inCodeBlock = false
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF1E1E1E))
                            .padding(10.dp)
                    ) {
                        Text(
                            text = code,
                            color = Color(0xFFCDCDCD),
                            fontSize = 13.sp,
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                            lineHeight = 20.sp
                        )
                    }
                    i++
                    continue
                }
            }

            if (inCodeBlock) {
                codeBlockLines.add(line)
                i++
                continue
            }

            // Table row — render monospace
            if (line.trimStart().startsWith("|")) {
                if (line.replace("|", "").replace("-", "").replace(":", "").isBlank()) {
                    i++
                    continue // skip separator row
                }
                Text(
                    text = line,
                    color = color,
                    fontSize = 13.sp,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                    lineHeight = 20.sp
                )
                i++
                continue
            }

            // Headers
            val headerMatch = Regex("^(#{1,3})\\s+(.*)").find(line)
            if (headerMatch != null) {
                val level = headerMatch.groupValues[1].length
                val headerText = headerMatch.groupValues[2]
                Text(
                    text = parseInline(headerText),
                    color = color,
                    fontSize = when (level) { 1 -> 18.sp; 2 -> 16.sp; else -> 15.sp },
                    fontWeight = FontWeight.Bold,
                    lineHeight = 24.sp
                )
                i++
                continue
            }

            // Bullet list
            val bulletMatch = Regex("^[\\s]*[-*+]\\s+(.*)").find(line)
            if (bulletMatch != null) {
                Row {
                    Text("• ", color = color, fontSize = 15.sp)
                    Text(
                        text = parseInline(bulletMatch.groupValues[1]),
                        color = color,
                        fontSize = 15.sp,
                        lineHeight = 22.sp
                    )
                }
                i++
                continue
            }

            // Numbered list
            val numberedMatch = Regex("^[\\s]*(\\d+)\\.\\s+(.*)").find(line)
            if (numberedMatch != null) {
                Row {
                    Text("${numberedMatch.groupValues[1]}. ", color = color, fontSize = 15.sp)
                    Text(
                        text = parseInline(numberedMatch.groupValues[2]),
                        color = color,
                        fontSize = 15.sp,
                        lineHeight = 22.sp
                    )
                }
                i++
                continue
            }

            // Empty line → small spacer
            if (line.isBlank()) {
                Spacer(Modifier.height(4.dp))
                i++
                continue
            }

            // Regular paragraph
            Text(
                text = parseInline(line),
                color = color,
                fontSize = 15.sp,
                lineHeight = 22.sp
            )
            i++
        }
    }
}

private fun parseInline(text: String): androidx.compose.ui.text.AnnotatedString {
    val builder = androidx.compose.ui.text.AnnotatedString.Builder()
    var i = 0
    while (i < text.length) {
        when {
            // Bold **text** or __text__
            (text.startsWith("**", i) || text.startsWith("__", i)) -> {
                val marker = text.substring(i, i + 2)
                val end = text.indexOf(marker, i + 2)
                if (end != -1) {
                    builder.pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold))
                    builder.append(text.substring(i + 2, end))
                    builder.pop()
                    i = end + 2
                } else { builder.append(text[i]); i++ }
            }
            // Italic *text* or _text_
            (text[i] == '*' || text[i] == '_') -> {
                val marker = text[i].toString()
                val end = text.indexOf(marker, i + 1)
                if (end != -1 && end > i + 1) {
                    builder.pushStyle(androidx.compose.ui.text.SpanStyle(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic))
                    builder.append(text.substring(i + 1, end))
                    builder.pop()
                    i = end + 1
                } else { builder.append(text[i]); i++ }
            }
            // Inline code `text`
            text[i] == '`' -> {
                val end = text.indexOf('`', i + 1)
                if (end != -1) {
                    builder.pushStyle(androidx.compose.ui.text.SpanStyle(
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                        background = Color(0x22FFFFFF)
                    ))
                    builder.append(text.substring(i + 1, end))
                    builder.pop()
                    i = end + 1
                } else { builder.append(text[i]); i++ }
            }
            else -> { builder.append(text[i]); i++ }
        }
    }
    return builder.toAnnotatedString()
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
