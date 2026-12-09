package com.secbrowser.app;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class ApkScanResult {
    public static final int RISK_SAFE = 0;
    public static final int RISK_SUSPICIOUS = 1;
    public static final int RISK_HIGH = 2;

    public int riskLevel = RISK_SAFE;
    public int score = 0;
    public String filePath = "";
    public String packageName = "";
    public String appLabel = "";
    public long fileSize = 0;

    // 汇总（原有）
    public List<String> findings = new ArrayList<String>();
    public List<String> dangerousPermissions = new ArrayList<String>();
    public List<String> allPermissions = new ArrayList<String>();
    public List<String> hitKeywords = new ArrayList<String>();

    // 分类
    public List<String> dexFindings = new ArrayList<String>();       // 危险 API / 危险类
    public List<String> shellFindings = new ArrayList<String>();     // 加固
    public List<String> assetFindings = new ArrayList<String>();     // assets 资源
    public List<String> permFindings = new ArrayList<String>();      // 权限
    public List<String> textFindings = new ArrayList<String>();      // 敏感文案
    public List<String> componentFindings = new ArrayList<String>(); // 组件

    public String formatSize() {
        if (fileSize < 1024) return fileSize + " B";
        if (fileSize < 1024 * 1024) return (fileSize / 1024) + " KB";
        return String.format(Locale.getDefault(), "%.2f MB",
            fileSize / 1024.0 / 1024.0);
    }

    public String riskLabel() {
        if (riskLevel == RISK_HIGH) return "高危";
        if (riskLevel == RISK_SUSPICIOUS) return "可疑";
        return "安全";
    }

    public int riskColor() {
        if (riskLevel == RISK_HIGH) return 0xFFD32F2F;
        if (riskLevel == RISK_SUSPICIOUS) return 0xFFFF9800;
        return 0xFF388E3C;
    }
}