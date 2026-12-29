# Future

**连接未来**

Future 是一款基于 **Clash（mihomo / Clash.Meta）** 内核的 Android 代理客户端。应用以深色未来风格呈现，支持落地 IP 与国家检测、直连 / 规则 / 全局三模式切换、节点延迟测速与快速切换。

## 功能概览

- 首页展示 **Future** 与口号 **连接未来**，以及未来小人形象
- 一键连接 / 断开，状态显示 `未连接` / `连接中...` / `已连接 · Clash 内核`
- 查看落地 IP、所属国家（旗帜 + 中文国名）、城市与运营商，支持手动刷新
- 首页三段式模式切换：`直连` / `规则` / `全局`
- 快速切换节点、一键测速，延迟以颜色区分（`<100ms` 绿色、`100–250ms` 琥珀、`>250ms` 红色、超时灰色）
- 独立节点页与配置页：导入 Clash YAML 订阅、粘贴配置、切换已保存配置
- 内置演示配置，安装后即可体验完整控制界面

## Clash 内核架构

1. 官方 [MetaCubeX/mihomo](https://github.com/MetaCubeX/mihomo) Android ARM64 内核打包为 `app/src/main/jniLibs/arm64-v8a/libclash.so`
2. `android:extractNativeLibs="true"`，Android 10+ 可从 `applicationInfo.nativeLibraryDir` 直接执行内核
3. `FutureVpnService` 以前台服务运行，生成运行时 YAML：
   - 本地混合端口 `7890`
   - External Controller `127.0.0.1:9090`（带 secret）
   - Android `VpnService` 建立 TUN，并由 hev-socks5-tunnel 转发到本地 SOCKS/HTTP 端口
4. 应用通过 Clash REST API 实时控制内核：
   - `PATCH /configs` 切换模式
   - `GET /proxies` 读取节点
   - `PUT /proxies/{group}` 切换节点
   - `GET /proxies/{name}/delay` 测速；内核未启动时回退到并发 TCP/HTTP 探测
5. 连接后，落地 IP 查询经 `127.0.0.1:7890` 发出；未连接时直连查询 `ipwho.is` / `ipapi.co` / `ip-api.com`

## 环境要求

- JDK 17+
- Android SDK 35
- 真机或模拟器：Android 8.0（API 26）及以上，ARM64

## 构建步骤

```bash
# 运行单元测试
./gradlew testDebugUnitTest

# 构建已签名的 Release APK
./gradlew assembleRelease
```

产物路径：

- `app/build/outputs/apk/release/app-release.apk`
- 仓库内发布包：`release/Future.apk`

安装：

```bash
adb install -r release/Future.apk
```

## 下载 APK

直接下载安装包：

[https://raw.githubusercontent.com/hajimiha177-boop/Future/refs/heads/main/release/Future.apk](https://raw.githubusercontent.com/hajimiha177-boop/Future/refs/heads/main/release/Future.apk)

## 使用说明

1. 打开 Future，首页即可看到 **连接未来**
2. 如需真实节点，进入「配置」导入 Clash 订阅链接或粘贴 YAML
3. 回到首页点击电源按钮，授予 VPN 权限后即可连接
4. 连接成功后可切换模式、测速、更换节点，并查看落地 IP 与国家

内置演示节点指向 `DIRECT`，用于开箱展示界面与 Clash 控制能力。导入真实订阅后即可使用实际代理线路。

## 包名与版本

- 应用名：Future
- 包名：`com.future.vpn`
- 版本：1.0.1（versionCode 2）
- Min SDK 26 / Target SDK 35
- 技术栈：Kotlin + Jetpack Compose + Material 3

## 许可说明

Clash / mihomo 内核版权归 MetaCubeX 及原作者所有。本仓库仅打包官方 Android ARM64 发行版用于客户端集成。
