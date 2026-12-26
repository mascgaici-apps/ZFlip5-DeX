package com.mascgaici.zflip5dex;

import android.app.ActivityOptions;
import android.app.Presentation;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import android.view.Display;
import android.view.MotionEvent;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * First independent desktop shell shown on a presentation display.
 * App activities are requested on the external display when Android permits it.
 */
public final class DesktopPresentation extends Presentation {
    private final Context appContext;
    private LinearLayout appGrid;
    private TextView clockView;
    private TextView touchStatusView;
    private final SimpleDateFormat clockFormat = new SimpleDateFormat("HH:mm", Locale.getDefault());

    public DesktopPresentation(Context context, Display display) {
        super(context, display);
        appContext = context.getApplicationContext();
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setType(WindowManager.LayoutParams.TYPE_APPLICATION);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        LinearLayout root = new LinearLayout(getContext());
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(28, 22, 28, 16);
        root.setBackgroundColor(Color.rgb(17, 24, 39));

        LinearLayout top = new LinearLayout(getContext());
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView brand = new TextView(getContext());
        brand.setText("ZFlip5 DeX");
        brand.setTextColor(Color.WHITE);
        brand.setTextSize(24);
        brand.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        top.addView(brand, new LinearLayout.LayoutParams(0, -2, 1));
        clockView = new TextView(getContext());
        clockView.setTextColor(Color.rgb(220, 230, 245));
        clockView.setTextSize(18);
        top.addView(clockView);
        root.addView(top);

        TextView hint = new TextView(getContext());
        hint.setText("外接屏桌面 · 选择应用以尝试在此屏幕打开");
        hint.setTextColor(Color.rgb(170, 185, 205));
        hint.setTextSize(14);
        hint.setPadding(0, 8, 0, 18);
        root.addView(hint);

        ScrollView scroll = new ScrollView(getContext());
        appGrid = new LinearLayout(getContext());
        appGrid.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(appGrid);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout taskbar = new LinearLayout(getContext());
        taskbar.setGravity(Gravity.CENTER_VERTICAL);
        taskbar.setPadding(12, 8, 12, 8);
        taskbar.setBackground(roundRect(Color.rgb(35, 47, 66), 18));
        Button refresh = new Button(getContext());
        refresh.setText("应用列表");
        refresh.setOnClickListener(v -> populateApps());
        taskbar.addView(refresh);
        TextView status = new TextView(getContext());
        status.setText("  独立桌面预览");
        status.setTextColor(Color.WHITE);
        status.setTextSize(13);
        taskbar.addView(status, new LinearLayout.LayoutParams(0, -2, 1));
        Button close = new Button(getContext());
        close.setText("关闭桌面");
        close.setOnClickListener(v -> dismiss());
        taskbar.addView(close);
        root.addView(taskbar);

        touchStatusView = new TextView(getContext());
        touchStatusView.setText("触摸诊断：等待外接触摸事件");
        touchStatusView.setTextColor(Color.rgb(170, 185, 205));
        touchStatusView.setTextSize(12);
        touchStatusView.setPadding(4, 8, 4, 0);
        root.addView(touchStatusView);

        setContentView(root);
        updateClock();
        populateApps();
    }

    /**
     * Passive observation only: report events Android actually routes to this
     * Presentation window. No event injection, remapping, or interception.
     */
    @Override public boolean dispatchTouchEvent(MotionEvent event) {
        boolean handled = super.dispatchTouchEvent(event);
        if (touchStatusView != null && event != null && event.getPointerCount() > 0) {
            int action = event.getActionMasked();
            String actionName;
            switch (action) {
                case MotionEvent.ACTION_DOWN: actionName = "按下"; break;
                case MotionEvent.ACTION_UP: actionName = "抬起"; break;
                case MotionEvent.ACTION_POINTER_DOWN: actionName = "新增触点"; break;
                case MotionEvent.ACTION_POINTER_UP: actionName = "触点抬起"; break;
                case MotionEvent.ACTION_MOVE: actionName = "移动"; break;
                case MotionEvent.ACTION_CANCEL: actionName = "取消"; break;
                default: actionName = "其他(" + action + ")";
            }
            StringBuilder detail = new StringBuilder();
            int count = Math.min(event.getPointerCount(), 5);
            for (int i = 0; i < count; i++) {
                if (i > 0) detail.append(" | ");
                detail.append("#").append(event.getPointerId(i))
                        .append(" (").append(String.format(Locale.US, "%.0f, %.0f", event.getX(i), event.getY(i)))
                        .append(") 压力=").append(String.format(Locale.US, "%.2f", event.getPressure(i)));
            }
            touchStatusView.setText(String.format(Locale.getDefault(),
                    "外屏触摸：%s · 触点=%d · display=%d · device=%d · source=0x%x\\n%s",
                    actionName, event.getPointerCount(), getDisplay().getDisplayId(),
                    event.getDeviceId(), event.getSource(), detail.toString()));
        }
        return handled;
    }

