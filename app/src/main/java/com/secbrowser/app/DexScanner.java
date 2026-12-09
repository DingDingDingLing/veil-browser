package com.secbrowser.app;

import org.jf.dexlib2.DexFileFactory;
import org.jf.dexlib2.Opcodes;
import org.jf.dexlib2.iface.ClassDef;
import org.jf.dexlib2.iface.DexFile;
import org.jf.dexlib2.iface.Method;
import org.jf.dexlib2.iface.MethodImplementation;
import org.jf.dexlib2.iface.instruction.Instruction;
import org.jf.dexlib2.iface.instruction.ReferenceInstruction;
import org.jf.dexlib2.iface.reference.MethodReference;
import org.jf.dexlib2.iface.reference.Reference;
import org.jf.dexlib2.iface.reference.StringReference;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

public class DexScanner {

    private static final String[] SHELL_PACKAGES = {
        "com.stub.StubApp",
        "com.tencent.StubShell",
        "com.tencent.bugly",
        "com.secneo.apkwrapper",
        "com.secneo",
        "com.qihoo.util.StubApp",
        "com.qihoo.util",
        "com.ali.mobisecenhive",
        "com.baidu.protect",
        "com.nqmy.application",
        "com.bytedance.stub",
        "com.bytedance.shadow",
        "com.bytedance.android.bytehook",
        "com.baidu.protect.StubApplication",
        "com.tencent.StubShell.TxAppEntry"
    };

    // ========= 保守：单 API 命中 =========
    private static final String[] SINGLE_HIT_APIS = {
        "Ljava/lang/Runtime;->exec",
        "Ljava/lang/ProcessBuilder;->start",
        "Ldalvik/system/InMemoryDexClassLoader;-><init>"
    };

    // ========= 保守：成对组合 =========
    private static final String[][] COMBO_APIS = {
        {"Ldalvik/system/DexClassLoader;-><init>",
         "Ljava/lang/ClassLoader;->loadClass"},
        {"Landroid/telephony/SmsManager;->sendTextMessage",
         "Ljava/net/HttpURLConnection;->connect"},
        {"Landroid/telephony/SmsManager;->sendMultipartTextMessage",
         "Ljava/net/HttpURLConnection;->connect"}
    };

    public interface ProgressListener {
        void onProgress(int current, int total, String currentDex);
    }

    public static void scanInto(File apk, ApkScanResult r,
                                ProgressListener listener) {
        scanInto(apk, r, listener, new ArrayList<String>());
    }

    public static void scanInto(File apk, ApkScanResult r,
                                ProgressListener listener,
                                List<String> customApis) {
        ZipFile zip = null;
        try {
            zip = new ZipFile(apk);
            List<String> dexNames = new ArrayList<String>();
            Enumeration<? extends ZipEntry> en = zip.entries();
            while (en.hasMoreElements()) {
                ZipEntry e = en.nextElement();
                String n = e.getName();
                if (n == null) continue;
                String ln = n.toLowerCase();
                if (ln.endsWith(".dex") && !ln.contains("/")) {
                    dexNames.add(n);
                }
            }
            if (dexNames.isEmpty()) return;

            Set<String> shellHits = new HashSet<String>();
            List<MethodHit> methodHits = new ArrayList<MethodHit>();

            int total = dexNames.size();
            int current = 0;
            for (String dexName : dexNames) {
                current++;
                if (listener != null) listener.onProgress(current, total, dexName);
                scanOneDex(zip, dexName, shellHits, methodHits, customApis);
            }

            buildFindings(r, shellHits, methodHits);

        } catch (Throwable t) {
            r.findings.add("DEX 扫描异常: " + t.getClass().getSimpleName());
        } finally {
            if (zip != null) try { zip.close(); } catch (Throwable ignored) {}
        }
    }

    private static void scanOneDex(ZipFile zip, String dexName,
                                   Set<String> shellHits,
                                   List<MethodHit> out,
                                   List<String> customApis) {
        InputStream is = null;
        File tmpDex = null;
        try {
            ZipEntry entry = zip.getEntry(dexName);
            if (entry == null) return;

            tmpDex = File.createTempFile("dex_scan_", ".dex");
            is = zip.getInputStream(entry);
            FileOutputStream fos = new FileOutputStream(tmpDex);
            byte[] buf = new byte[16384];
            int n;
            while ((n = is.read(buf)) > 0) fos.write(buf, 0, n);
            fos.close();
            is.close();
            is = null;

            DexFile dexFile = DexFileFactory.loadDexFile(tmpDex, Opcodes.getDefault());
            if (dexFile == null) return;

            for (ClassDef cls : dexFile.getClasses()) {
                String type = cls.getType();
                if (type == null) continue;

                for (String shell : SHELL_PACKAGES) {
                    String shellType = "L" + shell.replace('.', '/') + ";";
                    if (type.equals(shellType) || type.startsWith(shellType)) {
                        shellHits.add(shell);
                        break;
                    }
                }

                for (Method m : cls.getMethods()) {
                    MethodImplementation mi = m.getImplementation();
                    if (mi == null) continue;
                    MethodHit hit = analyzeMethod(type, m, mi, customApis);
                    if (hit != null) out.add(hit);
                }
            }

        } catch (Throwable t) {
            // 忽略单 dex 错误
        } finally {
            if (is != null) try { is.close(); } catch (Throwable ignored) {}
            if (tmpDex != null) try { tmpDex.delete(); } catch (Throwable ignored) {}
        }
    }

