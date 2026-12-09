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

public class DexRuleActivity extends Activity {

    private List<String> mRules = new ArrayList<String>();
    private BaseAdapter mAdapter;
    private ListView mList;
    private TextView mEmpty;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_dex_rule);
        UiInsets.applyTop(this);

        mList = (ListView) findViewById(R.id.list);
        mEmpty = (TextView) findViewById(R.id.empty);

        mAdapter = new RuleAdapter();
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
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        ImmersiveUtil.apply(this);
        ScreenshotGuard.apply(this);
    }

    private void reload() {
        mRules = Prefs.getDexCustomApis(this);
        mAdapter.notifyDataSetChanged();
        if (mRules.isEmpty()) {
            mEmpty.setVisibility(View.VISIBLE);
            mList.setVisibility(View.GONE);
        } else {
            mEmpty.setVisibility(View.GONE);
            mList.setVisibility(View.VISIBLE);
        }
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void showAddDialog() {
        final EditText et = new EditText(this);
        et.setHint("L类名;->方法名");
        et.setSingleLine(true);
        et.setInputType(InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(8), dp(20), dp(8));
        box.addView(et, new LinearLayout.LayoutParams(-1, -2));

        new AlertDialog.Builder(this)
            .setTitle("添加 DEX 规则")
            .setMessage("格式：L类名;->方法名\n例如：Ljava/lang/Runtime;->exec")
            .setView(box)
            .setPositiveButton("添加", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) {
                    String s = et.getText().toString().trim();
                    if (s.length() == 0) {
                        Toast.makeText(DexRuleActivity.this,
                            "规则不能为空", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (!s.startsWith("L") || !s.contains("->")) {
                        Toast.makeText(DexRuleActivity.this,
                            "格式错误，应形如 Ljava/lang/Runtime;->exec",
                            Toast.LENGTH_LONG).show();
                        return;
                    }
                    List<String> list = Prefs.getDexCustomApis(DexRuleActivity.this);
                    if (list.contains(s)) {
                        Toast.makeText(DexRuleActivity.this,
                            "规则已存在", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    list.add(s);
                    Prefs.setDexCustomApis(DexRuleActivity.this, list);
                    reload();
                }
            })
            .setNegativeButton("取消", null)
            .show();
    }

    private class RuleAdapter extends BaseAdapter {

        @Override public int getCount() { return mRules.size(); }
        @Override public Object getItem(int p) { return mRules.get(p); }
        @Override public long getItemId(int p) { return p; }

        @Override
        public View getView(int position, View cv, ViewGroup parent) {
            if (cv == null) {
                cv = LayoutInflater.from(DexRuleActivity.this)
                    .inflate(R.layout.item_dex_rule, parent, false);
            }
            final String rule = mRules.get(position);
            TextView pattern = (TextView) cv.findViewById(R.id.pattern);
            TextView del = (TextView) cv.findViewById(R.id.btn_del);

            pattern.setText(rule);

            del.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    new AlertDialog.Builder(DexRuleActivity.this)
                        .setTitle("删除规则")
                        .setMessage("确定删除？\n\n" + rule)
                        .setPositiveButton("删除", new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int w) {
                                List<String> list = Prefs.getDexCustomApis(DexRuleActivity.this);
                                list.remove(rule);
                                Prefs.setDexCustomApis(DexRuleActivity.this, list);
                                reload();
                            }
                        })
                        .setNegativeButton("取消", null)
                        .show();
                }
            });

            return cv;
        }
    }
}