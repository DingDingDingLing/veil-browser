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
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;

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

    private static final Object LOCK = new Object();
    private static List<BlockLog> sCache;
    private static final ExecutorService sWriter =
        Executors.newSingleThreadExecutor(new ThreadFactory() {
            @Override public Thread newThread(Runnable r) {
                Thread t = new Thread(r, "BlockLogWriter");
                t.setDaemon(true);
                return t;
            }
        });

    /** 内存中插入，JSON 序列化/落盘放到后台线程，避免阻塞页面加载和点击。 */
    public static void add(Context ctx, BlockLog log) {
        final Context app = ctx.getApplicationContext();
        final List<BlockLog> snapshot;
        synchronized (LOCK) {
            List<BlockLog> list = cacheLocked(ctx);
            list.add(0, log);
            while (list.size() > MAX_LOGS) {
                list.remove(list.size() - 1);
            }
            snapshot = new ArrayList<BlockLog>(list);
        }
        sWriter.execute(new Runnable() {
            @Override public void run() { write(app, snapshot); }
        });
    }

    public static List<BlockLog> load(Context ctx) {
        synchronized (LOCK) {
            return new ArrayList<BlockLog>(cacheLocked(ctx));
        }
    }

    public static void save(Context ctx, List<BlockLog> list) {
        final Context app = ctx.getApplicationContext();
        final List<BlockLog> copy = new ArrayList<BlockLog>();
        if (list != null) copy.addAll(list);
        synchronized (LOCK) {
            sCache = copy;
        }
        sWriter.execute(new Runnable() {
            @Override public void run() { write(app, copy); }
        });
    }

    public static void clear(Context ctx) {
        final Context app = ctx.getApplicationContext();
        synchronized (LOCK) {
            sCache = new ArrayList<BlockLog>();
        }
        sWriter.execute(new Runnable() {
            @Override public void run() {
                write(app, new ArrayList<BlockLog>());
            }
        });
    }

    private static List<BlockLog> cacheLocked(Context ctx) {
        if (sCache == null) sCache = read(ctx);
        return sCache;
    }

    private static List<BlockLog> read(Context ctx) {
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

    private static void write(Context ctx, List<BlockLog> list) {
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
}
