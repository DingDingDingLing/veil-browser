package com.secbrowser.app;

import android.content.Context;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ProviderInfo;
import android.content.pm.ServiceInfo;
import android.util.Base64;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public class ApkScanner {

    private static final String[] KEYWORDS = {
        "你被锁了", "设备已锁定", "屏幕已锁定", "手机已锁定",
        "解锁密码", "解锁码", "解锁费", "加QQ", "加微信",
        "赎金", "恶意锁机", "支付解锁", "付款解锁"
    };

    private static final String[] DANGEROUS_PERMISSIONS = {
        "android.permission.BIND_ACCESSIBILITY_SERVICE",
        "android.permission.SYSTEM_ALERT_WINDOW",
        "android.permission.FOREGROUND_SERVICE",
        "android.permission.RECEIVE_BOOT_COMPLETED",
        "android.permission.WAKE_LOCK",
        "android.permission.REQUEST_INSTALL_PACKAGES",
        "android.permission.DEVICE_ADMIN",
        "android.permission.REBOOT",
        "android.permission.SET_WALLPAPER",
        "android.permission.DISABLE_KEYGUARD"
    };

    private static final String[] CRACK_FEATURES = {
        "com.android.vending.BILLING",
        "com.android.vending.CHECK_LICENSE",
        "com.google.android.finsky.permission.BIND_GET_INSTALL_REFERRER_SERVICE",
        "android.permission.ACCESS_ADSERVICES_AD_ID",
        "android.permission.ACCESS_ADSERVICES_ATTRIBUTION",
        "android.permission.ACCESS_ADSERVICES_TOPICS",
        "android.permission.ACCESS_ADSERVICES_CUSTOM_AUDIENCE",
        "android.permission.POST_NOTIFICATIONS",
        "com.google.android.gms.permission.AD_ID"
    };

    private static final String[] AUTOMATION_FEATURES = {
        "com.stardust.autojs",
        "com.stardust.scriptdroid",
        "org.autojs",
        "com.touchsprite",
        "com.cyjh.mobileanjian",
        "com.scriptelf",
        "com.nrauto.assist",
        "com.jiao.jiaoben",
        "com.autoapps.autovoice",
        "com.termux"
    };

    private static final Pattern BASE64_RE =
        Pattern.compile("[A-Za-z0-9+/]{24,}={0,2}");

    private static final String[] DECODED_KEYWORDS = {
        "你被锁了", "解锁密码", "解锁码", "加QQ", "加微信",
        "赎金", "支付解锁", "付款解锁",
        "getDeviceId", "getSubscriberId", "getSimSerialNumber"
    };

    private static final String[] DECODED_CODE = {
        "eval(", "Function(", "execute(", "DexClassLoader",
        "PathClassLoader", "Runtime.exec", "Runtime.getRuntime",
        "ProcessBuilder", "invoke(", "loadLibrary",
        "android.telephony.SmsManager", "sendTextMessage",
        "getSystemService"
    };

    public static ApkScanResult scan(Context ctx, File apk) {
        return scan(ctx, apk, null);
    }

    public static ApkScanResult scan(Context ctx, File apk,
                                     final DexScanner.ProgressListener listener) {
        ApkScanResult r = new ApkScanResult();
        r.filePath = apk.getAbsolutePath();
        r.fileSize = apk.length();

        readPackageInfo(ctx, apk, r);
        scorePermissions(r);
        scanZip(apk, r);

        // 只有用户开启"实验性 DEX 检测"才跑
        boolean dexEnabled = Prefs.isDexScanEnabled(ctx);
        if (dexEnabled) {
            try {
                List<String> customApis = Prefs.getDexCustomApis(ctx);
                DexScanner.scanInto(apk, r, listener, customApis);
            } catch (Throwable t) {
                r.findings.add("DEX 扫描失败: " + t.getClass().getSimpleName());
            }
        }

        if (r.score >= 60) r.riskLevel = ApkScanResult.RISK_HIGH;
        else if (r.score >= 30) r.riskLevel = ApkScanResult.RISK_SUSPICIOUS;
        else r.riskLevel = ApkScanResult.RISK_SAFE;

        return r;
    }

    private static void readPackageInfo(Context ctx, File apk, ApkScanResult r) {
        try {
            PackageManager pm = ctx.getPackageManager();
            int flags = PackageManager.GET_ACTIVITIES
                      | PackageManager.GET_PERMISSIONS
                      | PackageManager.GET_SERVICES
                      | PackageManager.GET_RECEIVERS
                      | PackageManager.GET_PROVIDERS;

            PackageInfo pi = pm.getPackageArchiveInfo(apk.getAbsolutePath(), flags);
            if (pi == null) {
                r.findings.add("无法解析 APK 信息");
                return;
            }

            r.packageName = pi.packageName == null ? "" : pi.packageName;

            if (pi.applicationInfo != null) {
                pi.applicationInfo.sourceDir = apk.getAbsolutePath();
                pi.applicationInfo.publicSourceDir = apk.getAbsolutePath();
                try {
                    CharSequence lbl = pm.getApplicationLabel(pi.applicationInfo);
                    r.appLabel = lbl == null ? r.packageName : lbl.toString();
                } catch (Throwable t) {
                    r.appLabel = r.packageName;
                }
            }

            if (pi.requestedPermissions != null) {
                for (String p : pi.requestedPermissions) {
                    if (p == null) continue;
                    p = p.trim();
                    if (p.length() == 0) continue;
                    if (r.allPermissions.contains(p)) continue;
                    r.allPermissions.add(p);
                    if (isDangerous(p)) r.dangerousPermissions.add(p);
                }
            }

            if (pi.activities != null) {
                for (ActivityInfo ai : pi.activities) {
                    if (ai == null || ai.name == null) continue;
                    String ln = ai.name.toLowerCase();
                    if (ln.contains("lock") || ln.contains("ransom")
                            || ln.contains("jiesuo") || ln.contains("suoding")
                            || ln.contains("lockscreen") || ln.contains("screenlock")) {
                        r.componentFindings.add("可疑 Activity: " + ai.name);
                        r.score += 15;
                    }
                }
            }

            if (pi.services != null) {
                for (ServiceInfo si : pi.services) {
                    if (si == null || si.name == null) continue;
                    String full = si.name;
                    String ln = full.toLowerCase();

                    boolean autoHit = false;
                    for (String auto : AUTOMATION_FEATURES) {
                        if (ln.contains(auto)) {
                            r.componentFindings.add("内置自动化引擎: " + full);
                            r.score += 40;
                            autoHit = true;
                            break;
                        }
                    }
                    if (autoHit) continue;

                    if (ln.contains("lock") || ln.contains("ransom")
                            || ln.contains("jiesuo") || ln.contains("suoding")
                            || ln.contains("accessibility")) {
                        r.componentFindings.add("可疑 Service: " + full);
                        r.score += 15;
                    }
                }
            }

            if (pi.receivers != null) {
                for (ActivityInfo ri : pi.receivers) {
                    if (ri == null || ri.name == null) continue;
                    String ln = ri.name.toLowerCase();
                    if (ln.contains("boot") || ln.contains("lock")
                            || ln.contains("admin")) {
                        r.componentFindings.add("可疑 Receiver: " + ri.name);
                        r.score += 10;
                    }
                }
            }

            if (pi.providers != null) {
                for (ProviderInfo pvi : pi.providers) {
                    if (pvi == null || pvi.name == null) continue;
                    String ln = pvi.name.toLowerCase();
                    if (ln.contains("admin") || ln.contains("lock")) {
                        r.componentFindings.add("可疑 Provider: " + pvi.name);
                        r.score += 10;
                    }
                }
            }

        } catch (Throwable t) {
            r.findings.add("解析 APK 失败: " + t.getMessage());
        }
    }

    private static boolean isDangerous(String perm) {
        for (String p : DANGEROUS_PERMISSIONS) {
            if (p.equals(perm)) return true;
        }
        return false;
    }

    private static void scorePermissions(ApkScanResult r) {
        int n = r.dangerousPermissions.size();
        if (n > 0) {
            for (String p : r.dangerousPermissions) {
                int add;
                if ("android.permission.BIND_ACCESSIBILITY_SERVICE".equals(p)
                        || "android.permission.REQUEST_INSTALL_PACKAGES".equals(p)
                        || "android.permission.SYSTEM_ALERT_WINDOW".equals(p)) {
                    add = 20;
                    r.permFindings.add("严重权限: " + shortPerm(p) + "  (+20)");
                } else {
                    add = 10;
                    r.permFindings.add("高危权限: " + shortPerm(p) + "  (+10)");
                }
                r.score += add;
            }
        }

        int crack = 0;
        List<String> crackHits = new ArrayList<String>();
        for (String p : r.allPermissions) {
            for (String c : CRACK_FEATURES) {
                if (c.equals(p)) {
                    crack++;
                    crackHits.add(shortPerm(p));
                    break;
                }
            }
        }
        if (crack >= 3) {
            r.score += 20;
            r.permFindings.add("破解/广告特征 " + crack + " 项  (+20)");
        } else if (crack > 0) {
            r.score += crack * 5;
            r.permFindings.add("破解/广告特征 " + crack + " 项  (+" + (crack * 5) + ")");
        }
        for (String h : crackHits) {
            r.permFindings.add("破解特征: " + h);
        }
    }

    private static String shortPerm(String p) {
        if (p == null) return "";
        p = p.trim();
        if (p.length() == 0) return "";
        int i = p.lastIndexOf('.');
        if (i < 0 || i >= p.length() - 1) return p;
        return p.substring(i + 1);
    }

    private static void scanZip(File apk, ApkScanResult r) {
        ZipInputStream zis = null;
        try {
            zis = new ZipInputStream(new BufferedInputStream(new FileInputStream(apk)));
            byte[] buf = new byte[8192];
            ZipEntry e;
            while ((e = zis.getNextEntry()) != null) {
                String name = e.getName();
                if (name == null) continue;
                String ln = name.toLowerCase();

                boolean readContent = false;
                if ("resources.arsc".equals(name)) readContent = true;
                else if (ln.startsWith("res/values")) readContent = true;
                else if (ln.startsWith("assets/")) {
                    readContent = true;
                    if (ln.endsWith(".dex") || ln.endsWith(".jar") || ln.endsWith(".apk")) {
                        r.assetFindings.add("assets 内嵌可疑文件: " + name);
                        r.score += 40;
                    }
                } else if (ln.startsWith("res/raw/")) {
                    readContent = true;
                }

                if (!readContent) continue;

                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                int n;
                long total = 0;
                while ((n = zis.read(buf)) > 0) {
                    total += n;
                    if (total > 5 * 1024 * 1024) break;
                    baos.write(buf, 0, n);
                }
                byte[] data = baos.toByteArray();

                matchKeywords(data, r);
                scanBase64(data, r);
            }
        } catch (Throwable t) {
            r.findings.add("扫描 zip 出错: " + t.getMessage());
        } finally {
            if (zis != null) try { zis.close(); } catch (Throwable ignored) {}
        }
    }

    private static void matchKeywords(byte[] data, ApkScanResult r) {
        for (String kw : KEYWORDS) {
            if (r.hitKeywords.contains(kw)) continue;
            try {
                byte[] u8 = kw.getBytes("UTF-8");
                byte[] u16 = kw.getBytes("UTF-16LE");
                if (contains(data, u8) || contains(data, u16)) {
                    r.hitKeywords.add(kw);
                    r.score += 20;
                    r.textFindings.add("命中敏感文案: " + kw + "  (+20)");
                }
            } catch (Throwable ignored) {}
        }
    }

    private static void scanBase64(byte[] data, ApkScanResult r) {
        if (data == null || data.length < 32) return;
        try {
            String s = new String(data, "ISO-8859-1");
            Matcher m = BASE64_RE.matcher(s);
            int hit = 0;
            int maxCheck = 60;
            while (m.find() && hit < maxCheck) {
                String cand = m.group();
                hit++;
                if (cand.length() < 24 || cand.length() > 4000) continue;
                try {
                    byte[] decoded = Base64.decode(cand, Base64.DEFAULT);
                    if (decoded == null || decoded.length < 6) continue;
                    if (decoded.length > 3000) continue;
                    String text = new String(decoded, "UTF-8");
                    int printable = 0;
                    for (int i = 0; i < text.length(); i++) {
                        char c = text.charAt(i);
                        if (c >= 32 && c <= 126 || c >= 0x4E00 && c <= 0x9FFF) {
                            printable++;
                        }
                    }
                    if (printable * 10 < text.length() * 8) continue;

                    for (String kw : DECODED_KEYWORDS) {
                        String key = kw + "(编码)";
                        if (text.contains(kw) && !r.hitKeywords.contains(key)) {
                            r.hitKeywords.add(key);
                            r.score += 25;
                            r.textFindings.add("Base64 解码命中: " + kw + "  (+25)");
                        }
                    }
                    int codeHits = 0;
                    for (String code : DECODED_CODE) {
                        if (text.contains(code)) {
                            codeHits++;
                            r.textFindings.add("Base64 解码含代码: " + code);
                        }
                    }
                    if (codeHits >= 2) {
                        r.score += 30;
                        r.textFindings.add("Base64 解码后含 " + codeHits + " 段可疑代码  (+30)");
                    } else if (codeHits == 1) {
                        r.score += 15;
                    }
                } catch (Throwable ignored) {}
            }
        } catch (Throwable ignored) {}
    }

    /** Boyer-Moore-Horspool，避免对每个关键词做 O(n*m) 朴素扫描。 */
    private static boolean contains(byte[] data, byte[] sub) {
        int n = data.length;
        int m = sub.length;
        if (m == 0 || n < m) return false;

        int[] skip = new int[256];
        Arrays.fill(skip, m);
        for (int i = 0; i < m - 1; i++) {
            skip[sub[i] & 0xff] = m - 1 - i;
        }

        int i = m - 1;
        while (i < n) {
            int j = m - 1;
            int k = i;
            while (j >= 0 && data[k] == sub[j]) {
                j--;
                k--;
            }
            if (j < 0) return true;
            i += skip[data[i] & 0xff];
        }
        return false;
    }
}