    private static MethodHit analyzeMethod(String classType, Method method,
                                           MethodImplementation mi,
                                           List<String> customApis) {
        Set<String> apis = new HashSet<String>();
        int MAX_INS = 5000;
        int idx = 0;

        try {
            for (Instruction inst : mi.getInstructions()) {
                idx++;
                if (idx > MAX_INS) break;
                if (!(inst instanceof ReferenceInstruction)) continue;
                try {
                    Reference ref = ((ReferenceInstruction) inst).getReference();
                    if (ref instanceof MethodReference) {
                        MethodReference mr = (MethodReference) ref;
                        String defining = mr.getDefiningClass();
                        String name = mr.getName();
                        if (defining != null && name != null) {
                            apis.add(defining + "->" + name);
                        }
                    }
                } catch (Throwable ignored) {}
            }
        } catch (Throwable t) {
            return null;
        }

        if (apis.isEmpty()) return null;

        int score = 0;
        List<String> reasons = new ArrayList<String>();

        // 1. 单 API
        for (String api : SINGLE_HIT_APIS) {
            if (apis.contains(api)) {
                score += 40;
                reasons.add("高危API: " + shortMethod(api));
            }
        }

        // 2. 组合
        for (String[] combo : COMBO_APIS) {
            if (apis.contains(combo[0]) && apis.contains(combo[1])) {
                score += 50;
                reasons.add("危险组合: " + shortMethod(combo[0])
                    + " + " + shortMethod(combo[1]));
            }
        }

        // 3. 用户自定义
        if (customApis != null) {
            for (String ca : customApis) {
                if (ca == null) continue;
                ca = ca.trim();
                if (ca.length() == 0) continue;
                if (apis.contains(ca)) {
                    score += 30;
                    reasons.add("自定义规则: " + shortMethod(ca));
                }
            }
        }

        if (score < 30) return null;

        MethodHit mh = new MethodHit();
        mh.className = shortClass(classType);
        mh.methodName = method.getName();
        mh.score = score;
        mh.reasons = reasons;
        return mh;
    }

    private static void buildFindings(ApkScanResult r,
                                      Set<String> shellHits,
                                      List<MethodHit> methods) {
        if (!shellHits.isEmpty()) {
            for (String s : shellHits) {
                r.shellFindings.add("加固壳: " + s);
            }
            r.score += 60;
            r.findings.add("检测到加固壳 " + shellHits.size() + " 处");
        }

        Collections.sort(methods, new Comparator<MethodHit>() {
            @Override
            public int compare(MethodHit a, MethodHit b) {
                return b.score - a.score;
            }
        });

        int total = 0;
        int shown = 0;
        Set<String> seen = new HashSet<String>();

        for (MethodHit mh : methods) {
            if (shown >= 15) break;
            String key = mh.className + "->" + mh.methodName;
            if (seen.contains(key)) continue;
            seen.add(key);

            StringBuilder sb = new StringBuilder();
            sb.append("【").append(mh.score).append("分】");
            sb.append(shortName(mh.className)).append(".");
            sb.append(mh.methodName).append("()");
            r.dexFindings.add(sb.toString());

            for (String reason : mh.reasons) {
                r.dexFindings.add("      · " + reason);
            }

            total += mh.score;
            shown++;
        }

        int finalScore = Math.min(total / 2, 60);
        if (finalScore > 0) {
            r.score += finalScore;
            r.findings.add("DEX 命中 " + methods.size() + " 个方法");
        }
    }

    private static String shortMethod(String full) {
        try {
            int arrow = full.indexOf("->");
            if (arrow < 0) return full;
            String cls = full.substring(0, arrow);
            int slash = cls.lastIndexOf('/');
            if (slash >= 0) cls = cls.substring(slash + 1);
            if (cls.endsWith(";")) cls = cls.substring(0, cls.length() - 1);
            return cls + full.substring(arrow);
        } catch (Throwable t) {
            return full;
        }
    }

    private static String shortClass(String type) {
        if (type == null) return "";
        String s = type;
        if (s.startsWith("L")) s = s.substring(1);
        if (s.endsWith(";")) s = s.substring(0, s.length() - 1);
        return s.replace('/', '.');
    }

    private static String shortName(String cls) {
        if (cls == null) return "";
        int i = cls.lastIndexOf('.');
        if (i < 0) return cls;
        return cls.substring(i + 1);
    }

    private static class MethodHit {
        String className;
        String methodName;
        int score;
        List<String> reasons = new ArrayList<String>();
    }
}