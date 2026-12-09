package com.secbrowser.app;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class XssRuleManager {

    private static final String SP = "xss_rules";
    private static final String KEY_CUSTOM = "custom_rules";
    private static final String KEY_BUILTIN_PREFIX = "builtin_";

    // 系统内置规则（优化版，减少误报）
    private static final String[][] BUILTIN = {
        {"1", "脚本标签注入",
         "<script[\\s>][^<]{0,500}<\\/script>|<script[\\s>][^<]{0,500}$"},
        {"2", "SVG onload 注入",
         "<svg[^>]{0,200}\\sonload\\s*="},
        {"3", "IMG onerror 注入",
         "<img[^>]{0,200}\\sonerror\\s*="},
        {"4", "IFRAME javascript: 注入",
         "<iframe[^>]{0,200}src\\s*=\\s*[\"']javascript:"},
        {"5", "onmouseover 事件注入",
         "<[a-z]+[^>]{0,200}\\sonmouseover\\s*="},
        {"6", "document.cookie 窃取",
         "document\\.cookie\\s*[^=]"},
        {"7", "eval 动态执行",
         "eval\\s*\\([^)]{0,500}\\)"},
        {"8", "fromCharCode 编码绕过",
         "fromCharCode\\s*\\("},
        {"9", "atob 编码绕过",
         "atob\\s*\\([^)]{0,200}\\)"},
        {"10", "data:text/html 注入",
         "data:text\\/html"},
        {"11", "JavaScript 协议",
         "javascript\\s*:\\s*(alert|eval|document|window)"},
        {"12", "构造 Function",
         "new\\s+Function\\s*\\("},
        {"13", "appendChild script 注入",
         "createElement\\s*\\(\\s*['\"]script['\"]"},
        {"14", "隐藏 iframe 宽高为 0",
         "<iframe[^>]{0,200}(width|height)\\s*=\\s*[\"']?0"}
    };

    public static List<XssRule> getAll(Context ctx) {
        List<XssRule> list = new ArrayList<XssRule>();
        // 内置规则
        for (String[] b : BUILTIN) {
            boolean enabled = Prefs.getBool(ctx, KEY_BUILTIN_PREFIX + b[0], true);
            list.add(new XssRule("builtin_" + b[0], b[1], b[2], enabled, true));
        }
        // 用户规则
        list.addAll(getCustom(ctx));
        return list;
    }

    public static List<XssRule> getCustom(Context ctx) {
        List<XssRule> list = new ArrayList<XssRule>();
        try {
            SharedPreferences sp = ctx.getSharedPreferences(SP, Context.MODE_PRIVATE);
            String s = sp.getString(KEY_CUSTOM, "[]");
            JSONArray arr = new JSONArray(s);
            for (int i = 0; i < arr.length(); i++) {
                list.add(XssRule.fromJson(arr.getJSONObject(i)));
            }
        } catch (Throwable ignored) {}
        return list;
    }

    public static void saveCustom(Context ctx, List<XssRule> list) {
        try {
            JSONArray arr = new JSONArray();
            for (XssRule r : list) arr.put(r.toJson());
            SharedPreferences sp = ctx.getSharedPreferences(SP, Context.MODE_PRIVATE);
            sp.edit().putString(KEY_CUSTOM, arr.toString()).apply();
        } catch (Throwable ignored) {}
    }

    public static void setBuiltinEnabled(Context ctx, String builtinId, boolean enabled) {
        if (builtinId == null) return;
        String idx = builtinId;
        if (builtinId.startsWith("builtin_")) {
            idx = builtinId.substring("builtin_".length());
        }
        Prefs.setBool(ctx, KEY_BUILTIN_PREFIX + idx, enabled);
    }

    public static void addCustom(Context ctx, String name, String pattern) {
        List<XssRule> list = getCustom(ctx);
        XssRule r = new XssRule();
        r.id = "custom_" + System.currentTimeMillis();
        r.name = name;
        r.pattern = pattern;
        r.enabled = true;
        r.builtin = false;
        list.add(r);
        saveCustom(ctx, list);
    }

    public static void removeCustom(Context ctx, String id) {
        List<XssRule> list = getCustom(ctx);
        List<XssRule> next = new ArrayList<XssRule>();
        for (XssRule r : list) {
            if (!r.id.equals(id)) next.add(r);
        }
        saveCustom(ctx, next);
    }

    public static void updateCustom(Context ctx, String id, String name, String pattern, boolean enabled) {
        List<XssRule> list = getCustom(ctx);
        for (XssRule r : list) {
            if (r.id.equals(id)) {
                r.name = name;
                r.pattern = pattern;
                r.enabled = enabled;
            }
        }
        saveCustom(ctx, list);
    }

    // 生成要注入页面的 JS 规则字符串
    public static String buildRulesJson(Context ctx) {
        StringBuilder sb = new StringBuilder();
        sb.append("[");
        List<XssRule> list = getAll(ctx);
        boolean first = true;
        for (XssRule r : list) {
            if (!r.enabled) continue;
            if (r.pattern == null || r.pattern.length() == 0) continue;
            if (!first) sb.append(",");
            first = false;
            sb.append("{");
            sb.append("\"id\":").append(jsonStr(r.id)).append(",");
            sb.append("\"name\":").append(jsonStr(r.name)).append(",");
            sb.append("\"pattern\":").append(jsonStr(r.pattern));
            sb.append("}");
        }
        sb.append("]");
        return sb.toString();
    }

    private static String jsonStr(String s) {
        if (s == null) return "\"\"";
        StringBuilder sb = new StringBuilder("\"");
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '"') sb.append("\\\"");
            else if (c == '\\') sb.append("\\\\");
            else if (c == '\n') sb.append("\\n");
            else if (c == '\r') sb.append("\\r");
            else if (c == '\t') sb.append("\\t");
            else sb.append(c);
        }
        sb.append("\"");
        return sb.toString();
    }
}