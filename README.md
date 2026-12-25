# VideoLib

Android 本地视频库，使用 Kotlin、Jetpack Compose 和 AndroidX Media3，界面参考三星视频库的使用习惯。无账号，不需要网络权限。

当前版本为 **0.214**。界面、手势和组件参数见 [One UI 风格参考](docs/UI-REFERENCE.md)。

## 功能

- 按视频或文件夹浏览，支持两列、三列、列表、搜索、排序和多选。三种视图切换时，封面连续移动和缩放，保留当前浏览位置。滑块覆盖全部筛选结果，封面按需加载。视频页、文件夹页和目录内分别保留搜索状态。
- 重新打开应用时自动回到上次停留的「视频」或「文件夹」标签。首次打开默认显示「视频」。在具体文件夹内结束任务后，重新启动会显示文件夹列表。
- 点击或左右滑动切换「视频」与「文件夹」时，标题和数量随页面进度淡出再淡入。文件夹名称下只显示视频数量。
- 打开文件夹时，主页的标题、工具药丸、列表和底部导航整页向左滑出，文件夹内页从右侧滑入。返回时方向相反，保留原来的列表位置和标题展开状态。设置和回收站也使用同样的整页滑动。
- 有封面的文件夹默认展开大封面。文件夹内可在「更多 → 排序」开启日期分组。
- 按住右侧滚动条的滑块即可拖动快速定位，并触发一次轻震。大封面展开时，拖动滑块会先收拢封面，再定位视频列表。
- 主页和文件夹内页在浅色模式下统一使用 `#F1F1F3` 底色，开启莫奈取色后保持不变。列表在顶部时，右上角只显示操作图标，内容滑入顶栏后渐显药丸背景。
- 在主页「视频」和「文件夹」中，按住或拖动时上下药丸保持显示。松手后，只有预计能滑行足够久、距离列表边缘也足够远时，顶部工具和底部导航药丸才会一起原位淡出。短滑或快到列表两端时，药丸保持显示。惯性滑行减速期间，药丸保持隐藏，完全停下后才重新淡入。按住屏幕打断滑行也能恢复显示。淡入、淡出各用 500 毫秒。搜索、编辑和文件夹内浏览保持原来的操作方式。
- 编辑时，封面保留原色。选中圆圈里的灰色对勾从左到右画出，取消时沿原路收回。
- 列表和网格都显示续播进度。顶部「更多」里的排序采用底部单选弹窗。按「最近修改」排序时使用文件修改时间。
- 编辑视频或文件夹时，点“更多”会在编辑药丸上方独立展开操作菜单。重命名时返回一次即可收起键盘并取消输入，仍保留原来的勾选。
- 新建文件夹、移动和复制共用保存位置列表，使用左上角箭头或系统返回手势回到表单，保留填写内容。
- 本地进度、标记和字幕关联按媒体地址区分。完整授权后才迁移能唯一匹配的旧记录，暂时缺失的记录等视频再次可见时重试，重号记录保留原数据。
- 媒体库自动刷新；支持视频的重命名、移动和复制，以及文件夹的新建、重命名、移动、复制与空目录显示，目录中的照片和其他文件保持不变。
- 删除视频时移入系统回收站；独立回收站页面支持恢复及确认后的永久删除。
- 支持从其他应用打开本地视频。
- 从视频库打开的内置播放器和列表共用一个窗口。点「小窗播放」时，当前播放画面直接进入系统画中画，下方显示桌面或上一个应用，具体由 Android 的任务顺序决定。普通返回会恢复原来的标签、文件夹和浏览位置。「自动小窗播放」仍单独控制离开应用时的自动行为。
- 内置播放器支持进度记忆、倍速、手势控制和画中画。播放期间保持常亮，暂停、播放结束或失败后恢复系统熄屏策略。从媒体库打开视频时，遇到临时读取或解码错误会自动重试一次。仍然失败时可手动重新加载。
- 可选用三星视频播放器打开视频。开启后，内置播放器专属设置暂时停用，切回后继续沿用原设置。
- 按视频记忆倍速和画面适应方式；支持读取内置章节，以及添加、重命名和删除手动标记。
- 支持音轨和内嵌字幕切换，导入 SRT、VTT、ASS、SSA 字幕，并调整字幕延迟。
- 滑动画面和拖动进度条时，预览使用统一的底部位置；设置中的“滑动预览”默认开启，关闭后仅显示时间提示。
- 播放页的顶部系统状态栏与控制栏同步显示和隐藏，支持从屏幕边缘临时呼出。
- 音频播放及后台播放，可分别配置侧边返回、返回桌面和熄屏后的播放行为。
- 系统媒体通知显示视频封面，提供快退 10 秒、播放/暂停和快进 10 秒。
- 单选视频后，通过底部“编辑”按钮直接打开三星原生视频编辑器；返回后自动刷新媒体列表。
- 设置主页与后台播放二级页沿用 One UI 原生分组、单选弹窗和开关，系统栏附近提供白雾渐隐，返回箭头随滚动形成圆形悬浮药丸。
- 媒体库与播放器采用黑白灰毛玻璃药丸，圆角主体使用标准圆弧，直边交界处加入短距离柔和过渡。

