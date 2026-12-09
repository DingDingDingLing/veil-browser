# 更新记录

## 2026-12-09 — 1.0 对外发布

- 按项目所有者要求，对外版本统一重置为 `1.0 (1)`，并创建 `v1.0` 发布标签。
- Release 提供：
  - `VeilBrowser-1.0-release.apk`（签名）
  - `VeilBrowser-1.0-source.zip`（仅源码/构建配置/文档）
- 下面 1.1 / 1.2 / 1.2.1 的记录保留为内部迭代历史。

## 2026-12-09

### 命名与仓库

- 产品名从 `SecBrowser` 调整为 `VeilBrowser`（中文显示名「隐幕浏览器」）。
- 创建私有 GitHub 仓库 `DingDingDingLing/veil-browser`。
- `applicationId` 与运行期数据目录暂时保留，避免已安装用户无法升级。

### 设置页

- 重新分为 6 组：隐私防护 / 浏览与跳转 / 网页安全 / 协议控制 / APK 安全 / 数据与关于。
- 新增左上角返回按钮。
- 重建页面时保留滚动位置。
- 域名白名单、下载管理、关于页增加直接入口。

### 协议控制

- 网页协议：HTTP / HTTPS / WS / WSS。
- 外部应用协议：FTP / TEL / MAILTO / SMS / GEO / MARKET / INTENT。
- 外部协议默认关闭，开启后仍需二次确认。
- 协议判断移动到白名单之前，白名单不再绕过协议开关。
- `file://`、`content://`、`javascript:`、`data:`、`blob://`、`about:` 始终拦截。
- 修复「禁用 WebSocket」总开关未生效的问题。

### 安全加固（实测驱动）

- 防护注入从「HTML 重写」迁移到 `WebViewCompat.addDocumentStartJavaScript()`。
- 移除 `shouldInterceptRequest` 的二次抓取和 `Access-Control-Allow-Origin: *`，
  修复 SSRF/CORS 绕过，并保留站点原始 CSP/响应头。
- POST 页面、`srcdoc` iframe、`data:` iframe 现在也会注入防护。
- 修复 sendBeacon 被自身 `Object.defineProperty` 保护层反向挡住的问题。
- 新增内部恶意网页测试页（未随仓库发布），覆盖 XSS、SSRF、CORS、CSP、POST、srcdoc、
  剪贴板、摄像头/麦克风、WebRTC、Service Worker、WebSocket、sendBeacon、跳转等。
- 复测：XSS、WebRTC、Service Worker、window.open、history、sendBeacon、
  SSRF、POST、srcdoc、data:、CSP 页面均按预期拦截或注入。

### 其他

- 日志补充「外部协议 / XSS / PCDN」类型。
- 修复 lint 发现的 7 个 API/Manifest 错误；`lintDebug` 通过。
- 伪装摄像头默认画面与设备标签去掉旧品牌名。
- 生成新的 PKCS#12 签名密钥（alias `veilbrowser`），密钥只保存在本机。
- 新签名与旧包不兼容，需要卸载旧版后安装。

### 自定义协议（1.2）

- 新增「自定义协议映射」：把 `myproto://...` 翻译为 HTTPS 目标并在 WebView 内打开。
- 支持来源站点白名单、`*.example.com` 通配、启用/停用、添加/编辑/删除。
- 支持 `{host}`、`{path}`、`{query}`、`{queryRaw}`、`{fragment}`、`{url}` 占位符。
- 目标强制 HTTPS；系统协议禁止自定义；来源不匹配/规则禁用时拦截，不回落到外部应用。
- 实测：`myproto://chat/room?x=1` → `https://example.com/chat/room?x=1`；
  来源改为 `example.com` 后从 `localhost` 触发被拒绝。
- 版本号提升到 `1.2 (3)`。

### 性能与内存（1.2.1）

- 防护脚本增加轻量签名，只有设置/素材/规则变化时才重建，避免每次 onResume
  重复构造包含 Base64 伪装素材的巨大脚本。
- 行为日志改为内存缓存 + 后台单线程序列化/落盘，页面加载和点击不再同步读写
  500 条 JSON。
- 下载页移除 500ms 轮询，改为 Listener 刷新；Adapter 缓存列表，避免每行复制。
- 液态背景从 25fps 降到 20fps，降低持续绘制功耗。
- 设置页首次 `onResume` 不再重复整页重建。
- WebView 销毁时移除 JS 接口、Client、document-start handler 和 Handler 回调；
  不再在销毁时同步 `clearCache(true)`，减少退出卡顿。
- APK 关键词扫描从 O(n×m) 朴素比较改为 Boyer-Moore-Horspool。
- 仓库边界：dist/APK、本地日志、备份、旧 AndResGuard 配置、签名材料等不再进入 Git。
- 版本号提升到 `1.2.1 (4)`。
