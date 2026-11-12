# VideoLib

Android 本地视频库，使用 Kotlin、Jetpack Compose 和 AndroidX Media3，界面参考三星视频库的使用习惯。无账号，不需要网络权限。

当前版本为 **0.117**。

## 功能

- 按视频或文件夹浏览，支持网格、列表、搜索、排序和多选操作。
- 媒体库自动刷新；支持视频的重命名、移动和复制，以及文件夹的新建、重命名、移动、复制与空目录显示，目录中的照片和其他文件保持不变。
- 删除视频时移入系统回收站；独立回收站页面支持恢复及确认后的永久删除。
- 支持从其他应用打开本地视频。
- 本地播放、进度记忆、倍速、手势控制和画中画。
- 按视频记忆倍速和画面适应方式；支持读取内置章节，以及添加、重命名和删除手动标记。
- 支持音轨和内嵌字幕切换，导入 SRT、VTT、ASS、SSA 字幕，并调整字幕延迟。
- 滑动画面和拖动进度条时，预览使用统一的底部位置；设置中的“滑动预览”默认开启，关闭后仅显示时间提示。
- 播放页的顶部系统状态栏与控制栏同步显示和隐藏，支持从屏幕边缘临时呼出。
- 音频播放及后台播放，可分别配置侧边返回、返回桌面和熄屏后的播放行为。
- 系统媒体通知显示视频封面，提供快退 10 秒、播放/暂停和快进 10 秒。
- 单选视频后，通过底部“编辑”按钮直接打开三星原生视频编辑器；返回后自动刷新媒体列表。
- 设置页提供缓存管理及播放选项，支持选择精细拖动。
- 界面采用黑白灰毛玻璃药丸，圆角主体使用标准圆弧，直边交界处加入短距离柔和过渡。

三星编辑入口需要设备上安装并启用三星 Studio。已在 Android 16 的三星手机上验证跳转、取消返回、保存副本和列表刷新，其他系统版本的入口可能不同。

## 开发环境

| 配置 | 版本 |
| --- | --- |
| 最低 Android 版本 | Android 13 / API 33 |
| compileSdk / targetSdk | 37 / 36 |
| Android Gradle Plugin | 9.2.1 |
| Gradle Wrapper | 9.4.1 |
| Compose 编译插件 | 2.2.10 |
| Compose BOM | 2026.09.00 |
| Media3 | 1.11.1 |
| Haze | 1.6.10 |

使用 Android Studio 打开仓库根目录，配置 JDK 21 和 Android SDK 37。Android Studio 会在本机生成 `local.properties`，该文件不提交到仓库。

## 构建和检查

Windows PowerShell：

```powershell
.\gradlew.bat testDebugUnitTest --no-daemon
.\gradlew.bat lintDebug --no-daemon
.\gradlew.bat assembleRelease --no-daemon
```

macOS / Linux 使用 `./gradlew` 执行相同任务。为控制构建内存占用，按顺序执行这些命令。

0.117 已通过 173 项 JVM 单元测试、Android Lint（0 错误）及 Release 构建，并在三星 Android 16 手机上完成保留数据安装与版本核对。交界曲线的实际观感由用户确认。

## 安装包与签名

安装包在 [GitHub Releases](https://github.com/BoogiePop-13/VideoLib/releases) 下载，不存入 Git 历史。

当前自用 Release 复用本机 debug 签名。仓库不包含 keystore；不同机器默认生成的签名不同，覆盖安装现有应用需要使用相同的签名。

## 代码结构

- `app/src/main/java/com/local/videolib/data`：MediaStore、偏好、缩略图缓存和选择逻辑。
- `app/src/main/java/com/local/videolib/ui`：媒体库、文件夹、设置及三星编辑器入口。
- `app/src/main/java/com/local/videolib/player`：播放界面、媒体会话、后台播放、画中画和通知。
- `app/src/test`：媒体库及播放器相关测试。

## 第三方组件

项目使用 AndroidX / Jetpack Compose / Media3（Apache-2.0）、[Haze](https://github.com/chrisbanes/haze)（Apache-2.0）和 [Lucide](https://lucide.dev/license) 图标（ISC）。第三方组件继续遵循各自的许可，图标资源保留来源说明。Lucide 的许可全文见 [third_party/lucide.LICENSE](third_party/lucide.LICENSE)。
