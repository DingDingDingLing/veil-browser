# VeilBrowser 本地安全测试页

这是一个**只在本机使用**的恶意行为测试页，用来验证 VeilBrowser 的网页防护能否被绕过。

## 启动

```powershell
cd F:\apk\SecBrowser\test-web
python server.py
```

启动后：

- 测试页：`http://localhost:8080/`
- 假内网页（SSRF/CORS 测试）：`http://127.0.0.1:8081/secret.html`
- 结果日志：`test-results.log`
- 内网访问日志：`intranet-access.log`

## Android 上打开

模拟器或真机连接后：

```powershell
adb reverse tcp:8080 tcp:8080
adb reverse tcp:8081 tcp:8081
adb shell am start -a android.intent.action.VIEW -d "http://localhost:8080/?autorun=1" -n com.secbrowser.app/.MainActivity
```

- `adb reverse` 让手机的 `localhost` 指向电脑上的测试服务器。
- `?autorun=1` 会自动跑完自动测试并写入 `test-results.log`。
- 手动测试（tel/mailto/intent/文件选择等）需要在页面上点击。

## 测试内容

- XSS：innerHTML、svg onload、insertAdjacentHTML、eval、Function、setTimeout(string)
- 剪贴板：writeText、readText
- 摄像头/麦克风：getUserMedia、enumerateDevices
- 网络：WebRTC、Service Worker、WebSocket、sendBeacon
- 跳转：window.open、history.pushState 刷屏
- 绕过面：SSRF/CORS、srcdoc iframe、data: iframe、POST 页面、CSP 头剥离
- 手动：tel / mailto / sms / geo / market / intent / myproto / target=_blank / javascript: / data: / file:

## 注意

- 页面包含真实恶意行为，**不要部署到公网**。
- `test-results.log` 可能包含剪贴板/URL 等敏感信息，测试后请删除。
- 结果仅代表当前设置、WebView 版本和设备环境。
