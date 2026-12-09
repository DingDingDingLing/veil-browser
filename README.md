# VeilBrowser（隐幕浏览器）

VeilBrowser 是一个基于 Android WebView 的隐私优先浏览器，重点做四件事：

- **网页行为防护**：剪贴板、摄像头、麦克风、文件上传、跳转、返回键劫持、XSS、PCDN 盗用。
- **APK 下载与检测**：只允许下载 APK 到应用私有目录，下载完成后做权限、组件、资源、DEX 静态检测。
- **隐私保护**：无痕浏览、禁止截屏、进入应用静音、可选伪装素材。
- **本地运行**：没有账号、没有云端上传，所有规则和日志都在本机。

> 命名说明：产品名从 `SecBrowser` 调整为 `VeilBrowser`（中文显示名「隐幕浏览器」）。
> 为兼容已安装用户，`applicationId` 仍为 `com.secbrowser.app`，运行期数据目录
> `/storage/emulated/0/secbrowser/` 也保持不变，后续如需彻底改名会单独做数据迁移。

> 当前状态：目录、构建配置、产品命名已整理；设置页已按 6 个分类重构；
> 防护注入已迁移到 WebView `document-start`，覆盖 POST/iframe/srcdoc/data:；
> 协议控制已扩展到「网页协议 + 外部应用协议」。
> 已知问题与验证记录见 `docs/KNOWN_ISSUES.md`。

## 仓库

- GitHub（**Private**）：<https://github.com/DingDingDingLing/veil-browser>
- 默认保持私有；只有项目所有者明确同意后才改为公开。

### 仓库边界

Git **只跟踪**源码、资源、文档、Gradle Wrapper、备份脚本和 `test-web/` 安全测试工具。

不进入仓库的内容：

- `dist/` 下的 APK/AAB
- `_local/`、`_backups/`、`build/`、`.gradle/`、`.idea/`
- `local.properties`、`keystore.properties`、`*.jks`、`*.p12`、`SIGNING.txt`
- 日志、`test-web/test-results.log`、`test-web/*.xml`
- SDK/模拟器数据、AndResGuard 旧配置（已移到本地 `_local/`）

## 主要功能

| 模块 | 说明 |
|---|---|
| 浏览器 | WebView + 悬浮顶/底栏、音量键显隐、刘海与键盘适配、无痕模式 |
| 剪贴板 | 读取/写入分别支持「拦截 · 伪装 · 放行」 |
| 摄像头/麦克风 | 三态保护；伪装模式读取 `/storage/emulated/0/secbrowser/camera.*`、`mic.*` |
| 文件上传 | 三态保护；伪装模式返回 `upload.*` |
| 跳转防护 | 拦截/询问/放行三档；协议控制覆盖 http/https/ws/wss 与 ftp/tel/mailto/sms/geo/market/intent |
| 网页注入防护 | `document-start` 注入，覆盖主文档/POST/iframe/srcdoc/data:；剪贴板、历史劫持、XSS、WebRTC、Service Worker、WebSocket、WebTorrent、sendBeacon |
| APK 检测 | 权限、组件、assets/raw 文本、Base64 解码、可选 dexlib2 DEX 分析 |
| 日志 | 最多 500 条本地记录，支持按放行/拦截筛选 |
| 规则管理 | 内置 + 自定义 XSS 规则；自定义 DEX 危险 API 规则；域名白名单 |
| 设置页 | 隐私防护 / 浏览与跳转 / 网页安全 / 协议控制 / APK 安全 / 数据与关于 |
| 自定义协议 | 把 `myproto://...` 按规则映射到 HTTPS 目标，在 WebView 内打开；支持来源站点限制 |
| 安全测试 | `test-web/` 本地恶意网页实验室，覆盖 XSS、SSRF、CORS、srcdoc、POST、CSP、剪贴板、摄像头等 |

## 协议控制

设置页「协议控制」分为两组：

- **网页协议**
  - `HTTP` / `HTTPS`：控制地址栏和网页主文档的导航。
  - `WS` / `WSS`：控制网页内创建 `WebSocket`，不影响主文档加载。
