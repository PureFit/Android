package com.purefit.app.ui.screens.catalog

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.purefit.app.ui.theme.Lime

data class TypeStyle(val icon: ImageVector, val color: Color)

fun exerciseTypeStyle(type: String): TypeStyle = when (type.lowercase().trim()) {
    "strength" ->
        TypeStyle(Icons.Default.FitnessCenter, Color(0xFF4FC3F7))
    "cardio", "aerobic" ->
        TypeStyle(Icons.Default.DirectionsRun, Color(0xFFFF7043))
    "stretching", "yoga" ->
        TypeStyle(Icons.Default.SelfImprovement, Color(0xFF81C784))
    "plyometrics" ->
        TypeStyle(Icons.Default.FlashOn, Color(0xFFFFB300))
    "weightlifting" ->
        TypeStyle(Icons.Default.FitnessCenter, Color(0xFFCE93D8))
    else ->
        TypeStyle(Icons.Default.FitnessCenter, Lime)
}

@Composable
fun ExerciseTypeBadge(type: String, small: Boolean = false) {
    val style = exerciseTypeStyle(type)
    val iconSize = if (small) 11.dp else 14.dp
    val fontSize = if (small) 10.sp else 13.sp
    val padH = if (small) 7.dp else 10.dp
    val padV = if (small) 3.dp else 6.dp

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(style.color.copy(alpha = 0.15f))
            .padding(horizontal = padH, vertical = padV),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = style.icon,
            contentDescription = null,
            tint = style.color,
            modifier = Modifier.size(iconSize)
        )
        Text(
            text = type.replaceFirstChar { it.uppercase() },
            color = style.color,
            fontSize = fontSize,
            fontWeight = FontWeight.SemiBold
        )
    }
}
