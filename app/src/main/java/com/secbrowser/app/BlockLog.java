package com.secbrowser.app;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class BlockLog {

    public String type;
    public String url;
    public String detail;
    public long time;
    public String action;

    public BlockLog() {
        this.action = "block";
    }

    public BlockLog(String type, String url, String detail, long time) {
        this.type = type;
        this.url = url;
        this.detail = detail;
        this.time = time;
        this.action = "block";
    }

    public BlockLog(String type, String url, String detail, long time, String action) {
        this.type = type;
        this.url = url;
        this.detail = detail;
        this.time = time;
        this.action = action;
    }

    public boolean isAllow() {
        return "allow".equals(action);
    }

    public String formatTime() {
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault());
        return f.format(new Date(time));
    }

    public String formatType() {
        if ("page".equals(type))            return "浏览页面";
        if ("clipboard_read".equals(type))  return "读取剪贴板";
        if ("clipboard_write".equals(type)) return "写入剪贴板";
        if ("camera".equals(type))          return "摄像头";
        if ("mic".equals(type))             return "麦克风";
        if ("media".equals(type))           return "媒体设备";
        if ("file".equals(type))            return "文件选择";
        if ("permission".equals(type))      return "权限请求";
        if ("jump".equals(type))            return "跳转拦截";
        if ("external".equals(type))        return "外部协议";
        if ("protocol".equals(type))        return "自定义协议";
        if ("history".equals(type))         return "返回劫持";
        if ("xss".equals(type))             return "XSS 防护";
        if ("pcdn".equals(type))            return "PCDN 防护";
        return "其他";
    }

    private static final String SP_NAME = "block_logs";
    private static final String KEY_LOGS = "logs";
    private static final int MAX_LOGS = 500;

    public static synchronized void add(Context ctx, BlockLog log) {
        try {
            List<BlockLog> list = load(ctx);
            list.add(0, log);
            while (list.size() > MAX_LOGS) {
                list.remove(list.size() - 1);
            }
            save(ctx, list);
        } catch (Throwable ignored) {}
    }

    public static synchronized List<BlockLog> load(Context ctx) {
        List<BlockLog> list = new ArrayList<BlockLog>();
        try {
            SharedPreferences sp = ctx.getSharedPreferences(SP_NAME, Context.MODE_PRIVATE);
            String s = sp.getString(KEY_LOGS, "[]");
            JSONArray arr = new JSONArray(s);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                BlockLog log = new BlockLog();
                log.type = o.optString("type");
                log.url = o.optString("url");
                log.detail = o.optString("detail");
                log.time = o.optLong("time");
                log.action = o.optString("action", "block");
                list.add(log);
            }
        } catch (Throwable ignored) {}
        return list;
    }

    public static synchronized void save(Context ctx, List<BlockLog> list) {
        try {
            JSONArray arr = new JSONArray();
            for (BlockLog log : list) {
                JSONObject o = new JSONObject();
                o.put("type", log.type);
                o.put("url", log.url);
                o.put("detail", log.detail);
                o.put("time", log.time);
                o.put("action", log.action);
                arr.put(o);
            }
            SharedPreferences sp = ctx.getSharedPreferences(SP_NAME, Context.MODE_PRIVATE);
            sp.edit().putString(KEY_LOGS, arr.toString()).apply();
        } catch (Throwable ignored) {}
    }

    public static synchronized void clear(Context ctx) {
        try {
            SharedPreferences sp = ctx.getSharedPreferences(SP_NAME, Context.MODE_PRIVATE);
            sp.edit().putString(KEY_LOGS, "[]").apply();
        } catch (Throwable ignored) {}
    }
}
