package com.mascgaici.zflip5dex;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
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
import android.widget.Toast;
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
    private String reportText = "";
    private DisplayManager displayManager;
    private InputManager inputManager;
    private boolean listenersRegistered = false;
    private DesktopPresentation desktopPresentation;

    private final DisplayManager.DisplayListener displayListener = new DisplayManager.DisplayListener() {
        @Override public void onDisplayAdded(int displayId) { refreshReport(); updateExternalDesktop(); }
        @Override public void onDisplayRemoved(int displayId) { refreshReport(); updateExternalDesktop(); }
        @Override public void onDisplayChanged(int displayId) { refreshReport(); updateExternalDesktop(); }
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
        diagnosticsButton.setText("刷新设备诊断");
        diagnosticsButton.setOnClickListener(v -> {
            refreshReport();
            Toast.makeText(this, "设备信息已刷新", Toast.LENGTH_SHORT).show();
        });
        root.addView(diagnosticsButton);

        Button copyButton = new Button(this);
        copyButton.setText("一键复制完整诊断报告");
        copyButton.setOnClickListener(v -> copyReport());
        root.addView(copyButton);

        Button shareButton = new Button(this);
        shareButton.setText("分享 / 导出诊断报告");
        shareButton.setOnClickListener(v -> shareReport());
        root.addView(shareButton);

        Button shizukuButton = new Button(this);
        shizukuButton.setText("检查 Shizuku 授权");
        shizukuButton.setOnClickListener(v -> requestDiagnosticsPermission());
        root.addView(shizukuButton);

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
        updateExternalDesktop();
    }

    @Override protected void onPause() {
        dismissExternalDesktop();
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

    private void updateExternalDesktop() {
        if (isFinishing() || isDestroyed() || displayManager == null) return;
        Display target = null;
        for (Display candidate : displayManager.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION)) {
            if (candidate.getDisplayId() != Display.DEFAULT_DISPLAY && candidate.isValid()) {
                target = candidate;
                break;
            }
        }
        if (target == null) {
            dismissExternalDesktop();
            return;
        }
        if (desktopPresentation != null) {
            try {
                if (desktopPresentation.isShowing()
                        && desktopPresentation.getDisplay().getDisplayId() == target.getDisplayId()) return;
            } catch (Throwable ignored) { }
            dismissExternalDesktop();
        }
        try {
            desktopPresentation = new DesktopPresentation(this, target);
            desktopPresentation.setOnDismissListener(dialog -> desktopPresentation = null);
            desktopPresentation.show();
        } catch (Throwable error) {
            desktopPresentation = null;
            appendStatus("\\n外接屏桌面启动失败：" + error.getClass().getSimpleName());
        }
    }

    private void dismissExternalDesktop() {
        if (desktopPresentation != null) {
            try { desktopPresentation.dismiss(); } catch (Throwable ignored) { }
            desktopPresentation = null;
        }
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
        setReportText(out.toString());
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
                out.append("关联显示器 ID：").append(readAssociatedDisplayId(device)).append("\n");
            }
            boolean x = false, y = false, mtX = false, mtY = false;
            boolean mtSlot = false, mtTrackingId = false, mtTouchMajor = false;
            for (InputDevice.MotionRange range : device.getMotionRanges()) {
                int axis = range.getAxis();
                if (axis == 0) x = true;
                if (axis == 1) y = true;
                if (axis == 53) mtX = true;
                if (axis == 54) mtY = true;
                if (axis == 47) mtSlot = true;
                if (axis == 56) mtTrackingId = true;
                if (axis == 48) mtTouchMajor = true;
                String axisName = motionAxisName(axis);
                if (axisName != null) {
                    out.append("  ").append(axisName).append("（轴 ").append(axis).append("）：")
                        .append(String.format(Locale.US, "%.0f 至 %.0f", range.getMin(), range.getMax()))
                        .append("\\n");
                }
            }
            out.append("基础坐标轴：X=").append(x ? "有" : "无")
                .append("，Y=").append(y ? "有" : "无").append("\\n");
            out.append("多点触控轴：MT_X=").append(mtX ? "有" : "无")
                .append("，MT_Y=").append(mtY ? "有" : "无")
                .append("，MT_SLOT=").append(mtSlot ? "有" : "无")
                .append("，MT_TRACKING_ID=").append(mtTrackingId ? "有" : "无")
                .append("，MT_TOUCH_MAJOR=").append(mtTouchMajor ? "有" : "无").append("\\n");
            out.append("多点触控能力：").append(mtX && mtY ? "检测到多点坐标轴，仍需实测触点数量" : "公开轴信息不足，不能据此判定不支持多点触控")
                .append("\\n\\n");
        }
    }

    private String motionAxisName(int axis) {
        switch (axis) {
            case 0: return "X";
            case 1: return "Y";
            case 4: return "TOUCH_MAJOR";
            case 5: return "TOUCH_MINOR";
            case 6: return "TOOL_MAJOR";
            case 7: return "TOOL_MINOR";
            case 8: return "ORIENTATION";
            case 47: return "MT_SLOT";
            case 48: return "MT_TOUCH_MAJOR";
            case 49: return "MT_TOUCH_MINOR";
            case 50: return "MT_WIDTH_MAJOR";
            case 51: return "MT_WIDTH_MINOR";
            case 52: return "MT_ORIENTATION";
            case 53: return "MT_POSITION_X";
            case 54: return "MT_POSITION_Y";
            case 55: return "MT_TOOL_TYPE";
            case 56: return "MT_TRACKING_ID";
            case 57: return "MT_PRESSURE";
            default: return null;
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
        refreshReport();
        diagnosticsButton.setText("重新检查");
        appendStatus("\n\n【Shizuku 授权】已获得授权。当前版本使用公开 Android API 读取显示器和输入设备；系统级 dumpsys / getevent 采集尚未接入受支持的 Shizuku UserService，因此不会显示为已执行。");
    }

    private String readAssociatedDisplayId(InputDevice device) {
        try {
            Object value = InputDevice.class.getMethod("getAssociatedDisplayId").invoke(device);
            return String.valueOf(value);
        } catch (Throwable ignored) {
            return "当前系统 API 未公开此字段";
        }
    }

    private void setReportText(String value) {
        reportText = value == null ? "" : value;
        if (report != null) report.setText(reportText);
    }

    private void copyReport() {
        if (reportText.isEmpty()) refreshReport();
        ClipboardManager clipboard = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (clipboard == null) {
            Toast.makeText(this, "无法访问系统剪贴板", Toast.LENGTH_LONG).show();
            return;
        }
        clipboard.setPrimaryClip(ClipData.newPlainText("ZFlip5-DeX 诊断报告", reportText));
        Toast.makeText(this, "完整诊断报告已复制，可以直接粘贴发送", Toast.LENGTH_LONG).show();
    }

    private void shareReport() {
        if (reportText.isEmpty()) refreshReport();
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(Intent.EXTRA_SUBJECT, "ZFlip5-DeX 设备诊断报告");
        send.putExtra(Intent.EXTRA_TEXT, reportText);
        startActivity(Intent.createChooser(send, "分享诊断报告"));
    }

    private void appendStatus(String message) {
        if (report != null) setReportText(reportText + message);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
