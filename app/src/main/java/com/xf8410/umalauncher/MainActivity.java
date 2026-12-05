package com.xf8410.umalauncher;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public class MainActivity extends Activity {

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

    private TextView overlayState;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(C_BG);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(12), dp(16), dp(12), dp(40));
        scroll.addView(root);
        setContentView(scroll);

        root.addView(tv("赛马娘登录器", 20, C_TXT, true));
        root.addView(pad(tv("侧边栏会盖在游戏上方", 12, C_DIM, false), 4, 0, 0, 14));

        // 侧边栏控制
        LinearLayout card1 = card();
        card1.addView(pad(tv("贴边侧边栏", 14, C_TXT, true), 12, 12, 12, 6));
        overlayState = tv("未开启", 12, C_DIM, false);
        card1.addView(pad(overlayState, 12, 0, 12, 10));

        LinearLayout row1 = new LinearLayout(this);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        row1.setPadding(dp(12), 0, dp(12), dp(12));
        TextView on = btn("开启侧边栏", C_ACC);
        on.setOnClickListener(v -> startOverlay());
        TextView off = btn("关闭", 0xFF242A35);
        off.setOnClickListener(v -> stopService(new Intent(this, OverlayService.class)));
        LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        l1.rightMargin = dp(8);
        row1.addView(on, l1);
        row1.addView(off, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        card1.addView(row1);
        root.addView(card1);

        // 账号
        LinearLayout card2 = card();
        card2.addView(pad(tv("账号", 14, C_TXT, true), 12, 12, 12, 6));
        for (String[] a : ACCOUNTS) {
            final String pkg = a[1];
            LinearLayout r = new LinearLayout(this);
            r.setOrientation(LinearLayout.HORIZONTAL);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(dp(12), dp(8), dp(12), dp(8));

            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.addView(tv(a[0], 13, C_TXT, false));
            TextView sub = tv(pkg, 10, C_DIM, false);
            sub.setTypeface(Typeface.MONOSPACE);
            col.addView(sub);
            r.addView(col, new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            TextView go = btn("启动", C_ACC);
            go.setOnClickListener(v -> launch(pkg));
            r.addView(go);
            card2.addView(r);
        }
        root.addView(card2);

        root.addView(pad(tv("开启后回到桌面，侧边栏会贴在屏幕右边缘，点 ❮ 展开。", 11, C_DIM, false), 4, 6, 0, 0));
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (overlayState != null) {
            boolean ok = Settings.canDrawOverlays(this);
            overlayState.setText(ok ? "已授权悬浮窗，点开启即可" : "未授权：点开启会跳转设置页");
            overlayState.setTextColor(ok ? 0xFF3DDC84 : 0xFFE0B341);
        }
    }

    private void startOverlay() {
        if (!Settings.canDrawOverlays(this)) {
            Intent i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            startActivity(i);
            return;
        }
        Intent svc = new Intent(this, OverlayService.class);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(svc);
        else startService(svc);
        overlayState.setText("已开启");
        overlayState.setTextColor(0xFF3DDC84);
    }

    private void launch(String pkg) {
        Intent i = getPackageManager().getLaunchIntentForPackage(pkg);
        if (i == null) {
            overlayState.setText("未安装: " + pkg);
            return;
        }
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(i);
    }

    // ---------- ui helpers ----------

    private LinearLayout card() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable g = new GradientDrawable();
        g.setColor(C_CARD);
        g.setCornerRadius(dp(12));
        g.setStroke(dp(1), C_LINE);
        l.setBackground(g);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(12);
        l.setLayoutParams(lp);
        return l;
    }

    private TextView btn(String s, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        t.setTextColor(Color.WHITE);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(14), dp(9), dp(14), dp(9));
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(8));
        t.setBackground(g);
        return t;
    }

    private TextView tv(String s, int sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private TextView pad(TextView v, int l, int t, int r, int b) {
        v.setPadding(dp(l), dp(t), dp(r), dp(b));
        return v;
    }

    private int dp(int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                getResources().getDisplayMetrics());
    }
}
