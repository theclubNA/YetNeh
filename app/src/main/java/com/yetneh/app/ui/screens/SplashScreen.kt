package com.yetneh.app.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/**
 * Corporate Uber-style launch screen: pure jet-black canvas with bold tight-tracked "YetNeh" wordmark.
 */
@Composable
fun YetNehSplashScreen(
    onFinished: () -> Unit,
) {
    var startAnim by remember { mutableStateOf(false) }

    val wordAlpha by animateFloatAsState(
        targetValue = if (startAnim) 1f else 0f,
        animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
        label = "splashAlpha",
    )
    val wordOffset by animateFloatAsState(
        targetValue = if (startAnim) 0f else 10f,
        animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
        label = "splashOffset",
    )

    LaunchedEffect(Unit) {
        startAnim = true
        delay(1250)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .alpha(wordAlpha)
                .offset(y = wordOffset.dp),
        ) {
            Text(
                text = "YetNeh",
                color = Color.White,
                fontSize = 48.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-2.0).sp,
            )
            Text(
                text = "የት ነህ?",
                color = Color(0xFF9E9E9E),
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.6.sp,
            )
        }
    }
}
