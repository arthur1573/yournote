# yournote · 你的笔记

一款本地优先的 Android 笔记应用，使用 Kotlin + Jetpack Compose + Room 构建。
所有笔记数据只保存在设备本地，不依赖任何云服务。

## 功能

- 笔记的创建、编辑、自动保存
- 全文搜索，多匹配高亮（浅绿/深绿双色），可跳转任意匹配位置
- 正文插入图片（居中、自适应屏幕、点击全屏查看）
- 单个笔记另存为 PDF
- 回收站：删除的笔记 30 天后自动彻底删除
- 自定义主题色（绿/蓝/紫/橙/红/青/粉/靛）、深色模式、字号调节
- 中英双语，默认跟随系统
- 加密备份：导出/导入 `.yournote` 备份文件，用你设置的密码加密（PBKDF2 + AES-GCM）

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

发布版（签名）由 GitHub Actions 自动构建。

## 下载

最新 Release APK 通过 **Cloudflare Pages** 加速分发（国内可直连下载）：

- 当前版本 **0.0.8**：<https://yournote-4v0.pages.dev/yournote-0.0.8.apk>
- Cloudflare 下载站：<https://yournote-4v0.pages.dev/>

> 版本更新后链接格式不变，只需替换版本号：`https://yournote-4v0.pages.dev/yournote-<版本号>.apk`

也可在 [GitHub Releases](https://github.com/arthur1573/yournote/releases) 下载。

## 开源

MIT License，见 [LICENSE](LICENSE)。

> 说明：备份加密使用用户口令派生密钥，代码中不包含任何硬编码密钥；笔记正文在本地数据库中为明文存储（防君子不防小人的本地优先设计）。
