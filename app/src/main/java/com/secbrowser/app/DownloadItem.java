package com.secbrowser.app;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class DownloadItem {

    public static final int STATUS_PENDING     = 0;
    public static final int STATUS_DOWNLOADING = 1;
    public static final int STATUS_PAUSED      = 2;
    public static final int STATUS_SCANNING    = 3;
    public static final int STATUS_DONE        = 4;
    public static final int STATUS_FAILED      = 5;

    public String id;
    public String url;
    public String fileName;
    public String filePath;
    public String userAgent;
    public long totalBytes;
    public long downloadedBytes;
    public int status;
    public String error;
    public long createdAt;

    public int scanRisk;
    public int scanScore;
    public String scanPackageName = "";
    public String scanAppLabel = "";
    public long scanFileSize = 0;

    // 分类
    public List<String> scanFindings = new ArrayList<String>();
    public List<String> allPermissions = new ArrayList<String>();
    public List<String> dangerousPermissions = new ArrayList<String>();
    public List<String> hitKeywords = new ArrayList<String>();
    public List<String> dexFindings = new ArrayList<String>();
    public List<String> shellFindings = new ArrayList<String>();
    public List<String> assetFindings = new ArrayList<String>();
    public List<String> permFindings = new ArrayList<String>();
    public List<String> textFindings = new ArrayList<String>();
    public List<String> componentFindings = new ArrayList<String>();

    public transient volatile boolean pauseRequested;
    public transient volatile boolean cancelRequested;
    public transient long speed;
    public transient long lastBytes;
    public transient long lastSpeedTime;

    public int progress() {
        if (totalBytes <= 0) return 0;
        int p = (int) (downloadedBytes * 100 / totalBytes);
        if (p > 100) p = 100;
        return p;
    }

    public static String formatSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format("%.1f KB", bytes / 1024.0);
        if (bytes < 1024L * 1024 * 1024)
            return String.format("%.2f MB", bytes / 1024.0 / 1024.0);
        return String.format("%.2f GB", bytes / 1024.0 / 1024.0 / 1024.0);
    }

    public static String formatSpeed(long bps) {
        if (bps < 1024) return bps + " B/s";
        if (bps < 1024 * 1024) return String.format("%.1f KB/s", bps / 1024.0);
        return String.format("%.2f MB/s", bps / 1024.0 / 1024.0);
    }

    public String statusText() {
        switch (status) {
            case STATUS_PENDING:     return "等待中…";
            case STATUS_DOWNLOADING:
                if (totalBytes > 0) {
                    return progress() + "%   "
                        + formatSize(downloadedBytes) + " / " + formatSize(totalBytes)
                        + "   " + formatSpeed(speed);
                }
                return "下载中   " + formatSize(downloadedBytes)
                    + "   " + formatSpeed(speed);
            case STATUS_PAUSED:
                if (totalBytes > 0) {
                    return "已暂停   " + progress() + "%   "
                        + formatSize(downloadedBytes) + " / " + formatSize(totalBytes);
                }
                return "已暂停   " + formatSize(downloadedBytes);
            case STATUS_SCANNING:    return "正在进行安全检测…";
            case STATUS_DONE:
                if (scanRisk == ApkScanResult.RISK_HIGH)  return "⛔ 检测完成 · 高危风险";
                if (scanRisk == ApkScanResult.RISK_SUSPICIOUS) return "⚠ 检测完成 · 可疑";
                return "✓ 检测完成 · 安全";
            case STATUS_FAILED:      return "失败: " + (error == null ? "" : error);
        }
        return "";
    }

    public JSONObject toJson() {
        try {
            JSONObject o = new JSONObject();
            o.put("id", id);
            o.put("url", url);
            o.put("fileName", fileName);
            o.put("filePath", filePath);
            o.put("userAgent", userAgent == null ? "" : userAgent);
            o.put("totalBytes", totalBytes);
            o.put("downloadedBytes", downloadedBytes);
            o.put("status", status);
            o.put("error", error == null ? "" : error);
            o.put("createdAt", createdAt);
            o.put("scanRisk", scanRisk);
            o.put("scanScore", scanScore);
            o.put("scanPackageName", scanPackageName);
            o.put("scanAppLabel", scanAppLabel);
            o.put("scanFileSize", scanFileSize);
            o.put("scanFindings", toArr(scanFindings));
            o.put("allPermissions", toArr(allPermissions));
            o.put("dangerousPermissions", toArr(dangerousPermissions));
            o.put("hitKeywords", toArr(hitKeywords));
            o.put("dexFindings", toArr(dexFindings));
            o.put("shellFindings", toArr(shellFindings));
            o.put("assetFindings", toArr(assetFindings));
            o.put("permFindings", toArr(permFindings));
            o.put("textFindings", toArr(textFindings));
            o.put("componentFindings", toArr(componentFindings));
            return o;
        } catch (Throwable t) {
            return new JSONObject();
        }
    }

    public static DownloadItem fromJson(JSONObject o) {
        DownloadItem d = new DownloadItem();
        d.id = o.optString("id");
        d.url = o.optString("url");
        d.fileName = o.optString("fileName");
        d.filePath = o.optString("filePath");
        d.userAgent = o.optString("userAgent");
        d.totalBytes = o.optLong("totalBytes");
        d.downloadedBytes = o.optLong("downloadedBytes");
        d.status = o.optInt("status");
        d.error = o.optString("error");
        d.createdAt = o.optLong("createdAt");
        d.scanRisk = o.optInt("scanRisk");
        d.scanScore = o.optInt("scanScore");
        d.scanPackageName = o.optString("scanPackageName");
        d.scanAppLabel = o.optString("scanAppLabel");
        d.scanFileSize = o.optLong("scanFileSize");
        d.scanFindings = fromArr(o.optJSONArray("scanFindings"));
        d.allPermissions = fromArr(o.optJSONArray("allPermissions"));
        d.dangerousPermissions = fromArr(o.optJSONArray("dangerousPermissions"));
        d.hitKeywords = fromArr(o.optJSONArray("hitKeywords"));
        d.dexFindings = fromArr(o.optJSONArray("dexFindings"));
        d.shellFindings = fromArr(o.optJSONArray("shellFindings"));
        d.assetFindings = fromArr(o.optJSONArray("assetFindings"));
        d.permFindings = fromArr(o.optJSONArray("permFindings"));
        d.textFindings = fromArr(o.optJSONArray("textFindings"));
        d.componentFindings = fromArr(o.optJSONArray("componentFindings"));
        return d;
    }

    private static JSONArray toArr(List<String> list) {
        JSONArray arr = new JSONArray();
        if (list != null) {
            for (String s : list) arr.put(s);
        }
        return arr;
    }

    private static List<String> fromArr(JSONArray arr) {
        List<String> list = new ArrayList<String>();
        if (arr != null) {
            for (int i = 0; i < arr.length(); i++) {
                list.add(arr.optString(i));
            }
        }
        return list;
    }
}