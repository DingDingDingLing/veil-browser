package com.secbrowser.app;

import android.app.Activity;
import android.os.Build;
import android.view.DisplayCutout;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;

/**
 * 全屏 + 刘海屏适配：
 * 背景（AmbientBackdropView）铺满整屏，内容区自动避开摄像头挖孔区域。
 */
public final class UiInsets {

    private UiInsets() {}

    /** 自动寻找根 FrameLayout 中第一个非背景子 View，并为其加上刘海安全区顶部内边距。 */
    public static void applyTop(Activity activity) {
        if (activity == null) return;
        View content = activity.findViewById(android.R.id.content);
        if (!(content instanceof ViewGroup)) return;
        ViewGroup root = (ViewGroup) content;
        if (root.getChildCount() == 0) return;
        View first = root.getChildAt(0);
        if (!(first instanceof ViewGroup)) return;
        ViewGroup frame = (ViewGroup) first;
        for (int i = 0; i < frame.getChildCount(); i++) {
            View child = frame.getChildAt(i);
            if (child instanceof AmbientBackdropView) continue;
            applyTopPadding(activity, child);
            return;
        }
    }

    public static void applyTopPadding(final Activity activity, final View target) {
        if (activity == null || target == null) return;

        final int baseTop = target.getPaddingTop();
        final int left = target.getPaddingLeft();
        final int right = target.getPaddingRight();
        final int bottom = target.getPaddingBottom();

        activity.getWindow().getDecorView().setOnApplyWindowInsetsListener(
            new View.OnApplyWindowInsetsListener() {
                @Override
                public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                    int safeTop = 0;
                    if (Build.VERSION.SDK_INT >= 28) {
                        try {
                            DisplayCutout cutout = insets.getDisplayCutout();
                            if (cutout != null) safeTop = cutout.getSafeInsetTop();
                        } catch (Throwable ignored) {}
                    }
                    int want = baseTop + safeTop;
                    if (target.getPaddingTop() != want) {
                        target.setPadding(left, want, right, bottom);
                    }
                    return insets;
                }
            });
        activity.getWindow().getDecorView().requestApplyInsets();
    }
}