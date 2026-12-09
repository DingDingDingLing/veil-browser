# VeilBrowser（隐幕浏览器）

VeilBrowser 是一个基于 Android WebView 的隐私优先浏览器，重点做四件事：

- **网页行为防护**：剪贴板、摄像头、麦克风、文件上传、跳转、返回键劫持、XSS、PCDN 盗用。
- **APK 下载与检测**：只允许下载 APK 到应用私有目录，下载完成后做权限、组件、资源、DEX 静态检测。
- **隐私保护**：无痕浏览、禁止截屏、进入应用静音、可选伪装素材。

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