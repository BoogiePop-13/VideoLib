---
title: One UI 风格 Android App 参考
document_type: reusable_android_ui_reference
design_reference: One UI 8.5
reference_implementation: VideoLib
baseline: "0.217"
version_code: 217
language: zh-CN
---

# One UI 风格 Android App 参考

用于设计、实现或审查 One UI 风格的 Android 界面，尤其适合交给 AI 作为重构上下文。页面骨架、状态规则和验收手势可跨项目复用。组件名称、尺寸与依赖版本来自 VideoLib 0.217 的源码及资源，可按受众、布局和基础库调整。继承自 SESL 的样式以实际主题和设备为准。

- [折叠大标题与拖动手感](#3-折叠大标题与拖动手感) · [设置页整体布局](#4-设置页整体布局) · [设置项点击去向](#设置项右侧样式与点击去向) · [关于页](#关于页) · [菜单、表单和对话框](#5-菜单表单和对话框) · [标题与列表的层级](#折叠后的标题与列表是否同层)
- [颜色与材质](#2-颜色材质和轮廓) · [莫奈取色](#莫奈取色) · [手机顶部和底部](#手机顶部和底部怎么处理) · [媒体库组件](#6-案例组件与媒体库布局) · [底部导航药丸](#底部导航药丸的整体动画) · [上方工具药丸](#上方工具药丸的状态与菜单) · [跨层级页面转场](#跨层级页面转场) · [依赖](#9-依赖构建和图标来源)

## 1. 通用风格与应用骨架

### 新页面的实现顺序

1. **先搭页面层级。** 确定页面画布、滚动内容、白雾边缘、标题和悬浮操作。让滚动区域延伸到系统栏背后，由列表的内容 inset 保证首末项可达。顶栏图标、底部药丸和输入控件各自消费安全区。
2. **再定默认状态。** 先实现紧凑标题、普通浏览和一个设置分组，再处理下拉展开、选择、搜索与弹层。使用同一导航状态恢复标题、滚动位置和当前页。
3. **最后加材质与动效。** 用画布和卡片明度差建立层级，让阴影、毛玻璃、白纱各自可调。明确屏幕边缘的渐变、药丸内的模糊和窗口 dim 各覆盖哪里。在滚动、触摸换向和表单切页时优先保持坐标连续。
4. **选定组件来源。** 已依赖 One UI Design／SESL 的项目可沿用其顶栏、偏好行、开关和原生对话框。Compose 内容可以通过互操作接入原生顶栏。纯 Compose 项目可用 Material 3 实现同一结构，并按本文的手势及视觉状态检查结果。
5. **复核两套主题及交互。** 检查浅深色、动态取色开启和关闭、长文本、字体放大、窄屏、横屏、IME 与手势导航。先验证点击和返回，再检查过渡。

### VideoLib 的落地结构

One UI Design 和 SESL 提供原生标题、设置、关于及部分对话框。Jetpack Compose 实现媒体库、药丸、编辑区和播放器控件，Material 3 提供 Compose 的颜色角色、字号层级及基础控件。以下源码相对路径以 VideoLib 仓库为根。

| 页面 | 入口与组件 | 结构 |
| --- | --- | --- |
| 主页「视频／文件夹」 | `MainActivity` → `PlaybackPages` → `VideoLibraryScreen` | 每页原生折叠标题、右上角工具药丸和原生样式滚动条，下方 `HorizontalPager` 承载网格或列表，底部导航与搜索、选择、重命名共用悬浮区域 |
| 文件夹二级页 | `LibraryFolderTransition` → `OneUiCollapsingPage` ＋ `VideosPane` | 自己的原生标题、返回箭头、工具药丸、滚动位置和 Haze 采样，普通浏览时底部无导航，搜索或编辑时按状态显示 |
| 回收站 | `TrashActivity` → `TrashScreen` | 原生折叠标题、返回箭头、右上角选择工具、到期提示、视频列表。编辑状态底部显示恢复和永久删除 |
| 设置主页 | `SettingsActivity` → `OneUiSettingsActivity` ＋ `OneUiSettingsFragment` | 原生 `ToolbarLayout` 和 `PreferenceFragmentCompat`，Compose 绘制边缘白雾和返回圆面 |
| 后台播放与关于 | `BackgroundPlaybackSettingsActivity`、`AboutActivity` | 后台播放沿用原生偏好列表，关于使用原生 `AppInfoLayout`、应用图标、版本、作者、GitHub 和许可入口 |
| 内置播放器 | `PlaybackHostActivity` → `PlayerScreen` ＋ `PlayerControls` | 从媒体库播放时使用同一 Activity 窗口，外部视频由专用播放 Activity 承载。视频画面由 Media3 提供，Compose 绘制控件 |

入口参考见 [AndroidManifest.xml](../app/src/main/AndroidManifest.xml)、[VideoLibraryScreen.kt](../app/src/main/java/com/local/videolib/ui/VideoLibraryScreen.kt) 和 [PlayerActivity.kt](../app/src/main/java/com/local/videolib/player/PlayerActivity.kt)。

## 2. 颜色、材质和轮廓

### 页面画布

| 用途 | 当前值或来源 |
| --- | --- |
| 媒体库浅色画布 | `library_light_canvas = #F1F1F3`，涵盖两个主页标签和文件夹内页 |
| 媒体库深色画布 | `MaterialTheme.colorScheme.surface`，随当前深色取色方案变化。关闭莫奈时为 `#141417` |
| 设置页、后台播放和关于 | `settings_canvas` 来自 One UI 的 `oui_des_round_and_bgcolor`。设置卡片表面来自 `oui_des_background_color` |
| 回收站画布 | `MaterialTheme.colorScheme.surface`。滚动区域由回收站自身提供 Haze 采样 |
| 内置播放器画布 | `#000000`，视频上的标题、时间和进度条主要使用白色 |
| 浅色固定 Compose 主题 | `surface` 和 `background` 为 `#FBFBFE`，`onSurface` 为 `#1B1B1F`。媒体库使用自己的画布覆盖这个通用表面色 |

### 莫奈取色

「设置 → 外观 → 莫奈取色」默认开启。莫奈是 Android 的动态配色，应用读取系统当前提供的色板；设备可根据壁纸生成色板，也可提供用户选定的配色方案。开关控制的是应用采用系统色板还是固定配色，浅色和深色由独立的「深色模式」决定。因此系统当前提供蓝色色板时，开启莫奈的应用也会显示蓝色。Android 12 起提供动态色 API，VideoLib 当前的最低系统版本见第 9 章。 [Android Developers 的动态配色说明](https://developer.android.com/develop/ui/compose/designsystems/material3#dynamic-color-schemes)

#### 色板来源与主题接入

| 模式 | 强调色 `primary / videoLibAccent` | 配对前景 `onPrimary / videoLibOnAccent` |
| --- | --- | --- |
| 莫奈开启，浅色 | `android.R.color.system_accent1_600` | `android.R.color.system_accent1_0` |
| 莫奈开启，深色 | `android.R.color.system_accent1_200` | `android.R.color.system_accent1_800` |
| 莫奈关闭，浅色 | `#0068D0` | `#FFFFFF` |
| 莫奈关闭，深色 | `#85BDFF` | `#002F63` |

- **Compose。** `VideoLibTheme` 按浅深配置加载 `dynamicLightColorScheme()` 或 `dynamicDarkColorScheme()`，并将 `primary` 和 `onPrimary` 明确绑定为上表系统资源，从而与原生 One UI 控件匹配。关闭后改用对应的固定 `lightColorScheme()`／`darkColorScheme()`。
- **原生 One UI／SESL。** `oneUiSettingsTheme()` 选择动态主题 `Theme.VideoLib.Settings` 或固定主题 `Theme.VideoLib.Settings.Fixed`。浅深色由 `values/settings_colors.xml` 和 `values-night/settings_colors.xml` 提供。AppCompat 和 Android 两套 `colorPrimary`、`colorPrimaryDark`、`colorAccent`、`colorControlActivated` 都指向 `videoLibAccent`；原生对话框及后台播放的总开关样式从当前主题取色。

#### 哪些地方取色

| 界面 | 颜色用法 |
| --- | --- |
| 设置与原生控件 | 展开和紧凑标题、返回箭头、滚动条、开启的开关、单选标记与选中项文字、原生对话框按钮，以及使用原生样式的加载指示器使用当前强调色或主题派生色 |
| 媒体库与回收站 | 顶部工具图标、媒体选择圆、选中行反馈、续播进度及滚动条使用主题强调色；底部导航选中标签和玻璃菜单选中项用适合浅玻璃的强调色。文件夹列表开启莫奈时，名称直接用主强调色，数量用同色系较淡的一阶。关闭时回到中性文字色 |
| 画布与播放页 | 媒体库浅色画布固定为 `#F1F1F3`。设置沿用 One UI 主题的画布和卡片资源，深色媒体库和回收站的画布读取当前 Compose `surface`。播放器以黑色画布和白色视频叠层文字为主，普通药丸标签和有明确含义的动作色按各自组件取色 |

**玻璃上的对比度。** `glassAccent()` 以黑色内容、`79%` 白色叠层和 `6%` 黑色选中层叠加后的亮度作为保守基准。按顺序尝试强调色和配对前景色。两者都太浅时按比例降低强调色的 RGB，保留颜色倾向。目标对比度为文字 `4.5∶1`、图标 `3∶1`。返回箭头和工具图标随玻璃底渐显，在材料进度 `38%–62%` 之间从原强调色过渡到玻璃上的可读色。导航选中块的灰阶底仍由共享选中层提供，取色用于选中标签文字。 [GlassAccent.kt](../app/src/main/java/com/local/videolib/ui/components/GlassAccent.kt) · [LibraryTabPill.kt](../app/src/main/java/com/local/videolib/ui/components/LibraryTabPill.kt)

#### 开关如何保存和刷新

1. 「莫奈取色」开关更新 `SettingsViewModel`，由 `PrefsStore` 把布尔值存到本地 `monet_colors_enabled`。Compose 订阅此偏好，重新计算主题。
2. 原生设置页先让滑块完成过渡，再按最新偏好应用主题。等待时间为 `300 ms × 系统动画时长比例 + 32 ms`。系统动画关闭时走下一次主线程调度，快速连点以最后一次状态为准。
3. 原生 Activity 在主题资源确实变化时重建，以便列表、控件和随后打开的对话框读取同一色板。内容页的原生顶栏随 Compose 的强调色和画布变化重新创建主题宿主。

复用时用同一套语义色绑定 Compose 和原生控件。验收可按「浅色／深色 × 莫奈开启／关闭」四种组合，核对设置标题、开关、弹窗选中项、库页工具图标以及白纱上的标签。定位现有用例见 [SettingsDynamicColorsTest.kt](../app/src/test/java/com/local/videolib/ui/settings/SettingsDynamicColorsTest.kt)、[SettingsAppearanceTest.kt](../app/src/test/java/com/local/videolib/ui/settings/SettingsAppearanceTest.kt) 和 [LibraryAccentTest.kt](../app/src/test/java/com/local/videolib/ui/components/LibraryAccentTest.kt)。

实现见 [Theme.kt](../app/src/main/java/com/local/videolib/ui/theme/Theme.kt)、[原生主题](../app/src/main/res/values/themes.xml)、[浅色颜色资源](../app/src/main/res/values/settings_colors.xml)、[深色颜色资源](../app/src/main/res/values-night/settings_colors.xml)、[OneUiSettingsActivity.kt](../app/src/main/java/com/local/videolib/ui/settings/OneUiSettingsActivity.kt) 和 [PrefsStore.kt](../app/src/main/java/com/local/videolib/data/PrefsStore.kt)。

### 三种独立的画面处理

| 层 | 当前实现 | 适用位置 |
| --- | --- | --- |
| 毛玻璃采样 | Haze 模糊半径 `20 dp`，噪点系数 `0`，透明模糊底，额外铺 `79%` 白色。这个值等于 `40%` 白底与 `65%` 白纱的合成值 | 导航、工具、编辑、搜索、播放器药丸和使用 Haze 的菜单 |
| 系统栏白雾 | 在实际系统栏附近用页面画布色渐隐。上下范围、透明度节点与布局见[手机顶部和底部怎么处理](#手机顶部和底部怎么处理) | 设置、库页与回收站的上下边缘 |
| 原生对话框毛玻璃 | 保留 SESL 窗口背景的轮廓和内边距。从宿主窗口取样，经 `RenderEffect` 使用等效 `20 dp` 模糊，再盖上 `79%` 的浅色或深色叠层。采样不可用时使用原生底 | 单选、设置确认、回收站确认及部分其他原生对话框 |

通用药丸默认阴影 `10 dp`，选中内层为黑色 `6%`。主界面右上角 `5 dp`、文件夹内页右上角和返回圆面 `0 dp`。回收站和播放器有各自的覆盖值。画面的采样源用 `hazeSource`，药丸和菜单用 `hazeEffect`，布局时将控件放在采样层之外，避免叠影。文件夹转场的两页各有自己的 `HazeState`。

`ContinuousRoundedShape` 保留圆弧主体，只在直边与圆弧连接区域平滑过渡。通用 Compose 主题五级圆角为 `4 / 8 / 12 / 16 / 28 dp`。定高药丸通常取半高圆角，`ContinuousPillShape` 在等宽高时使用正圆。新组件优先使用实际所属的轮廓和阴影规则。

来源见 [LibraryPillSurface.kt](../app/src/main/java/com/local/videolib/ui/components/LibraryPillSurface.kt)、[OneUiSettingsGlass.kt](../app/src/main/java/com/local/videolib/ui/settings/OneUiSettingsGlass.kt)、[OneUiDialogGlass.kt](../app/src/main/java/com/local/videolib/ui/components/OneUiDialogGlass.kt) 和 [ContinuousRoundedShape.kt](../app/src/main/java/com/local/videolib/ui/components/ContinuousRoundedShape.kt)。

### 手机顶部和底部怎么处理

**使用全屏内容，给固定控件单独留出安全区。** 媒体库、文件夹、回收站和设置的滚动区域铺到窗口边缘。列表静止在起点时，顶部内容从实际 AppBar 底边开始，往上滚时可以经过它背后。固定的标题和返回按钮按系统状态栏与挖孔区域定位，列表末尾、浮动药丸和输入框各自计算底部留白。

| 位置 | 范围和绘制方式 | 视觉作用 |
| --- | --- | --- |
| 顶部状态栏附近 | 铺满页面宽度，高度为当前状态栏 inset 加 `12 dp`。从屏幕顶缘向内容区，等距不透明度节点为 `94 → 84 → 74 → 64 → 44 → 24 → 0%` | 滚入状态栏附近的列表内容逐渐融入画布，时钟等由系统绘制。标题、返回箭头和顶栏工具药丸在白雾前方 |
| 底部导航栏附近 | 铺满页面宽度，高度为当前导航栏 inset 加 `12 dp`。从屏幕底缘向内容区，等距不透明度节点为 `98 → 84 → 74 → 64 → 44 → 24 → 0%` | 手势条或导航按钮周围与页面背景连续衔接。内容可滚入渐隐区，悬浮操作留在手势区上方 |

上下都用当前页面画布色做透明渐变，模糊和噪点均为零。相应 inset 为零时该边的白雾高度也为零。白雾位于滚动内容之上、固定顶栏之下，按浅深主题调色。药丸的毛玻璃在各自轮廓内独立采样。折叠标题在内容进入紧凑顶栏的前 `12 dp` 内快速淡出。设置、后台播放、媒体库及回收站复用这套边缘叠层。

- **列表末端与底部药丸。** 设置列表底部在白雾范围之外再留 `24 dp`，最后一张「关于」卡片下面继续显示页面画布。媒体库底部导航和编辑药丸、回收站编辑药丸均以实际导航栏 inset 为基准，再上留 `12 dp`。媒体列表和网格另留末端滚动空间，使末项有位置展示在悬浮控件上方。
- **键盘避让。** 媒体库的搜索和重命名输入药丸跟随 IME inset。新建文件夹、移动和复制的表单在独立对话框内处理安全区与键盘，主页「视频／文件夹」导航保持按导航栏 inset 定位。退出输入后，底部控件按当前页面状态恢复。
- **播放页。** 视频铺满窗口。控制栏出现时显示系统状态栏，控制栏收起时隐藏状态栏，退出播放时恢复。顶栏使用忽略可见性的状态栏 inset，避免状态栏出现时标题和工具跳位。底部进度与药丸按导航栏 inset 放置，横屏同时避让左右系统栏。进度条拖动和画面横滑的预览引用同一个底部布局高度。
- **复用检查。** 用浅色、深色、手势导航、三键导航和横屏检查底色、安全区与首末项点击。打开搜索、重命名和新建文件夹验证跟随键盘的是当前输入控件，再切换播放控制栏查看顶部标题位置是否稳定。

实现见 [OneUiSettingsGlass.kt](../app/src/main/java/com/local/videolib/ui/settings/OneUiSettingsGlass.kt)、[OneUiSettingsLayout.kt](../app/src/main/java/com/local/videolib/ui/settings/OneUiSettingsLayout.kt)、[VideoLibraryScreen.kt](../app/src/main/java/com/local/videolib/ui/VideoLibraryScreen.kt)、[TrashScreen.kt](../app/src/main/java/com/local/videolib/ui/TrashScreen.kt)、[PlayerActivity.kt](../app/src/main/java/com/local/videolib/player/PlayerActivity.kt) 和 [PlayerControls.kt](../app/src/main/java/com/local/videolib/player/PlayerControls.kt)。

## 3. 折叠大标题与拖动手感

### 可复用交互

设置页和主页初次打开时显示紧凑标题，有封面的文件夹内页进入时直接展开。从列表中段向下拖或快速甩动，这次手势只负责把列表带回顶部。要重新展开大标题，先松手，再从已经到顶的列表开始一次新的下拉。手指反向上推时先收回大标题，再把滚动交给列表。标题收回后继续上推，首项开始进入紧凑顶栏。小标题此时在原位快速淡出。列表惯性到顶时保持紧凑。已经通过顶部下拉展开的标题，松手后由原生 AppBar 吸附到端点。

| 测试手势 | 应看到、感到什么 |
| --- | --- |
| 页面处于紧凑态且列表在顶部时轻轻下拉 | 紧凑标题开始展开，首行随之下移，列表本身仍在起点 |
| 还按着手指，改成向上推 | 标题跟随反向移动，无需抬手重来，首行随回收归位 |
| 大标题半开时松手 | 原生 AppBar 根据当前状态吸附到端点 |
| 从列表中段向下拖过顶部，以及松手靠惯性滑到顶部 | 都只回到列表起点，小标题恢复，保持紧凑。已经到顶时重新下拉才展开 |
| 大标题收回后继续上推 | 小标题随内容滑入前 `12 dp` 完成淡出。返回箭头和工具保持固定，玻璃材质按原有节奏渐显 |
| 空列表、横屏、带挖孔或不同导航方式 | 空态仍接收拖动。标题和首项保持对齐，角落可点击区域落在安全区 |
| 从展开的主页进入子页再返回 | 恢复主页进入子页前的标题与滚动上下文 |

### 可折叠大标题的统一尺寸

主页「视频／文件夹」、文件夹内页、回收站、设置及后台播放二级设置的展开区域统一比 SESL 原生高度**缩短 15%**。可展开窗口的标题区按 `当前窗口的原生展开高度 × 0.85` 计算，包含大标题、副标题和工具栏。系统栏安全区单独计算，紧凑栏仍由 SESL 测量。「关于」页的应用名属于静态应用信息布局，详见[关于页](#关于页)。

以本项目核对的竖屏手机为例，分辨率为 `1440 × 3120 px`，密度为 `3.75 px/dp`。状态栏 `124 px`、底部手势区 `56 px` 均显示时，可用窗口高为 `784 dp`。该窗口的 SESL 原生展开比例为 `0.38`，所以原生展开区域约 `298 dp`，缩短后的区域约 **253 dp**（`784 × 0.38 × 0.85`）。文件夹封面从屏幕顶端计，含状态栏约 **286 dp**。换设备或调整窗口后，按该窗口的 SESL 比例重新计算。 [共用高度参数](../app/src/main/java/com/local/videolib/ui/settings/OneUiSettingsLayout.kt) · [标题布局与尺寸回归](../app/src/test/java/com/local/videolib/ui/components/OneUiCollapsingPageTest.kt)

### 文件夹内页的封面大标题

普通浏览且文件夹有代表视频时，展开大标题会显示满宽封面。封面使用与文件夹卡片相同的本地视频缩略图，沿用仓库的缓存与异步加载。画面从状态栏后方铺到 AppBar 底边，第一行内容紧接其下。上沿的暗色渐变衬托系统图标。内页大封面、外部网格卡片和列表缩略图共用封面玻璃。从图片垂直中线开始只采样该张封面，单层渐变模糊沿竖直方向等距设置 64 个控制点，按缓入曲线 `CubicBezierEasing(0.563f, 0f, 1f, 1f)` 计算各点的强度，相邻点之间按距离线性插值。模糊半径从中线的 `0 dp` 增加到整张封面高度 75% 处的约 `2 dp`，在下沿达到 `8 dp`。此半径只用于封面，工具按钮沿用 `20 dp`。同一区域铺一层黑色渐变，从中线完全透明过渡到底边 `20%` 不透明度，保留封面原有色彩。文件夹名用 `30 sp` 白色半粗体，视频数量用 `15 sp`，两行居中、相距 `4 dp`，数量行距封面底边 `22 dp`。 [共用封面玻璃](../app/src/main/java/com/local/videolib/ui/FolderCoverImage.kt)

打开有封面的文件夹时直接展开，从播放器返回时恢复离开前的折叠状态。上推收拢后，重新从列表顶部下拉可让封面和返回圆面、右上工具药丸的背景随进度渐显。工具栏保持在状态栏下方的安全区域，展开空间在它下方增长。上推时标题文字先淡出，再由原生紧凑栏接回标题。展开时拖动右侧滑块，首次有效位移触发原生标题收拢动画，列表紧贴封面下沿，收完再定位到最新拖动位置。封面充分展开时状态栏用浅色图标，折叠后恢复当前主题。空文件夹默认紧凑，空文件夹、搜索和编辑状态采用原生纯色大标题。封面还未载入时使用同尺寸的主题色底，列表位置保持稳定。 [文件夹封面结构](../app/src/main/java/com/local/videolib/ui/FolderExpandedCover.kt)

### VideoLib 的实现与阻尼来源

1. **原生 AppBar 持有唯一的垂直偏移。** 设置根节点用 One UI Design 的 `ToolbarLayout`（`app:expanded="false"`）。内部 SESL `AppBarLayout` 处理触摸嵌套滚动、惯性、端点吸附和大小标题切换。共用布局通过 `seslSetCustomHeightProportion` 设置展开高度，工具栏、文件夹封面底边和首项都跟随同一 AppBar。页面整屏横移使用的 `256 ms` 与排列切换封面变形使用的 `dampingRatio = 0.78` 适用于各自的动画。移植时若更换组件库，需要重新检查慢拖、释放和反向换手感。 [One UI Design sample-app](https://github.com/tribalfs/oneui-design/tree/main/sample-app) · [AndroidX CoordinatorLayout](https://developer.android.com/reference/androidx/coordinatorlayout/widget/CoordinatorLayout)
2. **原生偏好列表接通完整的嵌套滚动。** `SettingsPreferenceHost` 实现 `NestedScrollingParent3`，把开始、接受、预滚动、滚动与剩余位移、预 fling、fling、结束转发给实际的 `CoordinatorLayout`，保留触摸和非触摸类型以及共享的 `consumed` 数组。慢拖与松手归位也依赖这条链路。共享顶栏在触摸嵌套滚动开始时记录列表是否已到顶。只有从顶部开始的触摸手势可以把向下的剩余位移交给大标题，列表惯性只负责返回起点。已经从顶部开始展开后，同一次拖动仍可反向收回。
3. **每次布局都让首项跟随原生 AppBar 底边。** 设置列表的顶部 padding 取 `max(0, AppBar 底边的窗口坐标 - 列表起点的窗口坐标)`。顶栏 offset 改变、内容重排和绘制前都可刷新。应用列表新 padding 后，同步用 `offsetChildrenVertical(topDelta)` 移动旧行的坐标，防止慢拖时有一帧脱节，或反向拖动时列表提前消费位移。横向 inset 在测量首行之前写入。
4. **Compose 内容接入同一条机制。** 媒体库、文件夹和回收站用 `OneUiCollapsingPage`，通过 `rememberNestedScrollInteropConnection()` 将 Compose 滑动交给原生顶栏。列表头占位 `OneUiHeaderSpacer` 在测量阶段读取 AppBar 底边，尚未测量时使用原生 action bar 高度作为初值。空态 `OneUiEmptyContent` 也接入垂直手势。采用纯 Compose 的项目可用 Material 3 `LargeTopAppBar` 和 `exitUntilCollapsedScrollBehavior()` 搭配父级 `nestedScroll`，然后按上表校验交互。 [Android Developers 的 Compose 顶栏](https://developer.android.com/develop/ui/compose/components/app-bars)
5. **紧凑标题和悬浮控件分别计算透明度。** 保留 SESL 的大／小标题过渡。列表进入紧凑工具栏的前 `12 dp` 内，小标题在原位从完整文字透明度降到零，回到顶部时反向恢复。返回圆面和工具药丸仍按 `折叠进度 × 工具栏与内容的重叠比例` 渐显。设置页的各个阶段见[标题与列表的层级](#折叠后的标题与列表是否同层)一节。

调试手感时，顺序是检查嵌套滚动的开始／结束与剩余量，再检查首行与 AppBar 的位置差，最后检查库的惯性和吸附。给标题单独加跟手动画会引入第二套位置来源，容易让边界附近出现迟滞。自动化入口为 `SettingsHeaderLayoutTest` 的小幅下拉、上推恢复首行、重复绑定和 inset 用例，以及 `SettingsGlassGeometryTest` 的折叠和内容重叠用例。上表的触感项仍需实机确认。

实现见 [OneUiSettingsLayout.kt](../app/src/main/java/com/local/videolib/ui/settings/OneUiSettingsLayout.kt)、[OneUiSettingsGlass.kt](../app/src/main/java/com/local/videolib/ui/settings/OneUiSettingsGlass.kt)、[activity_oneui_settings.xml](../app/src/main/res/layout/activity_oneui_settings.xml)、[OneUiCollapsingPage.kt](../app/src/main/java/com/local/videolib/ui/components/OneUiCollapsingPage.kt) 和 [SettingsHeaderLayoutTest.kt](../app/src/test/java/com/local/videolib/ui/settings/SettingsHeaderLayoutTest.kt)。

## 4. 设置页整体布局

### 可复用结构

用单一纵向列表承载所有设置分组。分组名放在页面底色上，每组的设置项共享一张圆角卡片。开关行展示即时状态和必要的说明，单选行展示当前值，带子页的设置行保留单独的导航入口。长列表的首行和末行通过内边距留出系统栏空间，滚动内容仍延伸到栏区背后。返回按钮随卡片边缘定位，标题与按钮保持固定间隔。

```text
窗口前层   系统状态栏与导航手势区
           透明原生 AppBar  ─  返回箭头、紧凑／展开标题
           边缘白雾叠层    ─  只在系统栏附近渐隐、允许触摸穿透
           可滚动偏好列表
             分组名        ─  露出页面底色
             ╭ 选项行     ╮
             │ 组内分隔线 │
             ╰ 最后一行   ╯
             下一组……
             「关于」单行完整圆角卡片
             底部留白      ─  露出页面底色
窗口背层   页面画布
```

### 折叠后的标题与列表是否同层

**标题和列表共用页面画布，分层绘制。** 以「设置」为例，紧凑标题和返回箭头位于透明的固定 AppBar，列表可从其后方滚过。浅色模式下，标题与分组名周围露出同一浅灰底，选项卡片的白底只覆盖对应卡片。

- **列表在顶部。** 「设置」在返回箭头右侧完整显示，首个分组从工具栏下沿开始，返回区只显示箭头。
- **从列表中段回到顶部。** 手指向下拖，列表回到起点，保持紧凑。松手后在顶部再次下拉才展开大标题。反向上推时，标题先收回，首项跟随工具栏下沿。
- **收回后继续上推。** 内容进入顶栏的前 `12 dp` 内，「设置」小标题在原位快速淡出。返回箭头保持固定，圆形毛玻璃底依原有重叠比例渐显。回到顶部时标题反向恢复。
- **状态栏区域。** 顶部白雾覆盖列表，位于标题与返回箭头下方。其范围是实际状态栏高度加 `12 dp` 羽化。白雾的范围与小标题淡出的距离独立计算。

验收时从列表中段向下拖到顶部，确认标题保持紧凑。松手后重新下拉展开，再向上推收回。内容进入顶栏后应先看到文字快速淡出，返回圆面接着按原进度渐显。 [OneUiSettingsLayout.kt](../app/src/main/java/com/local/videolib/ui/settings/OneUiSettingsLayout.kt) · [OneUiSettingsGlass.kt](../app/src/main/java/com/local/videolib/ui/settings/OneUiSettingsGlass.kt)

### VideoLib 的窗口、尺寸和对齐

| 层或组件 | 当前实现 |
| --- | --- |
| 宿主 | `OneUiSettingsActivity` 使用原生 `ToolbarLayout`。列表和玻璃叠层是同级全窗口容器，`FullWindowContentBehavior` 按窗口测量，固定顶栏另接系统栏和挖孔安全区。上层装饰不截获触摸 |
| 标题与返回 | 标题采用原生展开和紧凑样式，展开高度、字号由 SESL 主题确定。返回热区和圆面直径 `48 dp`，箭头图标按 `24 dp` 配置。紧凑标题在圆面外侧留 `8 dp`。展开／紧凑标题和返回箭头都使用当前可读的强调色 |
| 整组占位 | 卡片边缘按原生滚动条拇指实际可见像素定位。用半峰值透明度确定边缘，再叠加设备左右 inset。依照同一条边对齐返回按钮和顶栏内边距，避免横屏或滚动条更换时分离 |
| 颜色和圆角 | 设置画布为 `oui_des_round_and_bgcolor`，卡片为 `oui_des_background_color`。每张卡片跟随实际行绘制，首末行分别封上角和下角，单行封四角。分割线和圆角数值继承原生资源，分组标题和底部留空使用页面画布 |
| 滚动和边缘 | RecyclerView 允许内容进入 padding。上边距跟随 AppBar 底边，底部额外保留白雾范围及 `24 dp` 空间。有系统栏时白雾范围为实际 inset 加 `12 dp`。原生拇指采用主题强调色并支持拖拽 |
| 开关反馈 | 开关本体去除点击波纹，仍保留原生滑块和可访问状态。深色、莫奈在滑块完成后刷新主题。延时基于 `300 ms` 动画时长及系统动画比例，另留 `32 ms`；系统动画关闭时直接调度刷新。快速连点以最后一次状态为准 |

### 设置项右侧样式与点击去向

**设置列表的行尾统一省略右箭头 `›`，包括进入二级页的行。** 右侧只放实际控件，例如开关。单选项的当前值、权限状态等由行内摘要提供。顶部原生返回箭头独立于设置行，继续提供返回上一级的操作。

**「竖线＋总开关」表示这一行同时有二级页入口和总开关。** 以「后台播放」为例，点击竖线左侧的标题或摘要进入二级页，点击右侧滑块直接切换总开关。用 `SeslSwitchPreferenceScreen` 保留这两个独立的点击区域和无障碍语义。

- **只进入二级页。** 像「关于 VideoLib」这样只承担导航的行，整行点按进入子页，行尾留空。
- **在当前页完成选择或确认。** 「视图模式」「排序方式」「进度拖动」打开单选弹窗，「清除播放进度」「清理缩略图缓存」打开确认弹窗。
- **直接开关、系统入口和状态行。** 普通开关直接切换。「媒体访问权限」打开 Android 应用信息页，「本机视频」仅显示状态。

同组项目之间的横向细线用于分隔各行。行内的竖线专用于分开二级页入口和总开关两个点击区域。

| 交互 | 选用条件 | 行内反馈 |
| --- | --- | --- |
| 直接开关 | 单一启用或停用状态 | 显示滑块，点击后立即反馈状态 |
| 单选弹窗 | 少量互斥选项，每项可以用短标签说明 | 行内摘要显示当前值，点选后保存并关闭弹窗 |
| 确认弹窗 | 清除数据等需要用户确认后才执行的动作 | 写明影响，提供取消与具体动作 |
| 二级页＋总开关 | 需要独立管理一组子项，同时支持从设置主页快速启停 | 竖线左侧进入二级页，右侧切换总开关 |
| 单独的二级页入口 | 一个主题需要完整信息页或一组子设置 | 整行点按进入有自身标题和返回入口的页面，行尾留空 |
| 系统入口或只读信息 | 由系统管理的配置用系统入口，状态由只读行展示 | 系统入口有点击反馈，只读行仅更新摘要 |

#### VideoLib 设置主页逐项对照

| 分组 | 设置项 | 点击后的去向 |
| --- | --- | --- |
| 媒体库 | 视图模式 `view_mode` | 原生单选弹窗，可选三列网格、两列网格或列表 |
| 媒体库 | 排序方式 `sort` | 底部原生单选弹窗，可选最近修改、名称、大小或时长。与媒体库「更多 → 排序」共用 |
| 媒体库 | 显示隐藏文件夹 `show_hidden` | 直接切换开关 |
| 外观 | 深色模式 `dark_mode` | 直接切换开关，滑块完成过渡后应用主题 |
| 外观 | 莫奈取色 `monet_colors` | 直接切换开关，滑块完成过渡后刷新颜色。详见[莫奈取色](#莫奈取色) |
| 播放 | 使用三星视频播放器 `samsung_video_player` | 直接切换开关。开启后，依赖内置播放器的其余播放设置变灰，已保存的值保留 |
| 播放 | 后台播放 `background_playback` | 竖线左侧进入「后台播放」二级页，右侧滑块直接切换总开关 |
| 播放 | 自动小窗播放 `pip` | 直接切换开关，控制自动进入画中画 |
| 播放 | 长按 2 倍速 `long_press_speed` | 直接切换开关 |
| 播放 | 滑动预览 `seek_preview` | 直接切换开关 |
| 播放 | 进度拖动 `scrubbing` | 原生单选弹窗，设置画面滑动的进度灵敏度，可选「标准」或「精细」 |
| 数据与存储 | 清除播放进度 `resume` | 原生确认弹窗，确认后清除已记录的视频播放位置。暂无记录时置灰 |
| 数据与存储 | 清理缩略图缓存 `cache` | 原生确认弹窗，确认后清理缓存。暂无缓存或正在清理时置灰 |
| 权限 | 媒体访问权限 `permission` | 打开 Android 的 VideoLib 应用信息页，由系统提供权限管理 |
| 权限 | 本机视频 `visibility` | 只读，摘要展示当前视频可见范围 |
| 关于 | 关于 VideoLib `about` | 进入「关于」二级页。设置主页入口是独立的单行圆角卡片 |

#### 二级页里的后续操作

- **后台播放。** 复用同款折叠标题及分组列表。页首 `SwitchBarPreference` 与设置主页右侧的总开关联动，下方三个独立开关分别控制从播放页返回、返回桌面、熄屏后是否继续播放。总开关关闭时三项置灰。
- **关于。** 进入独立的应用信息概览，顶栏、底部按钮与布局细节见[关于页](#关于页)。

设置数据通过 `SettingsViewModel` 和 `PrefsStore` 共享。应用默认开启莫奈、自动小窗、长按倍速与滑动预览，默认关闭三星播放器、精细拖动和后台播放。单选、确认和转场的规格见第 5 章和第 8 章。

实现见 [设置主列表](../app/src/main/res/xml/oneui_settings.xml)、[单选选项](../app/src/main/res/values/oneui_settings_arrays.xml)、[OneUiSettingsFragment.kt](../app/src/main/java/com/local/videolib/ui/settings/OneUiSettingsFragment.kt)、[后台播放子页布局](../app/src/main/res/xml/oneui_background_playback.xml)、[OneUiBackgroundPlaybackFragment.kt](../app/src/main/java/com/local/videolib/ui/settings/OneUiBackgroundPlaybackFragment.kt)、[AboutActivity.kt](../app/src/main/java/com/local/videolib/ui/settings/AboutActivity.kt) 和 [PrefsStore.kt](../app/src/main/java/com/local/videolib/data/PrefsStore.kt)。

### 关于页

从「设置 → 关于 VideoLib」整行进入独立的 `AboutActivity`。页面用 One UI Design 的 `AppInfoLayout`，全屏画布复用设置页的 `settings_canvas`。以 0.192 竖屏截图为例，顶栏两侧放返回和信息图标，应用名放在页面上部的信息区。中间留出空间，底部把两个操作按钮放在手势区上方。

```text
‹ 返回                                 ⓘ 应用信息

                   应用图标
                    视频库
                  版本 0.192
              作者：白毛不吃折耳根


                  [ GitHub ]
               [ 图标与开源许可 ]

                  系统手势区
```

| 区域 | 布局与行为 |
| --- | --- |
| 左上角返回 | 由 `AppInfoLayout` 的原生顶栏提供，返回设置。设置内页进入用 `260 ms`，返回用 `240 ms`，见[跨层级页面转场](#跨层级页面转场) |
| 右上角信息图标 | 原生 `AppInfoLayout` 的 `ⓘ` 入口。点击打开 Android 中当前应用的「应用信息」，由系统管理应用详情 |
| 应用图标和名称 | 使用包的启动图标，应用给图标设置 `72 × 72 dp` 的绘制范围、图标到名称间距 `16 dp`。应用名读取包标签，竖屏的 One UI 默认样式是居中粗体 `34 sp` |
| 版本和作者 | 版本从已安装包读取 `versionName`，截图中的 `0.192` 来自当时安装的版本。作者来自 `about_author`。两行依次居中，使用原生次级文字色与 `13 sp` 样式 |
| 底部按钮 | 「GitHub」在上，「图标与开源许可」在下，两行同宽居中。按钮继承 One UI 实底胶囊样式，主题声明文字 `17 sp`、圆角 `26 dp`。实际宽度由容器与按钮文案共同测量，截图约为屏宽六成 |

- **GitHub。** 通过 `ACTION_VIEW` 把作者个人主页交给系统打开。设备没有可处理的应用时显示提示。 [作者的 GitHub 主页](https://github.com/BoogiePop-13)
- **图标与开源许可。** 在当前页打开原生信息弹窗，正文列出各依赖和图标许可，附上随包提供的 One UI Design MIT 许可原文。弹窗复用毛玻璃与白纱，点「完成」收起，许可内容可离线阅读。
- **视觉与适配。** 页面启用 Edge-to-Edge，设置画布延伸到系统栏。竖屏用原生可滚动布局承载上方信息和底部操作，横屏的库资源将两组内容分到左右。中性文字和按钮色由主题提供。更新状态设为 `NotUpdatable`，页面保留应用身份、作者和这两个操作入口。 [One UI Design 的 AppInfoLayout 源码](https://raw.githubusercontent.com/tribalfs/oneui-design/main/lib/src/main/java/dev/oneuiproject/oneui/layout/AppInfoLayout.kt)

复用时从应用包读取名称、图标和版本，以当前项目资源提供作者、主页与许可正文。验收从设置进入，依次核对系统应用信息、GitHub 个人主页、离线许可和返回动画。

实现见 [AboutActivity.kt](../app/src/main/java/com/local/videolib/ui/settings/AboutActivity.kt)、[activity_about.xml](../app/src/main/res/layout/activity_about.xml)、[文案和图标尺寸](../app/src/main/res/values/about.xml)、[应用入口与标签](../app/src/main/AndroidManifest.xml) 和 [AboutNavigationTest.kt](../app/src/test/java/com/local/videolib/ui/settings/AboutNavigationTest.kt)。

## 5. 菜单、表单和对话框

### 按任务选择容器

| 用户要做的事 | 推荐容器 | 锚点和背景 |
| --- | --- | --- |
| 展开与当前工具组相关的操作 | 锚定变形菜单 | 原药丸展开为菜单，收回时还原。背景保持原亮度 |
| 编辑时从「更多」选动作，或快速调整媒体参数 | 独立锚定菜单 | 从触发点附近弹出，编辑药丸继续显示。背景保持原亮度 |
| 在几个离散选项中选一项 | 原生单选对话框 | 沿用平台／库的布局、选中态、取消和窗口 dim。可接应用的玻璃表面 |
| 确认清理、恢复或永久删除 | 原生确认对话框 | 单独的确认步骤及取消按钮，说明对象数量和影响。窗口 dim 与玻璃材质分别设置 |
| 输入信息、挑选位置 | 固定外框的底部表单 | 使用系统栏和 IME 安全区，内部页面切换时保持外框稳定 |
| 查看详情、管理章节和轨道、查看批量结果 | 独立居中面板 | 内容较多时内部滚动。面板外区域沉浸式显示，是否支持关闭由业务状态决定 |
| 请求系统授权、打开分享或文件选择器 | Android 原生系统表面 | Android 与目标应用提供样式和选项，应用提供意图、文件 URI 与授权请求 |

这些容器的交互分别确定锚点、返回层级、背景 dim、背景采样和焦点。毛玻璃影响面板范围内的内容，dim 控制窗口其余区域，两项可以同时使用。对话框保留返回和可访问性语义，前景、遮罩与触摸拦截分别定义。

### 弹窗圆角

应用内菜单、底部表单、居中信息面板和 SESL 对话框共用 `library_popup_corner_radius`，外圆角为 **26 dp**。Compose 弹窗用 `ContinuousRoundedShape` 保留圆弧主体，只柔化直边与圆弧的交界。SESL 对话框由原生背景绘制轮廓，主题尺寸与紧凑窗口的尺寸资源都指向同一个值。系统授权、系统分享和文件选择器沿用 Android 提供的外观。 [弹窗尺寸资源](../app/src/main/res/values/popup_dimens.xml) · [SESL 平滑圆角实现](https://github.com/tribalfs/sesl-androidx/blob/sesl-androidx-sesl8/appcompat/appcompat/src/main/java/androidx/appcompat/util/SeslShapeDrawable.java#L37)

菜单从药丸变形时，圆角从源药丸的尺寸过渡到 `26 dp`，同一轮廓用于玻璃、裁切和阴影。内嵌选中层与按压反馈按同心圆角处理，菜单内缩 `8 dp` 时内圆角为 `18 dp`。

### A. 贴着工具的浮动菜单

- **右上角药丸变形。** `LibraryDropdownMenu` 配 `PillMenuMorph`，计算时把触发药丸和目标菜单转换到相同的坐标系。形状、边界和阴影在同一个表面内插值。展开 `260 ms`、收起 `210 ms`，用 `FastOutSlowInEasing`。展开圆角为 `26 dp`，媒体库右上角「更多」的展开宽度为 `155 dp`，列表项和点状分隔线左右各留 `18 dp`，菜单内部纵向留白 `8 dp`。可用窗口宽度不足时按安全区收窄。原图标到进度 `0.35` 时淡完，菜单内容从 `0.30` 开始进入，接近稳定态（进度大于 `0.97`）才接收点击。关闭后回到同一触发区域。应用同一层轮廓与毛玻璃可避免原药丸先消失再看到菜单。
- **编辑药丸上方的独立「更多」。** `MediaManagementMenu` 使用 `AbovePillMenuPositionProvider`。编辑药丸「更多」的展开宽度为 `155 dp`，卡片下缘与药丸上缘相距 `12 dp`。弹窗窗口和动画层在卡片外预留透明阴影空间，底部留白受这段间距限制。宽度和对齐按实际卡片计算，点击阴影区域可关闭菜单。可用高度取锚点与顶部安全区之间的空间，项目过多时内部滚动。缩放从 `0.8` 到 `1` 用 `180 ms`，淡入用 `120 ms`。单选和多选展示各自有效的动作，重命名和视频详情只在适用时出现。播放器的倍数、适应方式也使用上方锚定菜单。
- **入口转接。** 媒体库「更多」中的「排序」是一项，项目高 `44 dp`、横向内边距 `22 dp`。排序项下用直径 `1.5 dp`、间距约 `4 dp` 的圆点分割。点击时原锚定菜单开始收起，底部原生排序对话框随即打开。其它动作根据交互需要等待菜单收起后再执行，避免叠加两个可操作表面。

### B. 原生单选、确认和进行中

- **单选。** 媒体库与设置的「排序」共用 `createSortChoiceDialog` 及存储值，使用底部原生单选布局。视图模式、进度灵敏度走 `OneUiListPreferenceDialogFragment`。当前选项可见。点选提交与关闭，取消保留原值。对话框使用原生轮廓和统一圆角，行高、侧边距与按钮按原生主题适配窗口。
- **确认。** 回收站的恢复、永久删除与相关媒体确认使用 `MediaActionDialogs`。恢复和永久删除跟随同一个外框和按钮布局。底部留白取 `trash_edit_pill_bottom_spacing`（`12 dp`），使底层编辑药丸被覆盖。设置的清理等确认沿用原生布局。系统若还需媒体权限，由下一步系统授权表面处理。
- **材质。** `useOneUiDialogGlass()` 复用原生窗口背景的轮廓和边距，关闭 SESL 自带的背景模糊，通过 `PixelCopy` 从宿主窗口采样，再用 `RenderEffect` 做等效 `20 dp` 模糊并合成 `79%` 叠层。浅色用白色，深色取原生主题背景色；采样不可用时用原生底。原生窗口 dim 仍按主题生效。弹窗外变暗时，弹窗自己按独立前景层显示。
- **进行中。** 简单等待使用原生忙碌对话框，加载图标 `40 dp`，处理中不可取消。需要展示进度、结果或允许取消的批量任务走面板分支，按任务状态提供控制。

### C. 底部表单与内页选择

`DestinationForm` 用于新建文件夹、移动和复制。卡片底部对齐，叠加安全区、输入法以及额外 `12 dp` 内侧留白。左右窗口边距 `24 dp`、最大宽 `560 dp`、高为 `min(300 dp, 可用高度)`。容器圆角 `26 dp`、内控件圆角 `14 dp`、水平内容边距 `24 dp`、阴影 `6 dp`。可用卡片高度低于 `260 dp` 时内部垂直边距从 `20 dp` 收为 `12 dp`。窗口 dim 关闭，容器内使用共享 Haze 玻璃。

表单和「保存位置」列表共用同一外壳，切换只移动内部内容。进场／离场横移约为内容宽度的十分之一，位移时长 `240 / 180 ms`，淡入／淡出 `180 / 120 ms`；外壳在键盘或安全区变化时按可用高度布局。进入位置列表时隐藏键盘；选中位置或点返回箭头回到表单，保留表单已输入的名称。页内返回使用一个箭头。名称输入 `16 sp`、最小高度 `48 dp`，下划线未聚焦 `1 dp`、聚焦 `2 dp`。输入校验、路径切换、剩余空间与键盘占用一起检查。

### D. 居中信息面板与内联输入

- `MediaPanelDialog` 用于视频详情、章节和标记、字幕音轨及部分批量操作面板。安全区与 IME 之外的面板边距 `24 dp`、内边距 `24 dp`、最大宽 `560 dp`、圆角 `26 dp`、阴影 `6 dp`、内容间隔 `12 dp`。窗口 dim 关闭，容器使用 Haze 或组件主题底。提供关闭行为的调用方才显示关闭按钮，图标 `20 dp`。
- 搜索和重命名是页面底部的内联输入药丸。键盘出现时输入药丸上移，普通导航药丸按自身状态管理，键盘与页面返回按输入状态处理。章节面板可再打开实际的编辑操作，文件选择、系统权限和分享仍遵循各自的 Android 平台契约。

### 检查弹窗的组合状态

依次检查菜单展开、立即返回、切到下一层、再打开同一个入口；确认焦点和命中范围随当前表面切换。对底部表单检查键盘弹出、换目录、返回后是否保留输入。对原生对话框检查浅深色、取样失败回退、回收站药丸覆盖、确认和取消，以及系统权限的下一步。过长标题、高字体比例、横屏和单手热区都用实际窗口尺寸复核。

实现见 [LibraryDropdownMenu.kt](../app/src/main/java/com/local/videolib/ui/components/LibraryDropdownMenu.kt)、[PillMenuMorph.kt](../app/src/main/java/com/local/videolib/ui/components/PillMenuMorph.kt)、[SortChoiceDialog.kt](../app/src/main/java/com/local/videolib/ui/settings/SortChoiceDialog.kt)、[OneUiDialogGlass.kt](../app/src/main/java/com/local/videolib/ui/components/OneUiDialogGlass.kt)、[MediaActionDialogs.kt](../app/src/main/java/com/local/videolib/ui/MediaActionDialogs.kt)、[MediaManagementDialogs.kt](../app/src/main/java/com/local/videolib/ui/MediaManagementDialogs.kt) 和 [MediaPanelDialog.kt](../app/src/main/java/com/local/videolib/ui/components/MediaPanelDialog.kt)。

## 6. 案例组件与媒体库布局

| 组件 | 参数与行为 |
| --- | --- |
| 列表滚动条 | 设置、媒体库和回收站共用主题强调色。竖向滑块常态为 SESL 细条，长度 `58 dp`，约为右上工具药丸宽度的一半。短窗口按可用轨道缩短以保留移动空间。用户滚动后显示，停下后留出 `900 ms` 再开始淡出，程序恢复位置时保持初始隐藏。按下可见滑块即开始放大，显色宽度增至 `8 dp`，上下各延伸 `6 dp`，并触发一次遵循系统设置的轻震。按住可立刻拖动。拖动坐标以常态长度计算，按下原地松手时列表留在原位置 |
| 媒体库顶部工具 | `116 × 48 dp`。左右各 `4 dp` 内边距，普通态三个 `36 dp` 按钮，图标 `24 dp`，顺序为视图、搜索、更多。无重叠时只有图标。选择状态替换为选择工具 |
| 底部标签 | `232 × 56 dp`，内边距 `6 dp`、标签间距 `4 dp`、选中圆角 `22 dp`、文字 `15 sp`。选中底跟随 Pager 的连续位置，文字强调色跟随目标标签。点标签采用无波纹的 `selectable` |
| 底部编辑 | `280 × 64 dp`。项内图标 `22 dp`、标签 `13 sp`／行高 `17 sp`，图标与文字相距 `3 dp`。禁用项通常为黑色 `30%`。视频项为分享、编辑、删除、更多，文件夹项为显示或隐藏、重命名、删除、更多 |
| 搜索和重命名 | 外层药丸基准高 `56 dp`，扩至可用宽度，左右外留 `16 dp`；`LibraryInputPill` 左右留 `18 dp`。内联输入跟随 IME。返回优先级为重命名、选择、搜索、关闭文件夹 |
| 加载及空态 | `OneUiLoadingIndicator` 使用 SESL 原生非确定进度样式，常规 `48 dp`，强调色着色。空态通过 `OneUiEmptyContent` 支持下拉折叠交互，按场景附带授权或权限管理操作 |

来源见 [LibraryToolbar.kt](../app/src/main/java/com/local/videolib/ui/LibraryToolbar.kt)、[LibraryTabPill.kt](../app/src/main/java/com/local/videolib/ui/components/LibraryTabPill.kt)、[EditPill.kt](../app/src/main/java/com/local/videolib/ui/components/EditPill.kt) 和 [OneUiPageScrollbar.kt](../app/src/main/java/com/local/videolib/ui/components/OneUiPageScrollbar.kt)。

### 底部导航药丸的整体动画

底部药丸以导航栏 inset 为定位基准，居中悬浮在手势区上方。主页「视频」和「文件夹」共用一颗 `232 × 56 dp` 的导航药丸。外层用共享毛玻璃，内部有 `6 dp` 留白、`4 dp` 标签间距和一颗黑色 `6%` 的选中底。选中层圆角 `22 dp`。标签用 `15 sp`，选中时加粗并使用适合白纱的强调色，未选中时用黑色。

#### 视频与文件夹之间切换

点击标签调用 `HorizontalPager.animateScrollToPage()`，使用 `256 ms` 的缓入缓出。直接左右拖动列表时，Pager 跟着手指运动。选中底的位置每帧由 `currentPage + currentPageOffsetFraction` 决定。外层药丸固定，内部选中底随两页之间的实际进度左右滑动。选中文字跟随 `targetPage` 更新，新的默认标签在 `settledPage` 后保存。标题和副标题在横向切页的中点淡出换字，再淡入。标签点击保留选中反馈，行内波纹关闭。

#### 导航、搜索、编辑和重命名之间切换

| 当前状态 | 底部呈现 |
| --- | --- |
| 主页普通浏览 | 显示「视频／文件夹」导航，`232 × 56 dp` |
| 视频或文件夹进入选择状态 | 同一位置换成 `280 × 64 dp` 的编辑药丸。四个操作各占等宽区域，图标在上、文字在下 |
| 搜索或重命名 | 换成高 `56 dp` 的输入药丸，宽度扩到可用空间，两侧外留 `16 dp`。底部跟随当前键盘 inset |
| 文件夹内普通浏览 | 底部区域退场。进入搜索或编辑后再显示相应药丸 |
| 打开视频详情面板 | 暂时隐藏底部药丸，面板关闭后按当前页面状态恢复 |

同一位置的状态优先级是**重命名 → 文件夹选择 → 视频选择 → 搜索 → 普通浏览**。外层毛玻璃由一个表面持有，宽、高各用 `240 ms` 插值，圆角随当前高度保持半高。里面的文字、按钮或输入控件另行过渡，进入时从下方滑入约内容高度的 `1/6`，位移 `240 ms`、淡入 `200 ms`。退出时向下滑出同样距离，位移 `180 ms`、淡出 `140 ms`。普通浏览的文件夹内页让表面完全淡出后移出布局，列表可以接收原区域的触摸。

底部编辑药丸的「更多」在整颗药丸上方独立弹出，对准药丸上缘，间隔 `12 dp`。进入或退出文件夹时，父页底部导航随整页横移，文件夹内页按自己的底部状态显示。表单弹窗的键盘避让由弹窗自身负责。 [VideoLibraryScreen.kt](../app/src/main/java/com/local/videolib/ui/VideoLibraryScreen.kt) · [LibraryTabPill.kt](../app/src/main/java/com/local/videolib/ui/components/LibraryTabPill.kt) · [EditPill.kt](../app/src/main/java/com/local/videolib/ui/components/EditPill.kt) · [跨层级页面转场](#跨层级页面转场)

### 上方工具药丸的状态与菜单

主页和文件夹内页把工具药丸放在原生 AppBar 右侧。外框固定 `116 × 48 dp`，圆角由半高决定。左右各有 `4 dp` 内边距，普通态从左至右是切换视图、搜索、更多。按钮占位各 `36 dp`，图标 `24 dp`。编辑状态用相同尺寸替换成「全部」、全选圆圈和取消按钮。

| 页面或状态 | 上方药丸怎么表现 |
| --- | --- |
| 列表到顶或纯色大标题展开 | 显示工具图标，药丸的背景模糊、白纱和阴影的不透明度为零 |
| 文件夹封面大标题展开 | 返回圆面与工具药丸随封面展开渐显玻璃底，在照片上保持图标可读 |
| 内容继续向上滑入紧凑顶栏 | 原生 AppBar 的折叠比例乘以内容与工具栏的重叠比例，得到材质透明度。即使小标题已在前 `12 dp` 淡出，药丸仍按整个重叠范围继续渐显 |
| 主页与文件夹内页 | 共享 `20 dp` 模糊、`79%` 白色复合叠层。主页阴影基准 `5 dp`，文件夹内页为 `0 dp`。阴影跟着材质透明度淡入淡出，工具图标向玻璃上可读的强调色过渡 |
| 搜索、切换视图 | 开启搜索时，搜索图标切成关闭图标，底部同步换为搜索药丸。视图键循环三列、两列、列表，列表保持当前媒体位置锚点 |
| 选择状态、加载或权限 | 选中时顶部换成全选与取消，底部提供批量操作。媒体权限未授予或仍在加载时，工具组暂不显示 |
| 回收站 | 独立复用玻璃组件，普通态是 `76 × 44 dp` 的「选择」，编辑态用 `220 ms` 加宽至 `116 dp`。玻璃保持显示，阴影按是否到顶在 `0–10 dp` 之间过渡 |

点右上角「更多」时，**整个工具药丸**过渡到菜单。浮层先对齐源药丸的窗口坐标并完成准备，再接管绘制，从原尺寸、轮廓和材质连续展开。展开用 `260 ms`，收回用 `210 ms`，避免空一帧。顶部菜单依次提供「排序」、「显示隐藏项」或「不显示隐藏项」、「新建文件夹」、「回收站」和「设置」。点「排序」时，原浮层开始收回，同时打开屏幕下方同设置页共用的原生单选弹窗。

文件夹内页的排序弹窗在原有排序选项下方增加圆点分隔线和「按日期分组」开关，底部点「完成」应用，点「取消」保留原值。分组默认关闭，开启后按本地日期从新到旧排列，每组内部沿用当前排序。日期优先用拍摄时间，其次用媒体库添加时间，再用修改时间。日期标题从 `14 sp` 下调至 `13 sp`，在两列、三列网格中独占一行，在列表中随内容滚动。

文件夹进出时，工具药丸随所属页面平移，父页和详情各有自己的 Haze 采样。设置页的返回圆面采用同一套重叠反馈。播放器的顶部控件独立使用播放页布局。 [LibraryToolbar.kt](../app/src/main/java/com/local/videolib/ui/LibraryToolbar.kt) · [OneUiSettingsLayout.kt](../app/src/main/java/com/local/videolib/ui/settings/OneUiSettingsLayout.kt) · [LibraryPillSurface.kt](../app/src/main/java/com/local/videolib/ui/components/LibraryPillSurface.kt) · [PillMenuMorph.kt](../app/src/main/java/com/local/videolib/ui/components/PillMenuMorph.kt) · [TrashScreen.kt](../app/src/main/java/com/local/videolib/ui/TrashScreen.kt)

### 主页上下药丸的滑行显隐

「视频」和「文件夹」的普通浏览共用一份 `HomePillFade` 透明度。它控制整颗上方和下方药丸的显示。上方单独计算的材质透明度仍用来决定玻璃有多明显。

1. **手指按住并拖动。** 药丸始终在原位置显示。滑动条被拖拽时也保持显示。
2. **松手后开始纵向滑行。** 只在预计滑得足够久、距离边缘也足够时开始淡出。当前以释放速度至少 `500 dp/s` 作为门槛，使用与列表同源的衰减曲线检查约 `628 ms` 的速度和剩余距离，再用至少 `32 ms` 的初段实测位移确认确实在滑行。轻甩或马上碰到首尾时保持显示。
3. **滑行途中。** 两颗药丸原地同步淡出，`500 ms`、缓入缓出。滑行中途减速只影响列表位移。已经开始隐藏的药丸保持该状态，等列表完全停止再原地淡入，淡入也用 `500 ms`。
4. **重新触摸或进入别的状态。** 再按屏幕时从当前透明度恢复。搜索、选择、重命名、媒体管理弹窗及文件夹二级页使用各自的药丸状态。透明度到零后停止放置药丸，底层可以接收触摸。

复用和验收时依次核对横向切标签、上下慢拖、松手长滑、靠近列表首尾快滑、滑行中再次按住、进入编辑，以及从文件夹返回。每种动画各有自己的进度来源，列表先决定当前页面和滚动状态，药丸根据这些进度绘制。现有检查入口见 [HomePillIntegrationTest.kt](../app/src/test/java/com/local/videolib/ui/HomePillIntegrationTest.kt)、[HomePillFadeTest.kt](../app/src/test/java/com/local/videolib/ui/HomePillFadeTest.kt)、[LibraryTabPillTest.kt](../app/src/test/java/com/local/videolib/ui/components/LibraryTabPillTest.kt) 和 [LibraryToolbarSortTest.kt](../app/src/test/java/com/local/videolib/ui/LibraryToolbarSortTest.kt)。实现见 [HomePillFade.kt](../app/src/main/java/com/local/videolib/ui/HomePillFade.kt) 和 [LibraryMotion.kt](../app/src/main/java/com/local/videolib/ui/LibraryMotion.kt)。

### 网格、列表和选择

| 元素 | 当前设置 |
| --- | --- |
| 视图模式 | `0` 三列网格，`1` 两列网格，`2` 列表。按当前模式各自持有 Lazy 状态，`LibraryScrollPosition` 在切换模式时按媒体 ID 恢复同一位置。布局切换使用阻尼比 `0.78`、刚度 `640` 的弹簧，封面连续位移和缩放。文件夹网格的模糊随封面一起移动。布局切换时，旧位置的名称和数字立即隐藏，新位置的文字原地淡入。视频列表右侧文字在移动中的封面让开后淡入。已有满足尺寸的内存封面时复用原位图 |
| 视频网格 | 左右 `16 dp`、横纵间距 `8 dp`、封面圆角 `18 dp`。三列为正方形，两列为 `16:9`。右下角时长使用黑色 `55%` 底、`4 dp` 圆角。续播进度为 `3 dp` |
| 文件夹网格 | 两列、三列统一使用宽高比 `5:6` 的竖卡，圆角 `15 dp`，左右 `12 dp`、横纵间距 `8 dp`。玻璃从封面中线向下渐强，材质与[内页大封面](#文件夹内页的封面大标题)一致。名称 `13 sp` 用白色，数字 `11 sp` 用 `82%` 不透明度的白色，在卡片内居中。两行之间的留白、数字到底边的留白均为 `4 dp`，行高分别为 `16 sp` 和 `13 sp`。空文件夹用主题色底与文件夹图标，隐藏状态用独立角标 |
| 视频列表 | 封面 `88 × 50 dp`、圆角 `6 dp`；名称 `16 sp`，时长等次级信息 `13 sp` |
| 文件夹列表 | 左侧封面 `68 × 68 dp`，圆角 `10 dp`。每行上下各留 `10 dp`，右侧名称 `15 sp`，数字 `12 sp`。两行之间留白 `4 dp`，行高分别为 `18 sp` 和 `14 sp`。莫奈开启时名称使用主强调色，数量按实际画布调成同色系的较淡色阶，以至少 `4.5∶1` 的文字对比度为目标。关闭时用中性文字色。主页只显示数字，二级页副标题显示「N 个视频」 |
| 选择圆及封面 | `22 dp` 圆、`1.5 dp` 描边、`14 dp` 对勾区。选中填充强调色，对勾为 `#292929` 或 `#D5D5D5`，按笔画从短边到末端绘制。网格封面保留原色，部分列表选中态使用行底色 |
| 回收站 | 顶部工具 `76 × 44 dp`，选择态宽 `116 dp`。阴影随是否置顶在 `0–10 dp` 之间过渡，时长 `220 ms`。列表封面 `88 × 50 dp`，显示到期提示。底部编辑药丸复用 `280 × 64 dp`，到手势区上方 `12 dp` |

实现入口见 [VideoGridScreen.kt](../app/src/main/java/com/local/videolib/ui/VideoGridScreen.kt)、[LibraryVideoPane.kt](../app/src/main/java/com/local/videolib/ui/LibraryVideoPane.kt)、[LibraryFolderViews.kt](../app/src/main/java/com/local/videolib/ui/LibraryFolderViews.kt)、[SelectionCircle.kt](../app/src/main/java/com/local/videolib/ui/SelectionCircle.kt) 和 [TrashScreen.kt](../app/src/main/java/com/local/videolib/ui/TrashScreen.kt)。

## 7. 案例组件与内置播放器

| 部件 | 当前设置与交互 |
| --- | --- |
| 视频与采样 | `PlayerView` 使用 `TextureView`，关闭自带控制栏，画面注册为 Haze 源，便于药丸模糊视频。默认适应屏幕，还支持拉伸和裁剪 |
| 顶部 | 左侧标题单行省略，向上偏移 `16 dp`。右侧音频和更多的外部布局 `104 × 48 dp`，实际药丸高 `44 dp`，向上偏移 `8 dp`。更多包含视频详情、章节与标记、字幕与音轨 |
| 中央控制 | `64 dp` 圆形，黑色 `25%` 底。播放与暂停图标 `44 dp`，重新播放图标 `36 dp`。控件显示时叠加黑色 `18%` 画面遮罩 |
| 进度条 | 轨道 `4 dp`、滑块 `20 dp`、时间 `13 sp`、未播放轨道为白色 `35%`。普通高度 `48 dp`，紧凑高度 `36 dp`。进度布局垂直偏移横屏 `12 dp`、竖屏 `20 dp`，横向内边距 `28 dp`，竖屏内容最大宽 `640 dp` |
| 底部药丸 | 外部布局高 `56 dp`、实际药丸高 `52 dp`、最大宽 `420 dp`。正常宽度为可用空间 `94%`，窄屏 `100%`，锁定 `25%`。横屏下移 `4 dp`。从左到右为适应方式、小窗、倍数、旋转、锁定，锁定后只保留解锁 |
| 播放倍数 | `0.5X / 0.75X / 1X / 1.25X / 1.5X / 2X`。长按可临时 `2X`，恢复时回到此前倍数。倍数与适应方式按视频保存 |
| 手势 | 单击切换控制栏。左右各三分之一区域双击快退或快进 `10 s`，中间双击播放或暂停。画面横滑调进度，垂直手势调亮度或音量。控制栏和状态栏联动，普通播放空闲后约 `3.5 s` 自动隐藏 |
| 预览和提示 | 预览卡 `168 × 124 dp`，圆角 `18 dp`、阴影 `6 dp`、图像区高 `88 dp`。进度条拖动和画面横滑共用同一个底部高度，关闭预览仍显示时间。提示文本 `14 sp`。长按 `2X` 提示距状态栏下沿横屏 `16 dp`、竖屏 `56 dp` |
| 章节、标记、音轨 | 章节与标记作为进度条刻度，也可以在面板里跳转。标记可添加、改名、删除。字幕与音轨支持内嵌轨道、SRT／VTT／ASS／SSA 和字幕延迟 |
| 错误、后台、小窗 | 部分启动错误在原进度自动重试一次，失败后展示返回和重新加载。自动小窗由设置控制，手动入口独立。系统媒体通知和小窗提供快退、播放或暂停、快进。后台播放继续使用媒体会话 |

实现见 [PlayerScreen.kt](../app/src/main/java/com/local/videolib/player/PlayerScreen.kt)、[PlayerControls.kt](../app/src/main/java/com/local/videolib/player/PlayerControls.kt)、[player_surface.xml](../app/src/main/res/layout/player_surface.xml)、[PlaybackTimelineDialog.kt](../app/src/main/java/com/local/videolib/player/PlaybackTimelineDialog.kt) 和 [PlaybackTracksDialog.kt](../app/src/main/java/com/local/videolib/player/PlaybackTracksDialog.kt)。

## 8. 动效与状态规则

### 跨层级页面转场

**整页推进是媒体库的跨层级转场基线。** 进入下一层时，当前页整页向左退出，新页从右侧同步滑入。返回时，上一级从左侧回到原位，当前页向右退出。这里的左右是屏幕上的物理方向。以整页作为最外层的动画对象，页面内的标题、返回箭头、工具药丸、列表、底部控件和边缘白雾保持相对位置。

| 导航路径 | 当前实现 | 时长与画面 |
| --- | --- | --- |
| 文件夹列表 ↔ 文件夹详情 | 同一 Activity 内用 `LibraryFolderTransition` 放置两页 | 进入和返回均为 `256 ms`、`EaseInOut`。两页同时各移一屏，标题与右上角药丸跟随页面平移 |
| 媒体库 ↔ 设置或回收站 | 新 Activity 注册 `applyLibraryPageTransitions()`，Android 执行进出窗口的动画 | 同为 `256 ms`、各移一屏，使用曲线 `(0.42, 0, 0.58, 1)` 对齐文件夹的节奏 |
| 设置 ↔ 后台播放或关于 | 子 Activity 沿用 `anim/slide_*.xml` | 进入 `260 ms`，子页从右侧移入一屏，父页向左退 `22%` 并淡到 `92%`。返回 `240 ms`，父页从左侧 `22%` 位置复原至 `100%` 不透明，子页向右退出一屏。进入及父页回场用 `decelerate_quint`，子页退场用 `accelerate_quint` |

**文件夹详情如何保持连续。** `p` 是经过缓动的动画进度，打开时从 `0` 到 `1`，返回时从 `1` 到 `0`。设 `W` 是当前窗口内容宽度，两页在放置阶段读取同一个像素距离。

```text
d = round(p × W)
父页左边缘 = −d
子页左边缘 =  W − d
```

例如 `p = 0.5` 时，两页各占屏幕一半，接缝始终共用同一个坐标。快速返回时，动画从当前进度转向；离场页留到滑出边界，外层拦截触摸并清除语义。关闭文件夹会立即更新数据状态，动画仍用离场详情的文件夹名称和视频列表快照绘制到最后一帧，以免滑动中途变成主页的数据。

**标题和工具药丸的归属。** 父页与详情各自有原生 AppBar、工具栏和 Haze 采样源。各页按自身滚动状态绘制药丸底色，横移进度只移动外层页面。有封面的文件夹以展开的大标题进入，父页的列表位置和标题展开状态留在外层。返回时按原列表位置、原展开或折叠状态画出主页。当前实现保存标题端点状态，恢复时直接用于首次布局。系统侧滑返回优先退出当前重命名、选择或搜索，浏览态才关闭文件夹并启动页面返回动画。

**跨 Activity 如何匹配同一节奏。** 设置主页和回收站将打开与关闭各注册为一对动画。进入用 `in_right / out_left`，返回用 `in_left / out_right`。四个资源都是横向位移，距离使用 `100%p` 表示整个父容器宽度。页面自己的白雾、标题和操作控件随所在窗口移动。父 Activity 在返回时重新露出，列表数据按自身生命周期刷新。设置里面的后台播放与关于沿用上表的局部退让方式。 [Android Activity 转场 API](https://developer.android.com/reference/android/app/Activity#overrideActivityTransition(int,%20int,%20int))

**相邻交互的边界。** 主页「视频／文件夹」属于同级标签，使用 `HorizontalPager`。点击以 `256 ms` 缓动切页，手势时内容跟手，标题和副标题在中点切换并淡出淡入，底部选中块随 Pager 进度走。从媒体库打开内置播放器时，`PlaybackPages` 在同一 Activity 中直接切换可见内容，并保存媒体库状态。系统小窗由 Android 缩放播放器窗口。弹窗展开、弹窗内部换页与标题竖向折叠分别沿用各自的交互。 [弹窗选型](#5-菜单表单和对话框) · [标题折叠](#3-折叠大标题与拖动手感)

复用时以同一个进度移动父子两页，成对定义进入与返回，并为两页各自保存状态与采样源。验收可从展开的文件夹标题进入详情再返回，检查标题和右上角药丸是否随整页移动、两页之间是否露底，以及主页标题和列表是否回到原状态。再用设置和回收站对比整页位移节奏、用设置子页核对 `22%` 退让。

实现见 [LibraryFolderTransition.kt](../app/src/main/java/com/local/videolib/ui/LibraryFolderTransition.kt)、[VideoLibraryScreen.kt](../app/src/main/java/com/local/videolib/ui/VideoLibraryScreen.kt)、[LibraryPageActivityTransitions.kt](../app/src/main/java/com/local/videolib/ui/LibraryPageActivityTransitions.kt)、[全宽进入资源](../app/src/main/res/anim/library_page_in_right.xml)、[设置内页的父页退出资源](../app/src/main/res/anim/slide_out_left.xml) 和 [PlayerActivity.kt](../app/src/main/java/com/local/videolib/player/PlayerActivity.kt)。

### 页面内动效

| 交互 | 时长和动效 | 修改入口 |
| --- | --- | --- |
| 主页药丸随滑行显隐 | 原位淡入、淡出各 `500 ms`，按[上下药丸的滑行规则](#主页上下药丸的滑行显隐)执行 | `HomePillFade.kt`、`LibraryMotion.kt` |
| 底部导航、搜索、编辑、重命名切换 | 容器宽高变化 `240 ms`，内容进出与键盘避让见[底部导航药丸的整体动画](#底部导航药丸的整体动画) | `VideoLibraryScreen.kt`、`LibraryInputPill.kt` |
| 三列、两列、列表间切换 | 按 URI 或文件夹 ID 匹配同一封面。视图切换弹簧使用 `dampingRatio = 0.78`、`stiffness = 640`，圆角和封面位置同步过渡。文件夹名称与数字在旧位置立即隐藏，在新位置淡入。从完全透明且速度为零开始，约 `150 ms` 达到 `99%` 不透明度，约 `257 ms` 收尾 | `LibraryViewTransition.kt`、`LibraryScrollPosition.kt` |
| 按压与对勾 | `GrayIndication` 以灰阶叠层模拟按压，按下 `8%`、聚焦或悬停 `4%`，出现 `90 ms`、消退 `180 ms`。组件颜色补间 `180 ms`。对勾路径使用共用弹簧 | `GrayInteraction.kt`、`SelectionCircle.kt` |

整页转场的时长与曲线分别保存在 Compose 和 Android 资源层。修改同款效果时，将文件夹的 `LibraryTabSwitchSpec` 与 Activity 的 XML 一起核对，同时检查同样使用 `LibraryTabSwitchSpec` 的主页点选切页。 [LibraryMotion.kt](../app/src/main/java/com/local/videolib/ui/LibraryMotion.kt) · [library_page_motion.xml](../app/src/main/res/values/library_page_motion.xml) · [library_page_ease_in_out.xml](../app/src/main/res/interpolator/library_page_ease_in_out.xml)

## 9. 依赖、构建和图标来源

以下是案例工程的版本和用途。新项目可按兼容目标选择自己的 Android 最低版本。标题、滚动和偏好使用同一套组件依赖；Haze 可按是否需要采样毛玻璃引入；媒体能力有需要时再引入 Media3。

| 库或工具 | 版本来源 | 项目用途 |
| --- | --- | --- |
| Kotlin 与 Compose 编译插件 | `2.4.10` | Kotlin 源码与 Compose 编译 |
| Android Gradle Plugin／Gradle Wrapper | `9.3.3`／`9.5.0` | Android 应用构建 |
| JDK／Android SDK | JVM 与 Java 目标 `21`，compileSdk `37.1`、targetSdk `37`、minSdk `36` | 本版最低 Android 16 |
| Jetpack Compose | BOM `2026.09.00` | `ui`、动画、Pager、Lazy 布局、预览和状态。Material 3 与扩展图标由项目的依赖声明和 BOM 管理 |
| One UI Design | `io.github.tribalfs:oneui-design:0.9.20+oneui8` | 原生 `ToolbarLayout`、`AppInfoLayout`、One UI 主题、偏好控件及图标 |
| SESL AndroidX 与 SESL Material | One UI Design 的传递依赖，由 Gradle 解析 | AppCompat、Preference、RecyclerView、CoordinatorLayout、Switch 和 Material 的兼容实现。导入名可仍是 `androidx.*` |
| Haze | `dev.chrisbanes.haze:haze:1.6.10` | 采样毛玻璃，配合药丸、菜单和播放器的 `TextureView` |
| Media3 | `media3-exoplayer`、`media3-ui`、`media3-session` 均为 `1.11.1` | 播放、渲染、媒体会话、通知及后台播放 |
| Activity Compose／Lifecycle | `activity-compose:1.13.0`，`lifecycle-runtime-compose:2.11.0`，`lifecycle-viewmodel-compose:2.11.0` | 宿主 Activity、返回、生命周期、ViewModel |
| 测试与预览 | JUnit `4.13.2`、Robolectric `4.17`、Compose UI Test 和 Compose Tooling | 本地几何、状态和界面回归，调试预览 |
| Android 平台 API | 随设备系统提供 | MediaStore、MediaMetadataRetriever、PixelCopy、RenderEffect、画中画和系统分享 |

- One UI Design 和 SESL 经 GitHub Packages 解析，仓库与依赖排除规则见 `settings.gradle.kts` 和 `app/build.gradle.kts`。修改依赖时注意 SESL 替代了多组同名 AndroidX／Material 实现，保留现有排除关系。
- 图标来自三处。顶栏搜索使用 One UI Design 的 `oui_des_ic_ab_search`；关闭搜索和竖向三点从 SESL 主题属性取图；视图切换用 `ic_library_view_*`。普通动作优先复用项目的 Android VectorDrawable `ic_lucide_*`，部分播放器图标来自 Compose Material Icons。SVG 路径已经转换为 Android 矢量资源。
- 启动图标为自适应图标，资源名为 `ic_launcher`、`ic_launcher_round` 和 `ic_launcher_monochrome`。浅深模式的启动页底色通过 `library_splash_background` 绑定。
- 许可随组件来源保留。One UI Design 为 MIT，SESL、AndroidX、Media3、Haze 为 Apache-2.0，Lucide 为 ISC。应用内「图标与开源许可」可离线打开。

依赖见 [app/build.gradle.kts](../app/build.gradle.kts)、[settings.gradle.kts](../settings.gradle.kts)、[build.gradle.kts](../build.gradle.kts)、[Gradle Wrapper](../gradle/wrapper/gradle-wrapper.properties) 和 [README 第三方组件](../README.md#第三方组件)。

## 10. 给 AI 的改动索引

| 要改的内容 | 优先查找 | 联动检查 |
| --- | --- | --- |
| 共有药丸的模糊、白纱、形状 | `LibraryPillSurface.kt`、`ContinuousRoundedShape.kt` | 玻璃文字对比度、菜单变形轮廓、设置原生弹窗和播放器 |
| 系统栏白雾、返回圆面和底部避让 | `OneUiSettingsLayout.kt`、`OneUiSettingsGlass.kt`、`settings_dimens.xml` | 原生 Preference 与 Compose 滚动、横屏 inset、返回箭头与卡片的对齐 |
| 原生偏好布局与标题手感 | `OneUiSettingsLayout.kt`、`OneUiSettingsGlass.kt`、`SettingsCardBackground.kt` | 慢拖反向、嵌套滚动结束、第一行位置、卡片与滚动条对齐 |
| 主页顶部与底部药丸 | `LibraryToolbar.kt`、`LibraryTabPill.kt`、`VideoLibraryScreen.kt` | 回到顶部时的图标态、惯性显隐、搜索和编辑状态、文件夹页独立采样 |
| 关于页的图标、版本和底部按钮 | `AboutActivity.kt`、`activity_about.xml`、`values/about.xml` | 应用标签与包版本、系统应用信息、作者主页、离线许可和返回动画 |
| 设置颜色和开关 | `Theme.kt`、浅深色资源、`OneUiSettingsFragment.kt`、`PrefsStore.kt` | 莫奈开与关、浅深主题、原生控件与 Compose 色值一致 |
| 进入文件夹、设置或回收站的手感 | `LibraryFolderTransition.kt`、`LibraryPageActivityTransitions.kt` 和动画 XML | 整页移动、方向反转、标题展开状态、各 Activity 动画的时长与曲线 |
| 浮动菜单与原生对话框 | `PillMenuMorph.kt`、`LibraryDropdownMenu.kt`、`OneUiDialogGlass.kt` | 锚点和裁剪、关闭后的焦点、窗口 dim、深浅模式与取样回退 |
| 回收站、搜索和文件操作确认 | `TrashScreen.kt`、`MediaManagementDialogs.kt`、`MediaActionDialogs.kt` | 单选多选、弹窗恢复层级、IME 和实际系统授权 |
| 播放页布局和手势 | `PlayerControls.kt`、`PlayerScreen.kt`、`PlayerActivity.kt` | 横竖屏、锁屏操作、进度条及两个预览入口、画中画 |

源码检查时可从 `LibraryWindowRestoreTest`、`HomePillIntegrationTest`、`LibraryToolbarSortTest`、`SettingsHeaderLayoutTest`、`SettingsGlassGeometryTest`、`OneUiPageScrollbarComposeTest`、`PillMenuMorphGeometryTest` 和 `PlaybackStartupSessionTest` 找对应的回归用例。以上是定位索引，当前手册根据 0.217 源码整理，界面实机观感需按当前版本确认。
