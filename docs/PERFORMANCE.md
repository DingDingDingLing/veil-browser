# 性能与内存审计

## 1. 本次改动

| 热点 | 处理 |
|---|---|
| `onResume` 重复构造防护脚本 | 增加轻量 guard signature；只有设置、XSS 规则、伪装素材/剪贴板文件变化时才重建 |
| 页面加载同步写日志 | `BlockLog` 内存缓存，JSON 序列化/落盘放到后台单线程 |
| 下载页 500ms 轮询 | 移除轮询，仅使用 `DownloadManager.Listener`；Adapter 缓存列表 |
| 液态背景持续绘制 | 25fps → 20fps |
| 设置页首次打开 | onCreate 已构建，首次 onResume 不再整页重建 |
| WebView 销毁 | 移除 JS 接口/Client/document-start handler，清理 Handler 回调；移除销毁时同步 `clearCache(true)` |
| APK 关键词扫描 | 朴素 O(n×m) → Boyer-Moore-Horspool |
| 下载列表 | 不再每行复制 `DownloadManager` 列表 |

## 2. 模拟器对比

环境：Android 14 x86_64 AVD，无窗口、SwiftShader 软件 GPU。

同一测试页、相同 12 次滑动：

| 版本 | 95th percentile | 99th percentile |
|---|---|---|
| 1.2（优化前） | 250ms | 300ms |
| 1.2.1（优化后） | 200ms | 250ms |

> 无窗口 SwiftShader 的 GPU 延迟本身会拖慢所有帧，绝对数值不代表真机；
> 这里只用于同环境相对比较。

## 3. 内存稳定性

同一页面反复打开/关闭设置页 8 次，记录 `TOTAL PSS`：

```text
start        100055 KB
cycle 1      111236 KB
cycle 2      115771 KB
cycle 3      119995 KB
cycle 4      120179 KB
cycle 5      120110 KB
cycle 6      120148 KB
cycle 7      120218 KB
cycle 8      120241 KB
after trim   115245 KB
```

PSS 在第 4 次后基本稳定，没有持续线性增长；`RUNNING_CRITICAL` trim 后回落到
约 115MB。主要占用来自 WebView 渲染与页面缓存，不是 Activity/Listener 泄漏。

## 4. 复现命令

```powershell
adb install -r app-debug.apk
adb reverse tcp:8080 tcp:8080
adb shell am force-stop com.secbrowser.app
adb shell am start -W -a android.intent.action.VIEW `
  -d "http://localhost:8080/" -n com.secbrowser.app/.MainActivity

adb shell dumpsys gfxinfo com.secbrowser.app reset
# 滑动若干次
adb shell dumpsys gfxinfo com.secbrowser.app
adb shell dumpsys meminfo com.secbrowser.app
```

## 5. 仍需关注

- 伪装视频/音频仍以 Base64 内联进 page guard；大文件会带来明显内存峰值。
  长期方案是 `WebViewAssetLoader` 或本地内容服务提供 URL，而不是 Base64。
- 扫描 APK 仍使用下载线程；超大 APK 的 DEX 扫描可能抢占 CPU。
- 真实设备上的帧率/内存与 WebView 版本、GPU、系统负载有关，建议在目标真机上复测。
