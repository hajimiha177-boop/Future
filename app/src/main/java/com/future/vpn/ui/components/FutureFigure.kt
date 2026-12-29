package com.future.vpn.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.future.vpn.ui.theme.CyanGlow
import com.future.vpn.ui.theme.IndigoGlow

@Composable
fun FutureFigure(modifier: Modifier = Modifier, size: Dp = 56.dp) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        drawCircle(
            brush = Brush.radialGradient(
                listOf(CyanGlow.copy(alpha = 0.35f), Color.Transparent),
                center = Offset(cx, h * 0.42f),
                radius = w * 0.55f,
            ),
            radius = w * 0.55f,
            center = Offset(cx, h * 0.42f),
        )
        drawLine(
            color = CyanGlow,
            start = Offset(cx, h * 0.08f),
            end = Offset(cx, h * 0.22f),
            strokeWidth = w * 0.035f,
        )
        drawCircle(CyanGlow, radius = w * 0.055f, center = Offset(cx, h * 0.08f))
        drawCircle(Color(0xFFE2E8F0), radius = w * 0.22f, center = Offset(cx, h * 0.38f))
        drawRoundRect(
            color = Color(0xFF0F172A),
            topLeft = Offset(w * 0.30f, h * 0.32f),
            size = Size(w * 0.40f, h * 0.14f),
            cornerRadius = CornerRadius(w * 0.06f, w * 0.06f),
        )
        drawRoundRect(
            color = CyanGlow,
            topLeft = Offset(w * 0.33f, h * 0.345f),
            size = Size(w * 0.34f, h * 0.09f),
            cornerRadius = CornerRadius(w * 0.04f, w * 0.04f),
        )
        drawCircle(Color.White, radius = w * 0.025f, center = Offset(w * 0.42f, h * 0.39f))
        drawCircle(Color.White, radius = w * 0.025f, center = Offset(w * 0.58f, h * 0.39f))
        drawRoundRect(
            color = IndigoGlow,
            topLeft = Offset(w * 0.34f, h * 0.58f),
            size = Size(w * 0.32f, h * 0.26f),
            cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
        )
        drawRoundRect(
            color = CyanGlow,
            topLeft = Offset(w * 0.44f, h * 0.64f),
            size = Size(w * 0.12f, h * 0.035f),
            cornerRadius = CornerRadius(4f, 4f),
        )
    }
}
