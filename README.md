# ZFlip5-DeX

**项目语言：简体中文。**

面向 Samsung Galaxy Z Flip 5（SM-F731N）的独立桌面扩展项目，目标是在外接显示器和手机外屏上提供尽可能完整的 DeX 类桌面体验。

## 当前阶段

**阶段 0：独立工程与只读兼容性诊断**

- 独立 Android Java 工程，最低支持 Android 11（API 31），使用 Android SDK 36。
- 中文界面通过公开 Android API 查看设备信息、桌面相关组件、显示器信息、输入设备和触摸坐标能力。
- 可检查 Shizuku 服务连接与授权状态；当前尚未通过 Shizuku UserService 执行系统级 shell 诊断。
- 外接显示器或触摸设备插拔时自动刷新诊断结果。
- 当前版本不修改系统设置、不切换 DeX、不注入触摸事件。

## 独立性与安全边界

- 本项目与 Cover OS / ZFlip5-Mirror 分开开发。
- 不修改 Cover OS 的应用中心、快捷栏、Dock、多任务界面或既有镜像功能。
- 不需要 Root、解锁 Bootloader、刷机或修改系统分区。
- 后续如需修改系统设置，必须先记录原值，并确保停止、拔线、崩溃或重启时能够恢复。
- 触摸转发功能必须以真实触摸事件为目标，不能用模拟单击冒充滑动或多点触控。

## 上游参考与许可

技术行为参考：https://github.com/Vedjamkar/flipex

上游仓库目前未提供 LICENSE 文件。本项目不会在未获得明确许可前复制或重新发布上游源代码；当前从 Android / Shizuku 的公开接口独立实现。

## 构建

需要 JDK 17、Gradle 9.3.1 或兼容版本：

```bash
gradle :app:assembleDebug
```

GitHub Actions 从仓库组织密钥中读取以下签名配置，密钥不会提交到源码仓库：

- `SIGNING_KEYSTORE_BASE64`
- `SIGNING_STORE_PASSWORD`
- `SIGNING_KEY_ALIAS`
- `SIGNING_KEY_PASSWORD`

## 下一阶段

1. 确认 USB-C 一线通触摸设备是否被 Android 正确枚举。
2. 确认触摸设备与外接显示器的关联关系、坐标范围和多点触控能力。
3. 在独立、可关闭的模块中验证外接屏真实触摸事件转发。
4. 保留鼠标、键盘输入，并验证 Cover OS 原有功能不受影响。
