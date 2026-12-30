package com.carl.gameranks;

import android.app.Activity;
import android.content.*;
import android.net.Uri;
import android.os.Bundle;
import android.webkit.*;
import android.widget.Toast;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;

public class MainActivity extends Activity {
    private static final String PAGE = "file:///android_asset/index.html";
    private static final String UPDATE_URL =
        "https://raw.githubusercontent.com/Kingspooky93/GameRanks/main/app/src/main/assets/index.html";
    private ValueCallback<Uri[]> picker;
    private WebView web;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        web = new WebView(this);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.addJavascriptInterface(this, "Android");
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (picker != null) picker.onReceiveValue(null);
                picker = callback;
                startActivityForResult(params.createIntent(), 1);
                return true;
            }
        });
        setContentView(web);
        loadPage();
        checkForUpdate();
    }

    private File cacheFile() { return new File(getFilesDir(), "index.html"); }

    private String readCache() {
        try {
            File f = cacheFile();
            if (!f.exists()) return null;
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            try (InputStream in = new FileInputStream(f)) {
                byte[] buf = new byte[8192]; int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            }
            String html = out.toString("UTF-8");
            return html.contains("Game rankings") ? html : null;
        } catch (Exception e) { return null; }
    }

    private void loadPage() {
        String cached = readCache();
        if (cached != null) web.loadDataWithBaseURL(PAGE, cached, "text/html", "UTF-8", PAGE);
        else web.loadUrl(PAGE);
    }

    private void checkForUpdate() {
        new Thread(() -> {
            try {
                HttpURLConnection c = (HttpURLConnection) new URL(UPDATE_URL).openConnection();
                c.setConnectTimeout(8000); c.setReadTimeout(8000);
                c.setRequestProperty("Cache-Control", "no-cache");
                if (c.getResponseCode() != 200) return;
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                try (InputStream in = c.getInputStream()) {
                    byte[] buf = new byte[8192]; int n;
                    while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                }
                String html = out.toString("UTF-8");
                if (!html.contains("Game rankings")) return;
                String cached = readCache();
                if (html.equals(cached)) return;
                try (FileOutputStream fos = new FileOutputStream(cacheFile())) {
                    fos.write(html.getBytes("UTF-8"));
                }
                runOnUiThread(() -> {
                    web.loadDataWithBaseURL(PAGE, html, "text/html", "UTF-8", PAGE);
                    Toast.makeText(this, "GameRanks updated", Toast.LENGTH_SHORT).show();
                });
            } catch (Exception ignored) { }
        }).start();
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        if (request == 1 && picker != null) {
            picker.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(result, data));
            picker = null;
        }
    }

    @JavascriptInterface
    public void share(String text) {
        Intent send = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text);
        startActivity(Intent.createChooser(send, "Share ranking"));
    }

    @JavascriptInterface
    public void copy(String text) {
        ClipboardManager board = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        board.setPrimaryClip(ClipData.newPlainText("ranking", text));
    }
}
