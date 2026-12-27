<div align="center">
  <img src="logo/logo.png" width="120" alt="Toki logo">
  <h1>Toki</h1>
  <p>简洁、安全、完全离线的 Android TOTP 验证器</p>
  <p>
    <a href="https://github.com/Yingyya/toki-1/releases">
      <img alt="Release APK" src="https://img.shields.io/badge/Release-APK-4F46E5?style=flat-square">
    </a>
    <img alt="Android 13+" src="https://img.shields.io/badge/Android-13%2B-3DDC84?style=flat-square&logo=android&logoColor=white">
    <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-7F52FF?style=flat-square&logo=kotlin&logoColor=white">
    <img alt="Jetpack Compose" src="https://img.shields.io/badge/Jetpack%20Compose-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white">
    <img alt="Miuix" src="https://img.shields.io/badge/UI-Miuix-5B67CA?style=flat-square">
    <img alt="Offline-first" src="https://img.shields.io/badge/Offline-first-0F9D58?style=flat-square">
  </p>
  <p>
    <a href="#功能">功能</a>
    ·
    <a href="#界面预览">界面预览</a>
    ·
    <a href="#下载">下载</a>
    ·
    <a href="#开发">开发</a>
    ·
    <a href="#安全与隐私">安全与隐私</a>
  </p>
</div>

Toki 是一款面向 Android 13 及以上版本的本地 TOTP 验证器，使用 Kotlin、Jetpack Compose 与 Miuix
构建。它支持手动输入、相机扫码和 `otpauth://` 链接导入，不依赖账号系统、云同步或网络连接。

账号配置保存在本机 Room 数据库中，用于生成验证码的密钥由 Android Keystore 保护的 AES-GCM
加密。需要迁移或恢复时，可以通过独立密码生成受加密保护的 `.toki` 备份文件。

## 功能

| 能力             | 说明                                                                                                |
|------------------|-----------------------------------------------------------------------------------------------------|
| 标准 TOTP        | 支持 SHA-1、SHA-256、SHA-512，6/7/8 位验证码与多种时间周期，并显示动态倒计时。                      |
| 多种录入方式     | 支持手动输入、CameraX + ML Kit 二维码扫描，以及外部 `otpauth://` 链接；导入前会展示解析结果供确认。 |
| 本地密钥保护     | 密钥使用 Android Keystore 管理的 AES-256-GCM 密钥加密后写入数据库，明文密钥不落盘。                 |
| 应用锁与隐藏显示 | 可选生物识别或设备凭据解锁、离开应用后自动锁定、隐藏验证码，以及允许或禁止应用内截图。              |
| 加密备份         | 使用 PBKDF2-HMAC-SHA256 与 AES-256-GCM 加密账号数据，支持流式导出、完整性验证和事务式恢复。         |
| 隐私优先         | 不声明网络权限，不包含广告、统计、崩溃上报或云服务；同时禁用 Android 系统备份与换机迁移。           |
| 双语界面         | 内置简体中文与英文界面。                                                                            |

## 界面预览

<p align="center">
  <img src="images/home.png" width="21%" alt="Toki 账号列表与动态验证码">
  <img src="images/add-account.png" width="21%" alt="Toki 手动添加账号页面">
  <img src="images/settings.png" width="21%" alt="Toki 安全与备份设置页面">
  <img src="images/about.png" width="21%" alt="Toki 关于页面">
</p>

<p align="center"><sub>账号列表 · 添加账号 · 安全与备份 · 关于</sub></p>

> 截图采集自 Android 模拟器；示例账号与密钥均为无敏感信息的演示数据。

## 下载

- 大多数现代手机可选择 `arm64-v8a` APK。
- 不确定设备架构时，可选择 `universal` APK。
- 发布流程同时提供 `armeabi-v7a`、`x86`、`x86_64` 与 `universal` 构建。
- 最低支持 Android 13（API 33）。

## 开发

### 获取源码

```powershell
git clone https://github.com/Yingyya/Toki.git
cd Toki
```

### 构建

```powershell
# 构建 Debug APK
.\gradlew.bat :app:assembleDebug

# 构建并安装到已连接的设备或模拟器
.\gradlew.bat :app:installDebug

# 构建 Release APK
.\gradlew.bat :app:assembleRelease
```

## 安全与隐私

Toki 遵循本地优先与最小权限原则：

- **无网络权限**：Manifest 明确移除 `INTERNET` 与 `ACCESS_NETWORK_STATE`，当前版本不会主动上传账号、密钥、验证码或使用记录。
- **密钥保护**：数据库中的密钥使用 Android Keystore 管理的 AES-256-GCM 密钥加密；开启应用锁后，数据密钥通过
  `BiometricPrompt.CryptoObject` 绑定系统身份验证。
- **展示保护**：可隐藏验证码并要求点击后临时显示，也可关闭“允许截图”以阻止应用内截图和录屏。
- **系统备份禁用**：已关闭 Android 自动备份与换机迁移；迁移数据需使用 Toki 自身的加密导出功能。
- **原子化恢复**：备份在密码验证与全部记录校验成功后才提交 Room 事务，密码错误、文件损坏或内容篡改不会清除现有账号。

备份使用 PBKDF2-HMAC-SHA256 派生密钥，并为每条记录独立生成 IV 后使用 AES-256-GCM
加密；密码、派生密钥与解密后的密钥材料会在使用完毕后清零。

> `.toki` 备份只包含账号，不包含应用设置。导入成功后会替换当前设备上的全部账号；请妥善保管备份密码，密码无法找回。

## 贡献

欢迎提交 Issue 和 Pull Request。

- 提交缺陷前，请先确认问题可以复现，并写明设备型号、Android 版本与复现步骤。
- 请勿在 Issue、日志或截图中公开真实的 TOTP 密钥、验证码、备份文件或设备凭据。
- 修改 `core`、`data` 或 `feature` 时，请遵守现有依赖方向。
- 涉及 OTP、加密、备份、应用锁或 ViewModel 行为的改动应补充相应测试。
- 提交 Pull Request 前，请至少运行 `:app:testDebugUnitTest` 与 `:app:assembleDebug`。

如发现密钥保护、备份加密或应用锁相关问题，请先通过 `u@yingyya.cn` 私下联系维护者，避免在公开 Issue
中披露敏感细节。

## 开源协议

本项目采用 [Apache License 2.0](LICENSE) 开源。

该许可适用于 Toki 的原创源代码、文档和原创资源，不构成对 Toki 名称、Logo 或第三方服务商标、徽标的使用授权。第三方依赖仍适用各自许可证。

## 致谢

感谢 [Miuix](https://github.com/compose-miuix-ui/miuix) 提供 Compose UI 组件，以及
AndroidX、CameraX、ML Kit、Coil、Hilt、Room 等开源项目。应用内展示的服务名称与徽标归其各自权利人所有，仅用于标识对应服务。
