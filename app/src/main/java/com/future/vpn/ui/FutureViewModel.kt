package com.future.vpn.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.future.vpn.FutureApp
import com.future.vpn.core.ClashApiClient
import com.future.vpn.core.ClashMode
import com.future.vpn.core.ClashSnapshot
import com.future.vpn.core.ClashYaml
import com.future.vpn.core.IpGeoClient
import com.future.vpn.core.IpGeoInfo
import com.future.vpn.core.LatencyTester
import com.future.vpn.core.ModeController
import com.future.vpn.core.NodeSorter
import com.future.vpn.core.ProfileMeta
import com.future.vpn.core.ProxyNode
import com.future.vpn.core.VpnStatus
import com.future.vpn.vpn.VpnRuntime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class FutureUiState(
    val status: VpnStatus = VpnStatus.DISCONNECTED,
    val statusMessage: String? = null,
    val mode: ClashMode = ClashMode.RULE,
    val ipInfo: IpGeoInfo? = null,
    val ipLoading: Boolean = false,
    val ipError: String? = null,
    val nodes: List<ProxyNode> = emptyList(),
    val currentNode: String? = null,
    val primaryGroup: String? = null,
    val testingLatency: Boolean = false,
    val profiles: List<ProfileMeta> = emptyList(),
    val activeProfileId: String = "builtin",
    val toast: String? = null,
    val configBusy: Boolean = false,
    val configError: String? = null,
)

class FutureViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as FutureApp
    private val prefs = app.preferences
    private val profiles = app.profiles
    private val geoClient = IpGeoClient()

    private val _state = MutableStateFlow(
        FutureUiState(
            mode = prefs.mode,
            activeProfileId = prefs.activeProfileId,
            currentNode = prefs.selectedNode,
        ),
    )
    val state: StateFlow<FutureUiState> = _state.asStateFlow()

    private val modeController = ModeController(
        persist = { prefs.mode = it },
        livePatch = { mode ->
            ClashApiClient(secret = prefs.apiSecret).patchMode(mode)
        },
    )

    init {
        viewModelScope.launch {
            VpnRuntime.status.collect { status ->
                _state.update { it.copy(status = status) }
                if (status == VpnStatus.CONNECTED) {
                    refreshNodes()
                    refreshIp()
                }
            }
        }
        viewModelScope.launch {
            VpnRuntime.message.collect { msg ->
                _state.update { it.copy(statusMessage = msg) }
            }
        }
        viewModelScope.launch {
            VpnRuntime.snapshot.collect { snapshot ->
                if (snapshot != null) applySnapshot(snapshot)
            }
        }
        reloadProfiles()
        loadOfflineNodes()
        refreshIp()
    }

    fun consumeToast() {
        _state.update { it.copy(toast = null) }
    }

    fun switchMode(mode: ClashMode) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val running = VpnRuntime.status.value == VpnStatus.CONNECTED
                modeController.switchMode(mode, running)
                VpnRuntime.mode = mode
                _state.update { it.copy(mode = mode, toast = "已切换到${mode.labelZh}模式") }
                if (running) refreshIp()
            } catch (e: Exception) {
                _state.update { it.copy(toast = "切换模式失败：${e.message}") }
            }
        }
    }

    fun refreshIp() {
        viewModelScope.launch {
            _state.update { it.copy(ipLoading = true, ipError = null) }
            try {
                val connected = VpnRuntime.status.value == VpnStatus.CONNECTED
                val info = withContext(Dispatchers.IO) { geoClient.lookup(throughProxy = connected) }
                _state.update { it.copy(ipInfo = info, ipLoading = false) }
            } catch (e: Exception) {
                _state.update { it.copy(ipLoading = false, ipError = e.message ?: "查询失败") }
            }
        }
    }

    fun refreshNodes() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                if (VpnRuntime.status.value == VpnStatus.CONNECTED) {
                    val snapshot = ClashApiClient(secret = prefs.apiSecret).getProxies()
                    VpnRuntime.setSnapshot(snapshot)
                    applySnapshot(snapshot)
                } else {
                    loadOfflineNodes()
                }
            } catch (e: Exception) {
                loadOfflineNodes()
                _state.update { it.copy(toast = "读取节点失败：${e.message}") }
            }
        }
    }

    fun testLatency() {
        viewModelScope.launch {
            _state.update { it.copy(testingLatency = true) }
            try {
                val nodes = _state.value.nodes
                val running = VpnRuntime.status.value == VpnStatus.CONNECTED
                val api = if (running) ClashApiClient(secret = prefs.apiSecret) else null
                val tested = withContext(Dispatchers.IO) {
                    LatencyTester(api, running).testAll(nodes)
                }
                _state.update {
                    it.copy(
                        nodes = tested,
                        testingLatency = false,
                        toast = "测速完成",
                    )
                }
            } catch (e: Exception) {
                _state.update { it.copy(testingLatency = false, toast = "测速失败：${e.message}") }
            }
        }
    }

    fun sortByLatency() {
        _state.update { it.copy(nodes = NodeSorter.byLatency(it.nodes)) }
    }

    fun selectNode(node: ProxyNode) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                prefs.selectedNode = node.name
                val group = _state.value.primaryGroup ?: node.group
                if (VpnRuntime.status.value == VpnStatus.CONNECTED && group.isNotBlank()) {
                    ClashApiClient(secret = prefs.apiSecret).selectProxy(group, node.name)
                    val snapshot = ClashApiClient(secret = prefs.apiSecret).getProxies()
                    applySnapshot(snapshot)
                } else {
                    _state.update { current ->
                        current.copy(
                            currentNode = node.name,
                            nodes = current.nodes.map { it.copy(selected = it.name == node.name) },
                        )
                    }
                }
                _state.update { it.copy(toast = "已切换到 ${node.name}") }
                refreshIp()
            } catch (e: Exception) {
                _state.update { it.copy(toast = "切换节点失败：${e.message}") }
            }
        }
    }

    fun importUrl(url: String) {
        viewModelScope.launch {
            _state.update { it.copy(configBusy = true, configError = null) }
            try {
                val meta = withContext(Dispatchers.IO) { profiles.importFromUrl(url.trim()) }
                prefs.activeProfileId = meta.id
                reloadProfiles()
                loadOfflineNodes()
                _state.update {
                    it.copy(
                        configBusy = false,
                        activeProfileId = meta.id,
                        configError = null,
                        toast = "订阅导入成功：${meta.name}",
                    )
                }
            } catch (t: Throwable) {
                val reason = t.message?.takeIf { it.isNotBlank() } ?: t.javaClass.simpleName
                _state.update {
                    it.copy(
                        configBusy = false,
                        configError = reason,
                        toast = "导入失败：$reason",
                    )
                }
            }
        }
    }

    fun importRaw(yaml: String) {
        viewModelScope.launch {
            _state.update { it.copy(configBusy = true, configError = null) }
            try {
                val meta = withContext(Dispatchers.IO) { profiles.importRaw(yaml) }
                prefs.activeProfileId = meta.id
                reloadProfiles()
                loadOfflineNodes()
                _state.update {
                    it.copy(
                        configBusy = false,
                        activeProfileId = meta.id,
                        configError = null,
                        toast = "配置已保存",
                    )
                }
            } catch (t: Throwable) {
                val reason = t.message?.takeIf { it.isNotBlank() } ?: t.javaClass.simpleName
                _state.update {
                    it.copy(
                        configBusy = false,
                        configError = reason,
                        toast = "配置无效：$reason",
                    )
                }
            }
        }
    }

    fun activateProfile(id: String) {
        prefs.activeProfileId = id
        _state.update { it.copy(activeProfileId = id, toast = "已切换配置") }
        loadOfflineNodes()
    }

    fun deleteProfile(id: String) {
        try {
            profiles.delete(id)
            if (prefs.activeProfileId == id) {
                prefs.activeProfileId = "builtin"
            }
            reloadProfiles()
            loadOfflineNodes()
        } catch (e: Exception) {
            _state.update { it.copy(toast = e.message) }
        }
    }

    private fun reloadProfiles() {
        _state.update {
            it.copy(
                profiles = profiles.list(),
                activeProfileId = prefs.activeProfileId,
            )
        }
    }

    private fun loadOfflineNodes() {
        try {
            val yaml = profiles.readYaml(prefs.activeProfileId)
            val parsed = ClashYaml.parse(yaml)
            val primary = ClashApiClient.pickPrimaryGroup(parsed.groups)
            val selected = prefs.selectedNode ?: primary?.now
            val nodes = (primary?.all ?: parsed.proxies.map { it.name }).map { name ->
                val leaf = parsed.proxies.firstOrNull { it.name == name }
                ProxyNode(
                    name = name,
                    type = leaf?.type ?: parsed.groups.firstOrNull { it.name == name }?.type ?: "节点",
                    group = primary?.name.orEmpty(),
                    server = leaf?.server,
                    port = leaf?.port,
                    selected = name == selected,
                )
            }
            _state.update {
                it.copy(
                    nodes = nodes,
                    currentNode = selected,
                    primaryGroup = primary?.name,
                )
            }
        } catch (_: Exception) {
        }
    }

    private fun applySnapshot(snapshot: ClashSnapshot) {
        _state.update {
            it.copy(
                nodes = snapshot.nodes.map { node ->
                    val previous = it.nodes.firstOrNull { old -> old.name == node.name }
                    node.copy(delayMs = node.delayMs ?: previous?.delayMs)
                },
                currentNode = snapshot.currentNode,
                primaryGroup = snapshot.primaryGroup,
            )
        }
        snapshot.currentNode?.let { prefs.selectedNode = it }
    }
}
