package com.dsh.todo;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Context;
import android.os.Build;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.ValueCallback;
import android.widget.Toast;

public class MainActivity extends Activity {
    private WebView web;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        web = new WebView(this);
        web.setBackgroundColor(0xFFF7F6F2);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(true);
        s.setAllowFileAccessFromFileURLs(true);
        s.setAllowUniversalAccessFromFileURLs(true);
        s.setSupportZoom(false);
        s.setBuiltInZoomControls(false);
        s.setTextZoom(100);
        web.setWebViewClient(new WebViewClient());
        web.addJavascriptInterface(new Bridge(), "NativeTodo");
        setContentView(web);
        web.loadUrl("file:///android_asset/index.html");
    }

    @Override
    public void onBackPressed() {
        web.evaluateJavascript(
            "(function(){var o=document.querySelector('.ovl.show');" +
            "if(o){o.classList.remove('show');return '1';}return '0';})()",
            new ValueCallback<String>() {
                @Override public void onReceiveValue(String value) {
                    if (!"\"1\"".equals(value)) finish();
                }
            });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (web != null) web.onResume();
        TodoWidget.refresh(this);
    }

    class Bridge {
        @JavascriptInterface
        public String load() {
            return getSharedPreferences("todo", MODE_PRIVATE).getString("data", "");
        }

        @JavascriptInterface
        public void save(String data, String summary) {
            getSharedPreferences("todo", MODE_PRIVATE).edit()
                    .putString("data", data)
                    .putString("summary", summary)
                    .commit();
            TodoWidget.refresh(MainActivity.this);
        }

        @JavascriptInterface
        public boolean pinWidget() {
            if (Build.VERSION.SDK_INT < 26) return false;
            try {
                AppWidgetManager m = AppWidgetManager.getInstance(MainActivity.this);
                Boolean supported = (Boolean) AppWidgetManager.class
                        .getMethod("isRequestPinAppWidgetSupported").invoke(m);
                if (supported == null || !supported.booleanValue()) return false;
                ComponentName cn = new ComponentName(MainActivity.this, TodoWidget.class);
                Boolean ok = (Boolean) AppWidgetManager.class.getMethod("requestPinAppWidget",
                        ComponentName.class, Bundle.class, android.app.PendingIntent.class)
                        .invoke(m, cn, null, null);
                return ok != null && ok.booleanValue();
            } catch (Exception e) {
                return false;
            }
        }

        @JavascriptInterface
        public String widgetInfo() {
            AppWidgetManager m = AppWidgetManager.getInstance(MainActivity.this);
            int count = m.getAppWidgetIds(new ComponentName(MainActivity.this, TodoWidget.class)).length;
            String data = getSharedPreferences("todo", MODE_PRIVATE).getString("data", "");
            String summary = getSharedPreferences("todo", MODE_PRIVATE).getString("summary", "");
            return "{\"count\":" + count + ",\"data\":" + data.length() + ",\"summary\":" + summary.length() + "}";
        }

        @JavascriptInterface
        public void refreshWidgets() {
            TodoWidget.refresh(MainActivity.this);
        }

        @JavascriptInterface
        public void copy(String text) {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("todo-backup", text));
        }

        @JavascriptInterface
        public void toast(final String msg) {
            runOnUiThread(new Runnable() {
                @Override public void run() {
                    Toast.makeText(MainActivity.this, msg, Toast.LENGTH_SHORT).show();
                }
            });
        }
    }
}
