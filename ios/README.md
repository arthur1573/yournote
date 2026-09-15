# YourNote for iOS

iOS 版 yournote（SwiftUI + SwiftData），与 Android 版同仓库、同数据模型，`ios0.4` 分支。

## 构建（需要 macOS + Xcode 16+）

```bash
git clone -b ios0.4 https://github.com/arthur1573/yournote.git
cd yournote/ios/YourNote
open YourNote.xcodeproj
```

在 Xcode 中：
1. 选择 **YourNote** target → Signing & Capabilities → 选择你的 Apple Developer 团队（个人免费账号即可真机运行）
2. 选择运行设备（iOS 17+）或 Simulator
3. ⌘R 运行

> 无需 pod / SPM 依赖，纯系统框架（SwiftUI / SwiftData / PhotosUI）。

## 已实现功能

| 功能 | 说明 |
|---|---|
| 笔记列表 | 搜索、置顶优先、时间倒序、滑动删除到回收站 |
| 编辑器 | 标题 + 正文纯文本（标记原样存储，与 Android 完全兼容）、600ms 防抖自动保存 |
| 预览模式 | 渲染 `**粗**` `*斜*` `~~删~~`、内嵌图片、可点击 `[[双链]]` |
| 双链笔记 | `[[笔记名]]` 蓝色链接，点击跳转到标题匹配的笔记 |
| 图片插入 | PhotosPicker 选图 → 压缩（JPEG 85%/2048）→ 存沙盒 → 正文 `[img:xxx]` |
| Markdown 导出 | 系统分享面板导出 `.md` 文件 |
| 备份/恢复 | JSON 备份文件（与 Android 字段一致，可跨平台互导） |
| 回收站 | 软删除 → 恢复 / 彻底删除 / 清空 |
| 设置 | 深色模式、字号、调试日志（导出文件） |
| 中英双语 | 跟随系统语言自动切换 |

## 数据与兼容

- **存储格式**：正文是纯字符串，富文本用 markdown 标记（`**bold**` / `*italic*` / `~~strike~~`），图片用 `[img:文件名]`，双链用 `[[笔记名]]`——与 Android 版逐字一致
- **备份文件**：JSON（app/version/notes[]），字段 uuid/title/content/timestamp/createdAt/updatedAt/deletedAt/pinned 与 Android 对齐，Android 导出的备份可直接在 iOS 恢复
- **图片**：App 沙盒 `Documents/images/`，命名 `img_<毫秒>_<随机>.jpg`

## Roadmap

- [ ] 系统分享扩展（Share Extension：从其他 App 剪藏到 yournote，对应 Android 的分享剪藏）
- [ ] 富文本所见即所得编辑器（当前为纯文本 + 预览模式）
- [ ] 反向链接列表（哪些笔记引用了当前笔记）
- [ ] 录音笔记
- [ ] 生物识别锁

## 已知限制

- 云 Linux 环境无法编译 iOS（需 Xcode/macOS），本分支代码未经 Xcode 实机构建验证；如遇编译问题请提交 issue
- 首版无 App 图标（使用系统默认），后续补充 Assets.xcassets
