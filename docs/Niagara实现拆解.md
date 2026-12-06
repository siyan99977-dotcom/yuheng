# Niagara Launcher 实现拆解（bitpit.launcher 1.15.20）

> 分析时间：2026-12-06 ｜ 样本：`/storage/emulated/0/启动器.apk`
> **身份以本地 APK 为准，未联网比对商店**：`bitpit.launcher` / 1.15.20 (versionCode 1522) / minSdk 21 / targetSdk 36
> 方法：apktool 2.7 解码 → 清单/资源/布局直读 → smali 结构与类名分析（未运行、未联网、未改动原包）

---

## 1. 规模与技术栈

| 项 | 数值 |
|---|---|
| 类总数 | 10 150（multidex 10 个） |
| 自有类（`bitpit.launcher.*`） | 525 |
| 布局 | 404（含 AndroidX/Material 库，自有约 200） |
| native 库 | 仅 `libdatastore_shared_counter.so`（几乎纯 Java/Kotlin） |
| 依赖特征 | Koin（DI）、WorkManager、Room、OkHttp、Firebase（分析默认关闭）、Play Billing 7.1.1、Sesame bridge |
| **Compose** | **没有**。`smali` 里无 `androidx.compose` —— 纯 View + ConstraintLayout + RecyclerView + Fragment |

这一条对玉衡最关键：**它同样没上 Compose**，冷启动与体积都靠原生 View 撑住。

---

## 2. 清单层：为什么它"像真桌面"

`HomeActivity` 的属性组合（原样摘录）：

```xml
<activity android:name="bitpit.launcher.ui.HomeActivity"
    android:launchMode="singleTask"
    android:stateNotNeeded="true"
    android:clearTaskOnLaunch="true"
    android:resumeWhilePausing="true"     <!-- 关键：onPause 期间恢复不被拆掉 -->
    android:taskAffinity=""                <!-- 独立任务栈，不与别的 app 共享 -->
    android:screenOrientation="nosensor"
    android:windowSoftInputMode="stateAlwaysHidden|adjustResize"
    android:resizeableActivity="true"
    android:defaultWidth="200dip" android:defaultHeight="200dip"
    android:gravity="end|bottom|center" />
```

注意它**没有**写 `excludeFromRecents="true"`。玉衡（我写的 0.1.0）写了这个，导致 HOME 手势切走后从最近任务里都找不到，观感像被关掉。

还有一个巧思：**`FakeActivity`**

```xml
<activity android:name="bitpit.launcher.ui.FakeActivity"
    android:enabled="false" android:exported="false" android:launchMode="singleTask">
    <intent-filter>
        <action android:name="android.intent.action.MAIN"/>
        <category android:name="android.intent.category.HOME"/>
    </intent-filter>
</activity>
```

一个默认禁用、但也声明了 `CATEGORY_HOME` 的空 Activity。运行时用 `setComponentEnabledSetting` 临时切换，用来在过渡动画/某些 ROM 抢桌面的场景里"顶一下"。这是做桌面特有的黑魔法，不是必须，但能解决部分 ROM 的闪回。

其余系统集成组件：

| 组件 | 作用 |
|---|---|
| `notification.NotificationListener` | `BIND_NOTIFICATION_LISTENER_SERVICE` → 列表里的通知徽标 / 内嵌通知 / 快速回复 |
| `lock_screen.LockScreenService` | `BIND_ACCESSIBILITY_SERVICE` → 双击锁屏 |
| `widget.AppWidgetsRestoredReceiver` | `APPWIDGET_HOST_RESTORED` → 小组件恢复后重新绑定 |
| `BIND_APPWIDGET` 权限 | 小组件宿主的准入 |
| `shortcut.AddItemActivity` | 接 `CONFIRM_PIN_SHORTCUT` / `CONFIRM_PIN_APPWIDGET`，即系统"添加到主屏幕" |
| `icon.icon_pack.ApplyIconPackActivity` | 自定义 action `bitpit.launcher.APPLY_ICONS`，从图标包应用直接跳进来应用 |
| `settings.SettingsActivity` | 带 `APPLICATION_PREFERENCES`，长按设置图标能进系统应用信息 |
| `RestoreBackup`（activity-alias） | 关联 `.nlb` 备份文件，双击即恢复 |
| `ninja.sesame.*` | 与 Sesame Shortcuts 的 bridge（第三方集成，玉衡不需要） |

