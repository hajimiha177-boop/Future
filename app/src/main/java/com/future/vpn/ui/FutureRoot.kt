package com.future.vpn.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.future.vpn.ui.screens.ConfigScreen
import com.future.vpn.ui.screens.HomeScreen
import com.future.vpn.ui.screens.NodesScreen
import com.future.vpn.ui.theme.CyanGlow
import com.future.vpn.ui.theme.Midnight
import com.future.vpn.ui.theme.Obsidian
import com.future.vpn.ui.theme.TextMuted

@Composable
fun FutureRoot(
    viewModel: FutureViewModel,
    onToggleConnect: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var tab by remember { mutableIntStateOf(0) }
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(state.toast) {
        val toast = state.toast ?: return@LaunchedEffect
        snackbar.showSnackbar(toast)
        viewModel.consumeToast()
    }

    Scaffold(
        containerColor = Obsidian,
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            NavigationBar(containerColor = Midnight) {
                val colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = CyanGlow,
                    selectedTextColor = CyanGlow,
                    unselectedIconColor = TextMuted,
                    unselectedTextColor = TextMuted,
                    indicatorColor = CyanGlow.copy(alpha = 0.15f),
                )
                NavigationBarItem(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    icon = { Icon(Icons.Filled.Home, contentDescription = "首页") },
                    label = { Text("首页") },
                    colors = colors,
                )
                NavigationBarItem(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    icon = { Icon(Icons.Filled.Public, contentDescription = "节点") },
                    label = { Text("节点") },
                    colors = colors,
                )
                NavigationBarItem(
                    selected = tab == 2,
                    onClick = { tab = 2 },
                    icon = { Icon(Icons.Filled.Settings, contentDescription = "配置") },
                    label = { Text("配置") },
                    colors = colors,
                )
            }
        },
    ) { padding ->
        androidx.compose.foundation.layout.Box(Modifier.padding(padding)) {
            when (tab) {
                0 -> HomeScreen(
                    state = state,
                    onToggleConnect = onToggleConnect,
                    onRefreshIp = viewModel::refreshIp,
                    onSwitchMode = viewModel::switchMode,
                    onSelectNode = viewModel::selectNode,
                    onTestLatency = viewModel::testLatency,
                    onOpenNodes = { tab = 1 },
                )
                1 -> NodesScreen(
                    state = state,
                    onSelectNode = viewModel::selectNode,
                    onTestLatency = viewModel::testLatency,
                    onSort = viewModel::sortByLatency,
                )
                else -> ConfigScreen(
                    state = state,
                    onImportUrl = viewModel::importUrl,
                    onImportRaw = viewModel::importRaw,
                    onActivate = viewModel::activateProfile,
                    onDelete = viewModel::deleteProfile,
                )
            }
        }
    }
}
