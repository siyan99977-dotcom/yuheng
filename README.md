# 神羽 · 玉衡

**纯本地、零联网、可以不联网运行的 Android 桌面（Launcher）**

- 作者：肆厌（siyan）
- 系列索引：[siyan99977-dotcom/shenyu](https://github.com/siyan99977-dotcom/shenyu)
- 本仓库：[siyan99977-dotcom/yuheng](https://github.com/siyan99977-dotcom/yuheng)
- 当前版本：**0.3.0**（Niagara 结构：RecyclerView + 滚动容器 + 弹层）
- 包名：`com.siyan.shenyu.yuheng`
- 最低系统：Android 8.0（API 26）｜ targetSdk 34
- 许可：MIT
- 联系：**QQ 3782073674**

> 玉衡是北斗第五星，古称「权衡」之星。做桌面这件事，本意是：**桌面该帮你权衡什么该露在上面。**

---

## 这是什么

一个自己写的 Android 桌面。原生 Kotlin + 系统 View，不用 Compose、不联网、没有负一屏资讯流、没有应用推荐位。

它与「神羽·瑶光」（AI 客户端）、「神羽·天权」（灵动岛）、「神羽·天枢」（Root 模块）同属一个命名系列，**没有任何代码或运行时关系**，只共享命名、视觉 token 与文档体例。

---

## 功能（0.5.0）

形态参考 **Niagara Launcher**：单列竖向列表，没有网格、没有抽屉。

### 列表
- 应用按首字母分组，组头 + 右边缘字母索引条（按住滑动跳转，滚动时高亮跟随）
- 中文按拼音归桶（`android.icu.text.AlphabeticIndex`），不会全挤在 `#`
- 点击启动；长按出菜单：**快捷方式** / 收藏 / 隐藏 / 应用信息 / 卸载
- 隐藏的应用不再出现，长按桌面空白可一键恢复

### 顶栏
- 时钟（`TextClock`）+ 日期，长按出桌面菜单
- 搜索入口：覆盖层过滤（应用名 / 包名），回车启动第一条
- 收藏行：横排显示收藏应用的图标，点击启动，长按取消收藏

### 外观
- 圆角体系：卡片 20dp / 胶囊 22dp / 搜索框 14dp
- 液态玻璃：半透明 + 顶部高光 + 1dp 描边
- 真高斯模糊：弹层与搜索打开时对背后内容施加 `RenderEffect`（Android 12+）
- 界面背景是自有深色渐变，**不读取系统壁纸**

### 首次引导
安装后第一次打开走四步：说明边界 → **挑 1–7 个应用放首屏** → 通知使用权 → 设为默认桌面（桌面管理器）。

### 首屏与侧边栏
- 首屏只显示挑中的 1–7 个应用，其余不占位置
- 从屏幕右边缘往左滑 → 侧边栏（搜索 + 全部应用）
- 滚动条手柄默认隐藏，滑动时才浮现，1.6 秒后自动淡出

### 系统集成
- 注册 `CATEGORY_HOME`，可被系统选为默认桌面
- 一键「设为默认桌面」（`RoleManager.ROLE_HOME`，失败回落系统设置）
- 安装 / 卸载 / 更新应用后自动刷新
- 应用快捷方式走 `LauncherApps.getShortcuts`；非默认桌面时系统会拒绝，静默降级为不显示

### 性能
- 图标 `LruCache`（按 `包名/Activity@尺寸`）+ 后台解码，主线程只回填
- 取不到图标时用「深色圆角块 + 首字」兜底
- 应用清单查询在 IO 线程，主线程零 `PackageManager` IPC

## 技术栈

| 层 | 技术 |
|---|---|
| 语言 | Kotlin 1.9.24 |
| UI | 原生 View + `RecyclerView`，无 Compose、无 AppCompat |
| 自绘控件 | `ScrollbarView`（DST_IN 渐隐 + 拖动条）、`ScrollbarHandle`、`ElasticDragDismissFrameLayout`、`MaxLinearLayout` |
| 并发 | kotlinx-coroutines 1.8.1 |
| 存储 | `SharedPreferences`（桌面布局以 `包名/Activity` 行分隔，纯文本可手改） |
| 系统接口 | PackageManager、RoleManager、Intent.ACTION_MAIN/CATEGORY_HOME、AppWidgetHost（M2） |
| 构建 | Gradle 8.7 + AGP 8.5.2，compileSdk 34 / minSdk 26 |

### 架构要点

- **单 Activity**：`HomeActivity` 同时承载桌面层与抽屉层，靠 `visibility` + alpha 切换，避免 Activity 跳转开销。
- **手势在分发层判**：`ScrollView` 会拦截拖拽事件，`GestureDetector.onFling` 拿不到，所以上下滑在 `dispatchTouchEvent` 里按「位移 > 110dp 且 1200ms 内完成」判定。
- **图标按 tag 回填**：`convertView` 复用时先记 `tag = key`，异步解码回来若 tag 已变则丢弃，避免滑动错位。
- **版式 token 对齐天枢面板**：底 `#0D1017`、主文字 `#E7ECF3`、强调 `#4A8CF7`、玻璃面 + 1dp 描边、圆角 14dp。

---

## 构建

```bash
# 需要 JDK 17、Android SDK（compileSdk 34）
sh gradlew :app:assembleDebug     # 调试包
sh gradlew :app:assembleRelease   # 正式签名包，需要 keystore.properties
```

产物：`app/build/outputs/apk/release/app-release.apk`

arm64 开发机（手机内直接构建）：SDK 自带的 `aapt2` 只有 x86_64 版，`gradle.properties` 里
`android.aapt2FromMavenOverride=/opt/aapt2shim/aapt2` 指向 qemu 包装脚本；普通 x86_64 电脑删掉这一行。
exFAT 分区不保留执行位，所以用 `sh gradlew` 而不是 `./gradlew`。

---

## 数据与隐私

- 不申请 `INTERNET` 权限，没有网络代码
- 桌面布局、设置只存在本机 `SharedPreferences`
- 不采集设备信息、不上报任何统计
- 卸载即删除全部数据

详见 [PRIVACY.md](PRIVACY.md)。

---

## 免责声明

本项目为个人自用桌面，与任何手机厂商、系统桌面无关联。国产 ROM 可能在重启或系统更新后把默认桌面重置回系统桌面，这是系统行为，与本项目无关。

---

## 许可与致谢

- 代码：MIT，见 [LICENSE](LICENSE)
- 视觉 token（配色 / 圆角 / 玻璃）沿用「神羽·天枢」面板体系
- 后续若引入霞鹜文楷 Screen 字体，将按 OFL-1.1 单列于 `THIRD_PARTY_NOTICES.md`
- 作者形象为作者私设，不在 MIT 授权内

---

## 版本规则

功能更新中位 +1（0.1.0 → 0.2.0）；修复末位 +0.1（0.1.0 → 0.1.1）；单位满 10 进一。
`versionCode = major*100 + minor*10 + patch`。

## 路线

| 阶段 | 内容 | 状态 |
|---|---|---|
| M0 | 骨架：启动 + 默认桌面 | ✅ |
| M1 | Niagara 式单列列表、字母索引、收藏、隐藏、快捷方式 | ✅ 0.2.0 |
| M1.5 | 照 Niagara 结构重做：RecyclerView + 滚动容器 + 统一弹层 | ✅ 0.3.0 |
| M2 | 通知徽标/内嵌通知、popup 小组件、图标包、主题 | 计划中 |
| M3 | 自定义手势、使用统计、多用户/工作资料 | 可选 |

详见 [docs/立项书.md](docs/立项书.md) 与 [docs/系列对齐报告.md](docs/系列对齐报告.md)。

---

## 联系

**QQ：3782073674**
