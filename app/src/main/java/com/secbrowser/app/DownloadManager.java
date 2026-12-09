package com.secbrowser.app;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.webkit.CookieManager;

import java.io.File;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class DownloadManager {

    private static DownloadManager sInstance;

    public static synchronized DownloadManager get() {
        if (sInstance == null) sInstance = new DownloadManager();
        return sInstance;
    }

    public interface Listener {
        void onDownloadChanged();
    }

    private final List<DownloadItem> mItems = new ArrayList<DownloadItem>();
    private final Map<String, Thread> mThreads = new ConcurrentHashMap<String, Thread>();
    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final List<Listener> mListeners = new ArrayList<Listener>();
    private Context mCtx;
    private boolean mLoaded = false;

    public synchronized void init(Context ctx) {
        if (mLoaded) return;
        mCtx = ctx.getApplicationContext();
        mItems.addAll(DownloadStore.load(mCtx));
        for (DownloadItem d : mItems) {
            if (d.status == DownloadItem.STATUS_DOWNLOADING
                    || d.status == DownloadItem.STATUS_SCANNING
                    || d.status == DownloadItem.STATUS_PENDING) {
                d.status = DownloadItem.STATUS_PAUSED;
            }
        }
        mLoaded = true;
    }

    public void addListener(Listener l) {
        if (!mListeners.contains(l)) mListeners.add(l);
    }

    public void removeListener(Listener l) {
        mListeners.remove(l);
    }

    public List<DownloadItem> getItems() {
        return new ArrayList<DownloadItem>(mItems);
    }

    public DownloadItem getById(String id) {
        for (DownloadItem d : mItems) if (d.id.equals(id)) return d;
        return null;
    }

    public void injectItem(DownloadItem item) {
        init(mCtx);
        mItems.add(0, item);
        persist();
        notifyChanged();
    }

    public DownloadItem start(String url, String fileName, String userAgent) {
        init(mCtx);
        DownloadItem item = new DownloadItem();
        item.id = UUID.randomUUID().toString();
        item.url = url;
        item.fileName = fileName;
        item.userAgent = userAgent;
        item.createdAt = System.currentTimeMillis();
        item.status = DownloadItem.STATUS_PENDING;

        File dir = new File(mCtx.getFilesDir(), "apk_sandbox");
        if (!dir.exists()) dir.mkdirs();
        File out = new File(dir, item.id + "_" + fileName);
        item.filePath = out.getAbsolutePath();

        mItems.add(0, item);
        persist();
        notifyChanged();
        launch(item);
        return item;
    }

    public void pause(String id) {
        DownloadItem d = getById(id);
        if (d == null) return;
        if (d.status == DownloadItem.STATUS_DOWNLOADING
                || d.status == DownloadItem.STATUS_PENDING
                || d.status == DownloadItem.STATUS_SCANNING) {
            d.pauseRequested = true;
            d.status = DownloadItem.STATUS_PAUSED;
            persist();
            notifyChanged();
        }
    }

    public void resume(String id) {
        DownloadItem d = getById(id);
        if (d == null) return;
        if (d.status == DownloadItem.STATUS_PAUSED
                || d.status == DownloadItem.STATUS_FAILED) {
            d.pauseRequested = false;
            d.cancelRequested = false;
            d.status = DownloadItem.STATUS_PENDING;
            persist();
            notifyChanged();
            launch(d);
        }
    }

    public void remove(String id) {
        DownloadItem d = getById(id);
        if (d == null) return;
        d.cancelRequested = true;
        if (d.filePath != null) {
            try { new File(d.filePath).delete(); } catch (Throwable ignored) {}
        }
        mItems.remove(d);
        persist();
        notifyChanged();
    }

    public void clearFinished() {
        List<DownloadItem> rm = new ArrayList<DownloadItem>();
        for (DownloadItem d : mItems) {
            if (d.status == DownloadItem.STATUS_DONE
                    || d.status == DownloadItem.STATUS_FAILED) {
                rm.add(d);
            }
        }
        for (DownloadItem d : rm) {
            if (d.filePath != null) {
                try { new File(d.filePath).delete(); } catch (Throwable ignored) {}
            }
            mItems.remove(d);
        }
        persist();
        notifyChanged();
    }

    private void launch(final DownloadItem item) {
        Thread old = mThreads.get(item.id);
        if (old != null && old.isAlive()) return;

        Thread t = new Thread(new Runnable() {
            @Override public void run() {
                downloadLoop(item);
                mThreads.remove(item.id);
            }
        });
        mThreads.put(item.id, t);
        t.start();
    }

    private void downloadLoop(DownloadItem item) {
        HttpURLConnection conn = null;
        InputStream in = null;
        RandomAccessFile raf = null;
        try {
            item.status = DownloadItem.STATUS_DOWNLOADING;
            item.lastBytes = item.downloadedBytes;
            item.lastSpeedTime = System.currentTimeMillis();
            item.speed = 0;
            notifyChanged();

            conn = (HttpURLConnection) new URL(item.url).openConnection();
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(30000);
            if (item.userAgent != null && item.userAgent.length() > 0) {
                conn.setRequestProperty("User-Agent", item.userAgent);
            }
            if (item.downloadedBytes > 0) {
                conn.setRequestProperty("Range",
                    "bytes=" + item.downloadedBytes + "-");
            }
            try {
                String cookies = CookieManager.getInstance().getCookie(item.url);
                if (cookies != null) conn.setRequestProperty("Cookie", cookies);
            } catch (Throwable ignored) {}
            conn.connect();

            int code = conn.getResponseCode();
            if (code != 200 && code != 206) {
                throw new Exception("HTTP " + code);
            }

            long contentLen = conn.getContentLength();
            if (code == 200) {
                item.downloadedBytes = 0;
                item.totalBytes = contentLen;
            } else if (item.totalBytes <= 0) {
                item.totalBytes = item.downloadedBytes + contentLen;
            }

            File f = new File(item.filePath);
            raf = new RandomAccessFile(f, "rw");
            raf.seek(item.downloadedBytes);

            in = conn.getInputStream();
            byte[] buf = new byte[16384];
            int n;
            long lastUi = System.currentTimeMillis();

            while ((n = in.read(buf)) > 0) {
                if (item.cancelRequested) return;
                if (item.pauseRequested) {
                    item.status = DownloadItem.STATUS_PAUSED;
                    persist();
                    notifyChanged();
                    return;
                }
                raf.write(buf, 0, n);
                item.downloadedBytes += n;

                long now = System.currentTimeMillis();
                if (now - item.lastSpeedTime >= 1000) {
                    long diff = item.downloadedBytes - item.lastBytes;
                    long dt = now - item.lastSpeedTime;
                    item.speed = dt > 0 ? diff * 1000 / dt : 0;
                    item.lastBytes = item.downloadedBytes;
                    item.lastSpeedTime = now;
                    notifyChanged();
                    lastUi = now;
                } else if (now - lastUi >= 300) {
                    lastUi = now;
                    notifyChanged();
                }
            }

            raf.close(); raf = null;
            in.close();  in = null;

            if (item.cancelRequested) return;

            item.speed = 0;
            item.status = DownloadItem.STATUS_SCANNING;
            notifyChanged();

            ApkScanResult r = ApkScanner.scan(mCtx, new File(item.filePath));
            if (item.cancelRequested) return;

            item.scanRisk = r.riskLevel;
            item.scanScore = r.score;
            item.scanPackageName = r.packageName;
            item.scanAppLabel = r.appLabel;
            item.scanFileSize = r.fileSize;
            item.scanFindings = new ArrayList<String>(r.findings);
            item.allPermissions = new ArrayList<String>(r.allPermissions);
            item.dangerousPermissions = new ArrayList<String>(r.dangerousPermissions);
            item.hitKeywords = new ArrayList<String>(r.hitKeywords);
            item.dexFindings = new ArrayList<String>(r.dexFindings);
            item.shellFindings = new ArrayList<String>(r.shellFindings);
            item.assetFindings = new ArrayList<String>(r.assetFindings);
            item.permFindings = new ArrayList<String>(r.permFindings);
            item.textFindings = new ArrayList<String>(r.textFindings);
            item.componentFindings = new ArrayList<String>(r.componentFindings);
            item.status = DownloadItem.STATUS_DONE;
            persist();
            notifyChanged();

        } catch (Throwable t) {
            if (!item.cancelRequested) {
                item.error = t.getMessage();
                item.status = DownloadItem.STATUS_FAILED;
                persist();
                notifyChanged();
            }
        } finally {
            try { if (raf != null) raf.close(); } catch (Throwable ignored) {}
            try { if (in != null) in.close(); } catch (Throwable ignored) {}
            if (conn != null) try { conn.disconnect(); } catch (Throwable ignored) {}
        }
    }

    private void persist() {
        DownloadStore.save(mCtx, mItems);
    }

    private void notifyChanged() {
        mHandler.post(new Runnable() {
            @Override public void run() {
                List<Listener> copy = new ArrayList<Listener>(mListeners);
                for (Listener l : copy) {
                    try { l.onDownloadChanged(); } catch (Throwable ignored) {}
                }
            }
        });
    }
}