---

## 3. 主界面结构（`res/layout/home_activity.xml`）

```
ConstraintLayout root_view
├── BackgroundTintView            壁纸色调蒙版（theming 包）
├── Guideline top / bottom / end(end = scrollbar_width)
├── toolbar_box                   顶部搜索条（默认 invisible）
│   ├── View (box_background_rounded_max)
│   ├── ClearFocusEditText        hint=搜索应用，imeOptions=actionSearch
│   └── ImageView toolbar_button  搜索模式切换按钮
├── FloatingActionButton / CustomExtendedFab   "Niagara 按钮"（搜索/AI 入口）
├── include popup_container       ← 整个弹层（见 §5）
├── ScrollbarHandle               可拖动的滚动手柄（圆点）
├── ScrollbarView                 包裹 RecyclerView 的自定义容器
│   └── RecyclerView recycler_view
├── View scrim_view_top           高 80dp 的顶部渐变遮罩
├── View scrim_view_bottom        高 80dp 的底部渐变遮罩
└── FragmentContainerView         页面容器（设置/主题/授权页都在里面切）
```

要点：

1. **顶栏不是常驻的**：`toolbar_box` 默认 `visibility=invisible`，搜索时才显示（对应"下拉出搜索"的手势）。
2. **上下各一块 80dp 的 scrim**，让列表滚到边缘时自然淡出，而不是硬切。
3. **列表被 `ScrollbarView` 包着**，滚动条不是独立 View 叠在列表上，而是父容器在 `dispatchDraw` 里画 —— 这样不会跟列表的触摸抢事件。
4. `home_screen_top_padding_max=260dp / min=48dp`：顶部留白随滚动距离动态变化（滚动时列表上推、时钟淡出）。

---

## 4. 自定义控件（`bitpit.launcher.ui.*`）

| 类 | 职责 |
|---|---|
| `ScrollbarView` | 592 行 smali；`dispatchDraw` / `onTouchEvent` / `setScrollbar` / `setScrollbarEnabled`。滑动条绘制 + 拖拽跳转 |
| `ScrollbarHandle` | 手柄圆点；`setCurrentSection` 显示当前分组字母 |
| `HomeListLayoutManager` | 仅 42 行 smali —— 只是 `LinearLayoutManager` 的薄子类 |
| `HomeTabletGridLayoutManager` | 平板/折叠屏网格 |
| `HomeIconPackGridLayoutManager` | 图标包预览网格 |
| `RubberBandLayoutManager` / `RubberBandLayout` / `MotionLayoutRubberBandChild` | 越界回弹（橡皮筋）效果 |
| `ElasticDragDismissFrameLayout` | 弹层"往下拖关掉"，`dragDismissDistance=150dp`、`dragDismissScale=0.9` |
| `MaxLinearLayout` | 限制最大宽度（弹层 `max_popup_width=478dp`） |
| `BackgroundRoundedTopView` | 顶部圆角背景（弹层头部） |
| `FadingEdgeLayout` | 边缘淡出 |
| `CloseAppAnimationView` | 从应用返回桌面时的收缩动画 |
| `LoadingAnimationView` | 加载动画 |
| `CustomExtendedFab` | 扩展 FAB |
| `RoundedImageView` | 圆角图标 |

结论：**没有花哨组件，全是"把 RecyclerView 包一层 + 自己处理触摸"的路子**。玉衡完全可以用同样的方式做。

---

## 5. 弹层（`res/layout/popup_dialog.xml`）

这一个容器承载了三种东西：应用快捷方式、通知、popup 小组件。

```
FrameLayout (popup_container, elevation=7dp, 默认 invisible)
├── DialogDismissView                        点空白关闭
├── ElasticDragDismissFrameLayout            下拉关闭
│   └── MaxLinearLayout (maxWidth=478dp)
│       ├── ConstraintLayout (圆角20dp 卡片, elevation)
│       │   ├── BackgroundRoundedTopView header_view   标题 + 一键清除
│       │   ├── RecyclerView                            条目（快捷方式/通知）
│       │   └── reply_box / reply_edit_text / reply_send_button   通知快速回复（Group 控制显隐）
│       └── ViewStub action_widget_resize_stub → popup_widget_resize_layout   小组件弹层
```

