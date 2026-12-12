# mForceSleep

Manually activate Xiaomi PowerKeeper’s nighttime sleep policy during the day.

在白天一键息屏，触发小米「电量与性能」的夜间睡眠策略。亮屏后由系统恢复。睡眠时 Wi-Fi 和移动数据可能关闭，通知和无线 ADB 会中断。

## 适配范围

实验项目。原型在 REDMI K80 Pro、OS2.0.15.0.VOMCNXM、Android 15、PowerKeeper 4.2.00、KernelSU 和 LSPosed 2.1.0 上验证过进入和亮屏恢复。未测长期省电效果。其他版本内部消息编号可能不同，请勿盲用。

## 使用

1. 安装 APK，在 LSPosed 中启用，只勾选电量与性能（com.miui.powerkeeper），重启设备。
2. 在 Root 管理器中授权 mForceSleep。刷新状态出现 hook=ready 后点击「立即进入小米睡眠」。
3. 亮屏退出，必要时点击「恢复正常状态」。卸载前先恢复并关闭模块。

公开版包名为 io.github.leowood2000.mforcesleep。旧版原型用户请先停用旧模块，避免重复加载。

## 工作原理

模块在 PhoneSleepModeController 的 Handler 线程调用夜间初始化和睡眠检查，临时放行 hasTimeToSleep 并设置 mForceSleep，在 finally 中还原。App 通过具备系统 dump 权限的命令通道控制模块。不会保证 CPU 硬件深睡。

## 构建

使用 JDK 17、Gradle 8.13 和 Android SDK 35，在项目目录运行 gradle assembleDebug。输出位于 build/outputs/apk/debug/。
