package com.gymapp.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Festejo de récord: el emoji del equivalente (elefante, lancha, heladera...) "baila" y
 * explota un fuego artificial de una pasada. Se usa sólo si celebrationsEnabled está prendido.
 */
@Composable
fun Celebration(
    emoji: String,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "celebration")
    val scale by infinite.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.10f,
        animationSpec = infiniteRepeatable(tween(520, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "emojiScale"
    )
    val rotation by infinite.animateFloat(
        initialValue = -8f,
        targetValue = 8f,
        animationSpec = infiniteRepeatable(tween(700, easing = LinearEasing), RepeatMode.Reverse),
        label = "emojiRotation"
    )
    // Fuegos artificiales en loop para que se vean mientras el resumen está abierto.
    val burst by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(2200, easing = LinearOutSlowInEasing),
            RepeatMode.Restart
        ),
        label = "fireworks"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(112.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val particles = 30
            for (index in 0 until particles) {
                val angle = (index / particles.toFloat()) * 2f * PI.toFloat()
                val speed = 0.55f + (index % 5) * 0.12f
                val distance = size.minDimension * 0.46f * speed * burst
                val x = center.x + cos(angle) * distance
                val y = center.y + sin(angle) * distance + burst * burst * size.height * 0.28f
                val alpha = (1f - burst).coerceIn(0f, 1f)
                val radius = 2.2f + (index % 4)
                drawCircle(
                    color = PALETTE[index % PALETTE.size].copy(alpha = alpha * 0.9f),
                    radius = radius,
                    center = Offset(x, y)
                )
            }
        }
        Text(
            text = emoji,
            fontSize = 58.sp,
            modifier = Modifier.graphicsLayer(scaleX = scale, scaleY = scale, rotationZ = rotation)
        )
    }
}

private val PALETTE = listOf(
    Color(0xFF4C9AFF),
    Color(0xFF3FB950),
    Color(0xFFD29922),
    Color(0xFFF85149),
    Color(0xFF39C5CF),
    Color(0xFFA371F7)
)
