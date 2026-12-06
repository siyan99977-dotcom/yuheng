# 保留 Launcher 组件名，避免被 R8 改名后系统桌面绑定失效
-keep class com.siyan.shenyu.yuheng.ui.HomeActivity { *; }
-keep class com.siyan.shenyu.yuheng.YHApplication { *; }
