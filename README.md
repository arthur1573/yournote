# yournote · 你的笔记

> **中文** | [English](README_EN.md)  
> ![CI 状态](https://img.shields.io/endpoint?url=https%3A%2F%2Fpub-a307354ef46d491a977537361a335951.r2.dev%2Fci-status.json&style=flat&logo=github)
> ![R2 额度](https://img.shields.io/endpoint?url=https%3A%2F%2Fpub-a307354ef46d491a977537361a335951.r2.dev%2Fr2-usage.json&style=flat&logo=cloudflare)

![Star History](https://pub-a307354ef46d491a977537361a335951.r2.dev/star-history.svg)

一款**本地优先**的 Android 笔记应用，Kotlin + Jetpack Compose + Room 构建。笔记默认只存在本机：不注册账号、不上传正文、不依赖云端服务。需要多设备时再手动接上自己的 GitHub 私有仓库，可选端到端加密，密钥不离开设备。

## 下载

- 下载页面：<https://yournote-apk.pages.dev/>
- Pages（直链，发版自动指向最新构建）：<https://yournote-apk.pages.dev/yournote-latest.apk>
- Cloudflare R2（备用）：<https://pub-a307354ef46d491a977537361a335951.r2.dev/yournote-latest.apk>


## 主要功能

- 查看 / 编辑双模式、自动保存、全文搜索与高亮跳转；富文本（加粗、斜体、待办、列表）、图片插入与录音笔记。
- 双向链接、反向链接、标签 `#tag`、待办汇总、相关笔记与命令面板。
- 导出 PDF / Markdown / TXT / HTML，口令加密备份与恢复。
- RSS 订阅去重入库，外部笔记按章节导入。
- 版本历史、回收站（30 天可恢复）、可选端到端加密。
- 可选 GitHub 私有仓同步，设置随账号在换机后恢复。
- 主题色、深色模式、字号调节、中英双语、主屏小组件、应用锁。

## 开源

MIT License，见 [LICENSE](LICENSE)。未启用加密时正文在本地数据库为明文存储；启用 E2EE 后标题、正文、图片全部加密，锁屏即不可读。
