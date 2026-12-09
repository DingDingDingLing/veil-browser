package com.secbrowser.app;

import android.content.Context;
import android.content.SharedPreferences;

import java.net.URL;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class Prefs {

    private static final String NAME = "sec_browser_prefs";

    public static final String GUARD_CLIPBOARD_READ   = "guard_clipboard_read";
    public static final String GUARD_CLIPBOARD_WRITE  = "guard_clipboard_write";
    public static final String GUARD_CLIPBOARD_STRICT = "guard_clipboard_strict";
    public static final String GUARD_CAMERA           = "guard_camera";
    public static final String GUARD_MIC              = "guard_mic";
    public static final String GUARD_PERMISSION       = "guard_permission";
    public static final String GUARD_FILE             = "guard_file";
    public static final String GUARD_HISTORY          = "guard_history";
    public static final String GUARD_XSS              = "guard_xss";
    public static final String GUARD_SCREENSHOT       = "guard_screenshot";
    public static final String GUARD_MUTE             = "guard_mute";
    public static final String SEARCH_ENGINE          = "search_engine";
    public static final String JUMP_MODE              = "jump_mode";
    public static final String WHITELIST              = "whitelist";

    // 摄像头 / 麦克风 / 文件上传：0 拦截 · 1 伪装 · 2 放行
    public static final String CAMERA_MODE = "camera_mode";
    public static final String MIC_MODE    = "mic_mode";
    public static final String UPLOAD_MODE = "upload_mode";

    public static final int MODE_BLOCK = 0;
    public static final int MODE_FAKE  = 1;
    public static final int MODE_ALLOW = 2;

    public static final String MODES_MIGRATED = "modes_migrated";

    public static final String CLIPBOARD_READ_MODE     = "clipboard_read_mode";
    public static final String CLIPBOARD_WRITE_MODE    = "clipboard_write_mode";
    public static final String CLIPBOARD_PERM_PROMPTED = "clipboard_perm_prompted";

    public static final String DEX_SCAN_ENABLED = "dex_scan_enabled";
    public static final String DEX_CUSTOM_APIS  = "dex_custom_apis";

    public static final String GUARD_WEBRTC         = "guard_webrtc";
    public static final String GUARD_SERVICE_WORKER = "guard_service_worker";
    public static final String GUARD_WEBSOCKET      = "guard_websocket";
    public static final String GUARD_WEBTORRENT     = "guard_webtorrent";
    public static final String GUARD_SEND_BEACON    = "guard_send_beacon";

    // 协议白名单
    public static final String PROTO_HTTP   = "proto_http";
    public static final String PROTO_HTTPS  = "proto_https";
    public static final String PROTO_WS     = "proto_ws";
    public static final String PROTO_WSS    = "proto_wss";

    // 外部应用协议（默认关闭，开启后仍需用户确认）
    public static final String PROTO_FTP    = "proto_ftp";
    public static final String PROTO_TEL    = "proto_tel";
    public static final String PROTO_MAILTO = "proto_mailto";
    public static final String PROTO_SMS    = "proto_sms";
    public static final String PROTO_GEO    = "proto_geo";
    public static final String PROTO_MARKET = "proto_market";
    public static final String PROTO_INTENT = "proto_intent";

    public static SharedPreferences get(Context ctx) {
        return ctx.getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }

    public static boolean getBool(Context ctx, String key, boolean def) {
        return get(ctx).getBoolean(key, def);
    }

    public static void setBool(Context ctx, String key, boolean v) {
        get(ctx).edit().putBoolean(key, v).apply();
    }

    public static int getInt(Context ctx, String key, int def) {
        return get(ctx).getInt(key, def);
    }

    public static void setInt(Context ctx, String key, int v) {
        get(ctx).edit().putInt(key, v).apply();
    }

    public static String getString(Context ctx, String key, String def) {
        return get(ctx).getString(key, def);
    }

    public static void setString(Context ctx, String key, String v) {
        get(ctx).edit().putString(key, v).apply();
    }

    public static String getSearchUrl(Context ctx) {
        String e = getString(ctx, SEARCH_ENGINE, "bing");
        if ("google".equals(e))     return "https://www.google.com/search?q=";
        if ("baidu".equals(e))      return "https://www.baidu.com/s?wd=";
        if ("duckduckgo".equals(e)) return "https://duckduckgo.com/?q=";
        return "https://www.bing.com/search?q=";
    }

    public static String getSearchName(Context ctx) {
        String e = getString(ctx, SEARCH_ENGINE, "bing");
        if ("google".equals(e))     return "Google";
        if ("baidu".equals(e))      return "百度";
        if ("duckduckgo".equals(e)) return "DuckDuckGo";
        return "Bing";
    }

    public static String getHomeUrl(Context ctx) {
        String e = getString(ctx, SEARCH_ENGINE, "bing");
        if ("google".equals(e))     return "https://www.google.com";
        if ("baidu".equals(e))      return "https://www.baidu.com";
        if ("duckduckgo".equals(e)) return "https://duckduckgo.com";
        return "https://www.bing.com";
    }

    public static String getJumpModeName(Context ctx) {
        String m = getString(ctx, JUMP_MODE, "block");
        if ("ask".equals(m))   return "跳转时询问";
        if ("allow".equals(m)) return "不拦截";
        return "拦截一切跳转";
    }

    // ---------------- 剪贴板模式 ----------------

    public static int getClipboardReadMode(Context ctx) {
        return getInt(ctx, CLIPBOARD_READ_MODE, 1);
    }

    public static void setClipboardReadMode(Context ctx, int v) {
        setInt(ctx, CLIPBOARD_READ_MODE, v);
    }

    public static int getClipboardWriteMode(Context ctx) {
        return getInt(ctx, CLIPBOARD_WRITE_MODE, 1);
    }

    public static void setClipboardWriteMode(Context ctx, int v) {
        setInt(ctx, CLIPBOARD_WRITE_MODE, v);
    }

    public static String clipboardModeName(int mode) {
        if (mode == 0) return "拦截";
        if (mode == 1) return "伪装";
        if (mode == 2) return "放行";
        return "拦截";
    }

    // ---------------- 摄像头 / 麦克风 / 文件上传 ----------------

    /** 老版本只有"开/关"开关，这里一次性迁移成三态模式。 */
    private static void ensureProtectionModes(Context ctx) {
        if (getBool(ctx, MODES_MIGRATED, false)) return;
        setInt(ctx, CAMERA_MODE, getBool(ctx, GUARD_CAMERA, true) ? MODE_FAKE : MODE_ALLOW);
        setInt(ctx, MIC_MODE,    getBool(ctx, GUARD_MIC,    true) ? MODE_FAKE : MODE_ALLOW);
        setInt(ctx, UPLOAD_MODE, getBool(ctx, GUARD_FILE,   true) ? MODE_FAKE : MODE_ALLOW);
        setBool(ctx, MODES_MIGRATED, true);
    }

    public static int getCameraMode(Context ctx) {
        ensureProtectionModes(ctx);
        return getInt(ctx, CAMERA_MODE, MODE_FAKE);
    }

    public static void setCameraMode(Context ctx, int v) {
        ensureProtectionModes(ctx);
        setInt(ctx, CAMERA_MODE, v);
    }

    public static int getMicMode(Context ctx) {
        ensureProtectionModes(ctx);
        return getInt(ctx, MIC_MODE, MODE_FAKE);
    }

    public static void setMicMode(Context ctx, int v) {
        ensureProtectionModes(ctx);
        setInt(ctx, MIC_MODE, v);
    }

    public static int getUploadMode(Context ctx) {
        ensureProtectionModes(ctx);
        return getInt(ctx, UPLOAD_MODE, MODE_FAKE);
    }

    public static void setUploadMode(Context ctx, int v) {
        ensureProtectionModes(ctx);
        setInt(ctx, UPLOAD_MODE, v);
    }

    public static String protectionModeName(int mode) {
        if (mode == MODE_ALLOW) return "放行";
        if (mode == MODE_FAKE)  return "伪装";
        return "拦截";
    }

    // ---------------- DEX 检测 ----------------

    public static boolean isDexScanEnabled(Context ctx) {
        return getBool(ctx, DEX_SCAN_ENABLED, false);
    }

    public static void setDexScanEnabled(Context ctx, boolean v) {
        setBool(ctx, DEX_SCAN_ENABLED, v);
    }

    public static List<String> getDexCustomApis(Context ctx) {
        List<String> list = new ArrayList<String>();
        String s = getString(ctx, DEX_CUSTOM_APIS, "");
        if (s.length() == 0) return list;
        String[] parts = s.split(",");
        for (int i = 0; i < parts.length; i++) {
            String p = parts[i].trim();
            if (p.length() > 0) list.add(p);
        }
        return list;
    }

    public static void setDexCustomApis(Context ctx, List<String> list) {
        StringBuilder sb = new StringBuilder();
        if (list != null) {
            for (String s : list) {
                if (s == null) continue;
                s = s.trim();
                if (s.length() == 0) continue;
                if (sb.length() > 0) sb.append(",");
                sb.append(s);
            }
        }
        setString(ctx, DEX_CUSTOM_APIS, sb.toString());
    }

    // ---------------- 白名单 ----------------

    public static Set<String> getWhitelistSet(Context ctx) {
        Set<String> set = new HashSet<String>();
        String s = getString(ctx, WHITELIST, "");
        if (s.length() == 0) return set;
        String[] parts = s.split(",");
        for (int i = 0; i < parts.length; i++) {
            String p = parts[i].trim();
            if (p.length() > 0) set.add(p.toLowerCase());
        }
        return set;
    }

    public static void saveWhitelistSet(Context ctx, Set<String> set) {
        StringBuilder sb = new StringBuilder();
        for (String s : set) {
            if (sb.length() > 0) sb.append(",");
            sb.append(s);
        }
        setString(ctx, WHITELIST, sb.toString());
    }

    public static void addWhitelist(Context ctx, String host) {
        if (host == null) return;
        host = host.trim().toLowerCase();
        if (host.length() == 0) return;
        Set<String> set = getWhitelistSet(ctx);
        set.add(host);
        saveWhitelistSet(ctx, set);
    }

    public static void removeWhitelist(Context ctx, String host) {
        if (host == null) return;
        Set<String> set = getWhitelistSet(ctx);
        set.remove(host.toLowerCase());
        saveWhitelistSet(ctx, set);
    }

    public static boolean isWhitelisted(Context ctx, String url) {
        if (url == null || url.length() == 0) return false;
        String host = "";
        try {
            host = new URL(url).getHost();
        } catch (Throwable t) {
            return false;
        }
        if (host == null || host.length() == 0) return false;
        host = host.toLowerCase();

        Set<String> set = getWhitelistSet(ctx);
        if (set.contains(host)) return true;
        for (String w : set) {
            if (w.startsWith("*.")) {
                String suffix = w.substring(2);
                if (host.equals(suffix) || host.endsWith("." + suffix)) return true;
            }
        }
        return false;
    }

    public static void clearAllSettings(Context ctx) {
        get(ctx).edit().clear().apply();
    }
}