三星编辑入口需要设备上安装并启用三星 Studio。已在 Android 16 的三星手机上验证跳转、取消返回、保存副本和列表刷新，其他系统版本的入口可能不同。

## 开发环境

| 配置 | 版本 |
| --- | --- |
| 最低 Android 版本 | Android 16 / API 36 |
| compileSdk / targetSdk | 37.1 / 37 |
| Android Gradle Plugin | 9.3.3 |
| Gradle Wrapper | 9.5.0 |
| Kotlin / Compose 编译插件 | 2.4.10 |
| Compose BOM | 2026.09.00 |
| Media3 | 1.11.1 |
| Haze | 1.6.10 |
| One UI Design | 0.9.20+oneui8 |
| JVM | 21 |

使用 Android Studio 打开仓库根目录，配置 JDK 21 和 Android SDK 37.1。Android Studio 会在本机生成 `local.properties`，该文件不提交到仓库。

## 构建和检查

One UI Design 与 SESL 依赖通过 GitHub Packages 下载，需要具备 `read:packages` 权限的 GitHub 登录。Gradle 从 `GITHUB_ACTOR`、`GITHUB_PACKAGES_TOKEN` 环境变量或本机 Gradle 属性 `gpr.user`、`gpr.key` 读取凭据。

已登录 GitHub CLI 时，可在当前 PowerShell 进程提供凭据。

```powershell
$env:GITHUB_ACTOR = gh api user --jq '.login'
$env:GITHUB_PACKAGES_TOKEN = gh auth token
```

Windows PowerShell：

```powershell
.\gradlew.bat testDebugUnitTest --no-daemon
.\gradlew.bat lintDebug --no-daemon
.\gradlew.bat assembleRelease --no-daemon
```

macOS / Linux 使用 `./gradlew` 执行相同任务。为控制构建内存占用，按顺序执行这些命令。

设置页使用 `Theme.VideoLib.Settings`、`ToolbarLayout`、原生 `PreferenceCategory`、单选弹窗和开关。原生列表与 Compose 白雾分别通过 `layout_location="root"` 铺满窗口，列表保持原生嵌套滚动。左右 20dp 留白放在列表内容 padding 中。上下白雾的覆盖高度分别为实际状态栏或手势区高度加 12dp 羽化，使用纯色透明度渐变。48dp 返回圆形表面的左边缘与列表卡片对齐，24dp 原生箭头经过视觉居中校正。原生大标题使用 SESL 的交叉淡化和位移，返回圆面与紧凑标题的额外淡出依据实际 AppBar 折叠和内容重叠程度计算，淡出区间按紧凑栏实际高度自适应。设置控件与后台播放总开关使用与主页一致的系统动态色角色。偏好列表的固定视口遮罩透明化，分组首末行显式绘制各自圆角，并在底部白雾上方保留 24dp 内容留白。偏好经 `SettingsViewModel` 和 `PrefsStore` 保存。

视觉参数以工程 `AGENTS.md` 中合并后的 One UI 8.5 规范为准，组件包含系统浅色与纯黑模式的预览。实际界面由使用者在设备上确认。实现采用 One UI Design sample-app、根层布局与 Compose 渐变画刷的公开 API。[原生设置示例](https://github.com/tribalfs/oneui-design/tree/main/sample-app) · [Compose 渐变画刷](https://developer.android.com/develop/ui/compose/graphics/draw/brush)

## 安装包与签名

安装包在 [GitHub Releases](https://github.com/BoogiePop-13/VideoLib/releases) 下载，不存入 Git 历史。

当前自用 Release 复用本机 debug 签名。仓库不包含 keystore；不同机器默认生成的签名不同，覆盖安装现有应用需要使用相同的签名。

## 代码结构

- `app/src/main/java/com/local/videolib/data`：MediaStore、偏好、缩略图缓存和选择逻辑。
- `app/src/main/java/com/local/videolib/ui`：媒体库、文件夹、设置及三星编辑器入口。
- `app/src/main/java/com/local/videolib/player`：播放界面、媒体会话、后台播放、画中画和通知。
- `app/src/test`：媒体库及播放器相关测试。

## 第三方组件

项目使用 One UI Design（MIT）、SESL（Apache-2.0）、AndroidX / Jetpack Compose / Media3（Apache-2.0）、[Haze](https://github.com/chrisbanes/haze)（Apache-2.0）和 [Lucide](https://lucide.dev/license) 图标（ISC）。第三方组件继续遵循各自的许可，图标资源保留来源说明。Lucide 的许可全文见 [third_party/lucide.LICENSE](third_party/lucide.LICENSE)。

One UI Design 的许可全文见 [应用内离线许可](app/src/main/assets/licenses/oneui-design.LICENSE)。
