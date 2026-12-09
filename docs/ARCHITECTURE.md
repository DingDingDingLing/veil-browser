# 架构说明

## 1. 总体结构

单模块 Android 应用，包名 `com.secbrowser.app`，纯 Java 实现，没有引入 MVVM/Room/协程等额外框架。

```text
MainActivity (WebView 浏览器)
 ├── JsGuard            注入到网页的 JS 防护层
 ├── FakeMediaManager   摄像头/麦克风/上传伪装素材
 ├── ClipboardFakeManager  剪贴板伪装文本池
 ├── Prefs              SharedPreferences 设置中心
 ├── BlockLog           本地行为日志（最多 500 条）
 ├── DownloadManager    单例下载 + 扫描调度
 │    ├── DownloadStore    下载记录持久化（SharedPreferences JSON）
 │    ├── ApkScanner       清单/权限/资源/文本/Base64 检测
 │    └── DexScanner       可选 dexlib2 DEX 分析
 ├── SettingsActivity   动态构建设置页
 ├── XssRuleManager     XSS 内置 + 自定义规则
 ├── WhitelistActivity  域名白名单
 └── GlobalApplication  崩溃捕获 + 熄屏清理
```

## 2. 页面加载与防护注入

### 2.1 document-start 注入

`WebViewCompat.addDocumentStartJavaScript(webView, buildGuardScript(), {"*"})`：

- 在页面任何脚本执行前注入，主文档和子 frame 都生效；
- 对 POST 文档、`srcdoc`、`data:` iframe 同样生效；
- 不再通过 `shouldInterceptRequest` 重写 HTML，因此保留站点原始响应头和 CSP；
- 不会把 WebView 变成 SSRF 代理，也不会重复下载页面；
- 如果当前 WebView 不支持 document-start，则回退到 `onPageFinished()` 的 `evaluateJavascript()`。

`shouldInterceptRequest()` 现在直接返回 `null`。

### 2.2 设置变更与兜底

- `onResume()` 会重新安装 document-start 脚本，并对当前页面执行一次 `injectGuard()`；
- 脚本内部仍用 `window.__sbGuard` 防止重复初始化；
- 白名单站点不注入防护。

### 2.3 协议控制

`shouldOverrideUrlLoading()` → `handleNavigation()` → `resolveProtocol()`：

| 动作 | 说明 |
|---|---|
| `PROTO_BLOCK` | 直接拦截并写入日志 |
| `PROTO_WEB` | 交给 WebView 加载（http/https） |
| `PROTO_EXTERNAL` | 弹窗确认后交给外部应用 |

- HTTP/HTTPS 控制主文档导航；WS/WSS 只控制网页内 WebSocket。
- FTP/TEL/MAILTO/SMS/GEO/MARKET/INTENT 默认关闭，开启后仍需用户确认。
- `file://`、`content://`、`javascript:`、`data:`、`blob://`、`about:` 始终拦截。
- 协议判断在白名单之前，域名白名单不会绕过协议开关。

### 2.4 自定义协议

`MainActivity.handleCustomProtocol()` → `CustomProtocolManager.resolve()`：

- 规则：`scheme + 允许来源站点 + HTTPS 目标模板`；
- 命中且来源匹配时，在当前 WebView 内 `loadUrl(target)`；
- 规则禁用、来源不匹配、目标非 HTTPS 时拦截，不回落外部应用；
- 支持 `{host}` / `{path}` / `{query}` / `{queryRaw}` / `{fragment}` / `{url}`；
- 详细规则见 `docs/CUSTOM_PROTOCOLS.md`。

详见 `docs/SETTINGS.md`。

### 2.5 JsGuard 的层次

`JsGuard.SCRIPT` 按层组织：

1. `navigator.clipboard` 代理
2. `Clipboard.prototype`
3. `document.execCommand`
4. `dispatchEvent`
5. `ClipboardEvent`
6. `window.clipboardData`
7. copy/cut/paste 事件隔离
8. `addEventListener` 拦截
9. `oncopy/oncut/onpaste`
10. `Object.defineProperty` 保护
11. `contentEditable`
12. `queryCommandSupported/Enabled`
13. `window.open`
14. 摄像头/麦克风（`MEDIA_PART1`）
15. `history.pushState/replaceState` 返回劫持
16. XSS 规则（innerHTML/insertAdjacentHTML/document.write/eval/Function/setTimeout）
17. PCDN（WebRTC / Service Worker / WebSocket / magnet / sendBeacon）

