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

public class CustomProtocolActivity extends Activity {

    private final List<CustomProtocolRule> mRules = new ArrayList<CustomProtocolRule>();
    private BaseAdapter mAdapter;
    private ListView mList;
    private TextView mEmpty;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_custom_protocol);
        UiInsets.applyTop(this);

        mList = (ListView) findViewById(R.id.list);
        mEmpty = (TextView) findViewById(R.id.empty);
        mAdapter = new RuleAdapter();
        mList.setAdapter(mAdapter);

        findViewById(R.id.btn_add).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showRuleDialog(null); }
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
        mRules.clear();
        mRules.addAll(CustomProtocolManager.getAll(this));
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

    private class RuleAdapter extends BaseAdapter {

        @Override public int getCount() { return mRules.size(); }
        @Override public Object getItem(int p) { return mRules.get(p); }
        @Override public long getItemId(int p) { return p; }

        @Override
        public View getView(int position, View cv, ViewGroup parent) {
            if (cv == null) {
                cv = LayoutInflater.from(CustomProtocolActivity.this)
                    .inflate(R.layout.item_custom_protocol, parent, false);
            }
            final CustomProtocolRule r = mRules.get(position);

            TextView name = (TextView) cv.findViewById(R.id.name);
            TextView scheme = (TextView) cv.findViewById(R.id.scheme);
            TextView source = (TextView) cv.findViewById(R.id.source);
            TextView target = (TextView) cv.findViewById(R.id.target);
            SwitchCompat sw = (SwitchCompat) cv.findViewById(R.id.sw);
            TextView edit = (TextView) cv.findViewById(R.id.btn_edit);
            TextView del = (TextView) cv.findViewById(R.id.btn_del);

            name.setText(r.displayName());
            scheme.setText(CustomProtocolManager.normalizeScheme(r.scheme) + "://");
            source.setText("来源：" + (r.sources == null || r.sources.trim().length() == 0
                ? "任意站点（不推荐）" : r.sources));
            target.setText(r.target == null ? "" : r.target);

            sw.setOnCheckedChangeListener(null);
            sw.setChecked(r.enabled);
            sw.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
                @Override
                public void onCheckedChanged(android.widget.CompoundButton b, boolean v) {
                    r.enabled = v;
                    CustomProtocolStore.update(CustomProtocolActivity.this, r);
                }
            });

            edit.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { showRuleDialog(r); }
            });
            del.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { confirmDelete(r); }
            });
            cv.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { showRuleDialog(r); }
            });

            return cv;
        }
    }

    private void showRuleDialog(final CustomProtocolRule existing) {
        final EditText nameEt = new EditText(this);
        nameEt.setHint("可选，例如：我的聊天服务");
        nameEt.setSingleLine(true);
        nameEt.setInputType(InputType.TYPE_CLASS_TEXT);

        final EditText schemeEt = new EditText(this);
        schemeEt.setHint("myproto");
        schemeEt.setSingleLine(true);
        schemeEt.setInputType(InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            | InputType.TYPE_CLASS_TEXT);

        final EditText sourceEt = new EditText(this);
        sourceEt.setHint("example.com, *.example.com；留空=任意站点");
        sourceEt.setSingleLine(true);
        sourceEt.setInputType(InputType.TYPE_TEXT_VARIATION_URI
            | InputType.TYPE_CLASS_TEXT);

        final EditText targetEt = new EditText(this);
        targetEt.setHint("https://service.example.com/{host}{path}{query}");
        targetEt.setSingleLine(false);
        targetEt.setMinLines(2);
        targetEt.setInputType(InputType.TYPE_TEXT_VARIATION_URI
            | InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);

        if (existing != null) {
            nameEt.setText(existing.name == null ? "" : existing.name);
            schemeEt.setText(existing.scheme == null ? "" : existing.scheme);
            sourceEt.setText(existing.sources == null ? "" : existing.sources);
            targetEt.setText(existing.target == null ? "" : existing.target);
        }

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(8), dp(20), dp(8));
        addLabel(box, "名称");
        box.addView(nameEt, new LinearLayout.LayoutParams(-1, -2));
        addLabel(box, "自定义协议（不要用 http/https 等系统协议）");
        box.addView(schemeEt, new LinearLayout.LayoutParams(-1, -2));
        addLabel(box, "允许的来源站点（留空=任何站点，风险较高）");
        box.addView(sourceEt, new LinearLayout.LayoutParams(-1, -2));
        addLabel(box, "目标 HTTPS 地址模板");
        box.addView(targetEt, new LinearLayout.LayoutParams(-1, -2));

        final AlertDialog dialog = new AlertDialog.Builder(this)
            .setTitle(existing == null ? "添加自定义协议" : "编辑自定义协议")
            .setMessage("示例：myproto://chat/room\n→ https://service.example.com/chat/room\n\n"
                + "占位符：{host} 协议主机、{path} 路径、{query} 带?查询、"
                + "{queryRaw} 不带?查询、{fragment} 片段、{url} 完整原始 URL。")
            .setView(box)
            .setPositiveButton("保存", null)
            .setNegativeButton("取消", null)
            .create();

        dialog.setOnShowListener(new DialogInterface.OnShowListener() {
            @Override public void onShow(DialogInterface d) {
                dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                    .setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            saveRule(dialog, existing, nameEt, schemeEt, sourceEt, targetEt);
                        }
                    });
            }
        });
        dialog.show();
    }

    private void saveRule(AlertDialog dialog, CustomProtocolRule existing,
                          EditText nameEt, EditText schemeEt,
                          EditText sourceEt, EditText targetEt) {
        String scheme = CustomProtocolManager.normalizeScheme(
            schemeEt.getText().toString());
        if (!CustomProtocolManager.isValidScheme(scheme)) {
            Toast.makeText(this, "协议名无效，或与 http/https/file 等系统协议冲突",
                Toast.LENGTH_LONG).show();
            return;
        }
        String exceptId = existing == null ? null : existing.id;
        if (CustomProtocolManager.hasScheme(this, scheme, exceptId)) {
            Toast.makeText(this, "该协议已存在", Toast.LENGTH_SHORT).show();
            return;
        }

        String sourcesRaw = sourceEt.getText().toString();
        String sources = CustomProtocolManager.normalizeSources(sourcesRaw);
        if (sourcesRaw.trim().length() > 0 && sources.length() == 0) {
            Toast.makeText(this, "来源站点格式无效，例如 example.com 或 *.example.com",
                Toast.LENGTH_LONG).show();
            return;
        }

        String target = targetEt.getText().toString().trim();
        if (!CustomProtocolManager.isValidTargetTemplate(target)) {
            Toast.makeText(this, "目标必须是以 https:// 开头的地址",
                Toast.LENGTH_LONG).show();
            return;
        }

        String name = nameEt.getText().toString().trim();
        if (name.length() == 0) name = scheme;

        CustomProtocolRule r = existing;
        if (r == null) {
            r = new CustomProtocolRule();
            r.id = "cp_" + System.currentTimeMillis() + "_"
                + (int) (Math.random() * 1000);
            r.enabled = true;
        }
        r.name = name;
        r.scheme = scheme;
        r.sources = sources;
        r.target = target;

        if (existing == null) CustomProtocolStore.add(this, r);
        else CustomProtocolStore.update(this, r);

        Toast.makeText(this,
            sources.length() == 0
                ? "已保存；未限制来源站点，建议补充来源域名"
                : "已保存",
            Toast.LENGTH_SHORT).show();
        dialog.dismiss();
        reload();
    }

    private void confirmDelete(final CustomProtocolRule rule) {
        new AlertDialog.Builder(this)
            .setTitle("删除规则")
            .setMessage("确定删除「" + rule.displayName() + "」？")
            .setPositiveButton("删除", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) {
                    CustomProtocolStore.remove(CustomProtocolActivity.this, rule.id);
                    reload();
                }
            })
            .setNegativeButton("取消", null)
            .show();
    }

    private void addLabel(LinearLayout parent, String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(12);
        tv.setTextColor(0xFF7F8DA6);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(10);
        tv.setLayoutParams(lp);
        parent.addView(tv);
    }
}
