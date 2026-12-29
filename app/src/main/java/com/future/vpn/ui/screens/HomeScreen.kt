package com.future.vpn.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.future.vpn.core.ClashMode
import com.future.vpn.core.ProxyNode
import com.future.vpn.core.VpnStatus
import com.future.vpn.ui.FutureUiState
import com.future.vpn.ui.components.FutureFigure
import com.future.vpn.ui.components.LatencyPill
import com.future.vpn.ui.theme.CyanGlow
import com.future.vpn.ui.theme.IndigoGlow
import com.future.vpn.ui.theme.Midnight
import com.future.vpn.ui.theme.Obsidian
import com.future.vpn.ui.theme.Panel
import com.future.vpn.ui.theme.Success
import com.future.vpn.ui.theme.TextMuted
import com.future.vpn.ui.theme.TextPrimary

@Composable
fun HomeScreen(
    state: FutureUiState,
    onToggleConnect: () -> Unit,
    onRefreshIp: () -> Unit,
    onSwitchMode: (ClashMode) -> Unit,
    onSelectNode: (ProxyNode) -> Unit,
    onTestLatency: () -> Unit,
    onOpenNodes: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Obsidian, Midnight, Obsidian)))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FutureFigure(size = 58.dp)
            Spacer(Modifier.width(12.dp))
            Column {
                Text("Future", color = TextPrimary, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                Text("连接未来", color = CyanGlow, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            }
        }

        Spacer(Modifier.height(22.dp))
        PowerButton(status = state.status, onClick = onToggleConnect)
        Spacer(Modifier.height(10.dp))
        Text(
            text = statusLabel(state.status),
            color = if (state.status == VpnStatus.CONNECTED) Success else TextMuted,
            fontSize = 15.sp,
        )
        state.statusMessage?.takeIf { state.status != VpnStatus.CONNECTED }?.let {
            Text(it, color = TextMuted, fontSize = 12.sp)
        }

        Spacer(Modifier.height(20.dp))
        IpCard(state = state, onRefreshIp = onRefreshIp)

        Spacer(Modifier.height(16.dp))
        ModeSwitcher(current = state.mode, onSwitchMode = onSwitchMode)

        Spacer(Modifier.height(16.dp))
        QuickNodes(
            state = state,
            onSelectNode = onSelectNode,
            onTestLatency = onTestLatency,
            onOpenNodes = onOpenNodes,
        )
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun PowerButton(status: VpnStatus, onClick: () -> Unit) {
    val connected = status == VpnStatus.CONNECTED
    val connecting = status == VpnStatus.CONNECTING || status == VpnStatus.STOPPING
    val pulse = rememberInfiniteTransition(label = "pulse")
    val glow by pulse.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Reverse),
        label = "glow",
    )
    val ring = if (connected) CyanGlow else IndigoGlow
    Box(
        modifier = Modifier
            .size(148.dp)
            .shadow(24.dp, CircleShape, ambientColor = ring.copy(alpha = glow), spotColor = ring)
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    listOf(ring.copy(alpha = 0.35f), Panel, Obsidian),
                ),
            )
            .border(3.dp, ring.copy(alpha = if (connected) glow else 0.55f), CircleShape)
            .clickable(enabled = !connecting, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (connecting) {
            CircularProgressIndicator(color = CyanGlow, strokeWidth = 3.dp)
        } else {
            Icon(
                imageVector = Icons.Filled.PowerSettingsNew,
                contentDescription = "连接开关",
                tint = if (connected) CyanGlow else TextPrimary,
                modifier = Modifier.size(64.dp),
            )
        }
    }
}

@Composable
private fun IpCard(state: FutureUiState, onRefreshIp: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Panel)
            .border(1.dp, CyanGlow.copy(alpha = 0.18f), RoundedCornerShape(20.dp))
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("查看落地IP", color = TextMuted, fontSize = 12.sp)
                Text("查看IP所属国家", color = CyanGlow, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
            IconButton(onClick = onRefreshIp) {
                if (state.ipLoading) {
                    CircularProgressIndicator(Modifier.size(18.dp), color = CyanGlow, strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Filled.Refresh, contentDescription = "刷新落地IP", tint = CyanGlow)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        val info = state.ipInfo
        if (info != null) {
            Text(info.ip, color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(info.locationLabel, color = TextPrimary, fontSize = 16.sp)
            Text(info.isp ?: "运营商未知", color = TextMuted, fontSize = 13.sp)
        } else {
            Text(state.ipError ?: "正在探测当前出口…", color = TextMuted, fontSize = 14.sp)
        }
    }
}

@Composable
private fun ModeSwitcher(current: ClashMode, onSwitchMode: (ClashMode) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Text("代理模式", color = TextMuted, fontSize = 12.sp)
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(999.dp))
                .background(Panel)
                .padding(4.dp),
        ) {
            ClashMode.entries.forEach { mode ->
                val selected = mode == current
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (selected) CyanGlow else Color.Transparent)
                        .clickable { onSwitchMode(mode) }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = mode.labelZh,
                        color = if (selected) Obsidian else TextPrimary,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickNodes(
    state: FutureUiState,
    onSelectNode: (ProxyNode) -> Unit,
    onTestLatency: () -> Unit,
    onOpenNodes: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Panel)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("快速切换节点", color = TextPrimary, fontWeight = FontWeight.SemiBold)
                Text("快速查看节点延迟", color = TextMuted, fontSize = 12.sp)
            }
            Button(
                onClick = onTestLatency,
                enabled = !state.testingLatency,
                colors = ButtonDefaults.buttonColors(containerColor = IndigoGlow, contentColor = Color.White),
            ) {
                Icon(Icons.Filled.Speed, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (state.testingLatency) "测速中" else "一键测速")
            }
        }
        Spacer(Modifier.height(10.dp))
        state.nodes.take(6).forEach { node ->
            NodeRow(node = node, onClick = { onSelectNode(node) })
            Spacer(Modifier.height(8.dp))
        }
        Text(
            text = "查看全部节点",
            color = CyanGlow,
            modifier = Modifier
                .align(Alignment.End)
                .clickable(onClick = onOpenNodes)
                .padding(top = 4.dp),
        )
    }
}

@Composable
fun NodeRow(node: ProxyNode, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (node.selected) CyanGlow.copy(alpha = 0.12f) else Midnight)
            .border(
                1.dp,
                if (node.selected) CyanGlow.copy(alpha = 0.6f) else Color.Transparent,
                RoundedCornerShape(14.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(Modifier.weight(1f)) {
            Text(node.name, color = TextPrimary, fontWeight = FontWeight.Medium)
            Text(node.type, color = TextMuted, fontSize = 11.sp)
        }
        LatencyPill(node.delayMs)
    }
}

private fun statusLabel(status: VpnStatus): String = when (status) {
    VpnStatus.DISCONNECTED -> "未连接"
    VpnStatus.CONNECTING -> "连接中..."
    VpnStatus.CONNECTED -> "已连接 · Clash 内核"
    VpnStatus.STOPPING -> "正在断开..."
}