- **外部应用协议**
  - `FTP` / `TEL` / `MAILTO` / `SMS` / `GEO` / `MARKET` / `INTENT`
  - 默认关闭；开启后网页触发时仍会先弹窗确认，避免静默拉起外部应用。
- `file://`、`content://`、`javascript:`、`data:`、`blob://` 始终拦截。
- 域名白名单只跳过网页防护，不再绕过协议开关。
- **自定义协议映射**：在「协议控制 → 自定义协议映射」中定义
  `myproto://chat/room` → `https://service.example.com/chat/room`，
  只允许指定来源站点触发，目标必须是 HTTPS。

详细说明见 `docs/SETTINGS.md` 和 `docs/CUSTOM_PROTOCOLS.md`。

## 界面

| 隐私防护 | 协议控制 / APK 安全 |
|---|---|
| ![隐私防护](docs/screenshots/settings-privacy.png) | ![协议控制](docs/screenshots/settings-protocols.png) |

| 安全测试实验室 |
|---|
| ![安全测试](docs/screenshots/security-lab.png) |

## 安全测试

`test-web/` 是本地恶意网页实验室，启动方式：

```powershell
cd test-web
python server.py
```

Android（模拟器或真机）：

```powershell
adb reverse tcp:8080 tcp:8080
adb reverse tcp:8081 tcp:8081
adb shell am start -a android.intent.action.VIEW -d "http://localhost:8080/?autorun=1" -n com.secbrowser.app/.MainActivity
```

2026-12-09 在当前实现上的验证结果：

- 拦截：innerHTML/SVG/insertAdjacentHTML、eval/Function/setTimeout(string)、
  WebRTC、Service Worker、window.open、history 刷屏、sendBeacon
- 伪装/拦截：摄像头/麦克风、`enumerateDevices`、剪贴板读写（伪装模式）
- 已修复：SSRF/CORS、srcdoc iframe、data: iframe、POST 页面、CSP 头丢失、sendBeacon
- 仍需关注：WebSocket 默认按协议放行（由设置控制，关闭 WS/WSS 或总开关后拦截）、
  剪贴板真实内容验证需设备侧配合

完整测试说明见 `test-web/README.md`。

## 性能与内存

1.2.1 做了 guard 重建缓存、日志异步落盘、下载页去轮询、背景降帧、
WebView 销毁清理和 APK 扫描 BMH 优化。模拟器对比与内存稳定性数据见
`docs/PERFORMANCE.md`。

## 工程结构

```text
VeilBrowser/
├── app/
│   ├── build.gradle                 # 应用模块配置（含可选 release 签名）
│   ├── proguard-rules.pro
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/secbrowser/app/ # 29 个 Java 源文件
│       └── res/                     # 布局、drawable、主题、图标
├── docs/
│   ├── ARCHITECTURE.md              # 架构与关键流程
│   ├── SETTINGS.md                  # 设置页分类与协议语义
│   ├── CUSTOM_PROTOCOLS.md          # 自定义协议映射规则
│   ├── PERFORMANCE.md               # 性能与内存审计记录
│   ├── KNOWN_ISSUES.md              # 已识别的问题与改进路线
│   └── screenshots/                 # 设置页截图
├── test-web/                        # 本地恶意网页安全测试实验室
├── dist/                            # 本地 APK 归档（已忽略，不提交）
├── gradle/wrapper/                  # Gradle Wrapper（jar 已补齐）
├── tools/
│   └── backup.ps1                   # 改代码前的备份脚本（默认写到 ../_backups）
├── build.gradle                     # 根构建脚本
├── settings.gradle
├── gradle.properties
├── keystore.properties.example      # 签名配置模板
├── gradlew / gradlew.bat
├── local.properties                 # 本机 SDK 路径（不提交）
├── CHANGELOG.md                     # 更新记录
└── README.md
```

## 环境要求

- JDK 17（AGP 8.1 要求）
- Android SDK Platform 34 + Build-Tools
- Gradle 8.2（Wrapper 已配置，首次构建需要联网下载/校验发行版）

## 构建

```powershell
# 调试包
.\gradlew.bat assembleDebug

# 发布包（未配置签名时输出未签名 APK）
.\gradlew.bat assembleRelease
```

