package com.purefit.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.delay

private const val CYCLE_INTERVAL_MS = 3_000L
private const val ENTER_DURATION_MS  = 400
private const val EXIT_DURATION_MS   = 300
private const val SCALE_INITIAL      = 0.95f

/**
 * Shows a list of exercise gif/image URLs cycling every 3 seconds.
 *
 * Rules (task 07):
 * - Single image → no cycling.
 * - More than 6 → first 6 only.
 * - Failed to load → skipped (no blank flash).
 * - No images → dumbbell icon on #1F231B.
 * - Animations disabled in device settings → show first image, no cycling.
 * - Pause when off-screen is handled automatically by Compose (LazyColumn removes
 *   invisible items from composition, cancelling their coroutines).
 * - [startDelayMs]: stagger offset so cards in a list don't all cycle in sync.
 */
@Composable
fun ExerciseGifCycler(
    images: List<String>,
    modifier: Modifier = Modifier,
    startDelayMs: Long = 0L,
    contentScale: ContentScale = ContentScale.Crop
) {
    val context = LocalContext.current

    // Check if animations are globally disabled (Accessibility → Remove animations)
    val animationsEnabled = remember {
        try {
            android.provider.Settings.Global.getFloat(
                context.contentResolver,
                android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) != 0f
        } catch (_: Exception) { true }
    }

    val capped = remember(images) { images.take(6) }

    if (capped.isEmpty()) {
        Box(
            modifier = modifier.background(Color(0xFF1F231B)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Default.FitnessCenter,
                contentDescription = null,
                tint = Color(0xFF8A907E),
                modifier = Modifier.size(28.dp)
            )
        }
        return
    }

    // Track which images loaded successfully via Coil
    var readyImages by remember(capped) { mutableStateOf(emptyList<String>()) }

    // Invisible 1dp preloaders — warms Coil cache for all images
    Box(modifier = Modifier.size(1.dp)) {
        capped.forEach { url ->
            key(url) {
                AsyncImage(
                    model = url,
                    contentDescription = null,
                    modifier = Modifier.size(1.dp),
                    onSuccess = { if (url !in readyImages) readyImages = readyImages + url }
                )
            }
        }
    }

    var currentIdx by remember { mutableIntStateOf(0) }

    // Start cycling once more than 1 image is ready, unless animations are off
    LaunchedEffect(readyImages, animationsEnabled) {
        if (!animationsEnabled || readyImages.size <= 1) return@LaunchedEffect
        delay(startDelayMs)
        while (true) {
            delay(CYCLE_INTERVAL_MS)
            currentIdx = (currentIdx + 1) % readyImages.size
        }
    }

    // Reset index when image list changes
    LaunchedEffect(capped) { currentIdx = 0 }

    if (readyImages.isEmpty()) {
        // Images not yet loaded → show nothing (transparent), no white placeholder
        Box(modifier = modifier.background(Color.Transparent))
        return
    }

    if (readyImages.size == 1 || !animationsEnabled) {
        // Single image or animations disabled → no cycling
        AsyncImage(
            model = readyImages[0],
            contentDescription = null,
            contentScale = contentScale,
            modifier = modifier
        )
        return
    }

    val safeIdx = currentIdx.coerceIn(0, readyImages.lastIndex)

    AnimatedContent(
        targetState = safeIdx,
        transitionSpec = {
            (fadeIn(tween(ENTER_DURATION_MS)) + scaleIn(tween(ENTER_DURATION_MS), initialScale = SCALE_INITIAL)) togetherWith
            fadeOut(tween(EXIT_DURATION_MS))
        },
        label = "gif_cycle",
        modifier = modifier
    ) { idx ->
        AsyncImage(
            model = readyImages.getOrNull(idx),
            contentDescription = null,
            contentScale = contentScale,
            modifier = Modifier.fillMaxSize()
        )
    }
}
