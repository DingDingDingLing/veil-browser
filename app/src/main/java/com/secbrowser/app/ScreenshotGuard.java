package com.secbrowser.app;

import android.app.Activity;
import android.os.Build;
import android.view.Window;
import android.view.WindowManager;

public class ScreenshotGuard {

    private ScreenshotGuard() {}

    public static void apply(Activity a) {
        if (a == null) return;
        try {
            boolean enabled = Prefs.getBool(a, Prefs.GUARD_SCREENSHOT, true);
            if (enabled) enableSecure(a);
            else disableSecure(a);
        } catch (Throwable t) {
            try { enableSecure(a); } catch (Throwable ignored) {}
        }
    }

    private static void enableSecure(Activity a) {
        if (a == null) return;
        try {
            Window w = a.getWindow();
            if (w == null) return;

            // 方法 1：setFlags
            w.setFlags(
                WindowManager.LayoutParams.FLAG_SECURE,
                WindowManager.LayoutParams.FLAG_SECURE);

            // 方法 2：addFlags（确保生效）
            w.addFlags(WindowManager.LayoutParams.FLAG_SECURE);

            // 方法 3：通过 attributes 强制刷新（一加需要这个）
            try {
                WindowManager.LayoutParams lp = w.getAttributes();
                lp.flags |= WindowManager.LayoutParams.FLAG_SECURE;
                w.setAttributes(lp);
            } catch (Throwable ignored) {}

            // 方法 4：API 33+ 禁用最近任务截图
            if (Build.VERSION.SDK_INT >= 33) {
                try {
                    a.setRecentsScreenshotEnabled(false);
                } catch (Throwable ignored) {}
            }

            // 方法 5：一加特有——禁用 recents 缩略图
            try {
                a.setTaskDescription(new android.app.ActivityManager.TaskDescription(
                    null, null, 0xFF000000));
            } catch (Throwable ignored) {}

        } catch (Throwable ignored) {}
    }

    private static void disableSecure(Activity a) {
        if (a == null) return;
        try {
            Window w = a.getWindow();
            if (w == null) return;
            w.clearFlags(WindowManager.LayoutParams.FLAG_SECURE);

            try {
                WindowManager.LayoutParams lp = w.getAttributes();
                lp.flags &= ~WindowManager.LayoutParams.FLAG_SECURE;
                w.setAttributes(lp);
            } catch (Throwable ignored) {}

            if (Build.VERSION.SDK_INT >= 33) {
                try {
                    a.setRecentsScreenshotEnabled(true);
                } catch (Throwable ignored) {}
            }
        } catch (Throwable ignored) {}
    }
}