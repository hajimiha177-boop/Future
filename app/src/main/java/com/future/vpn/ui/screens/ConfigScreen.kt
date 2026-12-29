package com.future.vpn.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.future.vpn.ui.FutureUiState
import com.future.vpn.ui.theme.CyanGlow
import com.future.vpn.ui.theme.Danger
import com.future.vpn.ui.theme.IndigoGlow
import com.future.vpn.ui.theme.Midnight
import com.future.vpn.ui.theme.Obsidian
import com.future.vpn.ui.theme.Panel
import com.future.vpn.ui.theme.TextMuted
import com.future.vpn.ui.theme.TextPrimary

@Composable
fun ConfigScreen(
    state: FutureUiState,
    onImportUrl: (String) -> Unit,
    onImportRaw: (String) -> Unit,
    onActivate: (String) -> Unit,
    onDelete: (String) -> Unit,
) {
    var url by remember { mutableStateOf("") }
    var raw by remember { mutableStateOf("") }
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = CyanGlow,
        unfocusedBorderColor = Color(0xFF334155),
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary,
        cursorColor = CyanGlow,
        focusedLabelColor = CyanGlow,
        unfocusedLabelColor = TextMuted,
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Obsidian)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        Text("配置", color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text("导入 Clash YAML 订阅或粘贴配置", color = TextMuted, fontSize = 13.sp)
        Spacer(Modifier.height(16.dp))

        if (!state.configError.isNullOrBlank()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Danger.copy(alpha = 0.12f))
                    .border(1.dp, Danger.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                    .padding(12.dp),
            ) {
                Text("导入失败", color = Danger, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text(state.configError.orEmpty(), color = TextPrimary, fontSize = 13.sp)
            }
            Spacer(Modifier.height(14.dp))
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Panel)
                .padding(14.dp),
        ) {
            Text("订阅链接", color = TextPrimary, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = url,
                onValueChange = { url = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("https://example.com/clash.yaml") },
                colors = fieldColors,
                singleLine = true,
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { onImportUrl(url.trim()) },
                enabled = url.isNotBlank() && !state.configBusy,
                colors = ButtonDefaults.buttonColors(containerColor = CyanGlow, contentColor = Obsidian),
            ) { Text(if (state.configBusy) "导入中…" else "下载并导入") }
        }

        Spacer(Modifier.height(14.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Panel)
                .padding(14.dp),
        ) {
            Text("粘贴 YAML", color = TextPrimary, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = raw,
                onValueChange = { raw = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp),
                label = { Text("在此粘贴 Clash 配置") },
                colors = fieldColors,
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { onImportRaw(raw) },
                enabled = raw.isNotBlank() && !state.configBusy,
                colors = ButtonDefaults.buttonColors(containerColor = IndigoGlow, contentColor = Color.White),
            ) { Text("保存配置") }
        }

        Spacer(Modifier.height(18.dp))
        Text("已保存配置", color = TextPrimary, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        state.profiles.forEach { profile ->
            val active = profile.id == state.activeProfileId
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (active) CyanGlow.copy(alpha = 0.12f) else Midnight)
                    .border(1.dp, if (active) CyanGlow else Color.Transparent, RoundedCornerShape(14.dp))
                    .clickable { onActivate(profile.id) }
                    .padding(12.dp),
            ) {
                Text(profile.name, color = TextPrimary, fontWeight = FontWeight.Medium)
                Text(if (profile.builtin) "内置演示配置" else profile.source, color = TextMuted, fontSize = 12.sp)
                if (active) Text("当前使用", color = CyanGlow, fontSize = 12.sp)
                if (!profile.builtin) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "删除",
                        color = Danger,
                        modifier = Modifier.clickable { onDelete(profile.id) },
                    )
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
