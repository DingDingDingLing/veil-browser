package com.secbrowser.app;

import android.annotation.SuppressLint;
import android.Manifest;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Rect;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.WindowInsets;
import android.view.DisplayCutout;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.view.inputmethod.EditorInfo;
import android.webkit.CookieManager;
import android.webkit.DownloadListener;
import android.webkit.JavascriptInterface;
import android.webkit.PermissionRequest;
import android.webkit.URLUtil;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.lang.ref.WeakReference;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class MainActivity extends AppCompatActivity {

    private ScrollWebView mWebView;
    private EditText mUrlBar;
    private ProgressBar mProgress;
    private LinearLayout mTopBar;
    private LinearLayout mBottomBar;

    private boolean mTopVisible = true;
    private boolean mBottomVisible = true;
    private boolean mExternalDialogShowing = false;
    private int mTopHiddenX = 0;
    private int mBottomHiddenY = 0;
    private int mKeyboardOffset = 0;

    private long mLastTouchTime = 0;

    private final Handler mHandler = new Handler(Looper.getMainLooper());

    private final List<Long> mJumpAttempts = new ArrayList<Long>();
    private static final long JUMP_WINDOW_MS = 3000;
    private static final int  JUMP_THRESHOLD = 3;

    private static final int PROTO_BLOCK = 0;
    private static final int PROTO_WEB = 1;
    private static final int PROTO_EXTERNAL = 2;

    private long mLastBackTime = 0;
    private String mLastRecordedUrl = "";

    private static boolean sSoundMuted = false;

    private static final int REQ_MEDIA_PERMISSIONS = 4101;
    private PermissionRequest mPendingPermission;
    private List<String> mPendingGrant;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        ScreenshotGuard.apply(this);

        setContentView(R.layout.activity_main);

        muteSoundIfNeeded();

        DownloadManager.get().init(getApplicationContext());

        checkClipboardPermission();

        mUrlBar    = (EditText) findViewById(R.id.url_bar);
        mProgress  = (ProgressBar) findViewById(R.id.progress);
        mWebView   = (ScrollWebView) findViewById(R.id.webview);
        mTopBar    = (LinearLayout) findViewById(R.id.top_bar);
        mBottomBar = (LinearLayout) findViewById(R.id.bottom_bar);

        configureWebView();
        setupBars();
        setupKeyboardAdjust();
        applyCutoutMargins();

        findViewById(R.id.downloads).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, DownloadActivity.class));
            }
        });

        findViewById(R.id.settings).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, SettingsActivity.class));
            }
        });

        findViewById(R.id.logo).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, LogActivity.class));
            }
        });

        mUrlBar.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_GO
                        || actionId == EditorInfo.IME_ACTION_DONE
                        || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER)) {
                    navigate(mUrlBar.getText().toString());
                    return true;
                }
                return false;
            }
        });

        findViewById(R.id.btn_go).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                navigate(mUrlBar.getText().toString());
            }
        });

        navigate(Prefs.getHomeUrl(this));
    }

    // ---------------- 剪贴板权限引导 ----------------

    private void checkClipboardPermission() {
        boolean hasAccess = FakeMediaManager.hasStorageAccess(this);
        if (!Prefs.getBool(this, Prefs.CLIPBOARD_PERM_PROMPTED, false)) {
            Prefs.setBool(this, Prefs.CLIPBOARD_PERM_PROMPTED, true);
            if (!hasAccess) {
                new AlertDialog.Builder(this)
                    .setTitle("伪装素材权限")
                    .setMessage("为了让您自定义伪装内容，需要「所有文件访问」权限。\n\n" +
                        "素材目录：\n" + FakeMediaManager.DIR_PATH + "\n\n" +
                        "· 摄像头：camera.jpg / camera.mp4\n" +
                        "· 麦克风：mic.mp3 / mic.m4a\n" +
                        "· 文件上传：upload.pdf 等\n\n" +
                        "未授权时使用内置默认伪装画面与静音。")
                    .setPositiveButton("去授权",
                        new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int w) {
                                d.dismiss();
                                FakeMediaManager.requestAccess(MainActivity.this);
                            }
                        })
                    .setNegativeButton("稍后", null)
                    .show();
            } else {
                ClipboardFakeManager.ensureFileExists();
                FakeMediaManager.ensureDir();
            }
        } else if (hasAccess) {
            ClipboardFakeManager.ensureFileExists();
            FakeMediaManager.ensureDir();
        }
    }

    private boolean hasAppPermission(String perm) {
        try {
            return ContextCompat.checkSelfPermission(this, perm)
                == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable t) {
            return false;
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 3101) {
            FakeMediaManager.ensureDir();
            ClipboardFakeManager.ensureFileExists();
            return;
        }
        if (requestCode != REQ_MEDIA_PERMISSIONS) return;
        final PermissionRequest req = mPendingPermission;
        final List<String> grant = mPendingGrant;
        mPendingPermission = null;
        mPendingGrant = null;
        if (req == null) return;

        boolean allGranted = grantResults != null && grantResults.length > 0;
        if (grantResults != null) {
            for (int i = 0; i < grantResults.length; i++) {
                if (grantResults[i] != PackageManager.PERMISSION_GRANTED) allGranted = false;
            }
        }
        try {
            if (allGranted && grant != null) {
                req.grant(grant.toArray(new String[0]));
                record("permission", "已放行 WebView 权限: " + grant);
            } else {
                req.deny();
                record("permission", "系统未授权摄像头/麦克风");
                Toast.makeText(this, "未授予摄像头/麦克风权限，已拦截", Toast.LENGTH_SHORT).show();
            }
        } catch (Throwable ignored) {}
    }

    // ---------------- 静音 ----------------

    private void muteSoundIfNeeded() {
        if (!Prefs.getBool(this, Prefs.GUARD_MUTE, true)) return;
        if (sSoundMuted) return;
        sSoundMuted = true;
        try {
            AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (am == null) return;
            am.setStreamVolume(AudioManager.STREAM_MUSIC, 0, 0);
            am.setStreamVolume(AudioManager.STREAM_SYSTEM, 0, 0);
        } catch (Throwable ignored) {}
    }

    // ---------------- 生命周期 ----------------

    @Override
    protected void onResume() {
        super.onResume();
        ScreenshotGuard.apply(this);
        muteSoundIfNeeded();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        ImmersiveUtil.apply(this);
        ScreenshotGuard.apply(this);
    }

    // ---------------- 顶栏 / 底栏 ----------------

    private void setupBars() {
        mTopBar.post(new Runnable() {
            @Override
            public void run() {
                mTopHiddenX = mTopBar.getWidth() + dp(60);
                mTopBar.setTranslationX(0);
                mTopVisible = true;
                mTopBar.setAlpha(0f);
                mTopBar.animate().alpha(1f).setDuration(460).start();
            }
        });
        mBottomBar.post(new Runnable() {
            @Override
            public void run() {
                mBottomHiddenY = mBottomBar.getHeight() + dp(40);
                mBottomBar.setTranslationY(dp(24));
                mBottomBar.setAlpha(0f);
                mBottomVisible = true;
                mBottomBar.animate()
                    .alpha(1f)
                    .translationY(0)
                    .setDuration(460)
                    .start();
            }
        });
    }

    private void showTopBar() {
        if (mTopBar == null || mTopVisible) return;
        mTopVisible = true;
        mTopBar.animate()
            .translationX(0)
            .setDuration(520)
            .setInterpolator(new OvershootInterpolator(1.6f))
            .start();
    }

    private void hideTopBar() {
        if (mTopBar == null || !mTopVisible) return;
        mTopVisible = false;
        if (mTopHiddenX == 0) mTopHiddenX = mTopBar.getWidth() + dp(60);
        mTopBar.animate()
            .translationX(mTopHiddenX)
            .setDuration(380)
            .setInterpolator(new AccelerateInterpolator())
            .start();
    }

    private void showBottomBar() {
        if (mBottomBar == null || mBottomVisible) return;
        mBottomVisible = true;
        animateBottomBar();
    }

    private void hideBottomBar() {
        if (mBottomBar == null || !mBottomVisible) return;
        mBottomVisible = false;
        animateBottomBar();
    }

    private void animateBottomBar() {
        int target;
        long dur;
        if (mBottomVisible) {
            target = -mKeyboardOffset;
            dur = 520;
        } else {
            if (mBottomHiddenY == 0) mBottomHiddenY = mBottomBar.getHeight() + dp(40);
            target = mBottomHiddenY;
            dur = 380;
        }
        mBottomBar.animate()
            .translationY(target)
            .setDuration(dur)
            .setInterpolator(mBottomVisible
                ? new OvershootInterpolator(1.6f)
                : new AccelerateInterpolator())
            .start();
    }

    private int dp(int v) {
        return (int) TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    // ---------------- 刘海屏安全区 ----------------

    @SuppressLint("NewApi")
    private void applyCutoutMargins() {
        if (Build.VERSION.SDK_INT < 28) return;
        getWindow().getDecorView().setOnApplyWindowInsetsListener(
            new View.OnApplyWindowInsetsListener() {
                @Override
                public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                    int safeTop = 0;
                    int safeBottom = 0;
                    try {
                        DisplayCutout cutout = insets.getDisplayCutout();
                        if (cutout != null) {
                            safeTop = cutout.getSafeInsetTop();
                            safeBottom = cutout.getSafeInsetBottom();
                        }
                    } catch (Throwable ignored) {}
                    applyBarMargins(safeTop, safeBottom);
                    return insets;
                }
            });
        getWindow().getDecorView().requestApplyInsets();
    }

    private void applyBarMargins(int safeTop, int safeBottom) {
        if (mTopBar != null) {
            ViewGroup.MarginLayoutParams lp =
                (ViewGroup.MarginLayoutParams) mTopBar.getLayoutParams();
            int want = dp(10) + safeTop;
            if (lp.topMargin != want) {
                lp.topMargin = want;
                mTopBar.setLayoutParams(lp);
            }
        }
        if (mBottomBar != null) {
            ViewGroup.MarginLayoutParams lp =
                (ViewGroup.MarginLayoutParams) mBottomBar.getLayoutParams();
            int want = dp(10) + safeBottom;
            if (lp.bottomMargin != want) {
                lp.bottomMargin = want;
                mBottomBar.setLayoutParams(lp);
            }
        }
    }

    // ---------------- 音量键 ----------------

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_VOLUME_UP) {
            if (!mTopVisible)    showTopBar();
            if (!mBottomVisible) showBottomBar();
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
            if (mTopVisible)    hideTopBar();
            if (mBottomVisible) hideBottomBar();
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    public boolean onKeyUp(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_VOLUME_UP
                || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
            return true;
        }
        return super.onKeyUp(keyCode, event);
    }

    // ---------------- 键盘避让 ----------------

    private void setupKeyboardAdjust() {
        final View decor = getWindow().getDecorView();
        decor.getViewTreeObserver().addOnGlobalLayoutListener(
            new ViewTreeObserver.OnGlobalLayoutListener() {
                @Override
                public void onGlobalLayout() {
                    Rect r = new Rect();
                    decor.getWindowVisibleDisplayFrame(r);
                    int screenH = decor.getRootView().getHeight();
                    int keypadH = screenH - r.bottom;
                    int newOffset = keypadH > screenH * 0.15f ? keypadH + dp(16) : 0;
                    if (newOffset == mKeyboardOffset) return;
                    mKeyboardOffset = newOffset;
                    if (mBottomVisible) {
                        mBottomBar.animate()
                            .translationY(-mKeyboardOffset)
                            .setDuration(150)
                            .start();
                    }
                }
            });
    }

    // ---------------- WebView ----------------

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    private void configureWebView() {
        WebSettings s = mWebView.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(false);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setSaveFormData(false);
        s.setSavePassword(false);
        s.setSupportMultipleWindows(false);
        s.setJavaScriptCanOpenWindowsAutomatically(false);
        s.setMediaPlaybackRequiresUserGesture(true);
        s.setGeolocationEnabled(false);
        s.setDefaultTextEncodingName("UTF-8");

        if (Build.VERSION.SDK_INT >= 16) {
            s.setAllowFileAccessFromFileURLs(false);
            s.setAllowUniversalAccessFromFileURLs(false);
        }
        if (Build.VERSION.SDK_INT >= 21) {
            s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        }

        IncognitoManager.applyToWebView(mWebView);
        try { mWebView.setBackgroundColor(0x00000000); } catch (Throwable ignored) {}

        mWebView.setVerticalScrollBarEnabled(true);
        mWebView.setHorizontalScrollBarEnabled(false);
        mWebView.setLongClickable(true);
        mWebView.setHapticFeedbackEnabled(false);
        mWebView.addJavascriptInterface(new JsBridge(this), "SecBrowserBridge");

        mWebView.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                if (event.getAction() == MotionEvent.ACTION_DOWN) {
                    mLastTouchTime = System.currentTimeMillis();
                }
                return false;
            }
        });

        CookieManager cm = CookieManager.getInstance();
        if (cm != null) {
            cm.setAcceptCookie(true);
            if (Build.VERSION.SDK_INT >= 21) {
                cm.setAcceptThirdPartyCookies(mWebView, false);
            }
        }

        mWebView.setDownloadListener(new DownloadListener() {
            @Override
            public void onDownloadStart(String url, String userAgent,
                                        String contentDisposition,
                                        String mimetype, long contentLength) {
                String fn = URLUtil.guessFileName(url, contentDisposition, mimetype);
                if (fn == null || !fn.toLowerCase().endsWith(".apk")) {
                    Toast.makeText(MainActivity.this,
                        "仅支持下载 APK 文件", Toast.LENGTH_SHORT).show();
                    return;
                }
                DownloadManager.get().init(getApplicationContext());
                DownloadManager.get().start(url, fn, userAgent);
                startActivity(new Intent(MainActivity.this, DownloadActivity.class));
            }
        });

        mWebView.setWebViewClient(new WebViewClient() {

            @Override
            public void onPageStarted(WebView view, String url, Bitmap favicon) {
                super.onPageStarted(view, url, favicon);
                mUrlBar.setText(url);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                mUrlBar.setText(url);
                recordPage(url);
                injectGuard(view);
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                if (Build.VERSION.SDK_INT < 21) return false;
                String url = request.getUrl().toString();
                boolean isMain = true;
                try { isMain = request.isForMainFrame(); } catch (Throwable ignored) {}
                if (!isMain) return false;
                return handleNavigation(url);
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return handleNavigation(url);
            }

            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                if (Build.VERSION.SDK_INT < 21) return null;
                try {
                    return handleIntercept(request);
                } catch (Throwable t) {
                    return null;
                }
            }
        });

        mWebView.setWebChromeClient(new WebChromeClient() {

            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                mProgress.setProgress(newProgress);
                if (newProgress < 100) mProgress.setVisibility(View.VISIBLE);
                else mProgress.setVisibility(View.GONE);
            }

            @Override
            public void onPermissionRequest(final PermissionRequest request) {
                if (request == null) return;
                try {
                    String[] res = request.getResources();
                    if (res == null || res.length == 0) { request.deny(); return; }

                    int camMode = Prefs.getCameraMode(MainActivity.this);
                    int micMode = Prefs.getMicMode(MainActivity.this);
                    boolean permGuard = Prefs.getBool(MainActivity.this, Prefs.GUARD_PERMISSION, true);

                    List<String> grant = new ArrayList<String>();
                    List<String> missing = new ArrayList<String>();

                    for (int i = 0; i < res.length; i++) {
                        String r = res[i];
                        if (PermissionRequest.RESOURCE_VIDEO_CAPTURE.equals(r)) {
                            if (camMode == Prefs.MODE_ALLOW && !grant.contains(r)) {
                                grant.add(r);
                                if (!hasAppPermission(Manifest.permission.CAMERA)) {
                                    missing.add(Manifest.permission.CAMERA);
                                }
                            }
                        } else if (PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(r)) {
                            if (micMode == Prefs.MODE_ALLOW && !grant.contains(r)) {
                                grant.add(r);
                                if (!hasAppPermission(Manifest.permission.RECORD_AUDIO)) {
                                    missing.add(Manifest.permission.RECORD_AUDIO);
                                }
                            }
                        } else {
                            if (!permGuard && !grant.contains(r)) grant.add(r);
                        }
                    }

                    if (grant.isEmpty()) {
                        request.deny();
                        record("permission", "WebView 权限请求被拒绝");
                        return;
                    }
                    if (!missing.isEmpty()) {
                        mPendingPermission = request;
                        mPendingGrant = new ArrayList<String>(grant);
                        try {
                            ActivityCompat.requestPermissions(MainActivity.this,
                                missing.toArray(new String[0]), REQ_MEDIA_PERMISSIONS);
                        } catch (Throwable t) {
                            mPendingPermission = null;
                            mPendingGrant = null;
                            request.deny();
                        }
                        return;
                    }
                    request.grant(grant.toArray(new String[0]));
                    record("permission", "已放行 WebView 权限: " + grant);
                } catch (Throwable t) {
                    try { request.deny(); } catch (Throwable ignored) {}
                }
            }

            @Override
            public boolean onShowFileChooser(WebView webView,
                                             android.webkit.ValueCallback<Uri[]> cb,
                                             FileChooserParams params) {
                int mode = Prefs.getUploadMode(MainActivity.this);
                if (mode == Prefs.MODE_ALLOW) {
                    return false;
                }
                if (mode == Prefs.MODE_FAKE) {
                    Uri fake = FakeMediaManager.prepareUploadUri(getApplicationContext());
                    if (fake != null) {
                        if (cb != null) {
                            try { cb.onReceiveValue(new Uri[]{fake}); } catch (Throwable ignored) {}
                        }
                        record("file", "已返回伪装文件: " + FakeMediaManager.uploadName());
                        return true;
                    }
                    if (cb != null) {
                        try { cb.onReceiveValue(null); } catch (Throwable ignored) {}
                    }
                    record("file", "未找到 upload.* 伪装文件，已拦截");
                    Toast.makeText(MainActivity.this,
                        "未找到伪装文件：/storage/emulated/0/secbrowser/upload.*",
                        Toast.LENGTH_LONG).show();
                    return true;
                }
                if (cb != null) {
                    try { cb.onReceiveValue(null); } catch (Throwable ignored) {}
                }
                record("file", "网页尝试调起文件选择");
                return true;
            }

            @Override
            public boolean onCreateWindow(WebView view, boolean isDialog,
                                          boolean isUserGesture,
                                          android.os.Message resultMsg) {
                record("jump", "拦截 window.open / 新窗口"
                    + (isUserGesture ? " (用户手势)" : " (脚本)"));
                return false;
            }

            @Override
            public boolean onJsAlert(WebView view, String url, String message,
                                     android.webkit.JsResult result) {
                record("jump", "拦截 alert: " + message);
                if (result != null) result.cancel();
                return true;
            }

            @Override
            public boolean onJsConfirm(WebView view, String url, String message,
                                       android.webkit.JsResult result) {
                record("jump", "拦截 confirm: " + message);
                if (result != null) result.cancel();
                return true;
            }

            @Override
            public boolean onJsPrompt(WebView view, String url, String message,
                                      String defaultValue,
                                      android.webkit.JsPromptResult result) {
                record("jump", "拦截 prompt: " + message);
                if (result != null) result.cancel();
                return true;
            }

            @Override
            public boolean onJsBeforeUnload(WebView view, String url, String message,
                                            android.webkit.JsResult result) {
                if (result != null) result.confirm();
                return true;
            }
        });
    }

    // ---------------- 浏览记录 ----------------

    private void recordPage(String url) {
        if (url == null || url.length() == 0) return;
        if (url.equals(mLastRecordedUrl)) return;
        mLastRecordedUrl = url;

        if (Prefs.isWhitelisted(this, url)) return;
        if (url.startsWith("about:") || url.startsWith("data:")) return;

        String host = "";
        try { host = new URL(url).getHost(); } catch (Throwable ignored) {}
        if (host == null) host = "";

        BlockLog log = new BlockLog("page", url, host,
            System.currentTimeMillis(), "allow");
        BlockLog.add(getApplicationContext(), log);
    }

    // ---------------- HTML 早期注入 ----------------

    private WebResourceResponse handleIntercept(WebResourceRequest request) {
        String url = request.getUrl().toString();
        if (Prefs.isWhitelisted(this, url)) return null;

        String method = request.getMethod();
        if (method == null || !"GET".equalsIgnoreCase(method)) return null;

        if (!url.startsWith("http://") && !url.startsWith("https://")) return null;

        Map<String, String> reqHeaders = request.getRequestHeaders();
        String accept = null;
        if (reqHeaders != null) {
            accept = reqHeaders.get("Accept");
            if (accept == null) accept = reqHeaders.get("accept");
        }
        if (accept != null && !accept.contains("text/html") && !accept.contains("*/*")) {
            return null;
        }

        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(15000);
            conn.setInstanceFollowRedirects(false);

            if (reqHeaders != null) {
                for (Map.Entry<String, String> e : reqHeaders.entrySet()) {
                    String k = e.getKey();
                    String v = e.getValue();
                    if (k == null || v == null) continue;
                    String lk = k.toLowerCase();
                    if (lk.equals("accept-encoding")) continue;
                    if (lk.equals("host")) continue;
                    if (lk.equals("connection")) continue;
                    if (lk.equals("content-length")) continue;
                    try { conn.setRequestProperty(k, v); } catch (Throwable ignored) {}
                }
            }

            String cookies = CookieManager.getInstance().getCookie(url);
            if (cookies != null) conn.setRequestProperty("Cookie", cookies);

            int code = conn.getResponseCode();

            Map<String, List<String>> headers = conn.getHeaderFields();
            if (headers != null) {
                for (Map.Entry<String, List<String>> e : headers.entrySet()) {
                    String k = e.getKey();
                    if (k == null) continue;
                    if (k.equalsIgnoreCase("Set-Cookie")) {
                        List<String> vals = e.getValue();
                        if (vals != null) {
                            for (String sc : vals) {
                                try { CookieManager.getInstance().setCookie(url, sc); }
                                catch (Throwable ignored) {}
                            }
                        }
                    }
                }
            }

            if (code != 200) return null;

            String contentType = conn.getContentType();
            if (contentType == null) return null;
            String lct = contentType.toLowerCase();
            if (!lct.contains("text/html") && !lct.contains("application/xhtml")) return null;

            String encHeader = conn.getContentEncoding();
            InputStream in;
            if (encHeader != null && encHeader.toLowerCase().contains("gzip")) {
                in = new java.util.zip.GZIPInputStream(conn.getInputStream());
            } else if (encHeader != null && encHeader.toLowerCase().contains("deflate")) {
                in = new java.util.zip.InflaterInputStream(conn.getInputStream());
            } else {
                in = conn.getInputStream();
            }

            byte[] body = readAll(in);
            in.close();

            String charset = "UTF-8";
            int ci = lct.indexOf("charset=");
            if (ci >= 0) {
                charset = contentType.substring(ci + 8).trim();
                int semi = charset.indexOf(";");
                if (semi > 0) charset = charset.substring(0, semi).trim();
                charset = charset.replace("\"", "");
            }

            String html = new String(body, charset);
            String injected = injectIntoHtml(html);

            Map<String, String> respHeaders = new HashMap<String, String>();
            respHeaders.put("Access-Control-Allow-Origin", "*");

            return new WebResourceResponse("text/html", charset,
                200, "OK", respHeaders,
                new ByteArrayInputStream(injected.getBytes(charset)));
        } catch (Throwable t) {
            return null;
        } finally {
            if (conn != null) {
                try { conn.disconnect(); } catch (Throwable ignored) {}
            }
        }
    }

    private byte[] readAll(InputStream in) throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        int total = 0;
        final int MAX = 2 * 1024 * 1024;
        while ((n = in.read(buf)) > 0) {
            total += n;
            if (total > MAX) {
                throw new Exception("HTML 超过 2MB 上限");
            }
            bos.write(buf, 0, n);
        }
        return bos.toByteArray();
    }

    private String injectIntoHtml(String html) {
        boolean r = Prefs.getBool(this, Prefs.GUARD_CLIPBOARD_READ,   true);
        boolean w = Prefs.getBool(this, Prefs.GUARD_CLIPBOARD_WRITE,  true);
        int camMode = Prefs.getCameraMode(this);
        int micMode = Prefs.getMicMode(this);
        boolean s = Prefs.getBool(this, Prefs.GUARD_CLIPBOARD_STRICT, true);
        boolean h = Prefs.getBool(this, Prefs.GUARD_HISTORY,          true);
        boolean x = Prefs.getBool(this, Prefs.GUARD_XSS,              true);
        String rulesJson = XssRuleManager.buildRulesJson(this);
        int readMode = Prefs.getClipboardReadMode(this);
        int writeMode = Prefs.getClipboardWriteMode(this);
        String fakePool = ClipboardFakeManager.buildJsonArray();
        boolean webRtc = Prefs.getBool(this, Prefs.GUARD_WEBRTC,         true);
        boolean sw     = Prefs.getBool(this, Prefs.GUARD_SERVICE_WORKER, true);
        boolean ws     = Prefs.getBool(this, Prefs.GUARD_WEBSOCKET,      false);
        boolean wt     = Prefs.getBool(this, Prefs.GUARD_WEBTORRENT,     true);
        boolean sb     = Prefs.getBool(this, Prefs.GUARD_SEND_BEACON,    true);
        boolean pHttp  = Prefs.getBool(this, Prefs.PROTO_HTTP,  true);
        boolean pHttps = Prefs.getBool(this, Prefs.PROTO_HTTPS, true);
        boolean pWs    = Prefs.getBool(this, Prefs.PROTO_WS,    true);
        boolean pWss   = Prefs.getBool(this, Prefs.PROTO_WSS,   true);

        String script = "<script>" +
            JsGuard.buildScript(r, w, camMode, micMode, s, h, x, rulesJson,
                readMode, writeMode, fakePool,
                webRtc, sw, ws, wt, sb,
                pHttp, pHttps, pWs, pWss,
                FakeMediaManager.cameraKind(), FakeMediaManager.cameraMime(),
                FakeMediaManager.cameraBase64(), FakeMediaManager.micBase64()) +
            "</script>";

        String[] anchors = {"<head>", "<HEAD>", "<html>", "<HTML>"};
        for (String anchor : anchors) {
            int idx = html.indexOf(anchor);
            if (idx >= 0) {
                int end = html.indexOf(">", idx);
                if (end > 0) {
                    return html.substring(0, end + 1) + script + html.substring(end + 1);
                }
            }
        }
        return script + html;
    }

    // ---------------- 跳转拦截 ----------------

    private boolean handleNavigation(String url) {
        if (url == null) return true;

        // 协议检查必须放在白名单之前：白名单只应跳过网页防护，
        // 不能绕过协议开关，尤其不能让白名单站点触发 intent:// 等外部应用。
        int action = resolveProtocol(url);
        if (action == PROTO_BLOCK) {
            record("jump", "拦截协议: " + shortUrl(url));
            return true;
        }
        if (action == PROTO_EXTERNAL) {
            showExternalProtocolDialog(url);
            return true;
        }

        if (Prefs.isWhitelisted(this, url)) return false;

        String lower = url.toLowerCase(Locale.US);
        if (lower.endsWith(".apk") || lower.contains(".apk?")) {
            return false;
        }

        long now = System.currentTimeMillis();
        if (now - mLastTouchTime < 1500) return false;

        String mode = Prefs.getString(this, Prefs.JUMP_MODE, "block");
        if ("allow".equals(mode)) return false;

        boolean burst = registerJumpAttempt();

        if ("ask".equals(mode)) {
            if (burst) {
                record("jump", "检测到频繁跳转，已自动拦截: " + url);
                return true;
            }
            showJumpDialog(url);
            return true;
        }

        if (burst) {
            record("jump", "检测到频繁跳转，已拦截: " + url);
        } else {
            record("jump", "拦截强制跳转: " + url);
        }
        return true;
    }

    /**
     * 返回：
     * PROTO_BLOCK    - 直接拦截
     * PROTO_WEB      - 交给 WebView 加载（http/https）
     * PROTO_EXTERNAL - 用户确认后交给外部应用
     */
    private int resolveProtocol(String url) {
        String lower = url.toLowerCase(Locale.US);

        if (lower.startsWith("http://")) {
            return Prefs.getBool(this, Prefs.PROTO_HTTP, true) ? PROTO_WEB : PROTO_BLOCK;
        }
        if (lower.startsWith("https://")) {
            return Prefs.getBool(this, Prefs.PROTO_HTTPS, true) ? PROTO_WEB : PROTO_BLOCK;
        }

        // ws/wss 不能作为主文档加载；WebSocket 本身由 JsGuard 的协议开关控制。
        if (lower.startsWith("ws://") || lower.startsWith("wss://")) {
            return PROTO_BLOCK;
        }

        if (lower.startsWith("ftp://")) {
            return Prefs.getBool(this, Prefs.PROTO_FTP, false) ? PROTO_EXTERNAL : PROTO_BLOCK;
        }
        if (lower.startsWith("tel:")) {
            return Prefs.getBool(this, Prefs.PROTO_TEL, false) ? PROTO_EXTERNAL : PROTO_BLOCK;
        }
        if (lower.startsWith("mailto:")) {
            return Prefs.getBool(this, Prefs.PROTO_MAILTO, false) ? PROTO_EXTERNAL : PROTO_BLOCK;
        }
        if (lower.startsWith("sms:") || lower.startsWith("smsto:")) {
            return Prefs.getBool(this, Prefs.PROTO_SMS, false) ? PROTO_EXTERNAL : PROTO_BLOCK;
        }
        if (lower.startsWith("geo:")) {
            return Prefs.getBool(this, Prefs.PROTO_GEO, false) ? PROTO_EXTERNAL : PROTO_BLOCK;
        }
        if (lower.startsWith("market://")) {
            return Prefs.getBool(this, Prefs.PROTO_MARKET, false) ? PROTO_EXTERNAL : PROTO_BLOCK;
        }
        if (lower.startsWith("intent://")) {
            return Prefs.getBool(this, Prefs.PROTO_INTENT, false) ? PROTO_EXTERNAL : PROTO_BLOCK;
        }

        // file/content/javascript/data/blob/about 等一律拦截
        return PROTO_BLOCK;
    }

    private void showExternalProtocolDialog(final String url) {
        if (isFinishing()) return;
        if (mExternalDialogShowing) {
            record("external", "忽略重复外部协议请求: " + shortUrl(url));
            return;
        }
        mExternalDialogShowing = true;

        String scheme = "";
        try { scheme = Uri.parse(url).getScheme(); } catch (Throwable ignored) {}
        final String label = externalSchemeLabel(scheme);
        new AlertDialog.Builder(this)
            .setTitle("打开外部应用？")
            .setMessage("网页请求使用「" + label + "」\n\n" + url +
                "\n\n仅在确认来源可信时继续。")
            .setPositiveButton("打开", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) {
                    d.dismiss();
                    openExternalProtocol(url);
                }
            })
            .setNegativeButton("取消", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) {
                    d.dismiss();
                    record("external", "用户取消外部协议: " + shortUrl(url));
                }
            })
            .setOnDismissListener(new DialogInterface.OnDismissListener() {
                @Override public void onDismiss(DialogInterface d) {
                    mExternalDialogShowing = false;
                }
            })
            .show();
    }

    private String externalSchemeLabel(String scheme) {
        if (scheme == null) return "外部应用";
        String s = scheme.toLowerCase(Locale.US);
        if (s.equals("tel")) return "拨号盘";
        if (s.equals("mailto")) return "邮件应用";
        if (s.equals("sms") || s.equals("smsto")) return "短信应用";
        if (s.equals("geo")) return "地图应用";
        if (s.equals("market")) return "应用商店";
        if (s.equals("ftp")) return "FTP 链接";
        if (s.equals("intent")) return "其他应用";
        return "外部应用";
    }

    private void openExternalProtocol(String url) {
        try {
            Uri uri = Uri.parse(url);
            String scheme = uri.getScheme() == null
                ? "" : uri.getScheme().toLowerCase(Locale.US);
            Intent intent;
            if ("intent".equals(scheme)) {
                intent = Intent.parseUri(url, Intent.URI_INTENT_SCHEME);
            } else if ("tel".equals(scheme)) {
                intent = new Intent(Intent.ACTION_DIAL, uri);
            } else {
                intent = new Intent(Intent.ACTION_VIEW, uri);
            }
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
            record("external", "已打开外部协议: " + shortUrl(url));
        } catch (Throwable t) {
            Toast.makeText(this, "未找到可处理该协议的应用", Toast.LENGTH_SHORT).show();
            record("external", "外部协议打开失败: " + shortUrl(url));
        }
    }

    private String shortUrl(String url) {
        if (url == null) return "";
        if (url.length() <= 60) return url;
        return url.substring(0, 60) + "…";
    }

    private boolean registerJumpAttempt() {
        long now = System.currentTimeMillis();
        List<Long> kept = new ArrayList<Long>();
        for (int i = 0; i < mJumpAttempts.size(); i++) {
            long t = mJumpAttempts.get(i).longValue();
            if (now - t <= JUMP_WINDOW_MS) kept.add(Long.valueOf(t));
        }
        mJumpAttempts.clear();
        mJumpAttempts.addAll(kept);
        mJumpAttempts.add(Long.valueOf(now));
        return mJumpAttempts.size() >= JUMP_THRESHOLD;
    }

    private void showJumpDialog(final String url) {
        if (isFinishing()) return;
        new AlertDialog.Builder(this)
            .setTitle("是否跳转到其他页面？")
            .setMessage(url)
            .setPositiveButton("跳转", new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface d, int w) {
                    d.dismiss();
                    mJumpAttempts.clear();
                    mWebView.loadUrl(url);
                }
            })
            .setNegativeButton("取消", new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface d, int w) {
                    d.dismiss();
                    record("jump", "用户取消跳转: " + url);
                }
            })
            .show();
    }

    // ---------------- 其它 ----------------

    private void injectGuard(WebView view) {
        if (Prefs.isWhitelisted(this, view.getUrl())) return;
        boolean r = Prefs.getBool(this, Prefs.GUARD_CLIPBOARD_READ,   true);
        boolean w = Prefs.getBool(this, Prefs.GUARD_CLIPBOARD_WRITE,  true);
        int camMode = Prefs.getCameraMode(this);
        int micMode = Prefs.getMicMode(this);
        boolean s = Prefs.getBool(this, Prefs.GUARD_CLIPBOARD_STRICT, true);
        boolean h = Prefs.getBool(this, Prefs.GUARD_HISTORY,          true);
        boolean x = Prefs.getBool(this, Prefs.GUARD_XSS,              true);
        String rulesJson = XssRuleManager.buildRulesJson(this);
        int readMode = Prefs.getClipboardReadMode(this);
        int writeMode = Prefs.getClipboardWriteMode(this);
        String fakePool = ClipboardFakeManager.buildJsonArray();
        boolean webRtc = Prefs.getBool(this, Prefs.GUARD_WEBRTC,         true);
        boolean sw     = Prefs.getBool(this, Prefs.GUARD_SERVICE_WORKER, true);
        boolean ws     = Prefs.getBool(this, Prefs.GUARD_WEBSOCKET,      false);
        boolean wt     = Prefs.getBool(this, Prefs.GUARD_WEBTORRENT,     true);
        boolean sb     = Prefs.getBool(this, Prefs.GUARD_SEND_BEACON,    true);
        boolean pHttp  = Prefs.getBool(this, Prefs.PROTO_HTTP,  true);
        boolean pHttps = Prefs.getBool(this, Prefs.PROTO_HTTPS, true);
        boolean pWs    = Prefs.getBool(this, Prefs.PROTO_WS,    true);
        boolean pWss   = Prefs.getBool(this, Prefs.PROTO_WSS,   true);

        String js = JsGuard.buildScript(r, w, camMode, micMode, s, h, x, rulesJson,
            readMode, writeMode, fakePool,
            webRtc, sw, ws, wt, sb,
            pHttp, pHttps, pWs, pWss,
            FakeMediaManager.cameraKind(), FakeMediaManager.cameraMime(),
            FakeMediaManager.cameraBase64(), FakeMediaManager.micBase64());

        if (Build.VERSION.SDK_INT >= 19) {
            view.evaluateJavascript(js, null);
        } else {
            view.loadUrl("javascript:" + js);
        }
    }

    private void navigate(String input) {
        if (TextUtils.isEmpty(input)) return;
        input = input.trim();
        String url;
        String lowerInput = input.toLowerCase(Locale.US);
        if (lowerInput.contains("://")
                || lowerInput.startsWith("tel:")
                || lowerInput.startsWith("mailto:")
                || lowerInput.startsWith("sms:")
                || lowerInput.startsWith("smsto:")
                || lowerInput.startsWith("geo:")
                || lowerInput.startsWith("javascript:")
                || lowerInput.startsWith("data:")
                || lowerInput.startsWith("file:")
                || lowerInput.startsWith("content:")) {
            url = input;
        } else if (input.contains(".") && !input.contains(" ")) {
            url = "https://" + input;
        } else {
            url = Prefs.getSearchUrl(this) + Uri.encode(input);
        }

        int action = resolveProtocol(url);
        if (action == PROTO_BLOCK) {
            record("jump", "拦截协议: " + shortUrl(url));
            Toast.makeText(this, "该协议已被禁用", Toast.LENGTH_SHORT).show();
            return;
        }
        if (action == PROTO_EXTERNAL) {
            showExternalProtocolDialog(url);
            return;
        }

        mJumpAttempts.clear();
        mWebView.loadUrl(url);
    }

    private void record(String type, String detail) {
        String url = mWebView == null ? "" : mWebView.getUrl();
        if (url == null) url = "";
        BlockLog.add(getApplicationContext(),
            new BlockLog(type, url, detail, System.currentTimeMillis()));
    }

    public static class JsBridge {
        private final WeakReference<MainActivity> mRef;
        public JsBridge(MainActivity a) { mRef = new WeakReference<MainActivity>(a); }

        @JavascriptInterface
        public void onBlocked(final String type, final String detail) {
            final MainActivity a = mRef.get();
            if (a == null) return;
            a.mHandler.post(new Runnable() {
                @Override public void run() {
                    MainActivity act = mRef.get();
                    if (act == null) return;
                    act.record(type, detail);
                }
            });
        }
    }

    @Override
    public void onBackPressed() {
        if (mWebView == null) {
            super.onBackPressed();
            return;
        }

        if (!mWebView.canGoBack()) {
            super.onBackPressed();
            return;
        }

        boolean guard = Prefs.getBool(this, Prefs.GUARD_HISTORY, true);
        if (!guard) {
            mWebView.goBack();
            return;
        }

        long now = System.currentTimeMillis();
        if (now - mLastBackTime < 400) {
            return;
        }
        mLastBackTime = now;

        final String before = mWebView.getUrl();
        mWebView.goBack();

        mHandler.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (mWebView == null) return;
                String after = mWebView.getUrl();
                if (after == null || before == null) return;
                if (after.equals(before)) {
                    record("history", "返回被弹回，强制继续后退");
                    if (mWebView.canGoBack()) {
                        mWebView.goBack();
                    } else {
                        finish();
                    }
                }
            }
        }, 250);
    }

    @Override
    protected void onDestroy() {
        try {
            if (mWebView != null) {
                mWebView.loadUrl("about:blank");
                mWebView.stopLoading();
                mWebView.clearHistory();
                try { mWebView.clearCache(true); } catch (Throwable ignored) {}
                mWebView.destroy();
                mWebView = null;
            }
        } catch (Throwable ignored) {}

        try { IncognitoManager.clearCookies(); } catch (Throwable ignored) {}

        super.onDestroy();
    }
}