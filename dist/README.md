# 预编译产物

这里存放整理前已有的 APK，便于安装对比和回滚。`dist/` 已加入 `.gitignore`，不参与源码提交。

> 文件名沿用改名前的 `SecBrowser`；产品名现在是 **VeilBrowser（隐幕浏览器）**。

| 文件 | 来源 | 说明 |
|---|---|---|
| `SecBrowser-1.0-release.apk` | 原 `app/release/app-release.apk` | 2026-10-09 构建，已外部签名（`META-INF/CERT.RSA`） |
| `SecBrowser-1.0-debug-20261130.apk` | 原 `app/build/outputs/apk/debug/app-debug.apk` | 2026-11-30 构建，debug 签名 |
| `SecBrowser-1.0-debug-20261208.apk` | 2026-12-08 重新构建 | 整理后验证编译通过，debug 签名 |
| `VeilBrowser-1.0-debug-20261209.apk` | 2026-12-09 重新构建 | 设置页重构 + 协议扩展，debug 签名 |
| `VeilBrowser-1.1-debug-20261209.apk` | 2026-12-09 调试包 | document-start + 安全修复，debug 签名 |
| `VeilBrowser-1.1-release.apk` | 2026-12-09 正式包 | versionCode 2 / versionName 1.1，新密钥签名 |
| `VeilBrowser-1.2-debug-20261209.apk` | 2026-12-09 调试包 | 自定义协议映射，debug 签名 |
| `VeilBrowser-1.2-release.apk` | 2026-12-09 正式包 | versionCode 3 / versionName 1.2，新密钥签名 |

重新构建后，新产物默认位于 `app/build/outputs/apk/`。release 在未提供签名凭据时输出未签名 APK。