另一个可抄的点：**同一套 `dialog_sheet_*` / `dialog_content_*` 布局模板**（约 40 个），把"标题 + 一段说明 + 一个开关 + 主按钮"标准化，用来做权限引导（`dialog_content_home_screen_notifications`、`dialog_content_enable_setting`）。

---

## 6. 模块划分（自有类分布）

| 模块 | 类数 | 内容 |
|---|---|---|
| `ataglance` | 72 | 时钟样式：翻页钟 / 极简文字 / 模拟钟 / 竖排钟、天气、日历议程 |
| `themes` | 28 | 主题包：艺术家、字体（默认/Pro/远程）、主题设置 |
| `icon` | 21 | `Anycons`（自动给无图标应用生成风格化图标：Marble/Outline/Sticker/Watercolor/Dots…）、图标投票、图标包应用 |
| `categorization` | 10 | 应用自动分类（自带分类数据库，`BinaryAppCategoryDatabase`） |
| `search` | 7 | 网页搜索建议（DuckDuckGo 等，可远程禁用） |
| `widget` | 5 | `WidgetStackLayoutManager`（小组件堆叠）、恢复接收器 |
| `notification` | 4 | 监听服务、分类、通知批量页 |
| `backup` | 3 | `.nlb` 备份格式 |
| `scrollbar` | 2 | 滚动容器 + 手柄 |

玉衡对应关系：`ataglance` ↔ 时钟区，`notification` ↔ 未做（M2），`icon` ↔ 未做（M2），`widget` ↔ 未做（M2）。

---

## 7. 设计规格（可直接用的数值）

| token | 值 |
|---|---|
| 圆角 | small 6 / default 16 / large 20 / xxl 32 / huge 160 dp |
| 弹层最大宽 | 478dp |
| 下拉关闭距离 / 缩放 | 150dp / 0.9 |
| elevation | dialog 7dp、fragment 12dp |
| 顶部留白 | 48dp（最小）～260dp（最大） |
| 普通间距 | 4 / 8 / 16 / 24 / 32 / 36 / 52 / 56 / 72 dp |
| 最小触摸目标 | 48dp |
| 列表项内边距 | `action_padding_horizontal=8dp` |
| 图标尺寸（图标包页） | 56dp |

---

## 8. 玉衡的可落地清单

### P0（照着改就能立刻变稳）
1. **清单属性对齐**：删 `excludeFromRecents`，加 `resumeWhilePausing=true`、`taskAffinity=""`、`clearTaskOnLaunch=true`
2. **滚动容器化**：把"字母索引条"从"叠在 ListView 上的自定义 View"改成"包裹列表的容器自己画"（`ScrollbarView` 思路），彻底避开触摸打架
3. **上下 scrim**：列表两端加 80dp 渐变遮罩
4. **顶部留白动态化**：48dp ↔ 260dp 随滚动变化

### P1（形态感）
5. 搜索栏"默认隐藏、下拉出现"（现在是一个常驻按钮）
6. 弹层容器（`popup_dialog` 结构）：快捷方式 / 应用信息 / 通知都塞进同一个弹性下拉层
7. 越界回弹（`RubberBand*`）与"从应用返回桌面"的收缩动画（`CloseAppAnimationView`）

### P2（差异化功能）
8. `NotificationListener` → 列表徽标 → 内嵌通知卡片 → 快速回复
9. `AppWidgetHost` → popup 小组件（`ActionWidgetResizeStub` 那套）
10. `Anycons` 式自动图标生成（无图标应用统一风格）

### 明确不抄
- Sesame Shortcuts bridge（第三方协议）
- Firebase / Analytics / Play Billing（玉衡不联网、不收费）
- 云端主题包与艺术家内容（联网）
- `FakeActivity` 这个技巧（先观察玉衡在目标 ROM 上是否真的需要）

---

## 9. 一句话结论

Niagara 的"轻"不是靠少做功能，而是靠 **一个 RecyclerView + 一层弹层 + 一堆手写触摸控件**，把所有交互压在同一屏里；它的"稳"来自清单里那 4 个属性（`singleTask` / `stateNotNeeded` / `resumeWhilePausing` / `taskAffinity=""`），而不是什么特权接口。
