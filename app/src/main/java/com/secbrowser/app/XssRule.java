package com.secbrowser.app;

import org.json.JSONObject;

public class XssRule {
    public String id;
    public String name;
    public String pattern;
    public boolean enabled;
    public boolean builtin;

    public XssRule() {}

    public XssRule(String id, String name, String pattern, boolean enabled, boolean builtin) {
        this.id = id;
        this.name = name;
        this.pattern = pattern;
        this.enabled = enabled;
        this.builtin = builtin;
    }

    public JSONObject toJson() {
        try {
            JSONObject o = new JSONObject();
            o.put("id", id);
            o.put("name", name);
            o.put("pattern", pattern);
            o.put("enabled", enabled);
            o.put("builtin", builtin);
            return o;
        } catch (Throwable t) {
            return new JSONObject();
        }
    }

    public static XssRule fromJson(JSONObject o) {
        XssRule r = new XssRule();
        r.id = o.optString("id");
        r.name = o.optString("name");
        r.pattern = o.optString("pattern");
        r.enabled = o.optBoolean("enabled", true);
        r.builtin = o.optBoolean("builtin", false);
        return r;
    }
}