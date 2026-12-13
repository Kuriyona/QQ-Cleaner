# AGENTS.md

## 项目

Android 应用「QQ Cleaner」，包名 `com.kuriyona.qqcleaner`，用于查看/清理手机 QQ 聊天文件。

单一能力来源：**Shizuku**（shell uid），扫描、删除 `Android/data/com.tencent.mobileqq/` 下的文件；删除前先 `am force-stop com.tencent.mobileqq`。普通权限只能访问 `Pictures/QQ` 等公开目录。

UI 为单 Activity 单页（文件列表 + 筛选 + 权限卡片）；Android 12+ 使用系统动态色（Material You），低版本回退固定明暗色板。

## 构建

无 Gradle。执行 `./build.sh`，产物为根目录 `qqcleaner.apk`。

- SDK：`android-37.0`、`build-tools/36.0.0`；可用 `ANDROID_HOME` 覆盖。
- Shizuku 客户端：`libs/shizuku-*/classes.jar`。

## 关键约束

- 不申请任何存储/媒体权限（没有 READ_MEDIA_* 等），文件访问全部走 Shizuku。
- 扫描与删除只走 `Privilege`（Shizuku shell），不要直接用自己的 `File` API 处理 `Android/data` 内容。
- QQ 会把大量图片 mtime 改成 `2026-01-01 00:0x` 占位值；时间未知的文件默认不参与按时间删除。

## 验证

- `./build.sh && adb install -r qqcleaner.apk`
- `adb logcat | grep QqCleaner` 查看扫描计数。
