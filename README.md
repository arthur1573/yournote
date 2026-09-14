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
- 正文字体可选谷歌开源字体：思源黑体（Noto Sans SC，中英文黑体）与 Noto Sans（西文），默认系统字体
- 中英双语，默认跟随系统；界面文案不会中英混杂（中文界面全中文、英文界面全英文）
- 加密备份：导出/导入 `.yournote` 备份文件，用你设置的密码加密（PBKDF2 + AES-GCM）

## 技术栈

- Kotlin + Jetpack Compose (Material 3)
- Room (KSP) 本地数据库
- Navigation Compose
- Coroutines
- minSdk 24 / targetSdk 37

## 疑难问题解决记录

键盘弹出后看不见正在输入的文字（iQOO Z9 / Android 15）的完整排查与最终方案（光标行精确滚动），见 [Issue #2](https://github.com/arthur1573/yournote/issues/2)。

## 构建

环境要求：JDK 17+、Android SDK（compileSdk 37）。

```bash
./gradlew assembleDebug
```

发布版（签名）由 GitHub Actions 自动构建。

## 下载

最新 Release APK 通过 **Cloudflare Pages** 加速分发（国内可直连下载）：

<https://yournote-4v0.pages.dev/yournote-0.4-0d273ad.apk>

备用下载（Cloudflare R2，Pages 不可用时使用）：

<https://pub-a307354ef46d491a977537361a335951.r2.dev/yournote-0.4.apk>

也可在 [GitHub Releases](https://github.com/arthur1573/yournote/releases) 下载。

## 开源

MIT License，见 [LICENSE](LICENSE)。

> 说明：备份加密使用用户口令派生密钥，代码中不包含任何硬编码密钥；笔记正文在本地数据库中为明文存储（防君子不防小人的本地优先设计）。
