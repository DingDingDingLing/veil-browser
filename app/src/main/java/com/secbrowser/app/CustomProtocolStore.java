package com.secbrowser.app;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class CustomProtocolStore {

    private static final String SP = "custom_protocol_rules";
    private static final String KEY_RULES = "rules";

    public static synchronized List<CustomProtocolRule> load(Context ctx) {
        List<CustomProtocolRule> list = new ArrayList<CustomProtocolRule>();
        try {
            SharedPreferences sp = ctx.getSharedPreferences(SP, Context.MODE_PRIVATE);
            String s = sp.getString(KEY_RULES, "[]");
            JSONArray arr = new JSONArray(s);
            for (int i = 0; i < arr.length(); i++) {
                list.add(CustomProtocolRule.fromJson(arr.getJSONObject(i)));
            }
        } catch (Throwable ignored) {}
        return list;
    }

    public static synchronized void save(Context ctx, List<CustomProtocolRule> list) {
        try {
            JSONArray arr = new JSONArray();
            if (list != null) {
                for (CustomProtocolRule r : list) arr.put(r.toJson());
            }
            SharedPreferences sp = ctx.getSharedPreferences(SP, Context.MODE_PRIVATE);
            sp.edit().putString(KEY_RULES, arr.toString()).apply();
        } catch (Throwable ignored) {}
    }

    public static synchronized void add(Context ctx, CustomProtocolRule rule) {
        List<CustomProtocolRule> list = load(ctx);
        list.add(rule);
        save(ctx, list);
    }

    public static synchronized void update(Context ctx, CustomProtocolRule rule) {
        List<CustomProtocolRule> list = load(ctx);
        for (int i = 0; i < list.size(); i++) {
            if (rule.id != null && rule.id.equals(list.get(i).id)) {
                list.set(i, rule);
                save(ctx, list);
                return;
            }
        }
        list.add(rule);
        save(ctx, list);
    }

    public static synchronized void remove(Context ctx, String id) {
        List<CustomProtocolRule> list = load(ctx);
        List<CustomProtocolRule> next = new ArrayList<CustomProtocolRule>();
        for (CustomProtocolRule r : list) {
            if (r.id == null || !r.id.equals(id)) next.add(r);
        }
        save(ctx, next);
    }
}