    private void updateClock() {
        if (clockView != null) clockView.setText(clockFormat.format(new Date()));
    }

    private void populateApps() {
        if (appGrid == null) return;
        appGrid.removeAllViews();
        Intent query = new Intent(Intent.ACTION_MAIN, null);
        query.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> apps = getContext().getPackageManager().queryIntentActivities(query, 0);
        Collections.sort(apps, new Comparator<ResolveInfo>() {
            @Override public int compare(ResolveInfo a, ResolveInfo b) {
                return String.valueOf(a.loadLabel(getContext().getPackageManager()))
                        .compareToIgnoreCase(String.valueOf(b.loadLabel(getContext().getPackageManager())));
            }
        });

        TextView section = new TextView(getContext());
        section.setText("应用");
        section.setTextColor(Color.WHITE);
        section.setTextSize(20);
        section.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        section.setPadding(0, 8, 0, 14);
        appGrid.addView(section);

        GridLayout grid = new GridLayout(getContext());
        grid.setColumnCount(4);
        appGrid.addView(grid, new LinearLayout.LayoutParams(-1, -2));

        for (ResolveInfo info : apps) {
            final String packageName = info.activityInfo.packageName;
            final String className = info.activityInfo.name;
            String label = String.valueOf(info.loadLabel(getContext().getPackageManager()));
            LinearLayout tile = new LinearLayout(getContext());
            tile.setOrientation(LinearLayout.VERTICAL);
            tile.setGravity(Gravity.CENTER);
            tile.setPadding(8, 14, 8, 14);
            tile.setBackground(roundRect(Color.rgb(35, 47, 66), 16));
            ImageView icon = new ImageView(getContext());
            icon.setImageDrawable(info.loadIcon(getContext().getPackageManager()));
            icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(52, 52);
            iconParams.bottomMargin = 8;
            tile.addView(icon, iconParams);
            TextView name = new TextView(getContext());
            name.setText(label);
            name.setTextColor(Color.WHITE);
            name.setTextSize(13);
            name.setGravity(Gravity.CENTER);
            name.setMaxLines(2);
            tile.addView(name);
            tile.setOnClickListener(v -> launchOnExternalDisplay(packageName, className));
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = 0;
            lp.height = 132;
            lp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
            lp.setMargins(6, 6, 6, 6);
            grid.addView(tile, lp);
        }
        if (apps.isEmpty()) {
            TextView empty = new TextView(getContext());
            empty.setText("没有读取到可启动应用");
            empty.setTextColor(Color.WHITE);
            appGrid.addView(empty);
        }
    }

    private void launchOnExternalDisplay(String packageName, String className) {
        try {
            Intent launch = new Intent(Intent.ACTION_MAIN);
            launch.addCategory(Intent.CATEGORY_LAUNCHER);
            launch.setClassName(packageName, className);
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ActivityOptions options = ActivityOptions.makeBasic();
            options.setLaunchDisplayId(getDisplay().getDisplayId());
            appContext.startActivity(launch, options.toBundle());
        } catch (Throwable error) {
            Toast.makeText(getContext(), "无法在外接屏启动此应用：" +
                    error.getClass().getSimpleName(), Toast.LENGTH_LONG).show();
        }
    }

    private GradientDrawable roundRect(int color, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(radius);
        return drawable;
    }
}
