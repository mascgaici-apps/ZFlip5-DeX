# 首次实机测试 — SM-F731N

## 测试目的

确认手机通过 USB-C 一线通连接外接显示器时，Android 是否识别外接显示器和触摸输入设备，并读取其显示器关联关系与坐标能力。

## 测试步骤

1. 安装 CI 生成的测试 APK；不要卸载或修改 Cover OS。
2. 打开 ZFlip5-DeX，检查设备型号、Android 版本和系统构建信息。
3. 如需检查 Shizuku 状态，启动 Shizuku；授权不是读取 Android 公共显示器 / 输入设备 API 的前提。
4. 使用 USB-C 一线通连接触摸显示器。
5. 点击“开始诊断”，记录显示器数量、ID、名称、分辨率、刷新率和状态。
6. 查看“输入设备与触摸能力”，确认是否出现外接触摸设备、厂商 ID、产品 ID、关联显示器 ID、坐标轴范围和多点触控轴。
7. 测试期间确认 Cover OS 的外屏功能仍然正常。
8. 当前诊断版本不会开启桌面模式，也不会注入或拦截触摸事件。

## 辅助只读命令

当前 APK 只使用公开 Android API 读取设备、显示器和输入设备信息。Shizuku UserService 系统级采集尚未接入。需要更完整底层信息时，可通过 ADB 额外收集：

```bash
adb shell dumpsys display
adb shell dumpsys input
adb shell dumpsys window displays
adb shell getevent -lp
adb shell settings get global force_desktop_mode_on_external_displays
adb shell settings get global dex_on_external_display
adb shell settings get global mirror_built_in_display
```

## 回传内容

请提供应用中完整的诊断报告，尤其是：

- 外接显示器的 Display ID 和分辨率。
- 外接触摸设备名称及厂商 / 产品 ID。
- 输入设备关联的 Display ID。
- X/Y 和多点触控坐标轴的范围。
- `dumpsys input` 中对应设备的来源与显示器关联信息。

分享前请检查报告中是否包含个人信息。
