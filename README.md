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

### 键盘弹出后看不见正在输入的文字（iQOO Z9 / Android 15）

**现象**：vivo iQOO Z9（OriginOS，Android 15，SDK 36，机型 V2361A）上，键盘弹出后正在输入的行被键盘盖住，反复点击、滚动都无法看到光标。实测键盘高 979px、屏高 2400px，IME insets 上报正常，问题与"系统不上报键盘高度"无关。

**排查关键点**（供后人参考，避免重复踩坑）：

1. **Android 15 强制 edge-to-edge**，`adjustResize` 被系统忽略。编辑区必须用 `WindowInsets.ime` + `imePadding` 压缩，否则键盘不会顶起内容。
2. **在编辑区写布局/测量/滚动副作用会在 iQOO 上白屏**：measure → state → layout 循环触发 ANR。纯 Toast 诊断不会白屏，这导致早期几版修复只能靠日志逐步逼近。
3. **真正的根因**：笔记是**单个超长文本块**（内容高 8263px，远超屏高 2400px）。块级 `BringIntoViewRequester` 只保证"块的顶部"进入可视区——**块顶可见 ≠ 光标行可见**，光标所在位置永远在键盘下方。

**最终方案：光标行精确滚动**

- 编辑器改用 `BasicTextField`（新版 Material3 `TextField` 已移除 `onTextLayout` 参数，无法拿到布局结果）。
- 通过 `onTextLayout` 保存每块的 `TextLayoutResult`，`onGloballyPositioned` 记录块在窗口中的 Y（`positionInWindow`，滚动后自动更新）。
- 键盘弹出（IME insets 稳定后 300ms）：光标窗口位置 = 块窗口 Y + `getCursorRect(selection.end).top`；若低于"键盘顶部 − 40dp"，则 `scrollTo` 补足差值，把光标行完整滚到键盘上方（按行底部计算，避免只露出半个字）。
- 输入时（`onValueChange`）同样跟随滚动，打字不会再次被盖住。
- 键盘弹出期间，文本域内的垂直拖动转为滚动笔记（否则手势被输入框的光标手势吞掉，无法翻看上下文）。

**调试辅助**：设置页内置"调试模式"，记录焦点 / 键盘高度 / 光标位置等事件到手机下载目录的 log 文件，可一键查看、联网上传（Cloudflare R2）；未捕获崩溃自动写入 `crash-*.log`，便于远程定位问题。

## 构建

环境要求：JDK 17+、Android SDK（compileSdk 37）。

```bash
./gradlew assembleDebug
```

发布版（签名）由 GitHub Actions 自动构建。

## 下载

最新 Release APK 通过 **Cloudflare Pages** 加速分发（国内可直连下载）：

<https://yournote-4v0.pages.dev/yournote-0.4.apk>

备用下载（Cloudflare R2，Pages 不可用时使用）：

<https://pub-a307354ef46d491a977537361a335951.r2.dev/yournote-0.4.apk>

也可在 [GitHub Releases](https://github.com/arthur1573/yournote/releases) 下载。

## 开源

MIT License，见 [LICENSE](LICENSE)。

> 说明：备份加密使用用户口令派生密钥，代码中不包含任何硬编码密钥；笔记正文在本地数据库中为明文存储（防君子不防小人的本地优先设计）。
