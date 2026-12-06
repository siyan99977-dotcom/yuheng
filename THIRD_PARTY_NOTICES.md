# 第三方资源说明

## 代码依赖

| 组件 | 版本 | 许可 | 用途 |
|---|---|---|---|
| AndroidX Core KTX | 1.13.1 | Apache-2.0 | Kotlin 扩展（`toBitmap` 等） |
| kotlinx-coroutines-android | 1.8.1 | Apache-2.0 | 后台加载图标与应用列表 |

两者均为构建期依赖，未修改源码。

## 字体

M0 未内置字体，全部使用系统字体。

计划在 M2 引入 **霞鹜文楷 Screen**（LXGW WenKai Screen）子集，用于桌面应用名与设置页，
届时按 SIL Open Font License 1.1 在此登记，并保留原始许可文本。

## 视觉

配色 token（底色 / 玻璃面 / 描边 / 强调色 / 状态色）与圆角规格取自「神羽·天枢」面板体系，
同属本系列，无第三方授权问题。

## 图标

应用图标全部由系统 `PackageManager` 提供，本项目不内置任何商业应用图标。
启动图标（四芒星）为自绘 vector，不使用任何官方标识。
