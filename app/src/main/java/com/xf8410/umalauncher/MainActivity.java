package com.xf8410.umalauncher;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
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

public class MainActivity extends Activity {

    private static final String SO_URL = "http://127.0.0.1:18765";
    private static final String APP_URL = "http://127.0.0.1:18766";

    private static final String[][] ACCOUNTS = {
            {"日服·主号", "jp.co.cygames.umamusume"},
            {"日服·小号", "jp.co.cygames.umamusume.alt"},
    };

    private static final int C_BG = 0xFF0F1116;
    private static final int C_CARD = 0xFF171A21;
    private static final int C_LINE = 0xFF262B36;
    private static final int C_TXT = 0xFFDFE3EA;
    private static final int C_DIM = 0xFF8B93A3;
    private static final int C_ACC = 0xFF2B5CFF;
    private static final int C_OK = 0xFF3DDC84;
    private static final int C_WAIT = 0xFFE0B341;
    private static final int C_OFF = 0xFFE05252;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService pool = Executors.newSingleThreadExecutor();
    private final SimpleDateFormat hms = new SimpleDateFormat("HH:mm:ss", Locale.US);
    private final StringBuilder logs = new StringBuilder();

    private final LinearLayout[] panels = new LinearLayout[5];
    private final TextView[] tabs = new TextView[5];

    private TextView dotView;
    private TextView phaseView;
    private TextView soView;
    private TextView appView;
    private TextView tsView;
    private TextView logView;

