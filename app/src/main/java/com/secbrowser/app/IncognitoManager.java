package com.secbrowser.app;

import android.content.Context;
import android.webkit.CookieManager;
import android.webkit.WebStorage;
import android.webkit.WebView;

import java.io.File;

public class IncognitoManager {

    private IncognitoManager() {}

    // 无痕模式：无痕模式下所有 Cookie、缓存只在内存里，退出即清
    public static final boolean INCOGNITO_ALWAYS = true;

    public static boolean isIncognito() {
        return INCOGNITO_ALWAYS;
    }

    // 打开页面时应用无痕设置
    public static void applyToWebView(WebView webView) {
        if (webView == null) return;
        try {
            webView.getSettings().setCacheMode(
                android.webkit.WebSettings.LOAD_NO_CACHE);
            webView.getSettings().setDomStorageEnabled(false);
            webView.getSettings().setDatabaseEnabled(false);
        } catch (Throwable ignored) {}
    }

    // 清 Cookie
    public static void clearCookies() {
        try {
            CookieManager cm = CookieManager.getInstance();
            if (cm == null) return;
            cm.removeAllCookies(null);
            cm.flush();
        } catch (Throwable ignored) {}
    }

    // 清 WebView 缓存 + HTML5 存储
    public static void clearWebViewData(Context ctx) {
        try {
            WebStorage.getInstance().deleteAllData();
        } catch (Throwable ignored) {}
        try {
            CookieManager cm = CookieManager.getInstance();
            if (cm != null) {
                cm.removeAllCookies(null);
                cm.flush();
            }
        } catch (Throwable ignored) {}
        try {
            File cache = ctx.getCacheDir();
            if (cache != null && cache.isDirectory()) {
                deleteDir(cache);
            }
        } catch (Throwable ignored) {}
        try {
            File files = ctx.getFilesDir();
            if (files != null) {
                File wv = new File(files, "webview");
                if (wv.exists()) deleteDir(wv);
            }
        } catch (Throwable ignored) {}
    }

    // 清下载的 APK 沙箱
    public static void clearApkSandbox(Context ctx) {
        try {
            File dir = new File(ctx.getFilesDir(), "apk_sandbox");
            if (dir.exists()) deleteDir(dir);
        } catch (Throwable ignored) {}
    }

    // 清所有数据（除了白名单和防护设置）
    public static void clearUserData(Context ctx) {
        try {
            BlockLog.clear(ctx);
        } catch (Throwable ignored) {}
        clearWebViewData(ctx);
        clearApkSandbox(ctx);
    }

    // 清所有数据，包括设置（回到初始状态）
    public static void clearEverything(Context ctx) {
        clearUserData(ctx);
        Prefs.clearAllSettings(ctx);
    }

    private static void deleteDir(File dir) {
        if (dir == null || !dir.exists()) return;
        if (dir.isDirectory()) {
            File[] children = dir.listFiles();
            if (children != null) {
                for (File c : children) deleteDir(c);
            }
        }
        dir.delete();
    }
}