页面通过 `window.SecBrowserBridge.onBlocked(type, detail)` 回传日志；跨域 iframe 用 `postMessage` 转给顶层。

## 3. 摄像头/麦克风/上传伪装

素材目录固定为 `/storage/emulated/0/secbrowser/`：

- `camera.jpg|png|webp|gif|bmp|mp4|webm|mkv|3gp|mov`
- `mic.mp3|m4a|aac|wav|ogg|opus|flac|mp4`
- `upload.*`
- `js_clipboard.txt`：剪贴板伪装文本池，一行一条

`FakeMediaManager` 负责查找、读文件、转 Base64；`JsGuard` 在页面里用 Canvas/`captureStream`、WebAudio 构造假的 `MediaStream`。当前做法会把完整 Base64 拼进 JS，大文件有内存风险（见已知问题）。

## 4. 下载与检测流程

```text
网页触发 DownloadListener
  → 只接受 .apk
  → DownloadManager.start()
  → 下载到 files/apk_sandbox/<uuid>_<name>
  → HttpURLConnection + Range 续传
  → 下载完成
  → ApkScanner.scan()
      ├── PackageManager 解析清单/权限/组件
      ├── 扫描 resources.arsc、res/values、assets、res/raw
      ├── 文本关键词 + Base64 解码检测
      └── 可选 DexScanner（dexlib2）
  → DownloadItem 持久化
  → DownloadActivity 展示结果
  → FileProvider + ACTION_INSTALL_PACKAGE 安装
```

评分规则：`score >= 60` 高危，`>= 30` 可疑，其余安全。

## 5. 数据存储

| 数据 | 位置 | 说明 |
|---|---|---|
| 设置/白名单/规则开关 | `SharedPreferences: sec_browser_prefs` | `Prefs` |
| 下载记录 | `SharedPreferences: sec_browser_downloads` | JSON 数组 |
| 行为日志 | `SharedPreferences: block_logs` | 最多 500 条 |
| XSS 自定义规则 | `SharedPreferences: xss_rules` | JSON |
| 下载的 APK | `files/apk_sandbox/` | 应用私有目录 |
| 伪装素材 | `/storage/emulated/0/secbrowser/` | 外部存储 |
| 崩溃日志 | `getExternalCacheDir()/crash` | 外部缓存 |

## 6. 线程模型

- 下载：每条任务一个 `Thread`，进度通过主线程 Handler 回调。
- 扫描：直接运行在下载线程中，没有独立取消机制。
- UI 刷新：`DownloadManager.notifyChanged()` 主线程回调 + `DownloadActivity` 500ms 轮询。
- 日志/配置：SharedPreferences，主线程读写。

并发与性能问题详见 `docs/KNOWN_ISSUES.md`。

## 7. 关键文件索引

| 文件 | 职责 |
|---|---|
| `MainActivity.java` | WebView 配置、导航拦截、注入、下载入口 |
| `JsGuard.java` | 全部网页侧防护脚本 |
| `Prefs.java` | 设置项与白名单 |
| `FakeMediaManager.java` | 伪装素材读取与上传 URI |
| `DownloadManager.java` | 下载、续传、扫描调度 |
| `ApkScanner.java` | APK 静态检测 |
| `DexScanner.java` | DEX 深度检测 |
| `SettingsActivity.java` | 设置页（6 个分类、协议开关、关于页） |
| `CustomProtocolManager.java` | 自定义协议解析、来源匹配、占位符替换 |
| `CustomProtocolActivity.java` | 自定义协议规则管理 |
| `GlobalApplication.java` | 崩溃捕获、熄屏清理 |

## 8. 设置页结构

设置页按「隐私防护 / 浏览与跳转 / 网页安全 / 协议控制 / APK 安全 / 数据与关于」六组展示，协议语义与扩展方式见 `docs/SETTINGS.md`。

## 9. 内部安全测试（不随仓库发布）

维护者本地使用独立的测试页和 Python 服务，覆盖：

- XSS、clipboard、camera/mic、WebRTC、Service Worker、WebSocket、beacon
- 跳转、history、外部协议、自定义协议
- SSRF/CORS、srcdoc/data: iframe、POST、CSP

测试工具、结果日志和截图只保留在本地 `_local/`，不进入仓库。仓库只保留
安全结论和性能数据（`docs/PERFORMANCE.md`、`docs/KNOWN_ISSUES.md`）。
