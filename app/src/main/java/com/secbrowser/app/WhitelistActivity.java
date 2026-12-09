package com.secbrowser.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.os.Bundle;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public class WhitelistActivity extends Activity {

    private List<String> mHosts = new ArrayList<String>();
    private BaseAdapter mAdapter;
    private ListView mList;
    private TextView mEmpty;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_whitelist);
        UiInsets.applyTop(this);

        mList = (ListView) findViewById(R.id.list);
        mEmpty = (TextView) findViewById(R.id.empty);

        mAdapter = new WhitelistAdapter();
        mList.setAdapter(mAdapter);

        findViewById(R.id.btn_add).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showAddDialog(); }
        });

        reload();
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
        Set<String> set = Prefs.getWhitelistSet(this);
        mHosts.clear();
        mHosts.addAll(set);
        mAdapter.notifyDataSetChanged();
        if (mHosts.isEmpty()) {
            mEmpty.setVisibility(View.VISIBLE);
            mList.setVisibility(View.GONE);
        } else {
            mEmpty.setVisibility(View.GONE);
            mList.setVisibility(View.VISIBLE);
        }
    }

    private void showAddDialog() {
        final EditText et = new EditText(this);
        et.setInputType(InputType.TYPE_TEXT_VARIATION_URI);
        et.setHint("example.com 或 *.example.com");
        et.setSingleLine(true);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(10), dp(20), dp(10));
        box.addView(et, new LinearLayout.LayoutParams(-1, -2));

        new AlertDialog.Builder(this)
            .setTitle("添加白名单")
            .setView(box)
            .setPositiveButton("添加", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) {
                    String host = et.getText().toString().trim().toLowerCase();
                    if (host.length() == 0) {
                        Toast.makeText(WhitelistActivity.this,
                            "请输入域名", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (host.startsWith("http://"))  host = host.substring(7);
                    if (host.startsWith("https://")) host = host.substring(8);
                    int slash = host.indexOf('/');
                    if (slash > 0) host = host.substring(0, slash);
                    Prefs.addWhitelist(WhitelistActivity.this, host);
                    reload();
                }
            })
            .setNegativeButton("取消", null)
            .show();
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private class WhitelistAdapter extends BaseAdapter {

        @Override public int getCount() { return mHosts.size(); }
        @Override public Object getItem(int p) { return mHosts.get(p); }
        @Override public long getItemId(int p) { return p; }

        @Override
        public View getView(int position, View cv, ViewGroup parent) {
            if (cv == null) {
                cv = LayoutInflater.from(WhitelistActivity.this)
                    .inflate(R.layout.item_whitelist, parent, false);
            }
            final String host = mHosts.get(position);
            TextView hostTv = (TextView) cv.findViewById(R.id.host);
            TextView delBtn = (TextView) cv.findViewById(R.id.btn_del);
            hostTv.setText(host);
            delBtn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Prefs.removeWhitelist(WhitelistActivity.this, host);
                    reload();
                }
            });
            return cv;
        }
    }
}