> 如果本机 `~\.gradle\wrapper\dists` 里的 Gradle 发行版损坏，删除对应版本目录后重新执行即可：
> `Remove-Item -Recurse "$env:USERPROFILE\.gradle\wrapper\dists\gradle-8.2-bin"`

### 本机构建状态（2026-12-09）

- Gradle 8.2（腾讯云镜像） + JDK 17 已验证
- `assembleDebug`：成功
- `assembleRelease`：成功（已用新密钥签名）
- `lintDebug`：通过（0 errors；保留既有 warnings）
- Android SDK：已安装 `platforms;android-34`、`build-tools;33.0.1`、command-line tools

本机曾出现 `.gradle` 缓存与 wrapper jar 被 `00` 填充的损坏，已做如下处理（不影响源码）：

- 损坏的 `~/.gradle/caches` 已整体改名为 `caches_corrupt_20261208`，Gradle 已重新生成缓存；
- 全局 `~/.gradle/gradle.properties` 中失效的代理配置已注释，备份为 `gradle.properties.bak_20261208`；
- 项目通过 `systemProp.http.nonProxyHosts=*` 强制直连，使用 `settings.gradle` 里的阿里云 Maven 镜像。

## 签名

真实密钥库在工程外：`F:\apk\key\veilbrowser.p12`（PKCS#12，2026-12-09 新建）。
旧密钥 `F:\apk\key\key` 保留未删。工程内不保存密钥和密码。

- alias：`veilbrowser`
- 本机凭据：`F:\apk\key\SIGNING.txt` 与项目根目录的 `keystore.properties`（两者都不进仓库）

> 这是新的签名身份，旧版本 APK（旧签名）无法直接覆盖升级，需要先卸载旧版再安装新包。

1. 复制模板：
   ```powershell
   Copy-Item .\keystore.properties.example .\keystore.properties
   ```
2. 填写 `storePassword`、`keyAlias`、`keyPassword`。
3. 或者使用环境变量（适合 CI）：
   ```powershell
   $env:SB_STORE_PASSWORD = "..."
   $env:SB_KEY_ALIAS      = "..."
   $env:SB_KEY_PASSWORD   = "..."
   ```

`keystore.properties`、`*.jks`、`*.keystore`、`*.p12` 都已被 `.gitignore` 排除。没有提供凭据时，`assembleRelease` 仍可执行，但产物是未签名 APK。

## 备份（每次改代码前必须执行）

```powershell
powershell -ExecutionPolicy Bypass -File .\tools\backup.ps1 -Label before-xxx
```

- 默认备份到 `F:\apk\_backups\VeilBrowser_<时间戳>_<标签>.zip`
- 默认排除 `.gradle/`、`build/`、`.idea/`、`dist/`
- 需要同时备份 `dist/` 里的 APK 时加 `-IncludeDist`
- 改名前的历史备份仍以 `SecBrowser_` 开头，例如
  `F:\apk\_backups\SecBrowser_20261208_185948_pre_cleanup.zip`

## 本地预编译产物（未跟踪）

`dist/` 只用于本地归档，已被 `.gitignore` 排除；其中保留了历史 APK（文件名沿用改名前的 `SecBrowser`）：

- `SecBrowser-1.0-release.apk`：2026-10-09 的旧 release 包（旧签名）
- `SecBrowser-1.0-debug-20261130.apk`：2026-11-30 的旧 debug 包
- `SecBrowser-1.0-debug-20261208.apk`：整理后验证编译通过的 debug 包
- `VeilBrowser-1.1-release.apk`：2026-12-09 新签名 release 包（1.1 / code 2）
- `VeilBrowser-1.2-release.apk`：2026-12-09 自定义协议版（1.2 / code 3）
- `VeilBrowser-1.2-debug-20261209.apk`：2026-12-09 自定义协议 debug 包
- `VeilBrowser-1.2.1-release.apk`：2026-12-09 性能/内存优化版（1.2.1 / code 4）

## 版本

- applicationId：`com.secbrowser.app`
- versionName：`1.2.1`
- versionCode：`4`
- minSdk 21 / targetSdk 34 / compileSdk 34
