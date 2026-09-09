# yournote

一个本地优先的 Android 笔记应用，用 Kotlin + Jetpack Compose + Room 构建。所有笔记数据只保存在设备本地，不依赖任何云端服务。

## 功能

- 笔记的创建、编辑、删除，自动保存
- 全文搜索
- 网格 / 列表视图切换
- 深色模式
- 字体大小调节（S / M / L / XL）
- 字数统计
- 加密锁（AES，密钥随 APK 分发，仅作基础防护，不适合存储高度敏感信息）

## 技术栈

- Kotlin + Jetpack Compose (Material 3)
- Room (KSP) 本地数据库
- Navigation Compose
- Coroutines
- minSdk 24 / targetSdk 37

## 构建

环境要求：JDK 17+、Android SDK（compileSdk 37）。

```bash
./gradlew assembleDebug
```

调试 APK 输出在 `build/outputs/apk/debug/`。

### 签名发布

签名信息写在项目根目录的 `keystore.properties`（已被 gitignore，不会提交到仓库）：

```properties
storeFile=your-release.keystore
storePassword=***
keyAlias=your-alias
keyPassword=***
```

然后构建签名包：

```bash
./gradlew assembleRelease
```

CI（GitHub Actions）只构建 debug APK，不持有任何签名密钥。

## 下载

已发布版本见 [Releases](https://github.com/arthur1573/yournote/releases)。

## 许可证

[MIT](LICENSE)
