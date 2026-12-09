package com.secbrowser.app;

import android.app.Activity;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.core.content.FileProvider;

import java.io.File;
import java.util.List;

public class DownloadActivity extends Activity implements DownloadManager.Listener {

    private static final int REQ_PICK_APK = 1001;

    private ListView mList;
    private TextView mEmpty;
    private DownloadAdapter mAdapter;
    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private Runnable mRefreshRunnable;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_downloads);
        UiInsets.applyTop(this);

        DownloadManager.get().init(getApplicationContext());
        DownloadManager.get().addListener(this);

        mList = (ListView) findViewById(R.id.list);
        mEmpty = (TextView) findViewById(R.id.empty);

        mAdapter = new DownloadAdapter();
        mList.setAdapter(mAdapter);
        refresh();

        findViewById(R.id.btn_import).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                pickLocalApk();
            }
        });

        findViewById(R.id.btn_clear).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                DownloadManager.get().clearFinished();
            }
        });

        mRefreshRunnable = new Runnable() {
            @Override public void run() {
                mAdapter.notifyDataSetChanged();
                mHandler.postDelayed(this, 500);
            }
        };
        mHandler.postDelayed(mRefreshRunnable, 500);
    }

    @Override
    protected void onDestroy() {
        DownloadManager.get().removeListener(this);
        mHandler.removeCallbacks(mRefreshRunnable);
        super.onDestroy();
    }

    @Override
    protected void onResume() {
        super.onResume();
        ScreenshotGuard.apply(this);
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        ImmersiveUtil.apply(this);
        ScreenshotGuard.apply(this);
    }

    @Override
    public void onDownloadChanged() {
        refresh();
    }

    private void refresh() {
        mAdapter.notifyDataSetChanged();
        if (mAdapter.getCount() == 0) {
            mEmpty.setVisibility(View.VISIBLE);
            mList.setVisibility(View.GONE);
        } else {
            mEmpty.setVisibility(View.GONE);
            mList.setVisibility(View.VISIBLE);
        }
    }

    private int dp(int v) {
        return (int) TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    private String riskLabel(int risk) {
        if (risk == ApkScanResult.RISK_HIGH) return "高危";
        if (risk == ApkScanResult.RISK_SUSPICIOUS) return "可疑";
        return "安全";
    }

    private String shortPerm(String p) {
        if (p == null) return "";
        p = p.trim();
        if (p.length() == 0) return "";
        int i = p.lastIndexOf('.');
        if (i < 0 || i >= p.length() - 1) return p;
        return p.substring(i + 1);
    }

    private void showDetailDialog(DownloadItem d) {
        Intent i = new Intent(this, ScanDetailActivity.class);
        i.putExtra(ScanDetailActivity.EXTRA_ITEM_ID, d.id);
        startActivity(i);
    }

    // ---------------- 本地导入 APK ----------------

    private void pickLocalApk() {
        Intent i = new Intent(Intent.ACTION_GET_CONTENT);
        i.setType("*/*");
        i.addCategory(Intent.CATEGORY_OPENABLE);
        try {
            startActivityForResult(
                Intent.createChooser(i, "选择 APK 文件"), REQ_PICK_APK);
        } catch (Throwable t) {
            Toast.makeText(this, "无法打开文件选择器: " + t.getMessage(),
                Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_PICK_APK) return;
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        importLocalApk(data.getData());
    }

    private String queryFileName(Uri uri) {
        try {
            android.database.Cursor c = getContentResolver().query(
                uri, null, null, null, null);
            if (c != null) {
                int idx = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME);
                if (c.moveToFirst() && idx >= 0) {
                    String n = c.getString(idx);
                    c.close();
                    if (n != null && n.length() > 0) return n;
                }
                c.close();
            }
        } catch (Throwable ignored) {}
        String fallback = uri.getLastPathSegment();
        if (fallback == null) fallback = "unknown.apk";
        return fallback;
    }

    private void importLocalApk(final Uri uri) {
        final String name = queryFileName(uri);

        final android.app.ProgressDialog pd =
            new android.app.ProgressDialog(this);
        pd.setMessage("正在复制并检测…");
        pd.setCancelable(false);
        pd.show();

        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    File dir = new File(getFilesDir(), "apk_sandbox");
                    if (!dir.exists()) dir.mkdirs();
                    final File out = new File(dir,
                        System.currentTimeMillis() + "_" + name);

                    java.io.InputStream in =
                        getContentResolver().openInputStream(uri);
                    if (in == null) throw new Exception("无法读取文件");
                    java.io.FileOutputStream fos =
                        new java.io.FileOutputStream(out);
                    byte[] buf = new byte[16384];
                    int n;
                    while ((n = in.read(buf)) > 0) fos.write(buf, 0, n);
                    fos.close();
                    in.close();

                    final ApkScanResult res = ApkScanner.scan(
                        getApplicationContext(), out);

                    mHandler.post(new Runnable() {
                        @Override public void run() {
                            try { pd.dismiss(); } catch (Throwable ignored) {}

                            final DownloadItem item = new DownloadItem();
                            item.id = java.util.UUID.randomUUID().toString();
                            item.url = "(本地导入)";
                            item.fileName = name;
                            item.filePath = out.getAbsolutePath();
                            item.totalBytes = out.length();
                            item.downloadedBytes = out.length();
                            item.createdAt = System.currentTimeMillis();
                            item.status = DownloadItem.STATUS_DONE;
                            item.scanRisk = res.riskLevel;
                            item.scanScore = res.score;
                            item.scanPackageName = res.packageName;
                            item.scanAppLabel = res.appLabel;
                            item.scanFileSize = res.fileSize;
                            item.scanFindings = new java.util.ArrayList<String>(res.findings);
                            item.allPermissions = new java.util.ArrayList<String>(res.allPermissions);
                            item.dangerousPermissions = new java.util.ArrayList<String>(res.dangerousPermissions);
                            item.hitKeywords = new java.util.ArrayList<String>(res.hitKeywords);
                            item.dexFindings = new java.util.ArrayList<String>(res.dexFindings);
                            item.shellFindings = new java.util.ArrayList<String>(res.shellFindings);
                            item.assetFindings = new java.util.ArrayList<String>(res.assetFindings);
                            item.permFindings = new java.util.ArrayList<String>(res.permFindings);
                            item.textFindings = new java.util.ArrayList<String>(res.textFindings);
                            item.componentFindings = new java.util.ArrayList<String>(res.componentFindings);

                            DownloadManager.get().injectItem(item);

                            if (res.riskLevel == ApkScanResult.RISK_HIGH) {
                                new AlertDialog.Builder(DownloadActivity.this)
                                    .setTitle("安全风险提示")
                                    .setMessage("该 APK 存在安全风险问题\n可能存在锁机问题！\n\n是否查看详情？")
                                    .setPositiveButton("查看详情",
                                        new DialogInterface.OnClickListener() {
                                            @Override public void onClick(DialogInterface dlg, int w) {
                                                dlg.dismiss();
                                                showDetailDialog(item);
                                            }
                                        })
                                    .setNegativeButton("稍后", null)
                                    .show();
                            } else {
                                Toast.makeText(DownloadActivity.this,
                                    "检测完成: " + riskLabel(res.riskLevel)
                                    + " (评分 " + res.score + ")",
                                    Toast.LENGTH_LONG).show();
                            }
                        }
                    });
                } catch (final Throwable t) {
                    mHandler.post(new Runnable() {
                        @Override public void run() {
                            try { pd.dismiss(); } catch (Throwable ignored) {}
                            Toast.makeText(DownloadActivity.this,
                                "导入失败: " + t.getMessage(),
                                Toast.LENGTH_LONG).show();
                        }
                    });
                }
            }
        }).start();
    }

    // ---------------- 安装 ----------------

    private void tryInstall(DownloadItem d) {
        if (Build.VERSION.SDK_INT >= 26) {
            if (!getPackageManager().canRequestPackageInstalls()) {
                new AlertDialog.Builder(this)
                    .setTitle("需要授权")
                    .setMessage("请允许本应用安装其他应用")
                    .setPositiveButton("去设置", new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface dlg, int w) {
                            dlg.dismiss();
                            try {
                                Intent i = new Intent(
                                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES);
                                i.setData(Uri.parse("package:" + getPackageName()));
                                startActivity(i);
                            } catch (Throwable t) {
                                Toast.makeText(DownloadActivity.this,
                                    "无法打开设置页", Toast.LENGTH_SHORT).show();
                            }
                        }
                    })
                    .setNegativeButton("取消", null)
                    .show();
                return;
            }
        }
        try {
            File apk = new File(d.filePath);
            Uri uri = FileProvider.getUriForFile(this,
                getPackageName() + ".fileprovider", apk);
            Intent i = new Intent(Intent.ACTION_INSTALL_PACKAGE);
            i.setData(uri);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Throwable t) {
            Toast.makeText(this, "安装启动失败: " + t.getMessage(),
                Toast.LENGTH_LONG).show();
        }
    }

    // ---------------- Adapter ----------------

    private class DownloadAdapter extends BaseAdapter {

        private List<DownloadItem> items() {
            return DownloadManager.get().getItems();
        }

        @Override public int getCount() { return items().size(); }
        @Override public Object getItem(int p) { return items().get(p); }
        @Override public long getItemId(int p) { return p; }

        @Override
        public View getView(int position, View cv, ViewGroup parent) {
            final DownloadItem d = items().get(position);

            if (cv == null) {
                cv = LayoutInflater.from(DownloadActivity.this)
                    .inflate(R.layout.item_download, parent, false);
                H h = new H();
                h.icon = (ImageView) cv.findViewById(R.id.icon);
                h.name = (TextView) cv.findViewById(R.id.name);
                h.progress = (ProgressBar) cv.findViewById(R.id.progress);
                h.status = (TextView) cv.findViewById(R.id.status);
                h.action = (Button) cv.findViewById(R.id.btn_action);
                h.delete = (Button) cv.findViewById(R.id.btn_delete);
                h.detail = (Button) cv.findViewById(R.id.btn_detail);
                cv.setTag(h);
            }

            H h = (H) cv.getTag();

            h.name.setText(d.fileName == null ? "未知文件" : d.fileName);

            if (d.status == DownloadItem.STATUS_DOWNLOADING
                    || d.status == DownloadItem.STATUS_PENDING) {
                h.icon.setImageResource(R.drawable.ic_dl_download);
            } else if (d.status == DownloadItem.STATUS_PAUSED) {
                h.icon.setImageResource(R.drawable.ic_dl_pause);
            } else if (d.status == DownloadItem.STATUS_SCANNING) {
                h.icon.setImageResource(R.drawable.ic_dl_scan);
            } else if (d.status == DownloadItem.STATUS_DONE) {
                if (d.scanRisk == ApkScanResult.RISK_HIGH) {
                    h.icon.setImageResource(R.drawable.ic_dl_alert);
                } else {
                    h.icon.setImageResource(R.drawable.ic_dl_done);
                }
            } else {
                h.icon.setImageResource(R.drawable.ic_dl_error);
            }

            boolean showProgress =
                (d.status == DownloadItem.STATUS_DOWNLOADING
                    || d.status == DownloadItem.STATUS_PENDING
                    || d.status == DownloadItem.STATUS_PAUSED
                    || d.status == DownloadItem.STATUS_SCANNING);
            if (showProgress) {
                h.progress.setVisibility(View.VISIBLE);
                if (d.status == DownloadItem.STATUS_SCANNING) {
                    h.progress.setIndeterminate(true);
                } else {
                    h.progress.setIndeterminate(false);
                    h.progress.setProgress(d.progress());
                }
            } else {
                h.progress.setVisibility(View.GONE);
            }

            h.status.setText(d.statusText());
            if (d.status == DownloadItem.STATUS_DONE) {
                if (d.scanRisk == ApkScanResult.RISK_HIGH) {
                    h.status.setTextColor(0xFFE5484D);
                    h.status.setTypeface(Typeface.DEFAULT_BOLD);
                } else if (d.scanRisk == ApkScanResult.RISK_SUSPICIOUS) {
                    h.status.setTextColor(0xFFF5A623);
                    h.status.setTypeface(Typeface.DEFAULT_BOLD);
                } else {
                    h.status.setTextColor(0xFF12A87A);
                    h.status.setTypeface(Typeface.DEFAULT_BOLD);
                }
            } else {
                h.status.setTextColor(0xFF7F8DA6);
                h.status.setTypeface(Typeface.DEFAULT);
            }

            if (d.status == DownloadItem.STATUS_DOWNLOADING
                    || d.status == DownloadItem.STATUS_PENDING
                    || d.status == DownloadItem.STATUS_SCANNING) {
                h.action.setVisibility(View.VISIBLE);
                h.action.setText("暂停");
                h.action.setTextColor(0xFF46587A);
                h.action.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        DownloadManager.get().pause(d.id);
                    }
                });
            } else if (d.status == DownloadItem.STATUS_PAUSED
                    || d.status == DownloadItem.STATUS_FAILED) {
                h.action.setVisibility(View.VISIBLE);
                h.action.setText("继续");
                h.action.setTextColor(0xFF46587A);
                h.action.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        DownloadManager.get().resume(d.id);
                    }
                });
            } else if (d.status == DownloadItem.STATUS_DONE) {
                h.action.setVisibility(View.VISIBLE);
                if (d.scanRisk == ApkScanResult.RISK_HIGH) {
                    h.action.setText("仍要安装");
                    h.action.setTextColor(0xFFE5484D);
                } else {
                    h.action.setText("安装");
                    h.action.setTextColor(0xFF2F6BFF);
                }
                h.action.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        if (d.scanRisk == ApkScanResult.RISK_HIGH) {
                            new AlertDialog.Builder(DownloadActivity.this)
                                .setTitle("安全风险提示")
                                .setMessage("该 APK 存在安全风险问题\n你是否还要继续安装呢？\n\n可能存在锁机问题！")
                                .setPositiveButton("仍要安装",
                                    new DialogInterface.OnClickListener() {
                                        @Override public void onClick(DialogInterface dlg, int w) {
                                            dlg.dismiss();
                                            tryInstall(d);
                                        }
                                    })
                                .setNegativeButton("取消", null)
                                .show();
                        } else {
                            tryInstall(d);
                        }
                    }
                });
            } else {
                h.action.setVisibility(View.GONE);
            }

            if (d.status == DownloadItem.STATUS_DONE) {
                h.detail.setVisibility(View.VISIBLE);
                h.detail.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        showDetailDialog(d);
                    }
                });
            } else {
                h.detail.setVisibility(View.GONE);
                h.detail.setOnClickListener(null);
            }

            h.delete.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    new AlertDialog.Builder(DownloadActivity.this)
                        .setTitle("删除")
                        .setMessage("确定删除 " + d.fileName + " ？")
                        .setPositiveButton("删除", new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface dlg, int w) {
                                dlg.dismiss();
                                DownloadManager.get().remove(d.id);
                            }
                        })
                        .setNegativeButton("取消", null)
                        .show();
                }
            });

            cv.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (d.status == DownloadItem.STATUS_DONE) {
                        showDetailDialog(d);
                    }
                }
            });

            return cv;
        }
    }

    private static class H {
        ImageView icon;
        TextView name;
        ProgressBar progress;
        TextView status;
        Button action;
        Button delete;
        Button detail;
    }
}