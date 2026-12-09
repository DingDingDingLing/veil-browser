# 构建与打包

## 1. 环境要求

| 组件 | 版本 |
|---|---|
| JDK | 17 |
| Android SDK Platform | 34 |
| Android Build-Tools | 33.0.1 |
| Gradle | 8.2（仓库自带 Wrapper） |
| Android Studio | 可选，命令行即可构建 |

`minSdk 21 / targetSdk 34 / compileSdk 34`，applicationId 为
`com.secbrowser.app`。

## 2. 配置 Android SDK

方式 A：在项目根目录创建 `local.properties`：

```properties
# Windows（注意转义）
sdk.dir=C\:\\Users\\YOUR_NAME\\AppData\\Local\\Android\\Sdk

# macOS / Linux
# sdk.dir=/Users/YOUR_NAME/Library/Android/sdk
```

方式 B：设置环境变量 `ANDROID_HOME` 或 `ANDROID_SDK_ROOT`。

`local.properties` 已被 `.gitignore` 排除，不要提交。

安装 SDK 组件并接受许可证：

```powershell
sdkmanager --licenses
sdkmanager "platforms;android-34" "build-tools;33.0.1" "platform-tools"
```

## 3. 构建

Windows：

```powershell
.\gradlew.bat assembleDebug
.\gradlew.bat assembleRelease
.\gradlew.bat lintDebug
```

macOS / Linux：

```bash
./gradlew assembleDebug
./gradlew assembleRelease
./gradlew lintDebug
```

产物：

- debug：`app/build/outputs/apk/debug/app-debug.apk`
- release：`app/build/outputs/apk/release/app-release.apk`

## 4. 签名

仓库不包含任何真实 keystore。请生成自己的密钥：

```powershell
New-Item -ItemType Directory -Force keystore
keytool -genkeypair -v `
  -keystore keystore\veilbrowser.p12 `
  -alias veilbrowser `
  -keyalg RSA -keysize 2048 -validity 10000 `
  -storetype PKCS12
```

复制模板并填写：

```powershell
Copy-Item .\keystore.properties.example .\keystore.properties
```

```properties
storeFile=keystore/veilbrowser.p12
storePassword=YOUR_STORE_PASSWORD
keyAlias=veilbrowser
keyPassword=YOUR_KEY_PASSWORD
```

也可以使用环境变量（适合 CI）：

```powershell
$env:SB_STORE_PASSWORD = "..."
$env:SB_KEY_ALIAS      = "veilbrowser"
$env:SB_KEY_PASSWORD   = "..."
```

然后：

```powershell
.\gradlew.bat assembleRelease
```

未配置签名凭据时仍可构建，但产物是未签名 APK。

校验签名：

```powershell
apksigner verify --print-certs app\build\outputs\apk\release\app-release.apk
```

- `keystore.properties`、`*.jks`、`*.keystore`、`*.p12` 都已被忽略；
- keystore 与密码不要提交、不要发到公开渠道；
- 更换签名后，旧版 APK 不能直接覆盖升级，需要先卸载旧版。

## 5. 安装到设备

```powershell
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

## 6. 常见问题

### JDK 版本不对

AGP 8.1 需要 JDK 17：

```powershell
java -version
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-17..."
```

### SDK 许可证未接受

```powershell
sdkmanager --licenses
```

### 下载依赖失败

项目 `settings.gradle` 已配置阿里云 Maven 镜像。如果本机配置了失效代理，
检查 `~/.gradle/gradle.properties` 里的 `systemProp.*proxy*` 设置。

### Gradle Wrapper 无法启动

确认 `gradle/wrapper/gradle-wrapper.jar` 存在，且网络可访问
`gradle-wrapper.properties` 中的 `distributionUrl`。

### 清理构建

```powershell
.\gradlew.bat clean
```

## 7. 仓库里没有什么

仓库只包含源码、构建配置和文档，不包含：

- APK/AAB
- keystore、密码、`keystore.properties`
- `local.properties`
- `build/`、`.gradle/`、`.idea/`
- 本地测试页、截图、备份、SDK/模拟器数据
