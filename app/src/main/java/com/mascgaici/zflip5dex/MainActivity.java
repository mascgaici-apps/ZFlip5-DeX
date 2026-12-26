package com.mascgaici.zflip5dex;

import android.app.Activity;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.hardware.display.DisplayManager;
import android.hardware.input.InputManager;
import android.view.InputDevice;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Display;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import rikka.shizuku.Shizuku;

/**
 * Read-only compatibility probe for Samsung external-display desktop mode.
 * No system settings or persistent device state are modified by this activity.
 */
public final class MainActivity extends Activity {
    private static final int SHIZUKU_REQUEST_CODE = 4107;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private TextView report;
    private Button diagnosticsButton;
    private DisplayManager displayManager;
    private InputManager inputManager;
    private boolean listenersRegistered = false;

    private final DisplayManager.DisplayListener displayListener = new DisplayManager.DisplayListener() {
        @Override public void onDisplayAdded(int displayId) { refreshReport(); }
        @Override public void onDisplayRemoved(int displayId) { refreshReport(); }
        @Override public void onDisplayChanged(int displayId) { refreshReport(); }
    };

    private final InputManager.InputDeviceListener inputDeviceListener = new InputManager.InputDeviceListener() {
        @Override public void onInputDeviceAdded(int deviceId) { refreshReport(); }
        @Override public void onInputDeviceRemoved(int deviceId) { refreshReport(); }
        @Override public void onInputDeviceChanged(int deviceId) { refreshReport(); }
    };

