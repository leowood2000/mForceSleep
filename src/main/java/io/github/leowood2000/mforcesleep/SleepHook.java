package io.github.leowood2000.mforcesleep;

import android.os.Handler;
import android.os.Message;
import java.io.FileDescriptor;
import java.io.PrintWriter;
import de.robv.android.xposed.*;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public class SleepHook implements IXposedHookLoadPackage {
    private static final String BASE = "com.miui.powerkeeper.statemachine.";
    private static final ThreadLocal<Boolean> manual = new ThreadLocal<>();
    private static final String GUARD = "io.github.leowood2000.mforcesleep.nightGuard";
    private static volatile int skippedNights;
    private static volatile String last = "尚未执行";
    private static volatile boolean busy;
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam pkg) throws Throwable {
        if (!pkg.packageName.equals("com.miui.powerkeeper") || !pkg.processName.equals(pkg.packageName)) return;
        final Class<?> phone = XposedHelpers.findClass(BASE + "PhoneSleepModeController", pkg.classLoader);
        final Class<?> base = XposedHelpers.findClass(BASE + "SleepModeControllerNew", pkg.classLoader);
        // Check on the same queue as enter/exit, before resetThreshold() wipes
        // previous/restore. The manual ENTER_NIGHT already set the day alarm.
        XposedHelpers.findAndHookMethod(phone.getName() + "$SleepHandler", pkg.classLoader,
                "handleMessage", Message.class, new XC_MethodHook() {
            protected void beforeHookedMethod(MethodHookParam p) {
                Message msg = (Message) p.args[0];
                if (msg.what != NightGuard.ENTER_NIGHT) return;
                NightGuard guard = (NightGuard) XposedHelpers.getAdditionalInstanceField(p.thisObject, GUARD);
                if (guard == null) return;
                if (guard.skip(msg.what, msg.arg1, Boolean.TRUE.equals(manual.get()))) {
                    p.setResult(null);
                    skippedNights++;
                    XposedBridge.log("mForceSleep: skipped duplicate enter_night during manual sleep");
                } else {
                    // This initialization may reuse the same state array.
                    XposedHelpers.removeAdditionalInstanceField(p.thisObject, GUARD);
                }
            }
        });
        XposedHelpers.findAndHookMethod(phone, "hasTimeToSleep", new XC_MethodHook() {
            protected void beforeHookedMethod(MethodHookParam p) {
                if (Boolean.TRUE.equals(manual.get())) p.setResult(true);
            }
        });
        XposedHelpers.findAndHookMethod(BASE + "PowerStateMachineService", pkg.classLoader,
                "dump", FileDescriptor.class, PrintWriter.class, String[].class, new XC_MethodHook() {
            protected void beforeHookedMethod(MethodHookParam p) {
                String[] args = (String[]) p.args[2];
                String command = null;
                if (args != null) for (String a : args) if (a.startsWith("--mfs-")) command = a;
                if (command == null) return;
                PrintWriter out = (PrintWriter) p.args[1];
                p.setResult(null);
                try {
                    Object controller = XposedHelpers.callStaticMethod(base, "getInstance");
                    if (controller == null || !phone.isInstance(controller)) {
                        out.println("MFS ERROR: 未找到受支持的手机睡眠控制器"); return;
                    }
                    if (command.equals("--mfs-status")) {
                        out.println("MFS hook=ready asleep=" + XposedHelpers.callMethod(controller, "isInSleep") + " busy=" + busy);
                        out.println("nightGuard=ready skippedNights=" + skippedNights);
                        out.println("last=" + last);
                        out.println("SleepState=" + XposedHelpers.getObjectField(controller, "mSleepState"));
                        return;
                    }
                    if (!command.equals("--mfs-enter") && !command.equals("--mfs-exit")) {
                        out.println("MFS ERROR: 未知命令"); return;
                    }
                    if (busy) { out.println("MFS BUSY"); return; }
                    boolean enter = command.equals("--mfs-enter");
                    Handler handler = (Handler) XposedHelpers.getObjectField(controller, "mHandler");
                    busy = true;
                    if (!handler.post(() -> execute(controller, handler, enter))) {
                        busy = false; throw new IllegalStateException("Handler 已退出");
                    }
                    out.println("MFS QUEUED " + (enter ? "enter" : "exit"));
                } catch (Throwable e) { last = "失败: " + e; out.println("MFS ERROR " + e); XposedBridge.log(e); }
            }
        });
        XposedBridge.log("mForceSleep: PowerKeeper hooks installed");
    }
    private static void execute(Object c, Handler h, boolean enter) {
        boolean old = XposedHelpers.getBooleanField(c, "mForceSleep");
        try {
            if (enter && Boolean.TRUE.equals(XposedHelpers.callMethod(c, "isInSleep"))) {
                last = "已处于小米睡眠"; return;
            }
            if (enter) {
                manual.set(true);
                XposedHelpers.setBooleanField(c, "mForceSleep", true);
                Message night = Message.obtain(); night.what = NightGuard.ENTER_NIGHT;
                night.arg1 = NightGuard.CLOCK_REASON; night.arg2 = -1;
                h.handleMessage(night); night.recycle();
                Message check = Message.obtain(); check.what = 9;
                h.handleMessage(check); check.recycle();
            } else {
                Message day = Message.obtain(); day.what = 7;
                h.handleMessage(day); day.recycle();
            }
            boolean asleep = Boolean.TRUE.equals(XposedHelpers.callMethod(c, "isInSleep"));
            if (enter && asleep) {
                Object state = XposedHelpers.getObjectField(c, "mSleepState");
                XposedHelpers.setAdditionalInstanceField(h, GUARD, new NightGuard(
                        (int[]) XposedHelpers.getObjectField(state, "state"),
                        XposedHelpers.getIntField(state, "index")));
            }
            last = enter ? (asleep ? "已进入小米睡眠" : "未进入睡眠，请检查系统状态") : (asleep ? "恢复失败" : "已执行原生恢复");
        } catch (Throwable e) { last = "执行失败: " + e; XposedBridge.log(e); }
        finally { manual.remove(); XposedHelpers.setBooleanField(c, "mForceSleep", old); busy = false; }
    }
}
