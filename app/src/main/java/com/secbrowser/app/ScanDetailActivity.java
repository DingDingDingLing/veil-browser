package com.secbrowser.app;

import android.app.Activity;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

public class ScanDetailActivity extends Activity {

    public static final String EXTRA_ITEM_ID = "item_id";

    private DownloadItem mItem;
    private LinearLayout mContent;
    private TextView mTabDex, mTabPerm, mTabAsset, mTabComponent, mTabText;
    private int mCurrentTab = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_scan_detail);
        UiInsets.applyTop(this);

        DownloadManager.get().init(getApplicationContext());
        String id = getIntent().getStringExtra(EXTRA_ITEM_ID);
        if (id == null) { finish(); return; }
        mItem = DownloadManager.get().getById(id);
        if (mItem == null) { finish(); return; }

        mContent = (LinearLayout) findViewById(R.id.content_container);
        mTabDex = (TextView) findViewById(R.id.tab_dex);
        mTabPerm = (TextView) findViewById(R.id.tab_perm);
        mTabAsset = (TextView) findViewById(R.id.tab_asset);
        mTabComponent = (TextView) findViewById(R.id.tab_component);
        mTabText = (TextView) findViewById(R.id.tab_text);

        setTabListener(mTabDex, 0);
        setTabListener(mTabPerm, 1);
        setTabListener(mTabAsset, 2);
        setTabListener(mTabComponent, 3);
        setTabListener(mTabText, 4);

        selectTab(0);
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

    private void setTabListener(TextView tv, final int idx) {
        tv.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { selectTab(idx); }
        });
    }

    private void selectTab(int idx) {
        mCurrentTab = idx;
        styleTab(mTabDex, idx == 0);
        styleTab(mTabPerm, idx == 1);
        styleTab(mTabAsset, idx == 2);
        styleTab(mTabComponent, idx == 3);
        styleTab(mTabText, idx == 4);

        mContent.removeAllViews();
        mContent.setAlpha(0f);
        mContent.animate().alpha(1f).setDuration(180).start();

        // 概览卡片（所有 tab 都显示）
        addOverviewCard();

        switch (idx) {
            case 0: renderDex(); break;
            case 1: renderPerm(); break;
            case 2: renderAsset(); break;
            case 3: renderComponent(); break;
            case 4: renderText(); break;
        }
    }

    private void styleTab(TextView tv, boolean active) {
        if (active) {
            tv.setTextColor(0xFF2F6BFF);
            tv.setTypeface(Typeface.DEFAULT_BOLD);
            tv.setBackgroundResource(R.drawable.sb_tab_bg_selected);
        } else {
            tv.setTextColor(0xFF7F8DA6);
            tv.setTypeface(Typeface.DEFAULT);
            tv.setBackgroundResource(R.drawable.sb_tab_bg_normal);
        }
    }

    private int dp(int v) {
        return (int) TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    // ==================== 概览卡片 ====================

    private void addOverviewCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(getCardBg());
        card.setPadding(dp(18), dp(16), dp(18), dp(16));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, -2);
        clp.bottomMargin = dp(12);
        card.setLayoutParams(clp);

        // 风险行
        LinearLayout riskRow = new LinearLayout(this);
        riskRow.setOrientation(LinearLayout.HORIZONTAL);
        riskRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView riskLabel = new TextView(this);
        riskLabel.setText("风险等级");
        riskLabel.setTextSize(14);
        riskLabel.setTextColor(0xFF7F8DA6);
        riskRow.addView(riskLabel);

        View spacer = new View(this);
        spacer.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
        riskRow.addView(spacer);

        TextView riskValue = new TextView(this);
        String label = mItem.scanRisk == ApkScanResult.RISK_HIGH ? "高危"
                     : mItem.scanRisk == ApkScanResult.RISK_SUSPICIOUS ? "可疑"
                     : "安全";
        riskValue.setText(label);
        riskValue.setTextSize(14);
        riskValue.setTypeface(Typeface.DEFAULT_BOLD);
        riskValue.setTextColor(mItem.scanRisk == ApkScanResult.RISK_HIGH ? 0xFFD32F2F
                            : mItem.scanRisk == ApkScanResult.RISK_SUSPICIOUS ? 0xFFFF9800
                            : 0xFF388E3C);
        riskValue.setBackgroundResource(
            mItem.scanRisk == ApkScanResult.RISK_HIGH ? R.drawable.sb_bg_tag_red
          : mItem.scanRisk == ApkScanResult.RISK_SUSPICIOUS ? R.drawable.sb_bg_tag_orange
          : R.drawable.sb_bg_tag_green);
        riskValue.setPadding(dp(10), dp(3), dp(10), dp(3));
        riskRow.addView(riskValue);

        card.addView(riskRow);

        // 评分
        addInfoLine(card, "评分", String.valueOf(mItem.scanScore));

        if (mItem.scanAppLabel != null && mItem.scanAppLabel.length() > 0) {
            addInfoLine(card, "应用名", mItem.scanAppLabel);
        }
        if (mItem.scanPackageName != null && mItem.scanPackageName.length() > 0) {
            addInfoLine(card, "包名", mItem.scanPackageName);
        }
        if (mItem.fileName != null) {
            addInfoLine(card, "文件", mItem.fileName);
        }
        if (mItem.scanFileSize > 0) {
            addInfoLine(card, "大小", DownloadItem.formatSize(mItem.scanFileSize));
        }

        mContent.addView(card);
    }

    private void addInfoLine(LinearLayout parent, String label, String value) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(6), 0, 0);

        TextView l = new TextView(this);
        l.setText(label);
        l.setTextSize(13);
        l.setTextColor(0xFF8C99B0);
        l.setWidth(dp(60));
        row.addView(l);

        TextView v = new TextView(this);
        v.setText(value);
        v.setTextSize(13);
        v.setTextColor(0xFF101C33);
        v.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        v.setTextIsSelectable(true);
        row.addView(v);

        parent.addView(row);
    }

    private android.graphics.drawable.Drawable getCardBg() {
        return androidx.core.content.ContextCompat.getDrawable(this, R.drawable.glass_card);
    }

    // ==================== 内容卡片 ====================

    private LinearLayout newCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(getCardBg());
        card.setPadding(dp(18), dp(14), dp(18), dp(14));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, -2);
        clp.bottomMargin = dp(12);
        card.setLayoutParams(clp);
        mContent.addView(card);
        return card;
    }

    // ==================== 分类渲染 ====================

    private void renderDex() {
        if (mItem.dexFindings.isEmpty() && mItem.shellFindings.isEmpty()) {
            addEmptyCard("没有发现 DEX 层危险");
            return;
        }
        if (!mItem.shellFindings.isEmpty()) {
            LinearLayout card = newCard();
            addCardTitle(card, "加固壳");
            for (String s : mItem.shellFindings) {
                addItemLine(card, s, 0xFFD32F2F, R.drawable.sb_bg_tag_red);
            }
        }
        if (!mItem.dexFindings.isEmpty()) {
            LinearLayout card = newCard();
            addCardTitle(card, "危险 API / 危险类");
            for (String s : mItem.dexFindings) {
                if (s.startsWith("      · ")) {
                    addSubLine(card, s.substring(8));
                } else if (s.startsWith("危险类")) {
                    addItemLine(card, s, 0xFFFF9800, R.drawable.sb_bg_tag_orange);
                } else if (s.startsWith("【")) {
                    addItemLine(card, s, 0xFFD32F2F, R.drawable.sb_bg_tag_red);
                } else {
                    addItemLine(card, s, 0xFF46587A, 0);
                }
            }
        }
    }

    private void renderPerm() {
        if (mItem.permFindings.isEmpty() && mItem.allPermissions.isEmpty()) {
            addEmptyCard("没有权限信息");
            return;
        }
        if (!mItem.permFindings.isEmpty()) {
            LinearLayout card = newCard();
            addCardTitle(card, "权限评分项");
            for (String s : mItem.permFindings) {
                addItemLine(card, s, 0xFFD32F2F, R.drawable.sb_bg_tag_red);
            }
        }
        if (!mItem.allPermissions.isEmpty()) {
            LinearLayout card = newCard();
            addCardTitle(card, "全部权限 " + mItem.allPermissions.size() + " 项");
            for (String p : mItem.allPermissions) {
                boolean danger = mItem.dangerousPermissions.contains(p);
                addItemLine(card,
                    shortPerm(p),
                    danger ? 0xFFD32F2F : 0xFF666666,
                    danger ? R.drawable.sb_bg_tag_red : 0);
            }
        }
    }

    private void renderAsset() {
        if (mItem.assetFindings.isEmpty()) {
            addEmptyCard("没有发现可疑资源");
            return;
        }
        LinearLayout card = newCard();
        addCardTitle(card, "可疑资源文件");
        for (String s : mItem.assetFindings) {
            addItemLine(card, s, 0xFFD32F2F, R.drawable.sb_bg_tag_red);
        }
    }

    private void renderComponent() {
        if (mItem.componentFindings.isEmpty()) {
            addEmptyCard("没有发现可疑组件");
            return;
        }
        LinearLayout card = newCard();
        addCardTitle(card, "可疑组件");
        for (String s : mItem.componentFindings) {
            addItemLine(card, s, 0xFFFF9800, R.drawable.sb_bg_tag_orange);
        }
    }

    private void renderText() {
        if (mItem.textFindings.isEmpty() && mItem.hitKeywords.isEmpty()) {
            addEmptyCard("没有命中敏感文案");
            return;
        }
        if (!mItem.hitKeywords.isEmpty()) {
            LinearLayout card = newCard();
            addCardTitle(card, "命中关键词");
            for (String s : mItem.hitKeywords) {
                addItemLine(card, s, 0xFFD32F2F, R.drawable.sb_bg_tag_red);
            }
        }
        if (!mItem.textFindings.isEmpty()) {
            LinearLayout card = newCard();
            addCardTitle(card, "命中详情");
            for (String s : mItem.textFindings) {
                addItemLine(card, s, 0xFFD32F2F, 0);
            }
        }
    }

    // ==================== 渲染工具 ====================

    private void addCardTitle(LinearLayout card, String title) {
        TextView tv = new TextView(this);
        tv.setText(title);
        tv.setTextSize(14);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextColor(0xFF101C33);
        tv.setPadding(0, 0, 0, dp(8));
        card.addView(tv);
    }

    private void addItemLine(LinearLayout card, String text, int color, int tagBgRes) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(4), 0, dp(4));

        if (tagBgRes != 0) {
            View dot = new View(this);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(dp(6), dp(6));
            dlp.topMargin = dp(7);
            dlp.rightMargin = dp(8);
            dot.setLayoutParams(dlp);
            GradientDrawable gd = new GradientDrawable();
            gd.setShape(GradientDrawable.OVAL);
            gd.setColor(color);
            dot.setBackground(gd);
            row.addView(dot);
        }

        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(13);
        tv.setTextColor(color);
        tv.setTextIsSelectable(true);
        tv.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        row.addView(tv);

        card.addView(row);
    }

    private void addSubLine(LinearLayout card, String text) {
        TextView tv = new TextView(this);
        tv.setText("· " + text);
        tv.setTextSize(12);
        tv.setTextColor(0xFF7F8DA6);
        tv.setPadding(dp(14), dp(2), 0, dp(2));
        tv.setTextIsSelectable(true);
        card.addView(tv);
    }

    private void addEmptyCard(String text) {
        LinearLayout card = newCard();
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(14);
        tv.setTextColor(0xFF7F8DA6);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(0, dp(40), 0, dp(40));
        card.addView(tv);
    }

    private String shortPerm(String p) {
        if (p == null) return "";
        p = p.trim();
        if (p.length() == 0) return "";
        int i = p.lastIndexOf('.');
        if (i < 0 || i >= p.length() - 1) return p;
        return p.substring(i + 1);
    }
}