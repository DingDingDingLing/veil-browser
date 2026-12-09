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

Git **只跟踪**：

- `app/` 源码与资源
- `build.gradle`、`settings.gradle`、`gradle.properties`、Gradle Wrapper
- `docs/`、`README.md`、`CHANGELOG.md`、`CONTRIBUTORS.md`
- `keystore.properties.example`（签名模板，不含真实密码）

不进入仓库：APK/AAB、`dist/`、`_local/`、`_backups/`、`build/`、`.gradle/`、`.idea/`、`local.properties`、真实 keystore/密码、日志、截图、内部测试页、SDK/模拟器数据。

## Contributors

- **DingDingDingLing** — 项目所有者
- **Cline** — AI coding assistant（实现、重构、安全测试与文档）

详见 `CONTRIBUTORS.md`。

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

## 安全验证摘要（2026-12-09）

内部测试页与自动化脚本不随仓库发布。已验证：

- 拦截：innerHTML/SVG/insertAdjacentHTML、eval/Function/setTimeout(string)、WebRTC、Service Worker、window.open、history 刷屏、sendBeacon；
- 伪装/拦截：摄像头/麦克风、`enumerateDevices`、剪贴板读写；
- 修复：SSRF/CORS、srcdoc iframe、data: iframe、POST 页面、CSP 头丢失、sendBeacon；
- 剩余风险见 `docs/KNOWN_ISSUES.md`，性能/内存数据见 `docs/PERFORMANCE.md`。

## 性能与内存

1.2.1 做了 guard 重建缓存、日志异步落盘、下载页去轮询、背景降帧、
WebView 销毁清理和 APK 扫描 BMH 优化。模拟器对比与内存稳定性数据见
`docs/PERFORMANCE.md`。

## 工程结构

```text
VeilBrowser/
├── app/
│   ├── build.gradle                 # 应用模块配置（可选 release 签名）
│   ├── proguard-rules.pro
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/secbrowser/app/ # Java 源码
│       └── res/                     # 布局、drawable、主题、图标
├── docs/
│   ├── ARCHITECTURE.md              # 架构与关键流程
│   ├── SETTINGS.md                  # 设置页分类与协议语义
│   ├── CUSTOM_PROTOCOLS.md          # 自定义协议映射规则
│   ├── PERFORMANCE.md               # 性能与内存审计记录
│   ├── KNOWN_ISSUES.md              # 已识别的问题与改进路线
│   └── BUILD.md                     # 环境配置与打包教程
├── gradle/wrapper/                  # Gradle Wrapper
├── build.gradle                     # 根构建脚本
├── settings.gradle
├── gradle.properties
├── keystore.properties.example      # 签名配置模板（不含真实密码）
├── gradlew / gradlew.bat
├── .gitignore / .gitattributes
├── CHANGELOG.md                     # 更新记录
├── CONTRIBUTORS.md                  # 贡献者
└── README.md
```

## 环境与打包

完整教程见 **`docs/BUILD.md`**。

- JDK 17（AGP 8.1 要求）
- Android SDK Platform 34
- Android SDK Build-Tools 33.0.1
- SDK 路径通过 `local.properties` 或 `ANDROID_HOME` 配置
- Gradle 8.2 Wrapper（仓库已包含）

```powershell
# 调试包
.\gradlew.bat assembleDebug

# 发布包
.\gradlew.bat assembleRelease
```

发布签名是可选的：

- 复制 `keystore.properties.example` 为 `keystore.properties`，填写密码和 alias；
- 或使用 `SB_STORE_PASSWORD` / `SB_KEY_ALIAS` / `SB_KEY_PASSWORD` 环境变量；
- 不提供凭据时仍可构建未签名 release APK；
- keystore 和 `keystore.properties` 不要提交到仓库。

仓库不包含任何预编译 APK，请自行构建；`dist/` 只用于本地归档。

## 版本

- applicationId：`com.secbrowser.app`
- versionName：`1.2.1`
- versionCode：`4`
- minSdk 21 / targetSdk 34 / compileSdk 34
