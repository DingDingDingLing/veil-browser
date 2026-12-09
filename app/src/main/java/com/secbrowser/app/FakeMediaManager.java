package com.secbrowser.app;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.Settings;
import android.util.Base64;
import android.webkit.MimeTypeMap;

import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * 伪装素材管理：/storage/emulated/0/secbrowser/
 *
 * camera.*  摄像头伪装（图片或视频）
 * mic.*     麦克风伪装（音频；也可以放 mp4 只取音轨）
 * upload.*  文件上传伪装（任意文件，网页选择文件时直接返回它）
 */
public class FakeMediaManager {

    public static final String DIR_PATH = "/storage/emulated/0/secbrowser";
    public static final String README_NAME = "README.txt";

    private static final long MAX_IMAGE_BYTES = 6L * 1024 * 1024;
    private static final long MAX_AUDIO_BYTES = 10L * 1024 * 1024;
    private static final long MAX_VIDEO_BYTES = 20L * 1024 * 1024;

    private static final String[] IMAGE_EXT = {".jpg", ".jpeg", ".png", ".webp", ".gif", ".bmp"};
    private static final String[] AUDIO_EXT = {".mp3", ".m4a", ".aac", ".wav", ".ogg", ".opus", ".flac"};
    private static final String[] VIDEO_EXT = {".mp4", ".webm", ".mkv", ".3gp", ".mov"};

    private static final String README_TEXT =
        "VeilBrowser 伪装素材目录\n" +
        "==============================\n\n" +
        "1) 摄像头伪装：文件名以 camera. 开头\n" +
        "   支持：camera.jpg / camera.png / camera.webp / camera.mp4 / camera.webm\n" +
        "   说明：图片会作为摄像头画面；视频会循环播放作为摄像头画面。\n\n" +
        "2) 麦克风伪装：文件名以 mic. 开头\n" +
        "   支持：mic.mp3 / mic.m4a / mic.wav / mic.ogg / mic.mp4（只取音轨）\n" +
        "   说明：网页录音时只会录到这段声音。\n\n" +
        "3) 文件上传伪装：文件名以 upload. 开头\n" +
        "   支持：任意类型，例如 upload.jpg / upload.pdf / upload.zip\n" +
        "   说明：网页弹出选择文件时，直接返回这个文件。\n\n" +
        "命名规则：每个功能只认对应前缀；同类文件有多个时，按文件名排序取第一个。\n" +
        "大小建议：图片 < 6MB，音频 < 10MB，视频 < 20MB（超过会被忽略）。\n" +
        "修改文件后无需重启，下次打开网页自动生效。\n";

    private static final Map<String, String> sB64Cache = new HashMap<String, String>();
    private static final Map<String, Long> sB64Stamp = new HashMap<String, Long>();

    private FakeMediaManager() {}

    public static File getDir() {
        return new File(DIR_PATH);
    }

    // ---------------- 权限 ----------------

