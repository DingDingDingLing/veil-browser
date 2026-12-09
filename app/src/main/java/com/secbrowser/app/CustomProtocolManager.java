package com.secbrowser.app;

import android.content.Context;
import android.net.Uri;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** 自定义协议 → HTTPS 目标，例如 myproto://chat/room1 → https://.../chat/room1。 */
public final class CustomProtocolManager {

    private CustomProtocolManager() {}

    private static final Set<String> RESERVED = new HashSet<String>(Arrays.asList(
        "http", "https", "ws", "wss", "ftp", "file", "content",
        "javascript", "data", "blob", "about", "intent", "market",
        "tel", "mailto", "sms", "smsto", "geo", "chrome",
        "view-source", "android-app", "package"
    ));

    public static final class Result {
        public final boolean matched;
        public final String target;
        public final String reason;
        public final CustomProtocolRule rule;

        private Result(boolean matched, String target, String reason, CustomProtocolRule rule) {
            this.matched = matched;
            this.target = target;
            this.reason = reason;
            this.rule = rule;
        }

        static Result noMatch() { return new Result(false, null, "", null); }
        static Result reject(CustomProtocolRule r, String reason) {
            return new Result(true, null, reason, r);
        }
        static Result ok(CustomProtocolRule r, String target) {
            return new Result(true, target, "", r);
        }
    }

    public static List<CustomProtocolRule> getAll(Context ctx) {
        return CustomProtocolStore.load(ctx);
    }

    public static Result resolve(Context ctx, String url, String sourceUrl) {
        String scheme = schemeOf(url);
        if (scheme == null) return Result.noMatch();

        CustomProtocolRule disabled = null;
        CustomProtocolRule matched = null;
        for (CustomProtocolRule r : getAll(ctx)) {
            if (r == null || r.scheme == null) continue;
            if (!scheme.equals(normalizeScheme(r.scheme))) continue;
            if (r.enabled) { matched = r; break; }
            disabled = r;
        }
        if (matched == null) {
            return disabled != null
                ? Result.reject(disabled, "规则已禁用")
                : Result.noMatch();
        }
        if (!sourceAllowed(matched.sources, sourceUrl)) {
            return Result.reject(matched, "来源站点不允许");
        }
        String target = buildTarget(matched, url);
        if (target == null) {
            return Result.reject(matched, "目标地址无效（必须为 https://）");
        }
        return Result.ok(matched, target);
    }

    public static boolean isRegistered(Context ctx, String url) {
        String scheme = schemeOf(url);
        if (scheme == null) return false;
        for (CustomProtocolRule r : getAll(ctx)) {
            if (r != null && r.scheme != null
                    && scheme.equals(normalizeScheme(r.scheme))) return true;
        }
        return false;
    }

    public static String summary(Context ctx) {
        List<CustomProtocolRule> rules = getAll(ctx);
        if (rules.isEmpty()) return "未配置";
        int enabled = 0;
        for (CustomProtocolRule r : rules) if (r.enabled) enabled++;
        return enabled + " / " + rules.size() + " 条启用";
    }

    public static boolean hasScheme(Context ctx, String scheme, String exceptId) {
        String s = normalizeScheme(scheme);
        if (s.length() == 0) return false;
        for (CustomProtocolRule r : getAll(ctx)) {
            if (r == null) continue;
            if (exceptId != null && exceptId.equals(r.id)) continue;
            if (s.equals(normalizeScheme(r.scheme))) return true;
        }
        return false;
    }

    public static String normalizeScheme(String input) {
        if (input == null) return "";
        String s = input.trim().toLowerCase(Locale.US);
        if (s.endsWith("://")) s = s.substring(0, s.length() - 3);
        else if (s.endsWith(":")) s = s.substring(0, s.length() - 1);
        return s;
    }

    public static boolean isValidScheme(String input) {
        String s = normalizeScheme(input);
        if (!s.matches("[a-z][a-z0-9+.-]{0,31}")) return false;
        return !RESERVED.contains(s);
    }

