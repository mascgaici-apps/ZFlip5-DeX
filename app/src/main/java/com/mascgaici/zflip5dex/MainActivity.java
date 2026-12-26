package com.mascgaici.zflip5dex;

import android.app.Activity;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.hardware.display.DisplayManager;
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

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(24), dp(20), dp(24));
        TextView title = new TextView(this);
        title.setText("ZFlip5 DeX");
        title.setTextSize(26);
        root.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("独立 DeX 扩展 · 只读兼容性诊断");
        subtitle.setTextSize(14);
        subtitle.setPadding(0, dp(6), 0, dp(14));
        root.addView(subtitle);

        diagnosticsButton = new Button(this);
        diagnosticsButton.setText("读取 DeX / 外接显示器系统状态");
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
        refreshReport();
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
        out.append("设备信息\n型号：").append(Build.MODEL)
            .append("\n设备代号：").append(Build.DEVICE)
            .append("\nAndroid：").append(Build.VERSION.RELEASE)
            .append(" / API ").append(Build.VERSION.SDK_INT)
            .append("\nBuild：").append(Build.DISPLAY).append("\n\n");

        out.append("三星桌面相关组件（包名筛查）\n");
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

        out.append("\n显示器列表\n");
        DisplayManager dm = (DisplayManager) getSystemService(DISPLAY_SERVICE);
        Display[] displays = dm.getDisplays();
        if (displays.length == 0) out.append("系统未报告显示器\n");
        for (Display display : displays) {
            Display.Mode mode = display.getMode();
            out.append(String.format(Locale.US, "%s | id=%d | %dx%d | %.1f Hz | state=%d\n",
                display.getName(), display.getDisplayId(), mode.getPhysicalWidth(),
                mode.getPhysicalHeight(), mode.getRefreshRate(), display.getState()));
        }

        out.append("\nShizuku\n");
        boolean alive;
        try { alive = Shizuku.pingBinder(); } catch (Throwable ignored) { alive = false; }
        out.append("服务连接：").append(alive ? "已连接" : "未连接").append("\n");
        if (alive) {
            try {
                out.append("应用授权：").append(Shizuku.checkSelfPermission()
                    == PackageManager.PERMISSION_GRANTED ? "已授权" : "未授权").append("\n");
            } catch (Throwable ignored) { out.append("授权状态：暂时无法读取\n"); }
        }
        out.append("\n诊断说明\n按钮只执行读取命令，不写入 Settings、不切换 DeX、不启动/停止系统服务。");
        report.setText(out.toString());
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
        diagnosticsButton.setText("正在读取（只读）…");
        worker.execute(() -> {
            String result = executeReadOnlyProbe();
            mainHandler.post(() -> {
                diagnosticsButton.setEnabled(true);
                diagnosticsButton.setText("重新读取 DeX / 外接显示器系统状态");
                report.append("\n\n========== Shizuku 系统只读诊断 ==========\n");
                report.append(result);
            });
        });
    }

    private String executeReadOnlyProbe() {
        String script =
            "echo '--- Build / One UI ---'; " +
            "getprop ro.build.version.release; getprop ro.build.version.sdk; " +
            "getprop ro.build.display.id; getprop ro.build.version.oneui; " +
            "echo '--- Desktop-related global settings (read only) ---'; " +
            "for k in force_desktop_mode_on_external_displays dex_on_external_display " +
            "mirror_built_in_display; do echo \"$k=$(settings get global $k)\"; done; " +
            "echo '--- Display service summary ---'; " +
            "dumpsys display 2>/dev/null | grep -Ei 'DisplayDeviceInfo|mDisplayId|FLAG_PRESENTATION|FLAG_PRIVATE|state=|supportedModes' | head -80; " +
            "echo '--- Samsung DeX / desktop packages ---'; " +
            "pm list packages 2>/dev/null | grep -Ei 'dex|desktop|sem|multiwindow|launcher' | head -100; " +
            "echo '--- Relevant system activities ---'; " +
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
