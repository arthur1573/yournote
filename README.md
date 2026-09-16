# yournote · 你的笔记

> **中文** | [English](README_EN.md)  
![CI 状态](https://img.shields.io/endpoint?url=https%3A%2F%2Fpub-a307354ef46d491a977537361a335951.r2.dev%2Fci-status.json&style=flat&logo=github)

一款本地优先的 Android 笔记应用，使用 Kotlin + Jetpack Compose + Room 构建。
所有笔记数据只保存在设备本地，不依赖任何云服务（唯一联网能力是**手动**上传调试日志，用于排查问题）。

## 功能

- 笔记的创建、编辑、自动保存
- 全文搜索，多匹配高亮（浅绿/深绿双色），可跳转任意匹配位置
- 正文插入图片（居中、自适应屏幕、点击全屏查看），插入后自动收起键盘、不抢占光标
- **拍照直插**：编辑栏相机按钮直接调用系统相机，拍完即刻插入笔记（走 FileProvider，不申请存储权限）
- 编辑器底部快捷栏：加粗 / 斜体 / 删除线 / 待办 / 列表
- **交互式待办清单**：点击复选框直接勾选/取消（勾选后整行删除线），状态随笔记持久保存
- **录音笔记**：编辑栏一键录音（m4a），支持播放/暂停试听、删除；录音文件存应用私有目录，不占用系统存储权限
- **反向链接**（Obsidian 式）：编辑菜单一键查看「引用了本笔记的笔记」及上下文片段，点击直达
- **相关笔记**（Obsidian 图谱简化版）：编辑菜单按关联度列出相关笔记——直接关联（引用/被引用/提及）优先，间接关联（共同引用/共同提及）次之，带关系标签，点击直达
- **任务汇总**（印象笔记 Tasks 借鉴）：主界面菜单一键汇总散落在所有笔记里的 ☐/☑ 待办，未完成在前、已完成在后，点击直达所在笔记
- **命令面板 + 全局搜索 + 快速切换**（Obsidian 借鉴）：主界面与编辑页菜单均可打开命令面板，一个输入框同时过滤命令与笔记——输入关键词即全局搜索（标题+正文），输入命令名即执行（新建/每日笔记/切换主题/备份恢复等），空输入列出常用命令与最近笔记
- **回收站批量操作**：回收站支持选择模式——长按卡片进入选择，可全选、批量恢复、批量永久删除；单条恢复/删除与 30 天自动清空保留
- **导出 TXT / HTML**：编辑菜单除 Markdown 外，可导出纯文本 TXT 与自包含 HTML（富文本转 `<b>`/`<i>`/`<s>` 标签）
- **笔记统计**：主界面菜单一键查看全库统计——笔记总数、总字数、标签数、未完成/已完成待办、双链数、图片数、录音数
- **未链接提及**（Obsidian 式知识图谱）：反向链接面板下方自动列出「正文里提到但还没用 [[]] 链接的笔记」，一键补上链接
- **标签系统 `#tag`**：正文写 `#标签` 即自动识别并高亮着色；主界面顶部横向标签栏按笔记数展示，点击即可按标签筛选（与搜索叠加）
- **段落缩进**：渲染时保留自动换行，换行后的行跟随段落缩进
- 单个笔记另存为 PDF
- **导出为 Markdown**：编辑器菜单一键导出 `.md` 文件
- 置顶笔记（编辑页菜单）
- **分享剪藏**：从其他 App 分享文字 / 链接 / 图片，直接存入 yournote
- **主屏小组件**：主界面直接展示最近笔记 + 一键新建
- 回收站：删除的笔记 30 天后自动彻底删除
- 自定义主题色（绿/蓝/紫/橙/红/青/粉/靛）、深色模式、字号调节
- 中英双语，默认跟随系统；界面文案不会中英混杂（中文界面全中文、英文界面全英文）
- 加密备份：导出/导入 `.yournote` 备份文件，用你设置的密码加密（PBKDF2 + AES-GCM）
- 文本复制/剪切后 Toast 提示（已复制 / 已剪切）
- **调试日志**（设置页）：
  - 调试模式默认开启，记录点击 / 键盘 / 焦点 / 光标等事件
  - 日志文件保存到手机「下载」目录（Android 10+ 走 MediaStore 免权限；Android 9 及以下首次保存会请求存储权限，可在系统设置中管理）
  - 「保存日志到本地」与「上传日志到服务器」是两个独立功能
  - 日志 / 反馈上传后生成**公开链接**，永久显示在设置页（重启不丢），点击复制或直接打开；文件名带版本号（如 `yournote-0.5-debug-…`）
  - 未捕获崩溃自动写入 `crash-*.log`，上传失败与崩溃信息也都会写进日志
- **反馈**（设置页）：写下评价 / 建议 / 问题，一键上传到 Cloudflare R2，上传链接同样常驻显示，可转发给开发者

## 截图

<img src="docs/screenshots/home.png" width="280" alt="主界面" />

主界面：还没有笔记时的空状态提示（居中显示）。

## 技术栈

- Kotlin + Jetpack Compose (Material 3)
- Room (KSP) 本地数据库
- Navigation Compose
- Coroutines
- minSdk 24 / targetSdk 37

## 疑难问题解决记录

键盘弹出后看不见正在输入的文字（iQOO Z9 / Android 15）的完整排查与最终方案（光标行精确滚动），见 [Issue #2](https://github.com/arthur1573/yournote/issues/2)。

## 构建

环境要求：**JDK 21+**（JDK 11/17 会构建失败）、Android SDK（compileSdk 37）。

工具链版本：Gradle 9.7.1（wrapper 自带）· AGP 9.4.0 · Kotlin 2.4.20 · Compose BOM 2026.08。

```bash
./gradlew assembleDebug
```

发布版（签名）由 GitHub Actions 自动构建；CI 使用 Docker 构建镜像（ghcr.io/arthur1573/yournote/build-env），流水线包含：构建 → 上传 GitHub Release → 部署 Cloudflare Pages → 更新 README 下载链接 → 上传 Cloudflare R2 备份。

**统一签名**：发布密钥存放在 GitHub Secrets（`ANDROID_KEYSTORE_*`），CI 与本地构建共用同一签名——本地构建只要在项目根放一份 `yournote-release.keystore` + `keystore.properties`，任何机器构建的包都能与正式版互相覆盖安装。

## 下载

**稳定链接（永不失效）**：文件名固定，每次发版自动指向最新构建：

- Pages（国内直连）：<https://yournote-4v0.pages.dev/yournote-latest.apk>
- Cloudflare R2（备用）：<https://pub-a307354ef46d491a977537361a335951.r2.dev/yournote-latest.apk>

**动态入口**：每次访问重定向到带随机参数的全新地址，浏览器永不命中旧缓存：

- Pages（CDN 加速，国内一般更快）：<https://yournote-4v0.pages.dev/api/dl>
- R2（对象存储直读）：<https://yournote-4v0.pages.dev/api/dl-r2>

**版本化链接**（文件名含版本，发版后自动更新）：

- Pages 哈希名：<https://yournote-4v0.pages.dev/yournote-0.5-6d95a66.apk>
- Pages 固定名：<https://yournote-4v0.pages.dev/yournote-0.5.apk>
- Cloudflare R2：<https://pub-a307354ef46d491a977537361a335951.r2.dev/yournote-0.5.apk>
- [GitHub Releases](https://github.com/arthur1573/yournote/releases)（私有仓库，直链需登录 GitHub）

> 下载后建议核对文件大小：完整 APK 约 1.8 MB（1,849,023 字节）。若大小不符，说明下载中断，请删掉重下。

## 开源

MIT License，见 [LICENSE](LICENSE)。

> 说明：备份加密使用用户口令派生密钥，代码中不包含任何硬编码密钥；笔记正文在本地数据库中为明文存储（防君子不防小人的本地优先设计）。
