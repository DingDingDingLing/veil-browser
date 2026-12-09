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
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.core.content.FileProvider;

import java.io.File;

public class ApkScanActivity extends Activity {

    public static final String EXTRA_PATH = "path";

    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private LinearLayout mContainer;
    private ApkScanResult mResult;
    private String mFilePath;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_apk_scan);
        UiInsets.applyTop(this);

        mContainer = (LinearLayout) findViewById(R.id.apk_scan_container);
        mFilePath = getIntent().getStringExtra(EXTRA_PATH);

        if (mFilePath == null || !new File(mFilePath).exists()) {
            Toast.makeText(this, "文件不存在", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        showScanning();

        new Thread(new Runnable() {
                @Override
                public void run() {
                    final ApkScanResult result = ApkScanner.scan(
                        ApkScanActivity.this, new File(mFilePath));
                    mHandler.post(new Runnable() {
                            @Override
                            public void run() {
                                mResult = result;
                                renderResult();
                            }
                        });
                }
            }).start();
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

    private int dp(int v) {
        return (int) TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    private void showScanning() {
        mContainer.removeAllViews();

        TextView t = new TextView(this);
        t.setText("正在扫描安装包…");
        t.setTextSize(16);
        t.setTextColor(0xFF333333);
        t.setPadding(dp(20), dp(60), dp(20), dp(20));
        t.setGravity(Gravity.CENTER);
        mContainer.addView(t);

        TextView file = new TextView(this);
        file.setText(new File(mFilePath).getName());
        file.setTextSize(12);
        file.setTextColor(0xFF888888);
        file.setPadding(dp(20), 0, dp(20), dp(20));
        file.setGravity(Gravity.CENTER);
        mContainer.addView(file);
    }

    private void renderResult() {
        mContainer.removeAllViews();

        addInfoBlock("文件", new File(mFilePath).getName());
        addInfoBlock("大小", mResult.formatSize());
        if (mResult.appLabel != null && mResult.appLabel.length() > 0)
            addInfoBlock("应用名", mResult.appLabel);
        if (mResult.packageName != null && mResult.packageName.length() > 0)
            addInfoBlock("包名", mResult.packageName);

        TextView risk = new TextView(this);
        risk.setText("风险等级：" + mResult.riskLabel() + "  (评分 " + mResult.score + ")");
        risk.setTextSize(18);
        risk.setTextColor(0xFFFFFFFF);
        risk.setTypeface(Typeface.DEFAULT_BOLD);
        risk.setBackgroundColor(mResult.riskColor());
        risk.setPadding(dp(20), dp(16), dp(20), dp(16));
        risk.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
        rlp.topMargin = dp(16);
        risk.setLayoutParams(rlp);
        mContainer.addView(risk);

        if (mResult.riskLevel == ApkScanResult.RISK_HIGH) {
            TextView warn = new TextView(this);
            warn.setText("该 APK 存在安全风险问题\n可能存在锁机问题！");
            warn.setTextSize(15);
            warn.setTextColor(0xFFD32F2F);
            warn.setPadding(dp(20), dp(12), dp(20), dp(12));
            warn.setGravity(Gravity.CENTER);
            mContainer.addView(warn);
        }

        if (!mResult.findings.isEmpty()) {
            addSectionTitle("命中特征 (" + mResult.findings.size() + ")");
            for (String f : mResult.findings) {
                addListItem("• " + f, 0xFFD32F2F);
            }
        }

        if (!mResult.allPermissions.isEmpty()) {
            addSectionTitle("申请权限 (" + mResult.allPermissions.size() + ")");
            for (String p : mResult.allPermissions) {
                boolean danger = mResult.dangerousPermissions.contains(p);
                addListItem((danger ? "⚠ " : "• ") + p,
                            danger ? 0xFFD32F2F : 0xFF666666);
            }
        }

        addBottomButtons();
    }

    private void addInfoBlock(String label, String value) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(dp(20), dp(6), dp(20), dp(6));

        TextView l = new TextView(this);
        l.setText(label + "：");
        l.setTextSize(13);
        l.setTextColor(0xFF888888);
        l.setWidth(dp(70));
        row.addView(l);

        TextView v = new TextView(this);
        v.setText(value);
        v.setTextSize(13);
        v.setTextColor(0xFF333333);
        v.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        row.addView(v);

        mContainer.addView(row);
    }

    private void addSectionTitle(String title) {
        TextView t = new TextView(this);
        t.setText(title);
        t.setTextSize(14);
        t.setTextColor(0xFF222222);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(dp(20), dp(20), dp(20), dp(8));
        mContainer.addView(t);
    }

    private void addListItem(String text, int color) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(13);
        t.setTextColor(color);
        t.setPadding(dp(28), dp(4), dp(20), dp(4));
        mContainer.addView(t);
    }

    private void addBottomButtons() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setPadding(dp(12), dp(24), dp(12), dp(24));

        Button cancel = new Button(this);
        cancel.setText("取消");
        cancel.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        cancel.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) { finish(); }
            });
        bar.addView(cancel);

        Button install = new Button(this);
        if (mResult.riskLevel == ApkScanResult.RISK_HIGH) {
            install.setText("仍要安装");
            install.setTextColor(0xFFD32F2F);
        } else {
            install.setText("安装");
        }
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(0, -2, 1f);
        ilp.leftMargin = dp(8);
        install.setLayoutParams(ilp);
        install.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) { tryInstall(); }
            });
        bar.addView(install);

        mContainer.addView(bar);
    }

    private void tryInstall() {
        if (Build.VERSION.SDK_INT >= 26) {
            if (!getPackageManager().canRequestPackageInstalls()) {
                new AlertDialog.Builder(this)
                    .setTitle("需要授权")
                    .setMessage("请允许本应用安装其他应用")
                    .setPositiveButton("去设置", new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface d, int w) {
                            d.dismiss();
                            try {
                                Intent i = new Intent(
                                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES);
                                i.setData(Uri.parse("package:" + getPackageName()));
                                startActivity(i);
                            } catch (Throwable t) {
                                Toast.makeText(ApkScanActivity.this,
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
            File apk = new File(mFilePath);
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
}
