package com.secbrowser.app;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.CompoundButton;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;

import java.io.File;

public class SettingsActivity extends AppCompatActivity {

    private LinearLayout mContainer;
    private ScrollView mScroll;
    private boolean mFirstResume = true;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // 动态构建界面：液态背景 + 玻璃卡片
        FrameLayout root = new FrameLayout(this);

        root.addView(new AmbientBackdropView(this),
            new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));

        mScroll = new ScrollView(this);
        mScroll.setFillViewport(true);
        mScroll.setClipToPadding(false);
        mScroll.setVerticalScrollBarEnabled(false);

        mContainer = new LinearLayout(this);
        mContainer.setOrientation(LinearLayout.VERTICAL);
        mContainer.setPadding(dp(16), dp(6), dp(16), dp(28));
        mScroll.addView(mContainer, new ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT));

        root.addView(mScroll, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT));

        setContentView(root);
        UiInsets.applyTopPadding(this, mContainer);

        buildAll();
    }

    private void buildAll() {
        addHeader();

        // ==================== 隐私防护 ====================
        addSection("隐私防护");
        addSwitch("剪贴板严格模式",
                  "完全禁止网页执行复制操作，只能长按文本复制",
                  Prefs.GUARD_CLIPBOARD_STRICT, true);
        addArrowRow("剪贴板读取模式", currentReadModeLabel(), new Runnable() {
            @Override public void run() { showClipboardModeDialog(true); }
        });
        addArrowRow("剪贴板写入模式", currentWriteModeLabel(), new Runnable() {
            @Override public void run() { showClipboardModeDialog(false); }
        });
        addArrowRow("伪装内容文件",
                    ClipboardFakeManager.getFilePath(),
                    new Runnable() {
                        @Override public void run() {
                            ClipboardFakeManager.ensureFileExists();
                            ClipboardFakeManager.openFolder(SettingsActivity.this);
                        }
                    });
        addArrowRow("摄像头防护", modeSummary(Prefs.getCameraMode(this), 0),
                    new Runnable() {
                        @Override public void run() { showProtectionModeDialog(0); }
                    });
        addArrowRow("麦克风防护", modeSummary(Prefs.getMicMode(this), 1),
                    new Runnable() {
                        @Override public void run() { showProtectionModeDialog(1); }
                    });
        addArrowRow("文件上传防护", modeSummary(Prefs.getUploadMode(this), 2),
                    new Runnable() {
                        @Override public void run() { showProtectionModeDialog(2); }
                    });
        addSwitch("权限请求拦截", "拒绝所有网页权限请求", Prefs.GUARD_PERMISSION, true);
        addArrowRow("伪装素材目录", FakeMediaManager.describeMedia(this),
                    new Runnable() {
                        @Override public void run() {
                            if (!FakeMediaManager.hasStorageAccess(SettingsActivity.this)) {
                                FakeMediaManager.requestAccess(SettingsActivity.this);
                            } else {
                                FakeMediaManager.ensureDir();
                                FakeMediaManager.openFolder(SettingsActivity.this);
                            }
                        }
                    });
        addSwitch("禁止截屏与录屏", "禁止系统截图、录屏以及后台缩略图",
                                                              Prefs.GUARD_SCREENSHOT, true);
        addSwitch("进入应用静音", "启动应用时将媒体音量和系统音量设为 0",
                                                              Prefs.GUARD_MUTE,       true);
        endSection();

        // ==================== 浏览与跳转 ====================
        addSection("浏览与跳转");
        addArrowRow("强制跳转拦截", Prefs.getJumpModeName(this),
                    new Runnable() {
                        @Override public void run() { showJumpDialog(); }
                    });
        addSwitch("返回键劫持防护", "阻止网页操纵历史记录让您无法返回",
                                                              Prefs.GUARD_HISTORY, true);
        addArrowRow("域名白名单", whitelistSummary(),
                    new Runnable() {
                        @Override public void run() {
                            startActivity(new Intent(SettingsActivity.this,
                                WhitelistActivity.class));
                        }
                    });
        addArrowRow("搜索引擎", Prefs.getSearchName(this),
                    new Runnable() {
                        @Override public void run() { showSearchDialog(); }
                    });
        endSection();

        // ==================== 网页安全 ====================
        addSection("网页安全");
        addSwitch("XSS 注入防护", "检测并拦截 DOM 型脚本注入攻击",
                                                              Prefs.GUARD_XSS, true);
        addArrowRow("XSS 防护规则", "自定义拦截规则，管理内置规则",
                    new Runnable() {
                        @Override public void run() {
                            startActivity(new Intent(SettingsActivity.this,
                                XssRuleActivity.class));
                        }
                    });
        addSwitch("禁用 WebRTC",
                  "防止网页利用 P2P 通道盗用你的带宽。视频会议类网站会失效。",
                  Prefs.GUARD_WEBRTC, true);
        addSwitch("禁用 Service Worker",
                  "防止网页在后台偷偷下载。部分 PWA 网站会失效。",
                  Prefs.GUARD_SERVICE_WORKER, true);
        addSwitch("禁用 WebSocket",
                  "总开关：断开所有 WebSocket。关闭后仍可按下方 WS/WSS 协议分别控制。",
                  Prefs.GUARD_WEBSOCKET, false);
        addSwitch("禁用 WebTorrent",
                  "阻止磁力链接和浏览器 BT 下载。",
                  Prefs.GUARD_WEBTORRENT, true);
        addSwitch("禁用 sendBeacon",
                  "阻止网页在关闭时偷偷上报数据。",
                  Prefs.GUARD_SEND_BEACON, true);
        endSection();

        // ==================== 协议控制 ====================
        addSection("协议控制");
        addGroupLabel("网页协议");
        addProtoSwitch("HTTP", "允许打开 http:// 页面（明文传输）",
                       Prefs.PROTO_HTTP, true);
        addProtoSwitch("HTTPS", "允许打开 https:// 页面",
                       Prefs.PROTO_HTTPS, true);
        addProtoSwitch("WS", "允许网页内创建 WebSocket 连接（IM / 直播依赖）",
                       Prefs.PROTO_WS, true);
        addProtoSwitch("WSS", "允许网页内创建加密 WebSocket 连接",
                       Prefs.PROTO_WSS, true);

        addGroupLabel("外部应用协议");
        addProtoSwitch("FTP", "允许 ftp:// 链接交给外部应用",
                       Prefs.PROTO_FTP, false);
        addProtoSwitch("TEL", "允许 tel: 链接打开拨号盘（不会直接拨出）",
                       Prefs.PROTO_TEL, false);
        addProtoSwitch("MAILTO", "允许 mailto: 链接打开邮件应用",
                       Prefs.PROTO_MAILTO, false);
        addProtoSwitch("SMS", "允许 sms:/smsto: 链接打开短信应用",
                       Prefs.PROTO_SMS, false);
        addProtoSwitch("GEO", "允许 geo: 链接打开地图应用",
                       Prefs.PROTO_GEO, false);
        addProtoSwitch("MARKET", "允许 market:// 链接打开应用商店",
                       Prefs.PROTO_MARKET, false);
        addProtoSwitch("INTENT", "允许 intent:// 链接启动其他应用（风险较高）",
                       Prefs.PROTO_INTENT, false);

        addGroupLabel("自定义协议映射");
        addArrowRow("协议映射规则", CustomProtocolManager.summary(this),
                    new Runnable() {
                        @Override public void run() {
                            startActivity(new Intent(SettingsActivity.this,
                                CustomProtocolActivity.class));
                        }
                    });
        addNoteRow("file://、content://、javascript:、data:、blob:// 始终拦截。\n" +
                   "外部协议即使开启，也会先弹出确认，避免网页静默拉起其他应用。");
        endSection();

        // ==================== APK 安全 ====================
        addSection("APK 安全");
        addSwitch("DEX 深度检测（实验）",
                  "分析 APK 中的 DEX 代码，检测危险 API 调用。可能增加扫描时间。",
                  Prefs.DEX_SCAN_ENABLED, false);
        addArrowRow("自定义 DEX 规则", "填写危险方法签名，命中后加分",
                    new Runnable() {
                        @Override public void run() {
                            startActivity(new Intent(SettingsActivity.this,
                                DexRuleActivity.class));
                        }
                    });
        addArrowRow("下载管理", "查看下载任务与安全检测结果",
                    new Runnable() {
                        @Override public void run() {
                            startActivity(new Intent(SettingsActivity.this,
                                DownloadActivity.class));
                        }
                    });
        endSection();

        // ==================== 数据与关于 ====================
        addSection("数据与关于");
        addArrowRow("清除缓存", "清除网页缓存和 Cookie",
                    new Runnable() {
                        @Override public void run() {
                            IncognitoManager.clearWebViewData(SettingsActivity.this);
                            toast("已清除缓存");
                        }
                    });
        addArrowRow("清除浏览数据", "清除网页缓存、Cookie、浏览记录、下载文件",
                    new Runnable() {
                        @Override public void run() {
                            confirm("清除浏览数据",
                                "将清除：网页缓存、Cookie、浏览记录、已下载的 APK。\n" +
                                "白名单和防护设置会保留。",
                                new Runnable() {
                                    @Override public void run() {
                                        IncognitoManager.clearUserData(SettingsActivity.this);
                                        toast("已清除浏览数据");
                                    }
                                });
                        }
                    });
        addArrowRow("恢复出厂设置", "清除所有数据，包括设置和白名单",
                    new Runnable() {
                        @Override public void run() {
                            confirm("恢复出厂设置",
                                "将清除所有数据（包括白名单和所有设置），此操作不可恢复。\n\n确定继续吗？",
                                new Runnable() {
                                    @Override public void run() {
                                        IncognitoManager.clearEverything(SettingsActivity.this);
                                        toast("已恢复出厂设置，请重启应用");
                                    }
                                });
                        }
                    });
        addArrowRow("关于 VeilBrowser", "版本与项目信息",
                    new Runnable() {
                        @Override public void run() { showAboutDialog(); }
                    });
        endSection();
    }

    // ==================== 顶部 / 重建 ====================

    private void addHeader() {
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(-1, -2);
        hlp.topMargin = dp(10);
        header.setLayoutParams(hlp);

        TextView back = new TextView(this);
        back.setText("‹");
        back.setTextSize(32);
        back.setTextColor(0xFF101C33);
        back.setGravity(Gravity.CENTER);
        back.setContentDescription("返回");
        back.setPadding(dp(4), 0, dp(6), 0);
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        header.addView(back);

        TextView title = new TextView(this);
        title.setText("设置");
        title.setTextSize(26);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        title.setTextColor(0xFF101C33);
        title.setLetterSpacing(0.02f);
        title.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        header.addView(title);
        mContainer.addView(header);

        TextView subtitle = new TextView(this);
        subtitle.setText("VeilBrowser · 隐私防护 · 本地运行");
        subtitle.setTextSize(12);
        subtitle.setTextColor(0xFF7F8DA6);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, -2);
        slp.leftMargin = dp(5);
        slp.topMargin = dp(2);
        slp.bottomMargin = dp(4);
        subtitle.setLayoutParams(slp);
        mContainer.addView(subtitle);
    }

    /** 重建设置页，同时保留当前滚动位置。 */
    private void rebuild() {
        final int y = mScroll == null ? 0 : mScroll.getScrollY();
        mContainer.removeAllViews();
        buildAll();
        if (mScroll != null) {
            mScroll.post(new Runnable() {
                @Override public void run() { mScroll.scrollTo(0, y); }
            });
        }
    }

    private String whitelistSummary() {
        int n = Prefs.getWhitelistSet(this).size();
        return n == 0 ? "未添加，点击管理" : n + " 个域名，点击管理";
    }

    // ==================== 分组构建 ====================

    private LinearLayout mCurrentCard;

    private void addSection(String title) {
        // 结束上一个
        endSection();

        TextView tv = new TextView(this);
        tv.setText(title);
        tv.setTextSize(12);
        tv.setTextColor(0xFF7F8DA6);
        tv.setLetterSpacing(0.06f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.leftMargin = dp(10);
        lp.topMargin = dp(18);
        lp.bottomMargin = dp(8);
        tv.setLayoutParams(lp);
        mContainer.addView(tv);

        mCurrentCard = new LinearLayout(this);
        mCurrentCard.setOrientation(LinearLayout.VERTICAL);
        mCurrentCard.setBackground(getCardBackground());
        mCurrentCard.setClipToOutline(true);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, -2);
        mCurrentCard.setLayoutParams(clp);
        mContainer.addView(mCurrentCard);
    }

    private void endSection() {
        mCurrentCard = null;
    }

    private android.graphics.drawable.Drawable getCardBackground() {
        return getResources().getDrawable(R.drawable.glass_card);
    }

    private void addDividerIfNeeded() {
        if (mCurrentCard == null) return;
        if (mCurrentCard.getChildCount() == 0) return;
        View v = new View(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(1));
        lp.leftMargin = dp(20);
        lp.rightMargin = dp(20);
        v.setLayoutParams(lp);
        v.setBackgroundColor(0x14203A66);
        mCurrentCard.addView(v);
    }

    // ==================== 行：开关 ====================

    private void addSwitch(String title, String desc, final String key, boolean def) {
        if (mCurrentCard == null) addSection("");
        addDividerIfNeeded();

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(20), dp(14), dp(20), dp(14));
        row.setClickable(true);
        row.setBackgroundResource(R.drawable.sb_bg_row_flat);

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));

        TextView t = new TextView(this);
        t.setText(title);
        t.setTextSize(15);
        t.setTextColor(0xFF101C33);
        texts.addView(t);

        if (desc != null) {
            TextView d = new TextView(this);
            d.setText(desc);
            d.setTextSize(12);
            d.setTextColor(0xFF7F8DA6);
            d.setLineSpacing(dp(2), 1f);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-1, -2);
            dlp.topMargin = dp(3);
            d.setLayoutParams(dlp);
            texts.addView(d);
        }
        row.addView(texts);

        final SwitchCompat sw = new SwitchCompat(this);
        sw.setChecked(Prefs.getBool(this, key, def));
        sw.setClickable(false);
        row.addView(sw);

        row.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean next = !sw.isChecked();
                sw.setChecked(next);
                Prefs.setBool(SettingsActivity.this, key, next);
                if (Prefs.GUARD_SCREENSHOT.equals(key)) {
                    ScreenshotGuard.apply(SettingsActivity.this);
                }
            }
        });

        mCurrentCard.addView(row);
    }

    // ==================== 行：协议开关 ====================

    private void addProtoSwitch(String name, final String key, boolean def) {
        addProtoSwitch(name, null, key, def);
    }

    private void addProtoSwitch(String name, String desc,
                                final String key, boolean def) {
        if (mCurrentCard == null) addSection("");
        addDividerIfNeeded();

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(20), desc == null ? dp(10) : dp(12),
                       dp(20), desc == null ? dp(10) : dp(12));
        row.setClickable(true);
        row.setBackgroundResource(R.drawable.sb_bg_row_flat);

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));

        TextView t = new TextView(this);
        t.setText(name);
        t.setTextSize(14);
        t.setTextColor(0xFF101C33);
        t.setTypeface(android.graphics.Typeface.MONOSPACE);
        texts.addView(t);

        if (desc != null && desc.length() > 0) {
            TextView d = new TextView(this);
            d.setText(desc);
            d.setTextSize(11);
            d.setTextColor(0xFF7F8DA6);
            d.setLineSpacing(dp(2), 1f);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-1, -2);
            dlp.topMargin = dp(3);
            d.setLayoutParams(dlp);
            texts.addView(d);
        }
        row.addView(texts);

        final SwitchCompat sw = new SwitchCompat(this);
        sw.setChecked(Prefs.getBool(this, key, def));
        sw.setClickable(false);
        row.addView(sw);

        row.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean next = !sw.isChecked();
                sw.setChecked(next);
                Prefs.setBool(SettingsActivity.this, key, next);
            }
        });

        mCurrentCard.addView(row);
    }

    private void addGroupLabel(String text) {
        if (mCurrentCard == null) addSection("");
        addDividerIfNeeded();

        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(11);
        tv.setTextColor(0xFF7F8DA6);
        tv.setLetterSpacing(0.04f);
        tv.setPadding(dp(20), dp(14), dp(20), dp(4));
        mCurrentCard.addView(tv);
    }

    private void addNoteRow(String text) {
        if (mCurrentCard == null) addSection("");
        addDividerIfNeeded();

        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(11);
        tv.setTextColor(0xFF7F8DA6);
        tv.setLineSpacing(dp(2), 1f);
        tv.setPadding(dp(20), dp(12), dp(20), dp(14));
        mCurrentCard.addView(tv);
    }

    // ==================== 行：可点击箭头 ====================

    private void addArrowRow(String title, String value, final Runnable onClick) {
        if (mCurrentCard == null) addSection("");
        addDividerIfNeeded();

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(20), dp(14), dp(20), dp(14));
        row.setClickable(true);
        row.setBackgroundResource(R.drawable.sb_bg_row_flat);

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));

        TextView t = new TextView(this);
        t.setText(title);
        t.setTextSize(15);
        t.setTextColor(0xFF101C33);
        texts.addView(t);

        if (value != null && value.length() > 0) {
            TextView d = new TextView(this);
            d.setText(value);
            d.setTextSize(11);
            d.setTextColor(0xFF7F8DA6);
            d.setSingleLine(true);
            d.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-1, -2);
            dlp.topMargin = dp(3);
            d.setLayoutParams(dlp);
            texts.addView(d);
        }
        row.addView(texts);

        TextView arrow = new TextView(this);
        arrow.setText("›");
        arrow.setTextSize(22);
        arrow.setTextColor(0xFFB6C4DA);
        arrow.setPadding(dp(4), 0, 0, 0);
        row.addView(arrow);

        row.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                v.animate().scaleX(0.97f).scaleY(0.97f).setDuration(60)
                    .withEndAction(new Runnable() {
                        @Override public void run() {
                            v.animate().scaleX(1f).scaleY(1f).setDuration(80).start();
                        }
                    }).start();
                onClick.run();
            }
        });

        mCurrentCard.addView(row);
    }

    // ==================== 弹窗 ====================

    private String currentReadModeLabel() {
        return Prefs.clipboardModeName(Prefs.getClipboardReadMode(this));
    }

    private String currentWriteModeLabel() {
        return Prefs.clipboardModeName(Prefs.getClipboardWriteMode(this));
    }

    private void showClipboardModeDialog(final boolean isRead) {
        final String[] names = {
            "拦截（网页会报错）",
            "伪装（网页拿到假内容）",
            "放行（返回真实内容）"
        };
        int cur = isRead ? Prefs.getClipboardReadMode(this)
                         : Prefs.getClipboardWriteMode(this);

        new AlertDialog.Builder(this)
            .setTitle(isRead ? "剪贴板读取模式" : "剪贴板写入模式")
            .setSingleChoiceItems(names, cur, new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface d, int which) {
                    if (isRead) Prefs.setClipboardReadMode(SettingsActivity.this, which);
                    else Prefs.setClipboardWriteMode(SettingsActivity.this, which);
                    d.dismiss();
                    // 重建界面
                    rebuild();
                }
            })
            .setNegativeButton("取消", null)
            .show();
    }

    private void showJumpDialog() {
        final String[] keys  = {"block", "ask", "allow"};
        final String[] names = {"拦截一切跳转", "跳转时询问您是否跳转？", "不拦截"};
        String cur = Prefs.getString(this, Prefs.JUMP_MODE, "block");
        int idx = 0;
        for (int i = 0; i < keys.length; i++) if (keys[i].equals(cur)) idx = i;

        new AlertDialog.Builder(this)
            .setTitle("强制跳转拦截")
            .setSingleChoiceItems(names, idx, new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface d, int which) {
                    Prefs.setString(SettingsActivity.this, Prefs.JUMP_MODE, keys[which]);
                    d.dismiss();
                    rebuild();
                }
            })
            .setNegativeButton("取消", null)
            .show();
    }

    // ---------------- 摄像头 / 麦克风 / 文件上传 ----------------

    private String modeSummary(int mode, int which) {
        if (mode == Prefs.MODE_BLOCK) return "拦截 · 网页会报错/取消";
        if (mode == Prefs.MODE_ALLOW) return "放行 · 使用真实设备";
        File f;
        if (which == 0) {
            f = FakeMediaManager.findCamera();
            return "伪装 · " + (f == null ? "默认画面" : f.getName());
        }
        if (which == 1) {
            f = FakeMediaManager.findMic();
            return "伪装 · " + (f == null ? "静音" : f.getName());
        }
        f = FakeMediaManager.findUpload();
        return "伪装 · " + (f == null ? "未找到 upload.*" : f.getName());
    }

    private void showProtectionModeDialog(final int which) {
        final String title = which == 0 ? "摄像头防护"
                           : which == 1 ? "麦克风防护"
                           : "文件上传防护";
        final String[] names = {
            "拦截（网页会报错 / 取消）",
            "伪装（返回你放的文件）",
            "放行（使用真实设备 / 系统选择器）"
        };
        int cur = which == 0 ? Prefs.getCameraMode(this)
                : which == 1 ? Prefs.getMicMode(this)
                : Prefs.getUploadMode(this);

        new AlertDialog.Builder(this)
            .setTitle(title)
            .setSingleChoiceItems(names, cur, new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) {
                    if (which == 0) Prefs.setCameraMode(SettingsActivity.this, w);
                    else if (which == 1) Prefs.setMicMode(SettingsActivity.this, w);
                    else Prefs.setUploadMode(SettingsActivity.this, w);

                    d.dismiss();
                    if (w == Prefs.MODE_ALLOW) requestMediaPermission(which);
                    if (w == Prefs.MODE_FAKE
                            && !FakeMediaManager.hasStorageAccess(SettingsActivity.this)) {
                        FakeMediaManager.requestAccess(SettingsActivity.this);
                    }
                    rebuild();
                }
            })
            .setNeutralButton("命名规则", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) {
                    showMediaHelpDialog();
                }
            })
            .setNegativeButton("取消", null)
            .show();
    }

    private void showMediaHelpDialog() {
        new AlertDialog.Builder(this)
            .setTitle("伪装素材命名")
            .setMessage("目录：" + FakeMediaManager.DIR_PATH + "\n\n" +
                "· 摄像头：camera.jpg / camera.png / camera.mp4\n" +
                "· 麦克风：mic.mp3 / mic.m4a / mic.wav（mp4 只取音轨）\n" +
                "· 文件上传：upload.pdf / upload.jpg 等任意文件\n\n" +
                "同类文件有多个时按文件名排序取第一个；超过大小上限的文件会被忽略。")
            .setPositiveButton("知道了", null)
            .show();
    }

    private void requestMediaPermission(int which) {
        if (which == 2) return;
        String perm = which == 0 ? android.Manifest.permission.CAMERA
                                 : android.Manifest.permission.RECORD_AUDIO;
        if (androidx.core.content.ContextCompat.checkSelfPermission(this, perm)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            androidx.core.app.ActivityCompat.requestPermissions(this, new String[]{perm}, 3201);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != 3101 && requestCode != 3201) return;
        boolean ok = grantResults != null && grantResults.length > 0;
        if (grantResults != null) {
            for (int i = 0; i < grantResults.length; i++) {
                if (grantResults[i] != android.content.pm.PackageManager.PERMISSION_GRANTED) ok = false;
            }
        }
        toast(ok ? "已授权" : "未授权，相关功能可能不可用");
        if (ok) {
            FakeMediaManager.ensureDir();
            ClipboardFakeManager.ensureFileExists();
        }
        rebuild();
    }

    private void showSearchDialog() {
        final String[] keys  = {"bing", "google", "baidu", "duckduckgo"};
        final String[] names = {"Bing", "Google", "百度", "DuckDuckGo"};
        String cur = Prefs.getString(this, Prefs.SEARCH_ENGINE, "bing");
        int idx = 0;
        for (int i = 0; i < keys.length; i++) if (keys[i].equals(cur)) idx = i;

        new AlertDialog.Builder(this)
            .setTitle("选择搜索引擎")
            .setSingleChoiceItems(names, idx, new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface d, int which) {
                    Prefs.setString(SettingsActivity.this, Prefs.SEARCH_ENGINE, keys[which]);
                    d.dismiss();
                    rebuild();
                }
            })
            .setNegativeButton("取消", null)
            .show();
    }

    private void showAboutDialog() {
        String version = "1.0";
        long code = 0;
        String pkg = getPackageName();
        try {
            android.content.pm.PackageInfo pi =
                getPackageManager().getPackageInfo(pkg, 0);
            if (pi.versionName != null) version = pi.versionName;
            code = android.os.Build.VERSION.SDK_INT >= 28
                ? pi.getLongVersionCode() : pi.versionCode;
        } catch (Throwable ignored) {}

        new AlertDialog.Builder(this)
            .setTitle("关于 VeilBrowser")
            .setMessage("隐幕浏览器（VeilBrowser）\n\n" +
                "版本：" + version + " (" + code + ")\n" +
                "包名：" + pkg + "\n\n" +
                "隐私优先的 Android WebView 浏览器：\n" +
                "剪贴板 / 摄像头 / 麦克风三态防护、跳转拦截、\n" +
                "XSS 与 PCDN 防护、APK 静态检测。\n\n" +
                "全部数据保存在本机；项目仓库默认私有。\n" +
                "为兼容升级，applicationId 暂时保留 com.secbrowser.app。")
            .setPositiveButton("知道了", null)
            .show();
    }

    private void confirm(String title, String msg, final Runnable onOk) {
        new AlertDialog.Builder(this)
            .setTitle(title)
            .setMessage(msg)
            .setPositiveButton("确定", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) {
                    d.dismiss();
                    onOk.run();
                }
            })
            .setNegativeButton("取消", null)
            .show();
    }

    // ==================== 生命周期 ====================

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        ImmersiveUtil.apply(this);
        ScreenshotGuard.apply(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        ScreenshotGuard.apply(this);
        // onCreate 已经 buildAll；首次 onResume 不再重复整页重建。
        if (mFirstResume) {
            mFirstResume = false;
            return;
        }
        rebuild();
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    private int dp(int v) {
        return (int) TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }
}