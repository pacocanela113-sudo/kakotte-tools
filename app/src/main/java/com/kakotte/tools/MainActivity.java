package com.kakotte.tools;

import android.Manifest;
import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning;
import org.json.JSONObject;
import android.content.Context;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.os.Bundle;
import android.view.WindowManager;
import android.webkit.*;
import androidx.webkit.WebViewAssetLoader;

public class MainActivity extends Activity {
    private WebView web;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        web = new WebView(this);
        android.widget.FrameLayout root = new android.widget.FrameLayout(this);
        root.setBackgroundColor(0xFF030406);
        root.setFitsSystemWindows(true);
        root.addView(web);
        setContentView(root);
        web.setBackgroundColor(0xFF030406);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.getSettings().setMediaPlaybackRequiresUserGesture(false);

        final WebViewAssetLoader loader = new WebViewAssetLoader.Builder()
                .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(this))
                .build();
        web.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                return loader.shouldInterceptRequest(r.getUrl());
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onPermissionRequest(PermissionRequest request) {
                // solo llega desde nuestros propios archivos empaquetados
                request.grant(request.getResources());
            }
        });
        web.addJavascriptInterface(new Object() {
            @JavascriptInterface
            public void scan() {
                runOnUiThread(() -> GmsBarcodeScanning.getClient(MainActivity.this).startScan()
                        .addOnSuccessListener(code -> {
                            String text = code.getRawValue() == null ? "" : code.getRawValue();
                            web.evaluateJavascript("qrResult(" + JSONObject.quote(text) + ")", null);
                        })
                        .addOnFailureListener(e -> web.evaluateJavascript("qrError()", null)));
            }

            @JavascriptInterface
            public void copy(String text) {
                runOnUiThread(() -> ((ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE))
                        .setPrimaryClip(ClipData.newPlainText("QR", text)));
            }

            @JavascriptInterface
            public void torch(boolean on) {
                try {
                    CameraManager cm = (CameraManager) getSystemService(Context.CAMERA_SERVICE);
                    for (String id : cm.getCameraIdList()) {
                        if (Boolean.TRUE.equals(cm.getCameraCharacteristics(id)
                                .get(CameraCharacteristics.FLASH_INFO_AVAILABLE))) {
                            cm.setTorchMode(id, on);
                            return;
                        }
                    }
                } catch (Exception ignored) { }
            }
        }, "Android");

        requestPermissions(new String[]{Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO}, 1);
    }

    @Override
    public void onBackPressed() {
        web.evaluateJavascript("window.goHome && window.goHome()", r -> {
            if (!"true".equals(r)) finish();
        });
    }

    private void load() {
        web.loadUrl("https://appassets.androidplatform.net/assets/index.html");
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] p, int[] results) {
        load();
    }

    @Override
    protected void onPause() { super.onPause(); web.onPause(); }

    @Override
    protected void onResume() { super.onResume(); web.onResume(); }
}
