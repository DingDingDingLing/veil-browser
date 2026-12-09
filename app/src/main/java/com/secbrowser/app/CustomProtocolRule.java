package com.secbrowser.app;

import org.json.JSONObject;

public class CustomProtocolRule {

    public String id;
    public String name;
    public String scheme;
    public String sources;
    public String target;
    public boolean enabled = true;

    public CustomProtocolRule() {}

    public String displayName() {
        if (name != null && name.trim().length() > 0) return name.trim();
        if (scheme != null && scheme.length() > 0) return scheme + "://";
        return "未命名规则";
    }

    public JSONObject toJson() {
        try {
            JSONObject o = new JSONObject();
            o.put("id", id == null ? "" : id);
            o.put("name", name == null ? "" : name);
            o.put("scheme", scheme == null ? "" : scheme);
            o.put("sources", sources == null ? "" : sources);
            o.put("target", target == null ? "" : target);
            o.put("enabled", enabled);
            return o;
        } catch (Throwable t) {
            return new JSONObject();
        }
    }

    public static CustomProtocolRule fromJson(JSONObject o) {
        CustomProtocolRule r = new CustomProtocolRule();
        r.id = o.optString("id");
        r.name = o.optString("name");
        r.scheme = o.optString("scheme");
        r.sources = o.optString("sources");
        r.target = o.optString("target");
        r.enabled = o.optBoolean("enabled", true);
        return r;
    }
}
