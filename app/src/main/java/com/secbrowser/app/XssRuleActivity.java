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

import androidx.appcompat.widget.SwitchCompat;

import java.util.ArrayList;
import java.util.List;

public class XssRuleActivity extends Activity {

    private List<XssRule> mRules = new ArrayList<XssRule>();
    private BaseAdapter mAdapter;
    private ListView mList;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_xss_rule);
        UiInsets.applyTop(this);

        mList = (ListView) findViewById(R.id.list);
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
        mRules = XssRuleManager.getAll(this);
        mAdapter.notifyDataSetChanged();
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void showAddDialog() {
        final EditText nameEt = new EditText(this);
        nameEt.setHint("规则名称，例如：脚本注入");
        nameEt.setSingleLine(true);

        final EditText patEt = new EditText(this);
        patEt.setHint("正则表达式，例如：<script[\\s>]");
        patEt.setSingleLine(true);
        patEt.setInputType(InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(8), dp(20), dp(8));
        box.addView(nameEt, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(-1, -2);
        plp.topMargin = dp(12);
        box.addView(patEt, plp);

        new AlertDialog.Builder(this)
            .setTitle("添加 XSS 规则")
            .setView(box)
            .setPositiveButton("添加", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) {
                    String name = nameEt.getText().toString().trim();
                    String pat = patEt.getText().toString().trim();
                    if (name.length() == 0 || pat.length() == 0) {
                        Toast.makeText(XssRuleActivity.this,
                            "名称和正则不能为空", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    try {
                        java.util.regex.Pattern.compile(pat);
                    } catch (Throwable t) {
                        Toast.makeText(XssRuleActivity.this,
                            "正则表达式无效", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    XssRuleManager.addCustom(XssRuleActivity.this, name, pat);
                    reload();
                }
            })
            .setNegativeButton("取消", null)
            .show();
    }

    private void showEditDialog(final XssRule r) {
        final EditText nameEt = new EditText(this);
        nameEt.setText(r.name);
        nameEt.setSingleLine(true);

        final EditText patEt = new EditText(this);
        patEt.setText(r.pattern);
        patEt.setSingleLine(true);
        patEt.setInputType(InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(8), dp(20), dp(8));
        box.addView(nameEt, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(-1, -2);
        plp.topMargin = dp(12);
        box.addView(patEt, plp);

        new AlertDialog.Builder(this)
            .setTitle("编辑规则")
            .setView(box)
            .setPositiveButton("保存", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) {
                    String name = nameEt.getText().toString().trim();
                    String pat = patEt.getText().toString().trim();
                    if (name.length() == 0 || pat.length() == 0) return;
                    try {
                        java.util.regex.Pattern.compile(pat);
                    } catch (Throwable t) {
                        Toast.makeText(XssRuleActivity.this,
                            "正则表达式无效", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    XssRuleManager.updateCustom(XssRuleActivity.this,
                        r.id, name, pat, r.enabled);
                    reload();
                }
            })
            .setNegativeButton("取消", null)
            .show();
    }

    private void confirmDelete(final XssRule r) {
        if (r.builtin) {
            new AlertDialog.Builder(this)
                .setTitle("⚠ 删除内置规则")
                .setMessage("这是系统内置的防护规则。\n\n删除它会有安全风险——某些恶意网页可能因此绕过 XSS 防护。\n\n确定要删除吗？")
                .setPositiveButton("我明白风险，删除",
                    new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int w) {
                            XssRuleManager.setBuiltinEnabled(
                                XssRuleActivity.this, r.id, false);
                            reload();
                        }
                    })
                .setNegativeButton("取消", null)
                .show();
        } else {
            new AlertDialog.Builder(this)
                .setTitle("删除规则")
                .setMessage("确定删除规则 \"" + r.name + "\" ？")
                .setPositiveButton("删除", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        XssRuleManager.removeCustom(XssRuleActivity.this, r.id);
                        reload();
                    }
                })
                .setNegativeButton("取消", null)
                .show();
        }
    }

    private class RuleAdapter extends BaseAdapter {
        @Override public int getCount() { return mRules.size(); }
        @Override public Object getItem(int p) { return mRules.get(p); }
        @Override public long getItemId(int p) { return p; }

        @Override
        public View getView(int position, View cv, ViewGroup parent) {
            if (cv == null) {
                cv = LayoutInflater.from(XssRuleActivity.this)
                    .inflate(R.layout.item_xss_rule, parent, false);
            }
            final XssRule r = mRules.get(position);

            TextView tag = (TextView) cv.findViewById(R.id.tag);
            TextView name = (TextView) cv.findViewById(R.id.name);
            TextView pattern = (TextView) cv.findViewById(R.id.pattern);
            SwitchCompat sw = (SwitchCompat) cv.findViewById(R.id.sw);
            TextView edit = (TextView) cv.findViewById(R.id.btn_edit);
            TextView del = (TextView) cv.findViewById(R.id.btn_del);

            if (r.builtin) {
                tag.setText("内置");
                tag.setTextColor(0xFFFFFFFF);
                tag.setBackgroundResource(R.drawable.sb_bg_tag_green);
            } else {
                tag.setText("自定义");
                tag.setTextColor(0xFFFFFFFF);
                tag.setBackgroundResource(R.drawable.sb_bg_tag_blue);
            }

            name.setText(r.name);
            pattern.setText(r.pattern);

            sw.setOnCheckedChangeListener(null);
            sw.setChecked(r.enabled);
            sw.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
                @Override
                public void onCheckedChanged(android.widget.CompoundButton b, boolean v) {
                    if (r.builtin) {
                        XssRuleManager.setBuiltinEnabled(
                            XssRuleActivity.this, r.id, v);
                    } else {
                        XssRuleManager.updateCustom(
                            XssRuleActivity.this, r.id, r.name, r.pattern, v);
                    }
                    r.enabled = v;
                }
            });

            if (r.builtin) {
                edit.setVisibility(View.GONE);
            } else {
                edit.setVisibility(View.VISIBLE);
                edit.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        showEditDialog(r);
                    }
                });
            }

            del.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    confirmDelete(r);
                }
            });

            return cv;
        }
    }
}