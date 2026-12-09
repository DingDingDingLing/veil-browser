package com.secbrowser.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.method.ScrollingMovementMethod;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

public class LogActivity extends Activity {

    private static final int FILTER_ALL   = 0;
    private static final int FILTER_ALLOW = 1;
    private static final int FILTER_BLOCK = 2;

    private List<BlockLog> mAll = new ArrayList<BlockLog>();
    private List<BlockLog> mShown = new ArrayList<BlockLog>();
    private LogAdapter mAdapter;
    private ListView mList;
    private TextView mEmpty;
    private View mFilterBar;
    private TextView mBtnFilter;
    private TextView mFilterAll;
    private TextView mFilterAllow;
    private TextView mFilterBlock;
    private int mFilter = FILTER_ALL;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_log);
        UiInsets.applyTop(this);

        mList = (ListView) findViewById(R.id.list);
        mEmpty = (TextView) findViewById(R.id.empty);
        mFilterBar = findViewById(R.id.filter_bar);
        mBtnFilter = (TextView) findViewById(R.id.btn_filter);
        mFilterAll = (TextView) findViewById(R.id.filter_all);
        mFilterAllow = (TextView) findViewById(R.id.filter_allow);
        mFilterBlock = (TextView) findViewById(R.id.filter_block);

        mAdapter = new LogAdapter();
        mList.setAdapter(mAdapter);

        mBtnFilter.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { toggleFilterBar(); }
        });

        mFilterAll.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { setFilter(FILTER_ALL); }
        });
        mFilterAllow.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { setFilter(FILTER_ALLOW); }
        });
        mFilterBlock.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { setFilter(FILTER_BLOCK); }
        });

        findViewById(R.id.btn_clear).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                confirm("清空记录", "确定清空所有浏览记录？",
                    new Runnable() {
                        @Override public void run() {
                            BlockLog.clear(LogActivity.this);
                            mAll.clear();
                            applyFilter();
                        }
                    });
            }
        });

        findViewById(R.id.btn_whitelist).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(LogActivity.this, WhitelistActivity.class));
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        ScreenshotGuard.apply(this);
        reload();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        ImmersiveUtil.apply(this);
        ScreenshotGuard.apply(this);
    }

    private void reload() {
        mAll = BlockLog.load(this);
        applyFilter();
    }

    private void applyFilter() {
        mShown.clear();
        for (int i = 0; i < mAll.size(); i++) {
            BlockLog l = mAll.get(i);
            if (mFilter == FILTER_ALLOW && !l.isAllow()) continue;
            if (mFilter == FILTER_BLOCK && l.isAllow()) continue;
            mShown.add(l);
        }
        mAdapter.notifyDataSetChanged();
        if (mShown.isEmpty()) {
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

    private void toggleFilterBar() {
        if (mFilterBar.getVisibility() == View.GONE) {
            mFilterBar.setVisibility(View.VISIBLE);
            mFilterBar.setAlpha(0f);
            mFilterBar.setTranslationY(-dp(16));
            mFilterBar.animate()
                .alpha(1f).translationY(0)
                .setDuration(220)
                .setInterpolator(new android.view.animation.DecelerateInterpolator())
                .start();
            mBtnFilter.setText("筛选 ▲");
        } else {
            mFilterBar.animate()
                .alpha(0f).translationY(-dp(16))
                .setDuration(180)
                .setInterpolator(new android.view.animation.DecelerateInterpolator())
                .withEndAction(new Runnable() {
                    @Override public void run() {
                        mFilterBar.setVisibility(View.GONE);
                    }
                }).start();
            mBtnFilter.setText("筛选 ▼");
        }
    }

    private void setFilter(int f) {
        mFilter = f;
        styleFilter(mFilterAll,    f == FILTER_ALL);
        styleFilter(mFilterAllow,  f == FILTER_ALLOW);
        styleFilter(mFilterBlock,  f == FILTER_BLOCK);
        applyFilter();
    }

    private void styleFilter(TextView tv, boolean active) {
        if (active) {
            tv.setTextColor(0xFFFFFFFF);
            tv.setBackgroundResource(R.drawable.sb_bg_tag_blue);
        } else {
            tv.setTextColor(0xFF46587A);
            tv.setBackgroundResource(R.drawable.sb_bg_tag_grey);
        }
    }

    private void confirm(String title, String msg, final Runnable onOk) {
        new AlertDialog.Builder(this)
            .setTitle(title)
            .setMessage(msg)
            .setPositiveButton("确定", new android.content.DialogInterface.OnClickListener() {
                @Override public void onClick(android.content.DialogInterface d, int w) {
                    d.dismiss();
                    onOk.run();
                }
            })
            .setNegativeButton("取消", null)
            .show();
    }

    private void showLogDetail(final BlockLog log) {
        StringBuilder sb = new StringBuilder();
        sb.append("类型：").append(log.formatType()).append("\n");
        sb.append("时间：").append(log.formatTime()).append("\n");
        sb.append("状态：").append(log.isAllow() ? "放行" : "拦截").append("\n");
        sb.append("\n【站点】\n").append(log.url == null ? "(无)" : log.url).append("\n");
        if (log.detail != null && log.detail.length() > 0) {
            sb.append("\n【详情】\n").append(log.detail);
        }

        TextView tv = new TextView(this);
        tv.setText(sb.toString());
        tv.setTextSize(13);
        tv.setTextColor(0xFF222222);
        tv.setPadding(dp(20), dp(12), dp(20), dp(12));
        tv.setTextIsSelectable(true);
        tv.setMovementMethod(new ScrollingMovementMethod());

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFFFFFFFF);
        root.setPadding(dp(8), dp(8), dp(8), dp(8));
        root.addView(tv, new LinearLayout.LayoutParams(-1, dp(360)));

        new AlertDialog.Builder(this)
            .setTitle("记录详情")
            .setView(root)
            .setPositiveButton("知道了", null)
            .show();
    }

    private class LogAdapter extends BaseAdapter {

        @Override public int getCount() { return mShown.size(); }
        @Override public Object getItem(int p) { return mShown.get(p); }
        @Override public long getItemId(int p) { return p; }

        @Override
        public View getView(int position, View cv, ViewGroup parent) {
            ViewHolder h;
            if (cv == null) {
                cv = LayoutInflater.from(LogActivity.this)
                    .inflate(R.layout.item_log, parent, false);
                h = new ViewHolder();
                h.type = (TextView) cv.findViewById(R.id.type);
                h.time = (TextView) cv.findViewById(R.id.time);
                h.url = (TextView) cv.findViewById(R.id.url);
                h.detail = (TextView) cv.findViewById(R.id.detail);
                cv.setTag(h);
            } else {
                h = (ViewHolder) cv.getTag();
            }

            final BlockLog log = mShown.get(position);
            h.type.setText(log.formatType());
            if (log.isAllow()) {
                h.type.setBackgroundResource(R.drawable.sb_bg_tag_green);
            } else {
                h.type.setBackgroundResource(R.drawable.sb_bg_tag_red);
            }
            h.time.setText(log.formatTime());
            h.url.setText(log.url == null || log.url.length() == 0 ? "(未知)" : log.url);
            h.detail.setText(log.detail == null ? "" : log.detail);

            cv.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showLogDetail(log);
                }
            });

            return cv;
        }
    }

    private static class ViewHolder {
        TextView type;
        TextView time;
        TextView url;
        TextView detail;
    }
}