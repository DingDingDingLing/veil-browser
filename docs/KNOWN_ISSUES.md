# 已知问题与改进路线

> 本清单记录接手评审时发现的问题与后续迭代状态；已完成项在下方「已修复」中标注。
> 未完成项按优先级排列，供后续迭代使用。

## 已修复（2026-12-09）

- 白名单绕过协议检查：协议判断已提前到白名单之前。
- 外部协议全拦：新增 FTP/TEL/MAILTO/SMS/GEO/MARKET/INTENT 开关，开启后仍需二次确认。
- 日志类型缺失：补充 `external`、`xss`、`pcdn` 映射。
- 设置页重新分类：隐私防护 / 浏览与跳转 / 网页安全 / 协议控制 / APK 安全 / 数据与关于。
- 设置页新增返回按钮，重建时保留滚动位置；新增「关于 VeilBrowser」。
- HTML 重写导致的 SSRF/CORS、CSP 丢失、POST/srcdoc/data: 注入缺失：
  已迁移到 `WebViewCompat.addDocumentStartJavaScript()`，`shouldInterceptRequest()` 返回 null。
- sendBeacon 之前被自身的 `Object.defineProperty` 保护层挡住，已改为直接赋值并验证拦截。
- 新增 `test-web/` 本地恶意网页实验室，完成首轮实测。

## P0：安全 / 数据完整性 / 稳定性

### 1. ~~HTML 早期注入可被用作内网读取（SSRF）~~
- 已修复：`shouldInterceptRequest()` 直接返回 null，HTML 重写代码已移除；
  注入改为 `WebViewCompat.addDocumentStartJavaScript()`。
- 实测：SSRF/CORS 测试从 `BYPASS` 变为 `BLOCKED`；CSP 头不再被剥离。

### 2. 剪贴板内容明文落盘
- 位置：`JsGuard`（约 400 行）、`BlockLog.save()`
- 问题：`navigator.clipboard.writeText` 的完整内容被写进日志，并持久化到 SharedPreferences；`allowBackup=true` 时还可能被系统备份。
- 建议：日志只记录类型/长度；`allowBackup=false` 或配置 backup rules；提供日志脱敏开关。

### 3. 熄屏杀进程与下载冲突
- 位置：`GlobalApplication.setupScreenOffReceiver()`（约 61–105 行）
- 问题：锁屏直接 `finishAndRemoveTask()` + `killProcess()`，后台下载/扫描立即中断。
- 建议：下载改用前台服务（通知）或 WorkManager；熄屏清理改为可配置。

### 4. 伪装媒体全量 Base64 注入
- 位置：`FakeMediaManager.cameraBase64()/micBase64()`、`MainActivity.injectIntoHtml()`
- 问题：图片最大 6MB、音频 10MB、视频 20MB，转 Base64 后可达 8–27MB 的 JS 字符串，每次加载页面都注入，容易 ANR/OOM。
- 建议：改用 `WebViewAssetLoader` / 本地 ContentProvider 提供文件 URL，不要内联 Base64。

### 5. 下载 APK 不强制 HTTPS、不校验签名
- 位置：`DownloadManager.downloadLoop()`、`ApkScanner`
- 问题：允许 http 下载 APK；扫描器只做启发式检测，没有 v1/v2/v3 签名、debuggable、证书、exported 组件检查。
- 建议：APK 下载强制 HTTPS 或明确警告；安装前校验签名并展示证书信息；扫描结果增加签名风险项。

### 6. APK 扫描性能风险
- 位置：`ApkScanner.contains()`（约 392–403 行）、`scanZip()`；`DexScanner.scanOneDex()`
- 问题：朴素 O(n×m) 字节比较 × 20+ 关键词 × 每个最大 5MB 条目；DEX 每个文件写临时文件并全量加载，无取消、无全局上限。
- 建议：使用 KMP/Boyer-Moore 或 `String.indexOf`；限制总扫描字节数；增加取消、进度、超时；扫描放到独立线程池。

### 7. 下载列表并发安全
- 位置：`DownloadManager`（`mItems`、`persist()`）
- 问题：`ArrayList` 同时被 UI 线程和下载线程访问，`persist()` 未同步，可能 `ConcurrentModificationException` 或记录错乱。
- 建议：列表操作与持久化统一加锁；长期改用 Room。