    public static boolean hasStorageAccess(Context ctx) {
        if (ctx == null) return false;
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                return Environment.isExternalStorageManager();
            } catch (Throwable t) {
                return false;
            }
        }
        if (Build.VERSION.SDK_INT >= 23) {
            try {
                return ContextCompat.checkSelfPermission(
                    ctx, Manifest.permission.READ_EXTERNAL_STORAGE)
                    == PackageManager.PERMISSION_GRANTED;
            } catch (Throwable t) {
                return false;
            }
        }
        return true;
    }

    public static void requestAccess(Activity a) {
        if (a == null) return;
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                Intent i = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION);
                i.setData(Uri.parse("package:" + a.getPackageName()));
                a.startActivity(i);
                return;
            } catch (Throwable ignored) {}
            try {
                a.startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
            } catch (Throwable ignored) {}
            return;
        }
        if (Build.VERSION.SDK_INT >= 23) {
            try {
                ActivityCompat.requestPermissions(a,
                    new String[]{
                        Manifest.permission.READ_EXTERNAL_STORAGE,
                        Manifest.permission.WRITE_EXTERNAL_STORAGE
                    }, 3101);
            } catch (Throwable ignored) {}
        }
    }

    // ---------------- 目录与说明文件 ----------------

    public static boolean ensureDir() {
        try {
            File dir = getDir();
            if (!dir.exists() && !dir.mkdirs()) return false;
            File readme = new File(dir, README_NAME);
            if (!readme.exists()) {
                FileOutputStream fos = new FileOutputStream(readme);
                fos.write(README_TEXT.getBytes("UTF-8"));
                fos.close();
            }
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    public static void openFolder(Activity a) {
        if (a == null) return;
        ensureDir();
        try {
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(Uri.parse("file://" + DIR_PATH), "resource/folder");
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (i.resolveActivity(a.getPackageManager()) != null) {
                a.startActivity(i);
                return;
            }
        } catch (Throwable ignored) {}
        try {
            Intent i2 = new Intent(Intent.ACTION_GET_CONTENT);
            i2.setType("*/*");
            i2.addCategory(Intent.CATEGORY_OPENABLE);
            i2.setDataAndType(Uri.parse("file://" + DIR_PATH), "*/*");
            a.startActivity(Intent.createChooser(i2, "打开文件目录"));
            return;
        } catch (Throwable ignored) {}
        android.widget.Toast.makeText(a,
            "请手动打开文件管理器访问：\n" + DIR_PATH,
            android.widget.Toast.LENGTH_LONG).show();
    }

    // ---------------- 素材查找 ----------------

    public static File find(String prefix) {
        File[] files = getDir().listFiles();
        if (files == null) return null;
        String p = prefix.toLowerCase(Locale.US) + ".";
        File best = null;
        String bestName = null;
        for (File f : files) {
            if (f == null || !f.isFile()) continue;
            String name = f.getName();
            String ln = name.toLowerCase(Locale.US);
            if (!ln.startsWith(p)) continue;
            if (README_NAME.equalsIgnoreCase(ln)) continue;
            if (f.length() <= 0) continue;
            if (bestName == null || ln.compareTo(bestName) < 0) {
                best = f;
                bestName = ln;
            }
        }
        return best;
    }

    public static File findCamera() {
        File f = find("camera");
        if (f == null) return null;
        return (isImage(f) || isVideo(f)) ? f : null;
    }

    public static File findMic() {
        File f = find("mic");
        if (f == null) return null;
        return (isAudio(f) || isVideo(f)) ? f : null;
    }

    public static File findUpload() {
        return find("upload");
    }

    public static String mimeOf(File f) {
        if (f == null) return "application/octet-stream";
        String name = f.getName();
        int dot = name.lastIndexOf('.');
        if (dot < 0 || dot == name.length() - 1) return "application/octet-stream";
        String ext = name.substring(dot + 1).toLowerCase(Locale.US);
        try {
            String mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext);
            if (mime != null && mime.length() > 0) return mime;
        } catch (Throwable ignored) {}
        return "application/octet-stream";
    }

    private static boolean hasExt(File f, String[] exts) {
        if (f == null) return false;
        String n = f.getName().toLowerCase(Locale.US);
        for (String e : exts) {
            if (n.endsWith(e)) return true;
        }
        return false;
    }

    public static boolean isImage(File f) { return hasExt(f, IMAGE_EXT); }
    public static boolean isVideo(File f) { return hasExt(f, VIDEO_EXT); }
    public static boolean isAudio(File f) { return hasExt(f, AUDIO_EXT); }

    // ---------------- 注入用数据 ----------------

    public static String cameraKind() {
        File f = findCamera();
        if (f == null) return "";
        return isVideo(f) ? "video" : "image";
    }

    public static String cameraMime() {
        return mimeOf(findCamera());
    }

    /** 返回纯 Base64（不含 data: 前缀），没有素材或超过大小上限时返回空串。 */
    /** 轻量签名：只 stat 文件，不读取/编码内容。用于判断防护脚本是否需要重建。 */
    public static String mediaSignature() {
        File cam = findCamera();
        File mic = findMic();
        return (cam == null ? "-" : cam.length() + ":" + cam.lastModified())
            + "|" + (mic == null ? "-" : mic.length() + ":" + mic.lastModified());
    }

    public static String cameraBase64() {
        File f = findCamera();
        if (f == null) return "";
        long cap = isVideo(f) ? MAX_VIDEO_BYTES : MAX_IMAGE_BYTES;
        return base64Of("camera", f, cap);
    }

    public static String micBase64() {
        File f = findMic();
        if (f == null) return "";
        return base64Of("mic", f, MAX_AUDIO_BYTES);
    }

    private static synchronized String base64Of(String key, File f, long cap) {
        if (f == null || !f.exists() || f.length() <= 0 || f.length() > cap) return "";
        long stamp = f.length() * 31L + f.lastModified();
        Long old = sB64Stamp.get(key);
        if (old != null && old.longValue() == stamp) {
            String cached = sB64Cache.get(key);
            if (cached != null) return cached;
        }
        byte[] data = readAll(f);
        if (data == null || data.length == 0) return "";
        String b64 = Base64.encodeToString(data, Base64.NO_WRAP);
        sB64Cache.put(key, b64);
        sB64Stamp.put(key, Long.valueOf(stamp));
        return b64;
    }

    private static byte[] readAll(File f) {
        FileInputStream in = null;
        try {
            long len = f.length();
            if (len <= 0 || len > Integer.MAX_VALUE) return null;
            in = new FileInputStream(f);
            byte[] buf = new byte[(int) len];
            int off = 0;
            while (off < buf.length) {
                int n = in.read(buf, off, buf.length - off);
                if (n <= 0) break;
                off += n;
            }
            return buf;
        } catch (Throwable t) {
            return null;
        } finally {
            if (in != null) try { in.close(); } catch (Throwable ignored) {}
        }
    }

    // ---------------- 文件上传伪装 ----------------

    /** 把 upload.* 复制到应用缓存并返回 content:// URI，找不到返回 null。 */
    public static Uri prepareUploadUri(Context ctx) {
        if (ctx == null) return null;
        File src = findUpload();
        if (src == null) return null;
        try {
            File dir = new File(ctx.getCacheDir(), "fake");
            if (!dir.exists() && !dir.mkdirs()) return null;
            File dst = new File(dir, safeName(src.getName()));
            copyIfNeeded(src, dst);
            return FileProvider.getUriForFile(ctx,
                ctx.getPackageName() + ".fileprovider", dst);
        } catch (Throwable t) {
            return null;
        }
    }

    public static String uploadName() {
        File f = findUpload();
        return f == null ? "" : f.getName();
    }

    private static void copyIfNeeded(File src, File dst) throws Exception {
        if (dst.exists()
                && dst.length() == src.length()
                && dst.lastModified() >= src.lastModified()) {
            return;
        }
        FileInputStream in = new FileInputStream(src);
        FileOutputStream out = new FileOutputStream(dst);
        try {
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        } finally {
            try { in.close(); } catch (Throwable ignored) {}
            try { out.close(); } catch (Throwable ignored) {}
        }
        dst.setLastModified(src.lastModified());
    }

    private static String safeName(String name) {
        if (name == null || name.length() == 0) return "upload.bin";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')
                    || (c >= '0' && c <= '9') || c == '.' || c == '_' || c == '-') {
                sb.append(c);
            } else {
                sb.append('_');
            }
        }
        return sb.toString();
    }

    // ---------------- 设置页展示 ----------------

    public static String describeMedia(Context ctx) {
        StringBuilder sb = new StringBuilder();
        File cam = findCamera();
        File mic = findMic();
        File up = findUpload();
        if (cam != null) sb.append("摄像头 ").append(cam.getName());
        if (mic != null) {
            if (sb.length() > 0) sb.append(" · ");
            sb.append("麦克风 ").append(mic.getName());
        }
        if (up != null) {
            if (sb.length() > 0) sb.append(" · ");
            sb.append("上传 ").append(up.getName());
        }
        if (sb.length() == 0) return "未找到素材，点此查看命名规则";
        return sb.toString();
    }
}
