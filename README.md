# yournote · 你的笔记

> **中文** | [English](README_EN.md)  
![CI 状态](https://img.shields.io/endpoint?url=https%3A%2F%2Fpub-a307354ef46d491a977537361a335951.r2.dev%2Fci-status.json&style=flat&logo=github)

**下载**：
- Windows：[yournote-windows-x64-v62.exe](https://github.com/arthur1573/yournote/releases/download/desktop-v62/yournote-windows-x64-v62.exe)（48 MB，免安装，双击即用）
- Android：[yournote-0.8.apk](https://github.com/arthur1573/yournote/releases/download/v0.8/yournote-0.8.apk)（12 MB）

一款**本地优先**的 Android 笔记应用，使用 Kotlin + Jetpack Compose + Room 构建。
数据只保存在设备本地，不依赖任何云端服务；可选**端到端加密**（主密码 + AES-256-GCM）与**端侧大模型**（离线对话、自动标签）。联网能力只有三处：**手动**上传调试日志/反馈、按需下载本地 AI 模型，以及你主动添加的 **RSS 订阅源**。

> **使用范围**：这是个人自用的离线笔记工具，仓库和下载链接用于作者本人及少数熟人的备份与侧载测试，**不作公开发布，也不上架任何应用商店**。由于不面向公众提供服务，未办理 App 备案；若要对外分发或商用，请自行完成备案与合规（隐私政策、SDK 清单、境内接入等）。


## 功能

### 写作与编辑
- 创建、编辑、自动保存；全文搜索多匹配高亮（双色），可跳转任意匹配位置
- 富文本：加粗 / 斜体 / 删除线 / 待办清单 / 列表
- 插入图片（居中、自适应、点击全屏、拍照直插）；录音笔记（m4a，播放/试听/删除，存应用私有目录）
- **段落缩进**：光标所在段落整段向右/向左缩进（Python 式，保留自动换行，后续输入接续缩进）
- 文本复制 / 剪切后 Toast 提示

### 组织与关联（Obsidian 式）
- **反向链接**：一键查看「引用了本笔记的笔记」及上下文，点击直达
- **未链接提及**：反向链接面板自动列出「正文提到但还没用 [[]] 链接」的笔记，一键补链
- **相关笔记**：按关联度列出直接 / 间接关联笔记，带关系标签
- **标签系统 `#tag`**：正文写 `#标签` 即自动识别高亮；编辑页「编辑标签」对话框可手动增删，清空标签只在这里生效（重进页面不会把已有标签冲掉）；主界面顶部标签栏按笔记数展示，点击筛选（与搜索叠加）
- **自动标签**：端侧 LLM 阅读正文并建议标签，一键应用
- **任务汇总**：主界面一键汇总全库 ☐/☑ 待办，未完成在前，点击直达
- **笔记统计**：全库笔记总数、总字数、标签数、待办、双链数、图片数、录音数
- **命令面板 + 全局搜索 + 快速切换**：一个输入框同时过滤命令与笔记（新建 / 每日笔记 / 切换主题 / 备份恢复等）
- 置顶笔记（编辑页菜单）

### 导出与分享
- 单个笔记另存为 **PDF**（A4 分页）
- 导出 **Markdown** / **TXT** / **HTML**（富文本转加粗/斜体/删除线标签）
- **分享剪藏**：从其他 App 分享文字 / 链接 / 图片，直接存入 yournote
- 加密备份：导出/导入 `.yournote` 备份文件，口令加密（PBKDF2 + AES-GCM）
- **外部笔记导入与同步**：从导入源（GitHub 仓库 / 内置离线书库）按章节导入，自动生成一条目录笔记作为唯一入口，各章以隐藏笔记保存（不进列表、不进回收站，经 `[[链接]]` 直达）；源内容更新后可在设置页一键同步，目录行标注上次同步时间与状态

### RSS 订阅
- 设置页列出**已添加的订阅源**（标题 + 地址），每条都能单独删除；删订阅不会删掉已导入的笔记
- 添加订阅后**立刻**抓取该源最新 10 篇写进笔记本，不是只记一个 URL
- 刷新按「文章链接」去重：同一篇文章只导一次，反复刷新不会刷出重复条目；同一地址重复添加会复用原订阅行
- 支持 RSS 2.0 / Atom，自动处理重定向、gzip、编码回退；给的是网页地址时会自动发现其中的 feed 链接

### 版本与安全
- **版本历史**：每次从编辑页返回主界面时，若有改动自动存档；可查看、还原任意历史版本
- **端到端加密（E2EE）**：主密码 + PBKDF2 12 万次迭代派生密钥，字段级 AES-256-GCM 加密标题、正文与图片；启用时自动全量迁移，锁屏后任何进程都读不到明文（桌面小组件显示"已锁定"）；密钥只在解锁时驻留内存，**忘记主密码无法恢复**
- 回收站：删除的笔记 30 天后自动彻底删除；支持选择模式批量恢复 / 批量永久删除

### 本地 AI（完全离线）
- **问我的笔记**：端侧大模型（llama.cpp）基于全库笔记问答，数据不出设备
- **模型自由选择**：9 档模型——Qwen2.5 0.5B / 1.5B / 3B、Qwen3 0.6B / 1.7B / 4B、Llama3.2 1B、DeepSeek-R1 1.5B、MiniCPM3 4B；按需下载（直链 + hf-mirror 备用），模型不打包进 APK
- **笔记朗读**：编辑页菜单一键朗读全文（系统 TTS，离线）

### 界面与组件
- 主屏小组件：直接展示最近笔记，随组件尺寸自适应行数与字号
- 自定义主题色（绿/蓝/紫/橙/红/青/粉/靛）、深色模式、字号调节
- 中英双语，默认跟随系统；界面文案不会中英混杂（中文界面全中文、英文界面全英文）

### 桌面版（Windows / Linux / macOS）
- 同一套 Markdown 笔记，PySide6 实现，SQLite 本地存储，与 Android 端不共享数据库
- 实时预览 + 双向滚动同步、右侧大纲面板（折叠/展开）、标签多选 chips 筛选
- Markdown 语法高亮（代码块关键字/字符串/数字/注释着色）、导出 HTML 内嵌完整 CSS
- 笔记版本历史（Ctrl+H）、[[wiki]] 双链自动补全、Backlinks 面板
- 命令面板（Ctrl+K）、专注模式（Ctrl+J）、行号、状态栏字数 + 阅读时间估算
- 快捷键：Ctrl+B/I/` 加粗斜体行内代码、Ctrl+Shift+D 插入时间戳、Ctrl+Shift+F 清理行尾空格、Ctrl+Shift+L 删除当前行、Ctrl+U / Ctrl+Shift+U 选中文字大小写转换
- 右键菜单：Wrap as quote（> text）、Search web for selection、Copy created/modified/word count、Sort by updated
- 自动备份最近 10 份、portable 模式、布局持久化、启动时恢复上次打开的笔记

### 调试与反馈（设置页）
- **调试日志**：默认开启，记录点击 / 键盘 / 焦点 / 光标 / 崩溃；可存本地或上传，生成**公开链接**常驻显示（重启不丢）；文件名带版本号；未捕获崩溃自动写入 `crash-*.log`
- **反馈**：写下评价 / 建议 / 问题，一键上传，链接同样常驻显示，可转发给开发者

## 截图

<img src="docs/screenshots/home.png" width="280" alt="主界面" />

主界面：还没有笔记时的空状态提示（居中显示）。

## 技术栈

- Kotlin + Jetpack Compose (Material 3)
- Room (KSP) 本地数据库 · Navigation Compose · Coroutines
- C/C++ 原生库 llama.cpp（NDK 编译，端侧 LLM 推理）
- Android TextToSpeech（离线朗读）
- minSdk 24 / targetSdk 37

## 0.8 更新要点

- **RSS 订阅补齐三件事**：① 设置页终于有订阅列表，每个源都能删；② 添加订阅后立即抓取最新 10 篇入库，不再「加了等于没加」；③ 刷新改为按文章链接去重——新增 `feed_items` 台账表（唯一索引 `(feedId, itemKey)`），同一篇文章只导一次，反复刷新不会再刷出重复笔记。数据库升到 v19，带显式迁移，老笔记不受影响。
- **导入内容重做**：内置源只保留「高性价比人生指南（完整版·34 章）」，去掉 awesome 清单与本仓库 README 这类半成品源；导入改为「点击即跑、逐章回报进度」，删除导入后再点导入不会卡住，来源列表与上次同步时间实时刷新。
- **性能**：笔记列表的解密移到后台线程，并按（id, updatedAt）缓存明文——只有真正改动过的笔记才重新解密；冷启动按 CPU 核数并行解密。笔记变多以后列表滚动和搜索不再发涩。
- **编辑体验**：正文里的 `[[链接]]` 改为「手指抬起且没有滑动」才跳转，向下翻长笔记不会再误触；点链接也不会再停顿一下。

## 疑难问题解决记录

键盘弹出后看不见正在输入的文字（iQOO Z9 / Android 15）的完整排查与最终方案（光标行精确滚动），见 [Issue #2](https://github.com/arthur1573/yournote/issues/2)。

## 构建

环境要求：**JDK 21+**（JDK 11/17 会构建失败）、Android SDK（compileSdk 37）。

工具链版本：Gradle 9.7.1（wrapper 自带）· AGP 9.4.0 · Kotlin 2.4.20 · Compose BOM 2026.08。

```bash
./gradlew assembleDebug
```

发布版（签名）由 GitHub Actions 自动构建；CI 使用 Docker 构建镜像（ghcr.io/arthur1573/yournote/build-env），流水线包含：构建 → 上传 GitHub Release → 部署 Cloudflare Pages → 更新 README 下载链接 → 上传 Cloudflare R2 备份 → 更新 CI 健康开关（`ci-status.json`，成功 on / 失败 off，README 顶部徽章实时显示）。

**统一签名**：发布密钥存放在 GitHub Secrets（`ANDROID_KEYSTORE_*`），CI 与本地构建共用同一签名——本地构建只要在项目根放一份 `yournote-release.keystore` + `keystore.properties`，任何机器构建的包都能与正式版互相覆盖安装。

## 下载

**稳定链接（永不失效）**：文件名固定，每次发版自动指向最新构建：

- Pages（国内直连）：<https://yournote-4v0.pages.dev/yournote-latest.apk>
- Cloudflare R2（备用）：<https://pub-a307354ef46d491a977537361a335951.r2.dev/yournote-latest.apk>

**动态入口**：每次访问重定向到带随机参数的全新地址，浏览器永不命中旧缓存：

- Pages（CDN 加速，国内一般更快）：<https://yournote-4v0.pages.dev/api/dl>
- R2（对象存储直读）：<https://yournote-4v0.pages.dev/api/dl-r2>

**版本化链接**（文件名含版本，发版后自动更新）：

- Pages 哈希名：<https://yournote-4v0.pages.dev/yournote-0.8-5ef67dd.apk>
- Pages 固定名：<https://yournote-4v0.pages.dev/yournote-0.8.apk>
- Cloudflare R2：<https://pub-a307354ef46d491a977537361a335951.r2.dev/yournote-0.8.apk>
- [GitHub Releases](https://github.com/arthur1573/yournote/releases)（私有仓库，直链需登录 GitHub）

> **镜像状态**：Pages / R2 已同步到 0.8（CI 全流程 16 步通过，签名包 12,713,456 B，versionCode 675）。上面几个链接下载到的是同一个包。

> 下载后建议核对文件大小：完整 APK 约 12 MB（release 版）。本地 AI 模型**不打包进 APK**，首次使用「问我的笔记 / 自动标签」时按清单下载（0.3B 档约 346 MB，更大的模型约 0.4–3 GB，可选档位）。若 APK 大小与描述不符，说明下载中断，请删掉重下。

## 开源

MIT License，见 [LICENSE](LICENSE)。

> 说明：备份加密与 E2EE 均使用用户口令派生密钥，代码中不包含任何硬编码密钥。未启用 E2EE 时正文在本地数据库中为明文存储（本地优先设计，防君子不防小人）；**启用 E2EE 后标题、正文、图片全部加密存储**，锁屏即不可读，可随时在设置中开启或关闭。
