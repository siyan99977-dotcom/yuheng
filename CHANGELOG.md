# 更新记录

## 0.4.0 — 圆角 / 液态玻璃 / 首次引导
- **全部圆角化**：设置页原来是代码里的 `setBackgroundColor` 色块（所以是直角），改成一整套圆角玻璃卡片
  - 卡片 20dp、按钮与胶囊 22dp、弹层 20dp、搜索框 14dp
- **液态玻璃**：`bg_glass_card` / `bg_glass_pill` = 半透明白 + 顶部高光渐变 + 1dp 描边
- **真高斯模糊**：弹层 / 搜索打开时，对背后的列表与收藏行施加 `RenderEffect.createBlurEffect(16f)`（API 31+）；对话框额外请求窗口 `blur-behind`。低版本或 ROM 禁用时静默降级为半透明
- **首次安装引导**（`OnboardingActivity`，3 步）：
  1. 说明边界（不联网、不读壁纸、只读应用清单）
  2. 通知使用权（只统计条数）
  3. 设为默认桌面（`RoleManager.ROLE_HOME`，即桌面管理器）
  走完才写 `onboarding_done`；中途返回可回退一步
- 设置页重做：图标大小（28–52dp）、未读徽标开关、显示系统应用、恢复隐藏、重新运行引导
- 通知权限询问从 `AlertDialog` 换成玻璃弹层，与整体一致

## 0.3.2 — 与系统壁纸解耦
- `windowShowWallpaper` 关掉，窗口背景改为自有渐变（`#0D1017 → #12161F`，系列 token）
- 不再显示、也不读取手机壁纸；代码里没有任何 `WallpaperManager` 调用
- 移除 `SET_WALLPAPER` 权限（本来就没用到）
- 桌面与系统桌面彻底分离：应用清单只读，背景自成一套

## 0.3.1 — 通知徽标 + 权限主动申请
- 新增 `YHNotificationListener`（`BIND_NOTIFICATION_LISTENER_SERVICE`）：只统计每个应用的未读条数，跳过常驻/分组摘要通知，不读正文、不落盘
- 新增 `BadgeStore`：内存里的 包名→条数 表，进程结束即清空
- 应用列表右侧显示未读徽标（>9 显示 9+）
- **首次启动主动询问通知使用权**：还没授权时弹说明（用途 + 只统计数量），选「去开启」直接跳系统设置；拒绝后改为顶部横幅常驻入口
- 设置页新增「通知使用权」入口
- 未授权时功能自动降级：不显示徽标，不报错

## 0.3.0 — 照 Niagara 结构重做列表层
结构照 `bitpit.launcher` 1.15.20 的 `home_activity.xml` 与对应控件实现（自用，不走 MIT 兼容）：

- 列表换成 `RecyclerView`，外面包一层自定义 `ScrollbarView`：
  - 上下边缘淡出用 `saveLayer` + `PorterDuff.Mode.DST_IN` + `LinearGradient`（照抄它 0/0.66/1.0 与 0/0.33/1.0 的渐变节点），内容是真渐隐而不是被盖一层
  - 右侧可拖动手柄 + 按比例跳转，滚动时同步当前分组字母
- 新增 `ScrollbarHandle`（圆点 + 分组字母）、`MaxLinearLayout`（弹层限宽 478dp 思路）、`ElasticDragDismissFrameLayout`（下拉 150dp 关闭）
- 所有二级操作收进同一个弹层（`popup_container`）：应用菜单、快捷方式列表、桌面菜单，替代原来的 `AlertDialog`
- 清单属性对齐：去掉 `excludeFromRecents`，加 `resumeWhilePausing`、`taskAffinity=""`、`clearTaskOnLaunch`
- 移除 ListView 版适配器与旧字母条

## 0.2.0 — 形态改为 Niagara 式单列
- 桌面从「网格 + 抽屉」改为**单列竖向列表**：字母分组标头 + 右边缘字母索引
- 中文分组用 `AlphabeticIndex` 按拼音归桶（「微信」落 W，不再全堆在 #）
- 顶栏：时钟 / 日期 / 搜索入口 / 收藏快捷行（收藏横排置顶，长按取消）
- 点击启动；长按出菜单：快捷方式（`LauncherApps`，需默认桌面权限）/ 收藏 / 隐藏 / 应用信息 / 卸载
- 搜索改为覆盖层，不新开 Activity；回车直接启动第一条
- 应用可隐藏，长按桌面空白一键恢复全部
- 版本按系列规则 0.1.0 → 0.2.0（versionCode 20）

## 0.1.0 — M0 骨架
- 桌面应用网格：列数 3–6、图标缩放 70%–140%、应用名可关
- 应用抽屉：全量列表 + 实时搜索（名称 / 包名）+ 中文拼音排序
- 点按启动；长按菜单：应用信息 / 卸载 / 从桌面移除 / 添加到桌面
- 手势：桌面上滑开抽屉、抽屉顶部下滑收起、长按空白出桌面菜单
- 安装 / 卸载 / 更新应用后自动刷新
- 一键「设为默认桌面」（RoleManager，失败回落系统设置）
- 图标 LruCache + 后台解码 + 首字兜底块
- 包名对齐系列：`com.siyan.shenyu.yuheng`；应用名「神羽·玉衡」
- 配色 token 对齐系列（天枢面板）：底 `#0D1017`、强调 `#4A8CF7`、玻璃面 + 1dp 描边、圆角 14dp
