package com.secbrowser.app;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.Settings;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

public class ClipboardFakeManager {

    private static final String DIR_PATH = "/storage/emulated/0/secbrowser";
    private static final String FILE_PATH = DIR_PATH + "/js_clipboard.txt";
    private static final long MAX_FILE_SIZE = 1024 * 1024;
    private static final int MAX_LINES = 1000;

    private static final String[] DEFAULT_LINES = {
        "这是一段普通的文字",
        "Hello World",
        "测试内容 12345",
        "今天天气不错",
        "lorem ipsum dolor sit amet"
    };

    public static String getFilePath() {
        return FILE_PATH;
    }

    public static String getDirPath() {
        return DIR_PATH;
    }

    /** 轻量签名：只 stat 文件，用于判断防护脚本是否需要重建。 */
    public static String signature() {
        try {
            File f = new File(FILE_PATH);
            return f.exists() ? (f.length() + ":" + f.lastModified()) : "-";
        } catch (Throwable t) {
            return "-";
        }
    }

    // 检查是否有"所有文件访问"权限
    public static boolean hasStoragePermission(Context ctx) {
        try {
            if (Build.VERSION.SDK_INT >= 30) {
                return Environment.isExternalStorageManager();
            }
            // Android 11 以下，用普通外部存储权限就行
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    // 跳转系统设置页面让用户授权
    public static void requestStoragePermission(Activity a) {
        if (a == null) return;
        try {
            if (Build.VERSION.SDK_INT >= 30) {
                Intent i = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION);
                i.setData(Uri.parse("package:" + a.getPackageName()));
                a.startActivity(i);
            }
        } catch (Throwable t) {
            try {
                Intent i = new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION);
                a.startActivity(i);
            } catch (Throwable ignored) {}
        }
    }

    // 确保目录和文件存在，不存在则创建并写入默认内容
    public static boolean ensureFileExists() {
        try {
            File dir = new File(DIR_PATH);
            if (!dir.exists()) {
                if (!dir.mkdirs()) return false;
            }
            File f = new File(FILE_PATH);
            if (!f.exists()) {
                writeDefaults(f);
            }
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private static void writeDefaults(File f) {
        try {
            FileOutputStream fos = new FileOutputStream(f);
            for (int i = 0; i < DEFAULT_LINES.length; i++) {
                fos.write(DEFAULT_LINES[i].getBytes("UTF-8"));
                fos.write('\n');
            }
            fos.close();
        } catch (Throwable ignored) {}
    }

    // 从文件读取所有非空行
    public static List<String> readLines() {
        List<String> list = new ArrayList<String>();
        try {
            File f = new File(FILE_PATH);
            if (!f.exists()) {
                for (int i = 0; i < DEFAULT_LINES.length; i++) {
                    list.add(DEFAULT_LINES[i]);
                }
                return list;
            }
            if (f.length() > MAX_FILE_SIZE) {
                // 文件太大，只读前 1MB
            }
            FileInputStream fis = new FileInputStream(f);
            BufferedReader br = new BufferedReader(new InputStreamReader(fis, "UTF-8"));
            String line;
            long readBytes = 0;
            while ((line = br.readLine()) != null) {
                readBytes += line.length();
                if (readBytes > MAX_FILE_SIZE) break;
                line = line.trim();
                if (line.length() == 0) continue;
                list.add(line);
                if (list.size() >= MAX_LINES) break;
            }
            br.close();
            fis.close();
        } catch (Throwable t) {
            // 读失败用默认
        }
        if (list.isEmpty()) {
            for (int i = 0; i < DEFAULT_LINES.length; i++) {
                list.add(DEFAULT_LINES[i]);
            }
        }
        return list;
    }

    // 生成 JSON 数组字符串给 JS 用
    public static String buildJsonArray() {
        List<String> lines = readLines();
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < lines.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append(jsonStr(lines.get(i)));
        }
        sb.append("]");
        return sb.toString();
    }

    private static String jsonStr(String s) {
        if (s == null) return "\"\"";
        StringBuilder sb = new StringBuilder("\"");
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '"') sb.append("\\\"");
            else if (c == '\\') sb.append("\\\\");
            else if (c == '\n') sb.append("\\n");
            else if (c == '\r') sb.append("\\r");
            else if (c == '\t') sb.append("\\t");
            else if (c < 32) sb.append(' ');
            else sb.append(c);
        }
        sb.append("\"");
        return sb.toString();
    }

    // 用系统文件管理器打开目录
    public static void openFolder(Activity a) {
        if (a == null) return;
        try {
            File dir = new File(DIR_PATH);
            if (!dir.exists()) dir.mkdirs();

            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(Uri.parse("file://" + DIR_PATH), "resource/folder");
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);

            if (i.resolveActivity(a.getPackageManager()) != null) {
                a.startActivity(i);
                return;
            }

            // 尝试通用打开
            Intent i2 = new Intent(Intent.ACTION_GET_CONTENT);
            i2.setType("*/*");
            i2.addCategory(Intent.CATEGORY_OPENABLE);
            i2.setDataAndType(Uri.parse("file://" + DIR_PATH), "*/*");
            try {
                a.startActivity(Intent.createChooser(i2, "打开文件目录"));
                return;
            } catch (Throwable ignored) {}

            // 最后 fallback：提示用户手动打开
            android.widget.Toast.makeText(a,
                "请手动打开文件管理器访问：\n" + DIR_PATH,
                android.widget.Toast.LENGTH_LONG).show();

        } catch (Throwable t) {
            android.widget.Toast.makeText(a,
                "无法打开文件管理器：\n" + DIR_PATH,
                android.widget.Toast.LENGTH_LONG).show();
        }
    }
}