package com.xf8410.umalauncher;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 贴边竖侧边栏。手机上"包住游戏画面"只能靠 overlay 窗口，形态做成贴边抽屉。
 */
public class OverlayService extends Service {

    private static final String SO_URL = "http://127.0.0.1:18765";
    private static final String APP_URL = "http://127.0.0.1:18766";

    private static final int C_BG = 0xEE141821;
    private static final int C_LINE = 0xFF2A303C;
    private static final int C_TXT = 0xFFE6EAF2;
    private static final int C_DIM = 0xFF8B93A3;
    private static final int C_ACC = 0xFF2B5CFF;
    private static final int C_OK = 0xFF3DDC84;
    private static final int C_WAIT = 0xFFE0B341;
    private static final int C_OFF = 0xFFE05252;

    private WindowManager wm;
    private WindowManager.LayoutParams lp;
    private FrameLayout root;
    private TextView handle;
    private LinearLayout body;
    private boolean expanded = false;
    private volatile boolean running = true;

    private TextView dotView, phaseView, soView, appView, tsView;
    private LinearLayout pagesBlock;
    private final LinearLayout[] pages = new LinearLayout[4];
    private final TextView[] tabs = new TextView[4];

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService pool = Executors.newSingleThreadExecutor();
    private final SimpleDateFormat hms = new SimpleDateFormat("HH:mm:ss", Locale.US);

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        startAsForeground();
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        build();
        poll();
    }

    private void startAsForeground() {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(new NotificationChannel(
                    "sidebar", "侧边栏", NotificationManager.IMPORTANCE_LOW));
        }
        Notification n = new Notification.Builder(this, "sidebar")
                .setContentTitle("赛马娘侧边栏")
                .setContentText("正在游戏上方运行")
                .setSmallIcon(android.R.drawable.stat_sys_warning)
                .build();
        startForeground(1, n);
    }

    // ---------------- UI ----------------

    private void build() {
        root = new FrameLayout(this);

        handle = new TextView(this);
        handle.setText("❮");
        handle.setTextColor(Color.WHITE);
        handle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        handle.setGravity(Gravity.CENTER);
        handle.setBackground(bg(C_ACC, 8));
        handle.setOnClickListener(v -> expand());
        root.addView(handle, new FrameLayout.LayoutParams(dp(16), dp(64)));

        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setBackground(bg(C_BG, 10));
        body.setPadding(dp(10), dp(10), dp(10), dp(10));
        buildBody();
        body.setVisibility(View.GONE);
        root.addView(body, new FrameLayout.LayoutParams(dp(300), FrameLayout.LayoutParams.WRAP_CONTENT));

        lp = new WindowManager.LayoutParams(
                dp(16), dp(64),
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                        ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                        : WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.END | Gravity.CENTER_VERTICAL;
        lp.x = 0;
        lp.y = 0;

        try {
            wm.addView(root, lp);
        } catch (Throwable ignored) {
            stopSelf();
        }
    }

    private void buildBody() {
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = tv("赛马娘面板", 13, C_TXT, true);
        head.addView(title, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        dotView = tv("●", 11, C_OFF, true);
        head.addView(dotView);

        phaseView = tv(" offline ", 10, C_DIM, false);
        LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        pl.leftMargin = dp(6);
        head.addView(phaseView, pl);

        TextView close = tv("✕", 13, C_DIM, false);
        close.setPadding(dp(10), 0, 0, 0);
        close.setOnClickListener(v -> collapse());
        head.addView(close);

        body.addView(head);

        LinearLayout tabBar = new LinearLayout(this);
        tabBar.setOrientation(LinearLayout.HORIZONTAL);
        tabBar.setPadding(0, dp(8), 0, 0);
        String[] names = {"状态", "资源", "加速", "回放"};
        for (int i = 0; i < names.length; i++) {
            final int idx = i;
            TextView t = tv(names[i], 11, C_DIM, false);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, dp(6), 0, dp(6));
            t.setOnClickListener(v -> selectTab(idx));
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            tlp.leftMargin = dp(1);
            tlp.rightMargin = dp(1);
            tabBar.addView(t, tlp);
            tabs[i] = t;
        }
        body.addView(tabBar);

        pagesBlock = new LinearLayout(this);
        pagesBlock.setOrientation(LinearLayout.VERTICAL);
        pagesBlock.setPadding(0, dp(8), 0, 0);

        pages[0] = page();
        soView = kvRow(pages[0], "游戏 18765", "—");
        appView = kvRow(pages[0], "浮窗 18766", "—");
        kvRow(pages[0], "门控 phase", "—");
        tsView = kvRow(pages[0], "最近轮询", "—");

        pages[1] = page();
        pages[1].addView(tv("接线后由 /debug/inventory 填充", 11, C_DIM, false));
        kvGrid(pages[1]);

        pages[2] = page();
        LinearLayout chips = new LinearLayout(this);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        for (String s : new String[]{"1x", "2x", "4x", "8x"}) {
            TextView c = tv(s, 11, C_TXT, false);
            c.setPadding(dp(8), dp(4), dp(8), dp(4));
            c.setBackground(bg(0xFF232A36, 18));
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            clp.rightMargin = dp(5);
            chips.addView(c, clp);
        }
        pages[2].addView(chips);
        pages[2].addView(tv("未接线：只加速播放器，不动全局时钟", 10, C_DIM, false));

        pages[3] = page();
        pages[3].addView(tv("还没有回放记录", 11, C_DIM, false));

        ScrollView sv = new ScrollView(this);
        for (int i = 0; i < 4; i++) {
            pages[i].setVisibility(i == 0 ? View.VISIBLE : View.GONE);
            pagesBlock.addView(pages[i]);
        }
        sv.addView(pagesBlock);
        sv.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(260)));
        body.addView(sv);

        selectTab(0);
    }

    private void selectTab(int idx) {
        for (int i = 0; i < tabs.length; i++) {
            boolean on = i == idx;
            tabs[i].setTextColor(on ? Color.WHITE : C_DIM);
            tabs[i].setBackground(bg(on ? C_ACC : 0xFF1E222B, 6));
            pages[i].setVisibility(on ? View.VISIBLE : View.GONE);
        }
    }

    private void expand() {
        expanded = true;
        handle.setVisibility(View.GONE);
        body.setVisibility(View.VISIBLE);
        lp.width = dp(300);
        lp.height = WindowManager.LayoutParams.WRAP_CONTENT;
        lp.gravity = Gravity.END | Gravity.TOP;
        lp.y = dp(80);
        update();
    }

    private void collapse() {
        expanded = false;
        body.setVisibility(View.GONE);
        handle.setVisibility(View.VISIBLE);
        lp.width = dp(16);
        lp.height = dp(64);
        lp.gravity = Gravity.END | Gravity.CENTER_VERTICAL;
        lp.y = 0;
        update();
    }

    private void update() {
        try {
            wm.updateViewLayout(root, lp);
        } catch (Throwable ignored) {
        }
    }

    // ---------------- 轮询 ----------------

    private void poll() {
        pool.execute(() -> {
            while (running) {
                try {
                    refresh();
                } catch (Throwable ignored) {
                }
                try {
                    Thread.sleep(2000);
                } catch (InterruptedException e) {
                    break;
                }
            }
        });
    }

    private void refresh() {
        String st = get(SO_URL + "/status", 1500);
        String app = get(APP_URL + "/api/snapshot", 900);
        final String phase = st == null ? "offline" : pick(st, "\"phase\"\\s*:\\s*\"([a-z]+)\"", "unknown");
        final boolean soOn = st != null;
        final boolean appOn = app != null;
        final String ts = hms.format(new Date());

        ui.post(() -> {
            if (phaseView == null) return;
            phaseView.setText(phase);
            int c = "ready".equals(phase) ? C_OK : "offline".equals(phase) ? C_OFF : C_WAIT;
            dotView.setTextColor(c);
            phaseView.setTextColor(c);
            if (soView != null) {
                soView.setText(soOn ? "online" : "offline");
                soView.setTextColor(soOn ? C_OK : C_OFF);
            }
            if (appView != null) {
                appView.setText(appOn ? "online" : "offline");
                appView.setTextColor(appOn ? C_OK : C_OFF);
            }
            if (tsView != null) tsView.setText(ts);
        });
    }

    private String get(String url, int timeout) {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(timeout);
            c.setReadTimeout(timeout);
            if (c.getResponseCode() != 200) return null;
            BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream()));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = r.readLine()) != null) sb.append(line);
            r.close();
            return sb.toString();
        } catch (Exception e) {
            return null;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    private String pick(String body, String regex, String def) {
        try {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile(regex).matcher(body);
            return m.find() ? m.group(1) : def;
        } catch (Exception e) {
            return def;
        }
    }

    // ---------------- 小工具 ----------------

    private LinearLayout page() {
        LinearLayout p = new LinearLayout(this);
        p.setOrientation(LinearLayout.VERTICAL);
        return p;
    }

    private TextView kvRow(LinearLayout parent, String k, String v) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setPadding(0, dp(5), 0, dp(5));
        r.addView(tv(k, 11, C_DIM, false), new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView val = tv(v, 11, C_TXT, true);
        r.addView(val);
        parent.addView(r);
        return val;
    }

    private void kvGrid(LinearLayout parent) {
        String[] keys = {"金币", "宝石", "转蛋券", "友情点"};
        LinearLayout row = null;
        for (int i = 0; i < keys.length; i++) {
            if (i % 2 == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                parent.addView(row);
            }
            LinearLayout cell = new LinearLayout(this);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setPadding(dp(7), dp(6), dp(7), dp(6));
            cell.setBackground(bg(0xFF1B1F28, 7));
            cell.addView(tv(keys[i], 10, C_DIM, false));
            cell.addView(tv("—", 13, C_TXT, true));
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            clp.rightMargin = dp(5);
            clp.topMargin = dp(5);
            row.addView(cell, clp);
        }
    }

    private TextView tv(String s, int sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private GradientDrawable bg(int color, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radius));
        g.setStroke(dp(1), C_LINE);
        return g;
    }

    private int dp(int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                getResources().getDisplayMetrics());
    }

    @Override
    public void onDestroy() {
        running = false;
        pool.shutdownNow();
        try {
            if (root != null) wm.removeView(root);
        } catch (Throwable ignored) {
        }
        super.onDestroy();
    }
}