    private volatile boolean running = true;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(C_BG);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(10), dp(12), dp(10), dp(40));
        scroll.addView(root, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        setContentView(scroll);

        root.addView(buildHeader());
        root.addView(buildTabs());
        root.addView(buildPanels());
        root.addView(buildAccounts());

        selectTab(0);
        startPolling();
        log("launcher ready · v0.1.0");
    }

    // ---------- UI ----------

    private View buildHeader() {
        LinearLayout card = card();
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(11), dp(12), dp(11));

        TextView title = tv("赛马娘登录器", 15, C_TXT, true);
        row.addView(title, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        dotView = tv("●", 14, C_OFF, true);
        row.addView(dotView);

        phaseView = tv(" offline ", 11, C_DIM, false);
        phaseView.setPadding(dp(8), dp(2), dp(8), dp(2));
        phaseView.setBackground(bg(0x00000000, 6));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(8);
        row.addView(phaseView, lp);

        card.addView(row);
        return card;
    }

    private View buildTabs() {
        LinearLayout card = card();
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setPadding(dp(6), dp(6), dp(6), dp(6));

        String[] names = {"状态", "资源", "加速", "回放", "日志"};
        for (int i = 0; i < names.length; i++) {
            final int idx = i;
            TextView t = tv(names[i], 12, C_DIM, false);
            t.setGravity(Gravity.CENTER);
            t.setPadding(dp(6), dp(8), dp(6), dp(8));
            t.setOnClickListener(v -> selectTab(idx));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            lp.leftMargin = dp(2);
            lp.rightMargin = dp(2);
            bar.addView(t, lp);
            tabs[i] = t;
        }
        card.addView(bar);
        return card;
    }

    private View buildPanels() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);

        for (int i = 0; i < 5; i++) {
            LinearLayout p = card();
            p.setPadding(dp(12), dp(12), dp(12), dp(12));
            p.setVisibility(i == 0 ? View.VISIBLE : View.GONE);
            panel(p, i);
            panels[i] = p;
            box.addView(p);
        }
        return box;
    }

    private void panel(LinearLayout p, int idx) {
        switch (idx) {
            case 0: {
                p.addView(sec("游戏网关"));
                soView = kvRow(p, "游戏进程 (18765)", "—");
                appView = kvRow(p, "浮窗 App (18766)", "—");
                kvRow(p, "登录门控 phase", "—");
                tsView = kvRow(p, "最近轮询", "—");
                p.addView(sec("说明"));
                p.addView(tv("真机接线后读 /status：Boot → Waiting → Ready → Stale。\n"
                        + "游戏没开时 phase=offline 属正常。", 12, C_DIM, false));
                break;
            }
            case 1: {
                p.addView(sec("账号"));
                LinearLayout grid = new LinearLayout(this);
                grid.setOrientation(LinearLayout.VERTICAL);
                kvGrid(grid, "金币", "免费宝石", "有偿宝石", "转蛋券", "友情点", "彩虹结晶");
                p.addView(grid);
                p.addView(sec("背包"));
                p.addView(tv("接线后由 /debug/inventory 填充（mdb 富化名称与稀有度）", 12, C_DIM, false));
                break;
            }
            case 2: {
                p.addView(sec("动画倍速 · 未接线"));
                LinearLayout chips = new LinearLayout(this);
                chips.setOrientation(LinearLayout.HORIZONTAL);
                for (String s : new String[]{"1x", "2x", "4x", "8x"}) {
                    TextView c = tv(s, 12, C_TXT, false);
                    c.setPadding(dp(10), dp(5), dp(10), dp(5));
                    c.setBackground(bg(0xFF232A36, 20));
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                    lp.rightMargin = dp(6);
                    chips.addView(c, lp);
                }
                p.addView(chips);
                p.addView(sec("资源缓存"));
                kvRow(p, "本地缓存 CDN 资源", "关");
                p.addView(sec("原则"));
                p.addView(tv("只加速播放器（Animator 逐实例倍速），不动全局时钟。\n"
                        + "结算、冷却、在线时长一律不碰。", 12, C_DIM, false));
                break;
            }
            case 3: {
                p.addView(sec("回放记录"));
                p.addView(tv("还没有记录。接线后读 replay.jsonl 尾部 N 条。", 12, C_DIM, false));
                break;
            }
            default: {
                ScrollView sv = new ScrollView(this);
                logView = tv("", 11, 0xFF9AA3B4, false);
                logView.setTypeface(Typeface.MONOSPACE);
                sv.addView(logView);
                sv.setLayoutParams(new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, dp(220)));
                p.addView(sv);
                break;
            }
        }
    }

    private View buildAccounts() {
        LinearLayout card = card();
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setPadding(dp(12), dp(11), dp(12), dp(11));
        head.addView(tv("账号", 14, C_TXT, true), new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(tv("本地配置", 11, C_DIM, false));
        card.addView(head);
        card.addView(divider());

        for (String[] a : ACCOUNTS) {
            final String label = a[0];
            final String pkg = a[1];
            LinearLayout r = new LinearLayout(this);
            r.setOrientation(LinearLayout.HORIZONTAL);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(dp(12), dp(10), dp(12), dp(10));

            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.addView(tv(label, 13, C_TXT, false));
            TextView sub = tv(pkg, 10, C_DIM, false);
            sub.setTypeface(Typeface.MONOSPACE);
            col.addView(sub);
            r.addView(col, new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            TextView btn = tv("启动", 12, Color.WHITE, true);
            btn.setPadding(dp(16), dp(8), dp(16), dp(8));
            btn.setBackground(bg(C_ACC, 7));
            btn.setOnClickListener(v -> launch(pkg));
            r.addView(btn);

            card.addView(r);
            card.addView(divider());
        }
        return card;
    }

    private void selectTab(int idx) {
        for (int i = 0; i < tabs.length; i++) {
            boolean on = i == idx;
            tabs[i].setTextColor(on ? Color.WHITE : C_DIM);
            tabs[i].setBackground(bg(on ? C_ACC : 0xFF1E222B, 7));
            panels[i].setVisibility(on ? View.VISIBLE : View.GONE);
        }
    }

    // ---------- 行为 ----------

    private void launch(String pkg) {
        Intent i = getPackageManager().getLaunchIntentForPackage(pkg);
        if (i == null) {
            log("未安装: " + pkg);
            return;
        }
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(i);
        log("启动 " + pkg);
    }

    private void startPolling() {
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
            dotView.setTextColor(colorOf(phase));
            phaseView.setTextColor(colorOf(phase));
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

    private int colorOf(String phase) {
        if ("ready".equals(phase)) return C_OK;
        if ("offline".equals(phase)) return C_OFF;
        return C_WAIT;
    }

    private String get(String url, int timeout) {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(timeout);
            c.setReadTimeout(timeout);
            c.setRequestMethod("GET");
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

    private void log(String s) {
        logs.append('[').append(hms.format(new Date())).append("] ").append(s).append('\n');
        ui.post(() -> {
            if (logView != null) logView.setText(logs.toString());
        });
    }

    // ---------- 小工具 ----------

    private LinearLayout card() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setBackground(bg(C_CARD, 10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(10);
        l.setLayoutParams(lp);
        return l;
    }

    private View divider() {
        View v = new View(this);
        v.setBackgroundColor(C_LINE);
        v.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(1)));
        return v;
    }

    private TextView sec(String s) {
        TextView t = tv(s, 11, C_DIM, false);
        t.setPadding(0, dp(10), 0, dp(4));
        return t;
    }

    private TextView kvRow(LinearLayout parent, String k, String v) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setPadding(0, dp(7), 0, dp(7));
        r.addView(tv(k, 12, C_DIM, false), new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView val = tv(v, 12, C_TXT, true);
        r.addView(val);
        parent.addView(r);
        return val;
    }

    private void kvGrid(LinearLayout parent, String... keys) {
        LinearLayout row = null;
        for (int i = 0; i < keys.length; i++) {
            if (i % 2 == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                parent.addView(row);
            }
            LinearLayout cell = new LinearLayout(this);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setPadding(dp(10), dp(8), dp(10), dp(8));
            cell.setBackground(bg(0xFF1B1F28, 8));
            cell.addView(tv(keys[i], 11, C_DIM, false));
            TextView v = tv("—", 16, C_TXT, true);
            v.setTypeface(Typeface.MONOSPACE);
            cell.addView(v);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            lp.rightMargin = dp(6);
            lp.topMargin = dp(6);
            row.addView(cell, lp);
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
    protected void onDestroy() {
        running = false;
        pool.shutdownNow();
        super.onDestroy();
    }
}