### 8. 清除数据不彻底
- 位置：`Prefs.clearAllSettings()`、`IncognitoManager.clearUserData()`、`clearEverything()`
- 问题：不清 `sec_browser_downloads`、`xss_rules`、`block_logs`；删除沙箱文件后 DownloadItem 仍保留，点击安装会失败。
- 建议：增加统一的 `DataResetManager`，覆盖全部 SharedPreferences 和下载目录。

### 9. 旋转屏幕丢登录态
- 位置：`MainActivity.onDestroy()`（清 Cookie/WebView）、未保存 WebView 状态
- 问题：转屏/分屏重建后 Cookie 被清、页面回首页。
- 建议：保存/恢复 WebView 状态；Cookie 只在用户主动退出无痕会话时清理；必要时配置 `configChanges`。

## P1：兼容性 / 体验 / 隐私

1. ~~**白名单绕过协议检查**~~：已修复；`handleNavigation()` 现在先判断协议，再判断白名单。
2. **`target="_blank"` 失效**：`onCreateWindow()` 返回 false，`setSupportMultipleWindows(false)`。
3. **JS 对话框全部取消**：`alert/confirm/prompt` 直接 `cancel()`，影响登录、删除、支付确认。
4. ~~**外部协议全拦**~~：已修复；`tel:`、`mailto:`、`intent:` 等改为按协议开关，默认关闭并二次确认。
5. **强制静音不恢复**：`MainActivity.muteSoundIfNeeded()` 把设备媒体/系统音量设为 0，退出后不恢复。
6. **打开素材文件夹失败**：`FakeMediaManager.openFolder()` / `ClipboardFakeManager.openFolder()` 使用 `file://`，Android 7+ 触发 `FileUriExposedException`。
7. **上传伪装授权**：`onShowFileChooser` 返回 `content://` 时，WebView 渲染进程可能没有读权限。
8. **无痕与日志冲突**：`IncognitoManager` 强制无缓存/禁用 DOM Storage，但页面 URL 会写入「浏览记录」；DOM Storage 会让不少站点失效。
9. **JsGuard 兼容性过大**：禁用所有 copy/paste 监听、全局改写 `Object.defineProperty`、`Function` 构造，可能破坏在线文档/编辑器。
10. ~~**XSS 注入受 CSP 限制**~~：已改用 document-start 注入；实测严格 CSP 页面中外链脚本运行时 `__sbGuard=true`，内联脚本由站点 CSP 正常拦截。
11. **伪装可被识别**：`enumerateDevices()` 仍返回固定假设备名、`window.__sbGuard` 可探测，且 canvas/API 改写痕迹可被检测。
12. **放行模式仍返回假设备**：`enumerateDevices` 不区分放行；真实 `getUserMedia` 失败时静默回落伪装。
13. **基础浏览器能力缺失**：没有前进/后退/刷新/主页、标签页、书签、页内查找、非 APK 下载。
14. ~~**日志类型缺失**~~：已修复；`BlockLog.formatType()` 已映射 `external`、`xss`、`pcdn`。
15. **下载页轮询开销**：`DownloadActivity` 500ms 轮询 + Listener 双重刷新，`getItems()` 每行复制列表。
16. **死代码**：`ApkScanActivity` 已注册但未使用；`ScrollWebView.OnScrollListener` 未使用。
17. **Manifest 权限风险**：`MANAGE_EXTERNAL_STORAGE`、`REQUEST_INSTALL_PACKAGES`、`usesCleartextTraffic=true` 对上架不友好。
18. **Release 配置不完整**：本次已补签名骨架；仍需确认版本号策略、R8 规则（开启混淆时 `JsBridge` 需 keep）。

## 建议的迭代顺序

1. 隐私与安全：日志脱敏 → allowBackup → 清理逻辑 → 移除 ACAO `*` → HTTPS/签名校验。
2. 下载与扫描：前台服务/WorkManager → Room → 扫描性能与取消机制。
3. 兼容性：新窗口、JS 对话框、外部协议、白名单协议检查。
4. 体验：基础浏览器按钮、标签页/书签、非 APK 下载、素材目录 SAF。
5. 产品化：伪装可探测性策略、扫描结果措辞、国际化与无障碍。

每次改动前执行：

```powershell
powershell -ExecutionPolicy Bypass -File .\tools\backup.ps1 -Label before-xxx
```
