package com.mascgaici.zflip5dex;

import android.app.Activity;
import android.content.pm.PackageInfo;
import android.hardware.display.DisplayManager;
import android.os.Build;
import android.os.Bundle;
import android.view.Display;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import rikka.shizuku.Shizuku;

/** Initial read-only probe. This screen intentionally does not change system settings. */
public final class MainActivity extends Activity {
    private TextView report;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(24), dp(20), dp(24));
        TextView title = new TextView(this);
        title.setText("ZFlip5 DeX");
        title.setTextSize(26);
        root.addView(title);
        TextView subtitle = new TextView(this);
        subtitle.setText("独立 DeX 扩展 · 第一阶段：只读兼容性检查");
        subtitle.setTextSize(14);
        subtitle.setPadding(0, dp(6), 0, dp(18));
        root.addView(subtitle);
        report = new TextView(this);
        report.setTextSize(14);
        report.setTextIsSelectable(true);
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

        out.append("\n外接显示器\n");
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
                    == android.content.pm.PackageManager.PERMISSION_GRANTED ? "已授权" : "未授权").append("\n");
            } catch (Throwable ignored) { out.append("授权状态：暂时无法读取\n"); }
        }
        out.append("\n安全状态\n本版本只读取设备信息和显示器状态，不修改系统设置。")
            .append("\nCover OS、应用中心、快捷栏、Dock 和多任务均不受本项目影响。");
        report.setText(out.toString());
    }

    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
}