    public static String normalizeSources(String input) {
        if (input == null) return "";
        StringBuilder out = new StringBuilder();
        String[] parts = input.split("[,;\\s]+");
        for (String part : parts) {
            String p = part.trim().toLowerCase(Locale.US);
            if (p.length() == 0) continue;
            if (p.contains("://")) {
                try { p = Uri.parse(p).getHost(); } catch (Throwable ignored) {}
            }
            if (p == null) continue;
            int slash = p.indexOf('/');
            if (slash > 0) p = p.substring(0, slash);
            int colon = p.indexOf(':');
            if (colon > 0) p = p.substring(0, colon);
            p = p.trim();
            if (!isValidSourcePattern(p)) continue;
            if (out.length() > 0) out.append(",");
            out.append(p);
        }
        return out.toString();
    }

    public static boolean isValidSourcePattern(String p) {
        if (p == null) return false;
        String host = p.startsWith("*.") ? p.substring(2) : p;
        if (host.length() == 0 || host.length() > 253) return false;
        return host.matches("[a-z0-9]([a-z0-9.-]*[a-z0-9])?");
    }

    public static boolean isValidTargetTemplate(String target) {
        if (target == null) return false;
        String t = target.trim();
        if (!t.startsWith("https://")) return false;
        if (t.contains(" ") || t.contains("\n") || t.contains("\r")) return false;
        String probe = t
            .replace("{url}", "x")
            .replace("{host}", "x")
            .replace("{path}", "/x")
            .replace("{queryRaw}", "x")
            .replace("{query}", "?x")
            .replace("{fragment}", "x");
        try {
            Uri u = Uri.parse(probe);
            return "https".equalsIgnoreCase(u.getScheme())
                && u.getHost() != null && u.getHost().length() > 0;
        } catch (Throwable t2) {
            return false;
        }
    }

    public static String schemeOf(String url) {
        if (url == null) return null;
        String s = url.trim();
        int i = s.indexOf(':');
        if (i <= 0) return null;
        String scheme = s.substring(0, i).toLowerCase(Locale.US);
        return scheme.matches("[a-z][a-z0-9+.-]*") ? scheme : null;
    }

    private static boolean sourceAllowed(String sources, String sourceUrl) {
        if (sources == null || sources.trim().length() == 0) return true;
        String host = hostOf(sourceUrl);
        if (host.length() == 0) return false;
        for (String p : sources.toLowerCase(Locale.US).split("[,;\\s]+")) {
            if (p.length() == 0) continue;
            if (p.startsWith("*.")) {
                String suffix = p.substring(2);
                if (host.equals(suffix) || host.endsWith("." + suffix)) return true;
            } else if (host.equals(p)) {
                return true;
            }
        }
        return false;
    }

    private static String hostOf(String url) {
        if (url == null) return "";
        try {
            String h = Uri.parse(url).getHost();
            return h == null ? "" : h.toLowerCase(Locale.US);
        } catch (Throwable t) {
            return "";
        }
    }

    private static String buildTarget(CustomProtocolRule rule, String url) {
        if (rule == null || rule.target == null) return null;
        try {
            Uri u = Uri.parse(url);
            String host = u.getHost() == null ? "" : u.getHost();
            String path = u.getPath() == null ? "" : u.getPath();
            String query = u.getQuery() == null ? "" : u.getQuery();
            String fragment = u.getFragment() == null ? "" : u.getFragment();

            String target = rule.target.trim();
            target = target.replace("{url}", Uri.encode(url));
            target = target.replace("{host}", Uri.encode(host));
            target = target.replace("{path}", Uri.encode(path, "/"));
            target = target.replace("{queryRaw}", Uri.encode(query, "=&"));
            target = target.replace("{query}",
                query.length() == 0 ? "" : "?" + Uri.encode(query, "=&"));
            target = target.replace("{fragment}", Uri.encode(fragment));

            if (!target.startsWith("https://")) return null;
            Uri check = Uri.parse(target);
            if (check.getHost() == null || check.getHost().length() == 0) return null;
            return target;
        } catch (Throwable t) {
            return null;
        }
    }
}
