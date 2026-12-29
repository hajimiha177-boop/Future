package com.future.vpn.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.future.vpn.core.LatencyBucket
import com.future.vpn.core.LatencyPalette
import com.future.vpn.ui.theme.Danger
import com.future.vpn.ui.theme.Success
import com.future.vpn.ui.theme.TimeoutGray
import com.future.vpn.ui.theme.Warning

@Composable
fun LatencyPill(delayMs: Int?, modifier: Modifier = Modifier) {
    val bucket = LatencyPalette.bucket(delayMs)
    val color = when (bucket) {
        LatencyBucket.FAST -> Success
        LatencyBucket.MEDIUM -> Warning
        LatencyBucket.SLOW -> Danger
        LatencyBucket.TIMEOUT -> TimeoutGray
    }
    val label = when {
        delayMs == null -> "未测速"
        delayMs < 0 -> "超时"
        else -> "${delayMs}ms"
    }
    Text(
        text = label,
        color = Color.White,
        fontSize = 11.sp,
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(color.copy(alpha = 0.9f))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    )
}
