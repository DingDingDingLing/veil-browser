package com.secbrowser.app;

import android.content.Context;
import android.util.AttributeSet;
import android.webkit.WebView;

public class ScrollWebView extends WebView {

    public interface OnScrollListener {
        void onScroll(int dy);
    }

    private OnScrollListener mListener;

    public ScrollWebView(Context c) { super(c); }
    public ScrollWebView(Context c, AttributeSet a) { super(c, a); }
    public ScrollWebView(Context c, AttributeSet a, int d) { super(c, a, d); }

    public void setOnScrollListener(OnScrollListener l) { mListener = l; }

    @Override
    protected void onScrollChanged(int l, int t, int oldl, int oldt) {
        super.onScrollChanged(l, t, oldl, oldt);
        if (mListener != null) mListener.onScroll(t - oldt);
    }
}