    private final Shizuku.OnRequestPermissionResultListener permissionListener =
        (requestCode, grantResult) -> {
            if (requestCode == SHIZUKU_REQUEST_CODE) {
                refreshReport();
                if (grantResult == PackageManager.PERMISSION_GRANTED) {
                    runReadOnlyDiagnostics();
                }
            }
        };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Shizuku.addRequestPermissionResultListener(permissionListener);
        displayManager = (DisplayManager) getSystemService(DISPLAY_SERVICE);
        inputManager = (InputManager) getSystemService(INPUT_SERVICE);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(24), dp(20), dp(24));
        TextView title = new TextView(this);
        title.setText("ZFlip5 DeX");
        title.setTextSize(26);
        root.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("独立桌面扩展 · 简体中文 · 只读兼容性诊断");
        subtitle.setTextSize(14);
        subtitle.setPadding(0, dp(6), 0, dp(14));
        root.addView(subtitle);

        diagnosticsButton = new Button(this);
        diagnosticsButton.setText("开始诊断");
        diagnosticsButton.setOnClickListener(v -> requestDiagnosticsPermission());
        root.addView(diagnosticsButton);

        report = new TextView(this);
        report.setTextSize(14);
        report.setTextIsSelectable(true);
        report.setPadding(0, dp(14), 0, 0);
        root.addView(report);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(root);
        setContentView(scroll);
        refreshReport();
    }

    @Override protected void onResume() {
        super.onResume();
        if (!listenersRegistered) {
            if (displayManager != null) displayManager.registerDisplayListener(displayListener, mainHandler);
            if (inputManager != null) inputManager.registerInputDeviceListener(inputDeviceListener, mainHandler);
            listenersRegistered = true;
        }
        refreshReport();
    }

    @Override protected void onPause() {
        if (listenersRegistered) {
            if (displayManager != null) displayManager.unregisterDisplayListener(displayListener);
            if (inputManager != null) inputManager.unregisterInputDeviceListener(inputDeviceListener);
            listenersRegistered = false;
        }
        super.onPause();
    }

    @Override protected void onDestroy() {
        Shizuku.removeRequestPermissionResultListener(permissionListener);
        worker.shutdownNow();
        super.onDestroy();
    }

    private void requestDiagnosticsPermission() {
        if (!Shizuku.pingBinder()) {
            appendStatus("\nShizuku 服务未连接。请先启动 Shizuku，再返回本应用。");
            return;
        }
        try {
            if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                runReadOnlyDiagnostics();
            } else {
                Shizuku.requestPermission(SHIZUKU_REQUEST_CODE);
            }
        } catch (Throwable error) {
            appendStatus("\n请求 Shizuku 授权失败：" + error.getClass().getSimpleName());
        }
    }

    private void refreshReport() {
        StringBuilder out = new StringBuilder();
        out.append("【设备信息】\n型号：").append(Build.MODEL)
            .append("\n设备代号：").append(Build.DEVICE)
            .append("\nAndroid：").append(Build.VERSION.RELEASE)
            .append(" / API ").append(Build.VERSION.SDK_INT)
            .append("\nBuild：").append(Build.DISPLAY).append("\n\n");

        out.append("\n【三星桌面相关组件】\n");
        List<String> packages = new ArrayList<>();
        try {
            for (PackageInfo info : getPackageManager().getInstalledPackages(0)) {
                String name = info.packageName.toLowerCase(Locale.ROOT);
                if (name.contains("dex") || name.contains("desktop")
                        || name.contains("launcher") || name.contains("multiwindow")) {
                    packages.add(info.packageName);
                }
            }
            Collections.sort(packages);
        } catch (Throwable error) {
            out.append("读取失败：").append(error.getClass().getSimpleName()).append("\n");
        }
        if (packages.isEmpty()) out.append("未发现匹配包名（不代表设备没有 DeX 组件）\n");
        for (String name : packages) out.append("• ").append(name).append("\n");

        out.append("\n【显示器列表】\n");
        Display[] displays = displayManager != null ? displayManager.getDisplays() : new Display[0];
        if (displays.length == 0) out.append("系统未报告显示器\n");
        for (Display display : displays) {
            Display.Mode mode = display.getMode();
            out.append(String.format(Locale.US, "%s | id=%d | %dx%d | %.1f Hz | state=%d\n",
                display.getName(), display.getDisplayId(), mode.getPhysicalWidth(),
                mode.getPhysicalHeight(), mode.getRefreshRate(), display.getState()));
        }

        out.append("\n【Shizuku 授权状态】\n");
        boolean alive;
        try { alive = Shizuku.pingBinder(); } catch (Throwable ignored) { alive = false; }
        out.append("服务连接：").append(alive ? "已连接" : "未连接").append("\n");
        if (alive) {
            try {
                out.append("应用授权：").append(Shizuku.checkSelfPermission()
                    == PackageManager.PERMISSION_GRANTED ? "已授权" : "未授权").append("\n");
            } catch (Throwable ignored) { out.append("授权状态：暂时无法读取\n"); }
        }
        out.append("\n【安全说明】\n本页面仅读取设备信息，不修改系统设置、不切换 DeX、不启动或停止系统服务。");
        appendInputDevices(out);
        report.setText(out.toString());
    }

    private void appendInputDevices(StringBuilder out) {
        out.append("\n【输入设备与触摸能力】\n");
        int[] ids = InputDevice.getDeviceIds();
        if (ids.length == 0) out.append("系统未报告输入设备。\n");
        for (int id : ids) {
            InputDevice device = InputDevice.getDevice(id);
            if (device == null) continue;
            out.append("设备：").append(device.getName()).append("（ID ").append(id).append("）\n");
            out.append("连接方式：").append(device.isExternal() ? "外接设备" : "内置 / 系统设备")
                .append("；厂商 ID：").append(device.getVendorId())
                .append("；产品 ID：").append(device.getProductId()).append("\n");
            out.append("输入类型：").append(sourceNames(device.getSources())).append("（0x").append(Integer.toHexString(device.getSources())).append("）\n");
            if (Build.VERSION.SDK_INT >= 33) {
                out.append("关联显示器 ID：").append(device.getAssociatedDisplayId()).append("\n");
            }
            boolean x = false, y = false, mtX = false, mtY = false;
            for (InputDevice.MotionRange range : device.getMotionRanges()) {
                int axis = range.getAxis();
                if (axis == 0) x = true;
                if (axis == 1) y = true;
                if (axis == 53) mtX = true;
                if (axis == 54) mtY = true;
                if (axis == 0 || axis == 1 || axis == 53 || axis == 54) {
                    out.append("  坐标轴 ").append(axis).append("：")
                        .append(String.format(Locale.US, "%.0f 至 %.0f", range.getMin(), range.getMax()))
                        .append("\n");
                }
            }
            out.append("触摸坐标：X=").append(x ? "有" : "无")
                .append("，Y=").append(y ? "有" : "无")
                .append("；多点触控：").append(mtX && mtY ? "检测到 X/Y 轴" : "未完整检测到 X/Y 轴")
                .append("\n\n");
        }
    }

    private String sourceNames(int sources) {
        List<String> names = new ArrayList<>();
        if ((sources & InputDevice.SOURCE_TOUCHSCREEN) == InputDevice.SOURCE_TOUCHSCREEN) names.add("触摸屏");
        if ((sources & InputDevice.SOURCE_MOUSE) == InputDevice.SOURCE_MOUSE) names.add("鼠标");
        if ((sources & InputDevice.SOURCE_STYLUS) == InputDevice.SOURCE_STYLUS) names.add("手写笔");
        if ((sources & InputDevice.SOURCE_KEYBOARD) == InputDevice.SOURCE_KEYBOARD) names.add("键盘");
        if ((sources & InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD) names.add("游戏控制器");
        return names.isEmpty() ? "其他输入设备" : String.join("、", names);
    }

    private void runReadOnlyDiagnostics() {
        if (!Shizuku.pingBinder()) {
            appendStatus("\nShizuku 服务未连接，无法读取系统级诊断。");
            return;
        }
        try {
            if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                appendStatus("\n尚未获得 Shizuku 授权。");
                return;
            }
        } catch (Throwable error) {
            appendStatus("\n无法确认 Shizuku 授权状态。");
            return;
        }

        diagnosticsButton.setEnabled(false);
        diagnosticsButton.setText("正在读取诊断信息…");
        worker.execute(() -> {
            String result = executeReadOnlyProbe();
            mainHandler.post(() -> {
                diagnosticsButton.setEnabled(true);
                diagnosticsButton.setText("重新诊断");
                report.append("\n\n========== 系统级只读诊断结果 ==========\n");
                report.append(result);
            });
        });
    }

    private String executeReadOnlyProbe() {
        String script =
            "echo '【系统版本 / One UI】'; " +
            "getprop ro.build.version.release; getprop ro.build.version.sdk; " +
            "getprop ro.build.display.id; getprop ro.build.version.oneui; " +
            "echo '【桌面相关系统设置（只读）】'; " +
            "for k in force_desktop_mode_on_external_displays dex_on_external_display " +
            "mirror_built_in_display; do echo \"$k=$(settings get global $k)\"; done; " +
            "echo '【显示器服务信息】'; " +
            "dumpsys display 2>/dev/null | grep -Ei 'DisplayDeviceInfo|mDisplayId|FLAG_PRESENTATION|FLAG_PRIVATE|state=|supportedModes' | head -80; " +
            "echo '【输入设备与显示器关联（系统输入服务）】'; " +
            "dumpsys input 2>/dev/null | grep -Ei 'Device [0-9]+|Name:|Descriptor:|Location:|Sources:|DisplayId:|Motion Ranges|ABS_MT_POSITION|ABS_X|ABS_Y' | head -180; " +
            "echo '【触摸设备能力（getevent，只读）】'; " +
            "getevent -lp 2>/dev/null | grep -A24 -B2 -Ei 'touch|ABS_MT_POSITION_X|ABS_MT_POSITION_Y' | head -180; " +
            "echo '【三星 DeX / 桌面组件】'; " +
            "pm list packages 2>/dev/null | grep -Ei 'dex|desktop|sem|multiwindow|launcher' | head -100; " +
            "echo '【相关桌面启动入口】'; " +
            "cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.LAUNCHER 2>/dev/null | grep -Ei 'dex|desktop|secondary|launcher' | head -80";
        try {
            Process process = Shizuku.newProcess(new String[]{"sh", "-c", script}, null, null);
            StringBuilder output = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (output.length() < 24000) output.append(line).append('\n');
                }
            }
            int exitCode = process.waitFor();
            output.append("\n诊断命令退出码：").append(exitCode);
            if (output.length() <= 80) output.append("\n系统未返回可用内容。");
            return output.toString();
        } catch (Throwable error) {
            return "执行失败：" + error.getClass().getSimpleName() + ": " +
                String.valueOf(error.getMessage());
        }
    }

    private void appendStatus(String message) {
        if (report != null) report.append(message);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
