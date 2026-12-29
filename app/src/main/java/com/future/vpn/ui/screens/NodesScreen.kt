package com.future.vpn.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.future.vpn.core.ProxyNode
import com.future.vpn.ui.FutureUiState
import com.future.vpn.ui.theme.CyanGlow
import com.future.vpn.ui.theme.IndigoGlow
import com.future.vpn.ui.theme.Obsidian
import com.future.vpn.ui.theme.TextMuted
import com.future.vpn.ui.theme.TextPrimary

@Composable
fun NodesScreen(
    state: FutureUiState,
    onSelectNode: (ProxyNode) -> Unit,
    onTestLatency: () -> Unit,
    onSort: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Obsidian)
            .padding(16.dp),
    ) {
        Text("节点", color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text(
            text = "当前：${state.currentNode ?: "未选择"}  ·  分组 ${state.primaryGroup ?: "-"}",
            color = TextMuted,
            fontSize = 13.sp,
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Button(
                onClick = onTestLatency,
                enabled = !state.testingLatency,
                colors = ButtonDefaults.buttonColors(containerColor = IndigoGlow, contentColor = Color.White),
            ) { Text(if (state.testingLatency) "测速中" else "一键测速") }
            Button(
                onClick = onSort,
                colors = ButtonDefaults.buttonColors(containerColor = CyanGlow, contentColor = Obsidian),
            ) { Text("按延迟排序") }
        }
        Spacer(Modifier.height(12.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            items(state.nodes, key = { it.name }) { node ->
                NodeRow(node = node, onClick = { onSelectNode(node) })
            }
        }
    }
}
