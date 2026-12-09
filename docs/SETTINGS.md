# 设置页与协议控制

## 1. 设置页分类

`SettingsActivity` 采用动态构建，当前分为 6 组：

| 分组 | 内容 |
|---|---|
| 隐私防护 | 剪贴板严格模式、剪贴板读/写模式、伪装内容文件、摄像头/麦克风/文件上传防护、权限请求拦截、伪装素材目录、禁止截屏、进入应用静音 |
| 浏览与跳转 | 强制跳转拦截、返回键劫持防护、域名白名单、搜索引擎 |
| 网页安全 | XSS 注入防护、XSS 规则、WebRTC、Service Worker、WebSocket、WebTorrent、sendBeacon |
| 协议控制 | 网页协议（HTTP/HTTPS/WS/WSS）、外部应用协议（FTP/TEL/MAILTO/SMS/GEO/MARKET/INTENT）、自定义协议映射 |
| APK 安全 | DEX 深度检测、自定义 DEX 规则、下载管理 |
| 数据与关于 | 清除缓存、清除浏览数据、恢复出厂设置、关于 VeilBrowser |

界面行为：

- 左上角新增返回按钮；
- 修改设置后重建页面时保留滚动位置；
- 域名白名单可以直接从设置页进入；
- 「关于」显示版本、包名和项目定位。

## 2. 协议控制语义

`MainActivity.resolveProtocol(url)` 返回三种动作：

| 返回值 | 含义 |
|---|---|
| `PROTO_BLOCK` | 直接拦截并写入日志 |
| `PROTO_WEB` | 交给 WebView 加载 |
| `PROTO_EXTERNAL` | 弹出确认后交给外部应用 |

### 2.1 网页协议

| 协议 | 设置键 | 默认 | 行为 |
|---|---|---|---|
| HTTP | `proto_http` | 开 | 允许主文档导航 |
| HTTPS | `proto_https` | 开 | 允许主文档导航 |
| WS | `proto_ws` | 开 | 控制网页内 `WebSocket`，不用于主文档导航 |
| WSS | `proto_wss` | 开 | 控制网页内加密 `WebSocket` |

### 2.2 外部应用协议

| 协议 | 设置键 | 默认 | 打开方式 |
|---|---|---|---|
| FTP | `proto_ftp` | 关 | `ACTION_VIEW` |
| TEL | `proto_tel` | 关 | `ACTION_DIAL`（只打开拨号盘，不直接拨号） |
| MAILTO | `proto_mailto` | 关 | `ACTION_VIEW` |
| SMS / SMSTO | `proto_sms` | 关 | `ACTION_VIEW` |
| GEO | `proto_geo` | 关 | `ACTION_VIEW` |
| MARKET | `proto_market` | 关 | `ACTION_VIEW` |
| INTENT | `proto_intent` | 关 | `Intent.parseUri` 后启动 |

外部协议即使开启，也会先弹出「打开外部应用？」确认框；用户取消会写入「外部协议」日志。

### 2.3 始终拦截

以下协议不提供开关，统一拦截：

- `file://`
- `content://`
- `javascript:`
- `data:`
- `blob:`
- `about:`
- 其他未知协议

### 2.4 白名单顺序

`handleNavigation()` 现在先做协议判断，再判断域名白名单。白名单只跳过网页防护（注入、跳转拦截、日志等），不会绕过协议开关。

### 2.5 自定义协议映射

「设置 → 协议控制 → 自定义协议映射 → 协议映射规则」：

- 把自定义协议（如 `myproto://chat/room`）翻译成 HTTPS 目标，
  在 WebView 内打开；
- 规则包含：名称、协议、允许来源站点、目标 HTTPS 模板；
- 来源支持 `example.com` / `*.example.com`；不匹配或规则禁用时拦截；
- 目标必须先 `https://`，禁止使用系统协议名；
- 支持 `{host}`、`{path}`、`{query}`、`{queryRaw}`、`{fragment}`、`{url}`。

完整说明见 `docs/CUSTOM_PROTOCOLS.md`。

## 3. 新增协议的方法

如果需要继续扩展：

1. 在 `Prefs.java` 增加 `PROTO_XXX` 常量；
2. 在 `MainActivity.resolveProtocol()` 增加前缀判断和默认值；
3. 在 `SettingsActivity.buildAll()` 的「外部应用协议」组增加 `addProtoSwitch(...)`；
4. 如需特殊打开方式，在 `openExternalProtocol()` 中增加分支；
5. 更新本文档和 `docs/KNOWN_ISSUES.md`。

## 4. 相关代码

| 文件 | 职责 |
|---|---|
| `Prefs.java` | 协议开关持久化 |
| `MainActivity.resolveProtocol()` | 协议判定 |
| `MainActivity.showExternalProtocolDialog()` | 外部协议确认 |
| `MainActivity.openExternalProtocol()` | 启动外部应用 |
| `SettingsActivity.addProtoSwitch()` | 协议开关行 |
| `BlockLog.formatType()` | 「外部协议 / XSS / PCDN」日志类型 |
