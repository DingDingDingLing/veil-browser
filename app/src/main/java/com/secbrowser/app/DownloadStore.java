package com.secbrowser.app;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class DownloadStore {

    private static final String SP = "sec_browser_downloads";
    private static final String KEY = "items";

    public static synchronized List<DownloadItem> load(Context ctx) {
        List<DownloadItem> list = new ArrayList<DownloadItem>();
        try {
            SharedPreferences sp = ctx.getSharedPreferences(SP, Context.MODE_PRIVATE);
            String s = sp.getString(KEY, "[]");
            JSONArray arr = new JSONArray(s);
            for (int i = 0; i < arr.length(); i++) {
                list.add(DownloadItem.fromJson(arr.getJSONObject(i)));
            }
        } catch (Throwable ignored) {}
        return list;
    }

    public static synchronized void save(Context ctx, List<DownloadItem> list) {
        try {
            JSONArray arr = new JSONArray();
            for (DownloadItem d : list) arr.put(d.toJson());
            SharedPreferences sp = ctx.getSharedPreferences(SP, Context.MODE_PRIVATE);
            sp.edit().putString(KEY, arr.toString()).apply();
        } catch (Throwable ignored) {}
    }
}
