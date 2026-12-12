package io.github.leowood2000.mforcesleep;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Color;
import android.widget.*;
import java.io.*;

public class MainActivity extends Activity {
    private TextView status;
    private static final String DUMP = "dumpsys activity service com.miui.powerkeeper/.statemachine.PowerStateMachineService ";
    public void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this); root.setOrientation(1); root.setPadding(48, 72, 48, 32);
        root.setBackgroundColor(Color.rgb(245,247,250));
        TextView title = new TextView(this); title.setText("mForceSleep"); title.setTextSize(30); root.addView(title);
        TextView desc = new TextView(this);
        desc.setText("小米夜间睡眠 · PowerKeeper 4.2.00\n\n首次使用：在 LSPosed 启用本模块，作用域仅勾选「电量与性能」，然后重启手机。\n\n立即睡眠会息屏并执行小米原生夜间策略，可能限制网络、后台和通知。亮屏后由系统恢复。\n");
        desc.setTextSize(16); root.addView(desc);
        add(root, "立即进入小米睡眠", "enter"); add(root, "恢复正常状态", "exit"); add(root, "刷新状态 / 检查模块", "status");
        status = new TextView(this); status.setTextSize(14); status.setTextIsSelectable(true);
        ScrollView scroll = new ScrollView(this); scroll.addView(status); root.addView(scroll);
        setContentView(root); run("status");
    }
    private void add(LinearLayout l, String text, String action) {
        Button b = new Button(this); b.setText(text); b.setOnClickListener(v -> run(action)); l.addView(b);
    }
    private void run(String action) {
        status.setText("正在检查 Root 和模块…");
        new Thread(() -> {
            try {
                String initial = shell(DUMP + "--mfs-status");
                if (!initial.contains("MFS hook=ready")) {
                    show("模块尚未加载，或 Root 未授权。请在 LSPosed 启用并勾选电量与性能后重启。\n" + tail(initial)); return;
                }
                if (action.equals("status")) { show(initial); return; }
                if (action.equals("enter")) shell("input keyevent 223");
                String result = shell(DUMP + "--mfs-" + action);
                Thread.sleep(1200);
                show(result + "\n" + shell(DUMP + "--mfs-status"));
            } catch (Exception e) { show("失败：" + e); }
        }).start();
    }
    private String shell(String command) throws Exception {
        Process p = new ProcessBuilder("su", "-c", command).redirectErrorStream(true).start();
        ByteArrayOutputStream out = new ByteArrayOutputStream(); byte[] buf = new byte[4096]; int n;
        while ((n = p.getInputStream().read(buf)) != -1) out.write(buf,0,n);
        int code = p.waitFor(); return "exit=" + code + "\n" + out.toString("UTF-8");
    }
    private String tail(String s) { return s.length() > 1800 ? s.substring(s.length()-1800) : s; }
    private void show(String s) { runOnUiThread(() -> status.setText(s)); }
}
