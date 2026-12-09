# 更新记录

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

### 其他

- 日志补充「外部协议 / XSS / PCDN」类型。
- 修复 lint 发现的 7 个 API/Manifest 错误；`lintDebug` 通过。
- 伪装摄像头默认画面与设备标签去掉旧品牌名。
