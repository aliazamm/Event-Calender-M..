package com.eventcalenderm.webviewapp;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.webkit.CookieManager;
import android.webkit.DownloadListener;
import android.webkit.JavascriptInterface;
import android.webkit.PermissionRequest;
import android.webkit.SslErrorHandler;
import android.webkit.SslError;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.Toast;
import android.graphics.Color;
import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Build;
import android.provider.Settings;
import android.view.KeyEvent;
import android.util.Base64;

import androidx.core.content.FileProvider;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity {
    private static final String HOME_URL =
        "https://script.google.com/macros/s/AKfycbx10qxP0XUh3Yke0J2pU2mmDeHxSpeC4UbhluBQv6OJeOeeDXTZDrGEjOkrD_QzdhDq/exec";
    private static final int FILE_CHOOSER_REQUEST = 1001;
    private static final int WEB_PERMISSION_REQUEST = 1002;
    private static final int CALL_PERMISSION_REQUEST = 1003;

    private WebView webView;
    private ProgressBar progressBar;
    private ValueCallback<Uri[]> filePathCallback;
    private PermissionRequest pendingWebPermission;
    private String pendingPhoneNumber;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        buildLayout();
        configureWebView();
        if (savedInstanceState == null || webView.restoreState(savedInstanceState) == null) {
            webView.loadUrl(HOME_URL);
        }
    }

    private void buildLayout() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.WHITE);

        LinearLayout toolbar = new LinearLayout(this);
        toolbar.setOrientation(LinearLayout.HORIZONTAL);
        toolbar.setPadding(4, 2, 4, 2);
        toolbar.setBackgroundColor(Color.rgb(18, 59, 104));

        Button home = toolbarButton("হোম");
        Button refresh = toolbarButton("রিফ্রেশ");
        Button share = toolbarButton("শেয়ার");
        toolbar.addView(home, new LinearLayout.LayoutParams(0, -2, 1));
        toolbar.addView(refresh, new LinearLayout.LayoutParams(0, -2, 1));
        toolbar.addView(share, new LinearLayout.LayoutParams(0, -2, 1));

        progressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setMax(100);
        progressBar.setVisibility(ProgressBar.GONE);
        webView = new WebView(this);

        root.addView(toolbar, new LinearLayout.LayoutParams(-1, -2));
        root.addView(progressBar, new LinearLayout.LayoutParams(-1, 3));
        root.addView(webView, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);

        home.setOnClickListener(v -> webView.loadUrl(HOME_URL));
        refresh.setOnClickListener(v -> webView.reload());
        share.setOnClickListener(v -> shareCurrentPage());
    }

    private Button toolbarButton(String label) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextColor(Color.WHITE);
        b.setAllCaps(false);
        b.setTextSize(13);
        b.setBackgroundColor(Color.TRANSPARENT);
        return b;
    }

    private void configureWebView() {
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(true);
        settings.setJavaScriptCanOpenWindowsAutomatically(true);
        settings.setSupportMultipleWindows(false);
        settings.setLoadWithOverviewMode(true);
        settings.setUseWideViewPort(true);
        settings.setBuiltInZoomControls(false);
        settings.setDisplayZoomControls(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);

        CookieManager cookies = CookieManager.getInstance();
        cookies.setAcceptCookie(true);
        cookies.setAcceptThirdPartyCookies(webView, true);

        // Bridge used only by the trusted Apps Script WebView page.
        webView.addJavascriptInterface(new AndroidPdfBridge(), "AndroidPdfShare");

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return handleUrl(request.getUrl());
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return handleUrl(Uri.parse(url));
            }

            @Override
            public void onReceivedSslError(WebView view, SslErrorHandler handler, SslError error) {
                handler.cancel();
                Toast.makeText(MainActivity.this, "নিরাপদ সংযোগ স্থাপন করা যায়নি।",
                    Toast.LENGTH_LONG).show();
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int value) {
                progressBar.setProgress(value);
                progressBar.setVisibility(value >= 100 ? ProgressBar.GONE : ProgressBar.VISIBLE);
            }

            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback,
                                              FileChooserParams params) {
                if (filePathCallback != null) filePathCallback.onReceiveValue(null);
                filePathCallback = callback;
                try {
                    startActivityForResult(params.createIntent(), FILE_CHOOSER_REQUEST);
                    return true;
                } catch (Exception e) {
                    filePathCallback = null;
                    Toast.makeText(MainActivity.this, "ফাইল নির্বাচন করা যাচ্ছে না।",
                        Toast.LENGTH_LONG).show();
                    return false;
                }
            }

            @Override
            public void onPermissionRequest(PermissionRequest request) {
                runOnUiThread(() -> requestWebPermissions(request));
            }
        });

        webView.setDownloadListener((url, userAgent, disposition, mimeType, length) ->
            downloadFile(url, userAgent, disposition, mimeType));
    }

    private class AndroidPdfBridge {
        @JavascriptInterface
        public void sharePdf(String base64Pdf, String fileName) {
            runOnUiThread(() -> {
                try {
                    if (base64Pdf == null || base64Pdf.isEmpty()) {
                        throw new IOException("PDF data পাওয়া যায়নি");
                    }
                    byte[] pdfBytes = Base64.decode(base64Pdf, Base64.DEFAULT);
                    if (pdfBytes.length < 1000) throw new IOException("PDF ফাইলটি অসম্পূর্ণ");

                    File folder = new File(getCacheDir(), "shared_pdfs");
                    if (!folder.exists() && !folder.mkdirs()) {
                        throw new IOException("অস্থায়ী ফোল্ডার তৈরি করা যায়নি");
                    }
                    String safeName = (fileName == null || fileName.trim().isEmpty())
                        ? "Information_Report.pdf" : fileName.replaceAll("[^A-Za-z0-9._-]", "_");
                    if (!safeName.toLowerCase().endsWith(".pdf")) safeName += ".pdf";

                    File pdfFile = new File(folder, safeName);
                    try (FileOutputStream out = new FileOutputStream(pdfFile)) {
                        out.write(pdfBytes);
                        out.flush();
                    }

                    Uri contentUri = FileProvider.getUriForFile(
                        MainActivity.this,
                        getPackageName() + ".fileprovider",
                        pdfFile
                    );

                    Intent send = new Intent(Intent.ACTION_SEND);
                    send.setType("application/pdf");
                    send.putExtra(Intent.EXTRA_STREAM, contentUri);
                    send.putExtra(Intent.EXTRA_SUBJECT, "Information Report");
                    send.putExtra(Intent.EXTRA_TEXT, "প্রতিবেদন");
                    send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    startActivity(Intent.createChooser(send, "PDF শেয়ার করুন"));
                } catch (Exception e) {
                    Toast.makeText(MainActivity.this,
                        "PDF Share করা যায়নি: " + e.getMessage(), Toast.LENGTH_LONG).show();
                }
            });
        }
    }

    private void requestWebPermissions(PermissionRequest request) {
        List<String> required = new ArrayList<>();
        for (String resource : request.getResources()) {
            if (PermissionRequest.RESOURCE_VIDEO_CAPTURE.equals(resource)
                    && Build.VERSION.SDK_INT >= 23
                    && checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                required.add(Manifest.permission.CAMERA);
            }
            if (PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(resource)
                    && Build.VERSION.SDK_INT >= 23
                    && checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                required.add(Manifest.permission.RECORD_AUDIO);
            }
        }
        if (!required.isEmpty() && Build.VERSION.SDK_INT >= 23) {
            pendingWebPermission = request;
            requestPermissions(required.toArray(new String[0]), WEB_PERMISSION_REQUEST);
        } else {
            grantWebResources(request);
        }
    }

    private void grantWebResources(PermissionRequest request) {
        List<String> granted = new ArrayList<>();
        for (String resource : request.getResources()) {
            if (PermissionRequest.RESOURCE_VIDEO_CAPTURE.equals(resource)
                    && (Build.VERSION.SDK_INT < 23 || checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)) {
                granted.add(resource);
            } else if (PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(resource)
                    && (Build.VERSION.SDK_INT < 23 || checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)) {
                granted.add(resource);
            }
        }
        if (granted.isEmpty()) request.deny();
        else request.grant(granted.toArray(new String[0]));
    }

    private boolean handleUrl(Uri uri) {
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase();
        if ("http".equals(scheme) || "https".equals(scheme)) {
            String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase();
            if (host.equals("script.google.com") || host.equals("script.googleusercontent.com")
                    || host.equals("accounts.google.com") || host.equals("google.com")
                    || host.endsWith(".google.com") || host.endsWith(".googleusercontent.com")) {
                return false;
            }
            openExternal(new Intent(Intent.ACTION_VIEW, uri));
            return true;
        }
        if ("tel".equals(scheme)) {
            pendingPhoneNumber = uri.getSchemeSpecificPart();
            if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission(Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.CALL_PHONE}, CALL_PERMISSION_REQUEST);
            } else placeCall();
            return true;
        }
        if ("intent".equals(scheme)) {
            try {
                Intent intent = Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME);
                intent.addCategory(Intent.CATEGORY_BROWSABLE);
                intent.setComponent(null);
                intent.setSelector(null);
                startActivity(intent);
            } catch (Exception ignored) { }
            return true;
        }
        if ("mailto".equals(scheme) || "sms".equals(scheme) || "smsto".equals(scheme)
                || "geo".equals(scheme) || "whatsapp".equals(scheme)) {
            openExternal(new Intent(Intent.ACTION_VIEW, uri));
            return true;
        }
        return true;
    }

    private void placeCall() {
        if (pendingPhoneNumber == null) return;
        try {
            startActivity(new Intent(Intent.ACTION_CALL, Uri.parse("tel:" + pendingPhoneNumber)));
        } catch (Exception e) {
            openExternal(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + pendingPhoneNumber)));
        }
        pendingPhoneNumber = null;
    }

    private void openExternal(Intent intent) {
        try { startActivity(intent); }
        catch (ActivityNotFoundException e) {
            Toast.makeText(this, "উপযুক্ত অ্যাপ পাওয়া যায়নি", Toast.LENGTH_SHORT).show();
        }
    }

    private void shareCurrentPage() {
        Intent share = new Intent(Intent.ACTION_SEND);
        share.setType("text/plain");
        share.putExtra(Intent.EXTRA_TEXT, webView.getUrl() == null ? HOME_URL : webView.getUrl());
        startActivity(Intent.createChooser(share, "লিংক শেয়ার করুন"));
    }

    private void downloadFile(String url, String userAgent, String disposition, String mimeType) {
        try {
            android.app.DownloadManager.Request request =
                new android.app.DownloadManager.Request(Uri.parse(url));
            String name = android.webkit.URLUtil.guessFileName(url, disposition, mimeType);
            request.setTitle(name);
            request.setNotificationVisibility(
                android.app.DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            if (userAgent != null) request.addRequestHeader("User-Agent", userAgent);
            String cookie = CookieManager.getInstance().getCookie(url);
            if (cookie != null) request.addRequestHeader("Cookie", cookie);
            request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name);
            android.app.DownloadManager dm =
                (android.app.DownloadManager) getSystemService(DOWNLOAD_SERVICE);
            dm.enqueue(request);
            Toast.makeText(this, "ডাউনলোড শুরু হয়েছে", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "ডাউনলোড করা যায়নি", Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == FILE_CHOOSER_REQUEST && filePathCallback != null) {
            Uri[] result = null;
            if (resultCode == RESULT_OK && data != null) {
                if (data.getData() != null) result = new Uri[]{data.getData()};
                else if (data.getClipData() != null) {
                    int count = data.getClipData().getItemCount();
                    result = new Uri[count];
                    for (int i = 0; i < count; i++) result[i] = data.getClipData().getItemAt(i).getUri();
                }
            }
            filePathCallback.onReceiveValue(result);
            filePathCallback = null;
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode == WEB_PERMISSION_REQUEST && pendingWebPermission != null) {
            PermissionRequest req = pendingWebPermission;
            pendingWebPermission = null;
            grantWebResources(req);
        } else if (requestCode == CALL_PERMISSION_REQUEST) {
            if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) placeCall();
            else if (pendingPhoneNumber != null) {
                openExternal(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + pendingPhoneNumber)));
                pendingPhoneNumber = null;
            }
        }
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK && webView != null && webView.canGoBack()) {
            webView.goBack();
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        if (webView != null) webView.saveState(out);
        super.onSaveInstanceState(out);
    }

    @Override
    protected void onDestroy() {
        if (filePathCallback != null) filePathCallback.onReceiveValue(null);
        if (pendingWebPermission != null) pendingWebPermission.deny();
        if (webView != null) {
            webView.removeJavascriptInterface("AndroidPdfShare");
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }
}
