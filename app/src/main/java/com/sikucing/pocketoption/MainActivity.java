package com.sikucing.pocketoption;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.http.SslError;
import android.os.Build;
import android.os.Bundle;
import android.os.Message;
import android.util.Base64;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.SslErrorHandler;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebStorage;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.Toast;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.webkit.WebSettingsCompat;
import androidx.webkit.WebViewFeature;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Locale;
import org.json.JSONObject;

public class MainActivity extends AppCompatActivity {

    private WebView brokerWebView;
    private WebView uiWebView;
    private FrameLayout overlayContainer;
    private Button btnNavBack;
    private Button btnNavFwd;
    private Button btnSheetToggle;
    private SharedPreferences prefs;
    private String currentSheetMode = "half";

    private static final String DEFAULT_WHITELIST_FALLBACK =
            "{\"ib_link\":\"https://pocket-friends.co/r/16ay0ynhly\"," +
            "\"contact\":\"@SiKucingAdmPO\"," +
            "\"demo_max_trades\":18," +
            "\"members\":[" +
            "{\"id\":\"145533478\",\"email\":\"aldieyana41@gmail.com\",\"name\":\"Aldiyana (Admin)\",\"role\":\"admin\",\"exp\":\"2099-12-31\"}," +
            "{\"id\":\"184282919\",\"email\":\"aldieyana42@gmail.com\",\"name\":\"Aldiyana Backup (Admin)\",\"role\":\"admin\",\"exp\":\"2099-12-31\"}" +
            "]}";

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this,
                        new String[]{Manifest.permission.POST_NOTIFICATIONS}, 101);
            }
        }

        prefs = getSharedPreferences("SiKucingPocketOptionV1Prefs", MODE_PRIVATE);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.parseColor("#0B0F19"));

        LinearLayout brokerLayout = new LinearLayout(this);
        brokerLayout.setOrientation(LinearLayout.VERTICAL);

        LinearLayout navBar = buildBrowserNavBar();
        brokerLayout.addView(navBar, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(42)));

        brokerWebView = new WebView(this);
        brokerLayout.addView(brokerWebView, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1.0f));

        root.addView(brokerLayout, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        overlayContainer = new FrameLayout(this);
        GradientDrawable sheetBg = new GradientDrawable();
        sheetBg.setColor(Color.parseColor("#F50B0F19"));
        sheetBg.setCornerRadii(new float[]{dp(18), dp(18), dp(18), dp(18), 0, 0, 0, 0});
        sheetBg.setStroke(dp(1), Color.parseColor("#263554"));
        overlayContainer.setBackground(sheetBg);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            overlayContainer.setElevation(dp(16));
        }

        uiWebView = new WebView(this);
        uiWebView.setBackgroundColor(Color.TRANSPARENT);
        overlayContainer.addView(uiWebView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        FrameLayout.LayoutParams overlayLp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, dp(360), Gravity.BOTTOM);
        root.addView(overlayContainer, overlayLp);

        setContentView(root);
        setupBrokerWebView();
        setupUiWebView();
        setupBackNavigation();
        root.post(() -> applySheetMode("half"));
    }

    private int dp(int val) {
        return (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, val, getResources().getDisplayMetrics());
    }

    private Button makeNavBtn(String label, int bgColor, int txtColor, float weight) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(txtColor);
        b.setPadding(dp(4), 0, dp(4), 0);
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(bgColor);
        gd.setCornerRadius(dp(7));
        b.setBackground(gd);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(30), weight);
        lp.setMargins(dp(2), dp(6), dp(2), dp(6));
        b.setLayoutParams(lp);
        return b;
    }

    private LinearLayout buildBrowserNavBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(Color.parseColor("#111827"));
        bar.setPadding(dp(4), 0, dp(4), 0);

        btnNavBack = makeNavBtn("◀", Color.parseColor("#1F2937"), Color.parseColor("#F1F5F9"), 0.7f);
        btnNavFwd = makeNavBtn("▶", Color.parseColor("#1F2937"), Color.parseColor("#94A3B8"), 0.7f);
        Button btnReload = makeNavBtn("↻ Reload", Color.parseColor("#1F2937"), Color.parseColor("#F1F5F9"), 1.0f);
        Button btnTrade = makeNavBtn("📈 Chart", Color.parseColor("#10B981"), Color.parseColor("#000000"), 1.0f);
        btnSheetToggle = makeNavBtn("🐱 HUD: Split", Color.parseColor("#38BDF8"), Color.parseColor("#000000"), 1.3f);

        btnNavBack.setOnClickListener(v -> {
            if (brokerWebView.canGoBack()) {
                brokerWebView.goBack();
                updateNavButtonsState();
            }
        });
        btnNavFwd.setOnClickListener(v -> {
            if (brokerWebView.canGoForward()) {
                brokerWebView.goForward();
                updateNavButtonsState();
            }
        });
        btnReload.setOnClickListener(v -> {
            brokerWebView.clearCache(true);
            brokerWebView.reload();
        });
        btnReload.setOnLongClickListener(v -> {
            WebStorage.getInstance().deleteAllData();
            brokerWebView.clearCache(true);
            brokerWebView.clearHistory();
            CookieManager.getInstance().removeAllCookies(null);
            CookieManager.getInstance().flush();
            brokerWebView.loadUrl("https://pocketoption.com/");
            Toast.makeText(MainActivity.this, "Sesi & Cache Pocket Option direset!", Toast.LENGTH_SHORT).show();
            return true;
        });
        btnTrade.setOnClickListener(v -> {
            brokerWebView.evaluateJavascript(
                    "window.location.href = window.location.origin + '/en/cabinet/demo-quick-high-low/';", null);
            applySheetMode("mini");
        });
        btnSheetToggle.setOnClickListener(v -> {
            if ("mini".equals(currentSheetMode)) {
                applySheetMode("half");
            } else if ("half".equals(currentSheetMode)) {
                applySheetMode("full");
            } else {
                applySheetMode("mini");
            }
        });

        bar.addView(btnNavBack);
        bar.addView(btnNavFwd);
        bar.addView(btnReload);
        bar.addView(btnTrade);
        bar.addView(btnSheetToggle);
        return bar;
    }

    private void applySheetMode(String mode) {
        currentSheetMode = mode;
        View rootView = getWindow().getDecorView().findViewById(android.R.id.content);
        int totalH = rootView != null ? rootView.getHeight() : getResources().getDisplayMetrics().heightPixels;
        if (totalH <= 0) totalH = getResources().getDisplayMetrics().heightPixels;

        int targetH;
        if ("mini".equals(mode)) {
            targetH = dp(112);
            if (btnSheetToggle != null) btnSheetToggle.setText("🐱 HUD: Mini");
        } else if ("full".equals(mode)) {
            targetH = (int) (totalH * 0.86f);
            if (btnSheetToggle != null) btnSheetToggle.setText("🐱 HUD: Full");
        } else {
            currentSheetMode = "half";
            targetH = (int) (totalH * 0.50f);
            if (btnSheetToggle != null) btnSheetToggle.setText("🐱 HUD: Split");
        }

        ViewGroup.LayoutParams lp = overlayContainer.getLayoutParams();
        if (lp != null) {
            lp.height = targetH;
            overlayContainer.setLayoutParams(lp);
        }
        overlayContainer.bringToFront();
        uiWebView.evaluateJavascript(
                "if(window.onSheetModeChanged) window.onSheetModeChanged('" + currentSheetMode + "');", null);
        injectPocketOptionHook();
    }

    private void updateNavButtonsState() {
        if (btnNavBack != null) {
            btnNavBack.setAlpha(brokerWebView != null && brokerWebView.canGoBack() ? 1.0f : 0.45f);
        }
        if (btnNavFwd != null) {
            btnNavFwd.setAlpha(brokerWebView != null && brokerWebView.canGoForward() ? 1.0f : 0.45f);
        }
    }

    private void setupBackNavigation() {
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if ("full".equals(currentSheetMode)) {
                    applySheetMode("half");
                } else if ("half".equals(currentSheetMode)) {
                    applySheetMode("mini");
                } else if (brokerWebView.canGoBack()) {
                    brokerWebView.goBack();
                    updateNavButtonsState();
                } else {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                    setEnabled(true);
                }
            }
        });
    }

    @SuppressLint("SetJavaScriptEnabled")
    private void setupBrokerWebView() {
        brokerWebView.clearCache(true);
        WebSettings ws = brokerWebView.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setDatabaseEnabled(true);
        ws.setUseWideViewPort(true);
        ws.setLoadWithOverviewMode(true);
        ws.setJavaScriptCanOpenWindowsAutomatically(true);
        ws.setSupportMultipleWindows(true);
        ws.setAllowFileAccess(true);
        ws.setAllowContentAccess(true);
        ws.setCacheMode(WebSettings.LOAD_DEFAULT);
        ws.setMediaPlaybackRequiresUserGesture(false);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            ws.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        }
        try {
            if (WebViewFeature.isFeatureSupported("REQUESTED_WITH_HEADER_ORIGIN_ALLOW_LIST")) {
                java.lang.reflect.Method m = WebSettingsCompat.class.getMethod(
                        "setRequestedWithHeaderOriginAllowList", WebSettings.class, java.util.Set.class);
                m.invoke(null, ws, Collections.emptySet());
            }
        } catch (Throwable ignored) {}

        ws.setUserAgentString("Mozilla/5.0 (Linux; Android 13; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36");
        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(brokerWebView, true);
        brokerWebView.addJavascriptInterface(new BrokerBridge(), "AndroidBroker");

        brokerWebView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onCreateWindow(WebView view, boolean isDialog, boolean isUserGesture, Message resultMsg) {
                WebView tempView = new WebView(MainActivity.this);
                tempView.setWebViewClient(new WebViewClient() {
                    @Override
                    public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest req) {
                        brokerWebView.loadUrl(req.getUrl().toString());
                        return true;
                    }
                });
                WebView.WebViewTransport transport = (WebView.WebViewTransport) resultMsg.obj;
                transport.setWebView(tempView);
                resultMsg.sendToTarget();
                return true;
            }
        });

        brokerWebView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                String u = request.getUrl().toString();
                return !(u.startsWith("http://") || u.startsWith("https://"));
            }

            @Override
            public void onReceivedSslError(WebView view, SslErrorHandler handler, SslError error) {
                handler.proceed();
            }

            @Override
            public void onPageStarted(WebView view, String url, android.graphics.Bitmap favicon) {
                super.onPageStarted(view, url, favicon);
                updateNavButtonsState();
                injectEarlyNetworkHook();
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                CookieManager.getInstance().flush();
                updateNavButtonsState();
                injectPocketOptionHook();
            }
        });

        brokerWebView.loadUrl("https://pocketoption.com/");
    }

    @SuppressLint({"SetJavaScriptEnabled", "AllowUniversalAccessFromFileURLs"})
    private void setupUiWebView() {
        WebSettings ws = uiWebView.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setAllowFileAccess(true);
        try {
            ws.setAllowFileAccessFromFileURLs(true);
            ws.setAllowUniversalAccessFromFileURLs(true);
        } catch (Throwable ignored) {}

        uiWebView.addJavascriptInterface(new UiBridge(), "AndroidUI");
        uiWebView.setWebChromeClient(new WebChromeClient());
        uiWebView.setWebViewClient(new WebViewClient());
        uiWebView.loadUrl("file:///android_asset/ui.html");
    }

    private String httpGetPlain(String urlStr, String acceptHeader) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        conn.setRequestMethod("GET");
        conn.setConnectTimeout(7000);
        conn.setReadTimeout(7000);
        conn.setUseCaches(false);
        conn.setRequestProperty("User-Agent", "SiKucingPocketOption-Android/1.0.2");
        conn.setRequestProperty("Cache-Control", "no-cache");
        if (acceptHeader != null) {
            conn.setRequestProperty("Accept", acceptHeader);
        }
        int code = conn.getResponseCode();
        if (code < 200 || code >= 300) {
            conn.disconnect();
            throw new Exception("HTTP " + code);
        }
        BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = br.readLine()) != null) {
            sb.append(line).append('\n');
        }
        br.close();
        conn.disconnect();
        return sb.toString();
    }

    private String resolveWhitelistFromMirrors() {
        long ts = System.currentTimeMillis();
        String[] rawMirrors = new String[]{
                "https://raw.githubusercontent.com/zgmzdiana/SiKucingPocketOption-APK/main/whitelist.json?t=" + ts,
                "https://cdn.jsdelivr.net/gh/zgmzdiana/SiKucingPocketOption-APK@main/whitelist.json?t=" + ts
        };
        for (String url : rawMirrors) {
            try {
                String body = httpGetPlain(url, "application/json, text/plain, */*");
                JSONObject obj = new JSONObject(body);
                if (obj.has("members")) {
                    prefs.edit().putString("cached_whitelist_json", body).apply();
                    return body;
                }
            } catch (Exception ignored) {}
        }

        try {
            String apiResp = httpGetPlain(
                    "https://api.github.com/repos/zgmzdiana/SiKucingPocketOption-APK/contents/whitelist.json",
                    "application/vnd.github+json"
            );
            JSONObject meta = new JSONObject(apiResp);
            String b64 = meta.optString("content", "").replaceAll("\\s+", "");
            if (!b64.isEmpty()) {
                byte[] decoded = Base64.decode(b64, Base64.DEFAULT);
                String decodedJson = new String(decoded, StandardCharsets.UTF_8);
                JSONObject obj = new JSONObject(decodedJson);
                if (obj.has("members")) {
                    prefs.edit().putString("cached_whitelist_json", decodedJson).apply();
                    return decodedJson;
                }
            }
        } catch (Exception ignored) {}

        String cached = prefs.getString("cached_whitelist_json", "");
        if (cached != null && cached.contains("\"members\"")) {
            return cached;
        }
        return DEFAULT_WHITELIST_FALLBACK;
    }

    private void injectEarlyNetworkHook() {
        String netJs = "(() => {" +
                " if (window.__skPoNetHookV2) return;" +
                " window.__skPoNetHookV2 = true;" +
                " window.__skWsState = {" +
                "   connected: false, price: 0, digits: 5, priceTime: 0," +
                "   ric: '', demoBal: -1, realBal: -1, currency: 'USD', uid: ''" +
                " };" +
                " function normNetBalance(rawVal, curr) {" +
                "   if (typeof rawVal !== 'number' || rawVal < 0) return -1;" +
                "   const c = (curr || window.__skWsState.currency || 'USD').toUpperCase();" +
                "   if ((c === 'IDR' || c === 'VND' || c === 'JPY' || c === 'KRW') && Number.isInteger(rawVal) && rawVal >= 1000000) {" +
                "     return rawVal / 100;" +
                "   }" +
                "   return rawVal;" +
                " }" +
                " function formatAssetLabel(sym) {" +
                "   if (!sym || typeof sym !== 'string') return '';" +
                "   let s = sym.trim();" +
                "   const isOtc = /_otc$/i.test(s);" +
                "   s = s.replace(/_otc$/i, '').replace(/^#/, '');" +
                "   if (/^[A-Z]{6}$/i.test(s)) s = s.slice(0, 3).toUpperCase() + '/' + s.slice(3).toUpperCase();" +
                "   else s = s.toUpperCase();" +
                "   return isOtc ? (s + ' OTC') : s;" +
                " }" +
                " function recordWsTick(val, strVal, sym) {" +
                "   if (val !== window.__skWsState.price) {" +
                "     window.__skWsState.price = val;" +
                "     const decPart = strVal.includes('.') ? strVal.split('.')[1] : '';" +
                "     window.__skWsState.digits = Math.min(10, Math.max(2, decPart.length));" +
                "     window.__skWsState.priceTime = Date.now();" +
                "   }" +
                "   const formatted = formatAssetLabel(sym);" +
                "   if (formatted && formatted.length >= 3 && formatted.length <= 26) window.__skWsState.ric = formatted;" +
                " }" +
                " function inspectPayload(obj, depth) {" +
                "   if (!obj || depth > 7) return;" +
                "   if (Array.isArray(obj)) {" +
                "     if (obj.length >= 3 && typeof obj[0] === 'string' && typeof obj[1] === 'number' && obj[1] > 100000000 && typeof obj[2] === 'number' && obj[2] > 0.00001 && obj[2] < 10000000) {" +
                "       recordWsTick(obj[2], String(obj[2]), obj[0]);" +
                "     } else if (obj.length >= 2 && typeof obj[0] === 'string' && typeof obj[1] === 'number' && obj[1] > 0.00001 && obj[1] < 10000000) {" +
                "       const s2 = String(obj[1]);" +
                "       if (s2.includes('.')) recordWsTick(obj[1], s2, obj[0]);" +
                "     }" +
                "     for (let i = 0; i < obj.length; i++) inspectPayload(obj[i], depth + 1);" +
                "     return;" +
                "   }" +
                "   if (typeof obj === 'object') {" +
                "     if (typeof obj.currency === 'string' && /^[A-Z]{3}$/.test(obj.currency) && obj.is_active !== false) window.__skWsState.currency = obj.currency;" +
                "     const isOwnAccountObj = (typeof obj.email === 'string' && obj.email.includes('@')) || typeof obj.demo_balance === 'number' || typeof obj.real_balance === 'number' || typeof obj.isDemo === 'number' || typeof obj.isDemo === 'boolean' || typeof obj.is_demo === 'number' || typeof obj.is_demo === 'boolean';" +
                "     if (isOwnAccountObj) {" +
                "       const uidCand = obj.uid || obj.user_id || obj.userId;" +
                "       if (uidCand && /^\\d{6,12}$/.test(String(uidCand))) window.__skWsState.uid = String(uidCand);" +
                "     }" +
                "     const cand = obj.rate ?? obj.price ?? obj.quote ?? obj.bid ?? obj.ask ?? obj.close ?? obj.val;" +
                "     if (typeof cand === 'number' && cand > 0.00001 && cand < 10000000) {" +
                "       const s = String(cand);" +
                "       if (s.includes('.')) recordWsTick(cand, s, obj.ric || obj.symbol || obj.asset || obj.pair || obj.name);" +
                "     }" +
                "     if (typeof obj.demo_balance === 'number') window.__skWsState.demoBal = normNetBalance(obj.demo_balance, obj.currency);" +
                "     if (typeof obj.real_balance === 'number') window.__skWsState.realBal = normNetBalance(obj.real_balance, obj.currency);" +
                "     if (typeof obj.balance === 'number' && obj.balance >= 0 && obj.balance < 1e14 && obj.is_active !== false && obj.active !== false) {" +
                "       const nb = normNetBalance(obj.balance, obj.currency);" +
                "       if (obj.isDemo === 1 || obj.isDemo === true || obj.is_demo === 1 || obj.is_demo === true || obj.type === 'demo') window.__skWsState.demoBal = nb;" +
                "       else if (obj.isDemo === 0 || obj.isDemo === false || obj.is_demo === 0 || obj.is_demo === false || obj.type === 'real') window.__skWsState.realBal = nb;" +
                "     }" +
                "     for (const k in obj) if (Object.prototype.hasOwnProperty.call(obj, k)) inspectPayload(obj[k], depth + 1);" +
                "   }" +
                " }" +
                " function tryParseText(raw) {" +
                "   if (typeof raw !== 'string' || raw.length < 2) return;" +
                "   const idxObj = raw.indexOf('{'), idxArr = raw.indexOf('[');" +
                "   const start = (idxObj >= 0 && idxArr >= 0) ? Math.min(idxObj, idxArr) : Math.max(idxObj, idxArr);" +
                "   if (start >= 0 && start <= 10) { try { inspectPayload(JSON.parse(raw.slice(start)), 0); } catch (e) {} }" +
                " }" +
                " const OrigWS = window.WebSocket;" +
                " if (OrigWS && typeof Proxy !== 'undefined') {" +
                "   window.WebSocket = new Proxy(OrigWS, {" +
                "     construct(target, args, newTarget) {" +
                "       const ws = Reflect.construct(target, args, newTarget);" +
                "       ws.addEventListener('open', () => { window.__skWsState.connected = true; });" +
                "       ws.addEventListener('message', (ev) => {" +
                "         window.__skWsState.connected = true;" +
                "         try {" +
                "           if (typeof ev.data === 'string') tryParseText(ev.data);" +
                "           else if (ev.data instanceof ArrayBuffer && typeof TextDecoder !== 'undefined') tryParseText(new TextDecoder('utf-8').decode(ev.data));" +
                "         } catch (e) {}" +
                "       });" +
                "       return ws;" +
                "     }" +
                "   });" +
                " }" +
                "})();";
        brokerWebView.evaluateJavascript(netJs, null);
    }

    private void injectPocketOptionHook() {
        injectEarlyNetworkHook();
        String js = "(() => {" +
                " if (window.__skPocketOptionV3Ready) return;" +
                " window.__skPocketOptionV3Ready = true;" +
                " window.__skLastClick = 0;" +
                " window.__skCanvasHooked = false;" +
                " window.__skCanvasPillPrice = ''; window.__skCanvasPillDec = 0; window.__skCanvasPillTs = 0;" +
                " window.__skCanvasBestPrice = ''; window.__skCanvasBestDec = 0; window.__skCanvasFrameTs = 0;" +
                " window.__skLastKnownBal = -1; window.__skLastKnownCurr = 'USD';" +
                " window.__skDomUid = '';" +
                " let lastSent = 0;" +

                " function isLoginOrLanding() {" +
                "   const path = (location.pathname || '').toLowerCase();" +
                "   if (path.includes('/login') || path.includes('/register') || path.includes('/signin') || path.includes('/signup')) return true;" +
                "   const pwd = document.querySelector('input[type=\"password\"]');" +
                "   return !!(pwd && pwd.offsetParent !== null);" +
                " }" +

                " function isTradingArea() {" +
                "   if (isLoginOrLanding()) return false;" +
                "   const path = (location.pathname || '').toLowerCase();" +
                "   if (path.includes('high-low') || path.includes('try-demo') || path.includes('/trading') || path.includes('/cabinet')) return true;" +
                "   return !!document.querySelector('canvas');" +
                " }" +

                " function parsePriceCandidate(raw) {" +
                "   let s = (raw || '').trim().replace(/\\s+/g, '');" +
                "   if (!s || s.includes('%') || s.includes(':')) return null;" +
                "   if (/^\\d{1,3}(?:,\\d{3})+\\.\\d{1,10}$/.test(s)) s = s.replace(/,/g, '');" +
                "   else if (/^\\d{1,3}(?:\\.\\d{3})+,\\d{1,10}$/.test(s)) s = s.replace(/\\./g, '').replace(',', '.');" +
                "   else s = s.replace(',', '.');" +
                "   return /^\\d+\\.\\d{1,10}$/.test(s) ? s : null;" +
                " }" +

                " function ensureCanvasHook() {" +
                "   if (window.__skCanvasHooked || !document.querySelector('canvas')) return;" +
                "   window.__skCanvasHooked = true;" +
                "   const origFillRect = CanvasRenderingContext2D.prototype.fillRect;" +
                "   CanvasRenderingContext2D.prototype.fillRect = function(x, y, w, h, ...args) {" +
                "     try { if (this.canvas && this.canvas.width > 220 && x > this.canvas.width * 0.62 && w > 30 && h >= 12 && h <= 60) this.__skLastPillBoxTs = Date.now(); } catch (e) {}" +
                "     return origFillRect.call(this, x, y, w, h, ...args);" +
                "   };" +
                "   const origFill = CanvasRenderingContext2D.prototype.fillText;" +
                "   CanvasRenderingContext2D.prototype.fillText = function(text, x, y, ...args) {" +
                "     try {" +
                "       if (this.canvas && this.canvas.width > 220 && x > this.canvas.width * 0.65) {" +
                "         const clean = parsePriceCandidate(String(text));" +
                "         if (clean) {" +
                "           const dec = clean.includes('.') ? clean.split('.')[1].length : 0;" +
                "           const now = Date.now();" +
                "           const fs = String(this.fillStyle || '').toLowerCase();" +
                "           const isPillText = (this.__skLastPillBoxTs && (now - this.__skLastPillBoxTs) <= 6) || fs === '#000000' || fs === '#ffffff' || (fs.startsWith('rgb(') && !fs.startsWith('rgba('));" +
                "           if (isPillText) { window.__skCanvasPillPrice = clean; window.__skCanvasPillDec = dec; window.__skCanvasPillTs = now; }" +
                "           if (now - window.__skCanvasFrameTs > 70) { window.__skCanvasFrameTs = now; window.__skCanvasBestDec = dec; window.__skCanvasBestPrice = clean; }" +
                "           else if (dec >= window.__skCanvasBestDec) { window.__skCanvasBestDec = dec; window.__skCanvasBestPrice = clean; }" +
                "         }" +
                "       }" +
                "     } catch (e) {}" +
                "     return origFill.call(this, text, x, y, ...args);" +
                "   };" +
                " }" +

                " function parseSmartNum(raw) {" +
                "   let s = (raw || '').replace(/[^\\d.,]/g, '');" +
                "   if (!s) return -1;" +
                "   const hasComma = s.includes(','), hasDot = s.includes('.');" +
                "   if (hasComma && hasDot) s = s.lastIndexOf(',') > s.lastIndexOf('.') ? s.replace(/\\./g, '').replace(',', '.') : s.replace(/,/g, '');" +
                "   else if (hasComma) s = (/,\\d{1,2}$/.test(s) && (s.match(/,/g) || []).length === 1) ? s.replace(',', '.') : s.replace(/,/g, '');" +
                "   else if (hasDot && ((s.match(/\\./g) || []).length > 1 || /\\.\\d{3}$/.test(s))) s = s.replace(/\\./g, '');" +
                "   const v = parseFloat(s);" +
                "   return isNaN(v) ? -1 : v;" +
                " }" +

                " function extractCurrencyAndAmount(txt) {" +
                "   if (!txt || txt.length > 95 || txt.includes('%') || txt.includes(':')) return null;" +
                "   const clean = txt.replace(/[\\u00A0\\s]+/g, ' ').trim();" +
                "   if (/\\b(?:OTC|VIP|EXP|Profit|Payout|Bonus|Gems|ID)\\b/i.test(clean)) return null;" +
                "   const rules = [" +
                "     { code: 'IDR', re: /(?:Rp\\.?|IDR)\\s*([\\d.,]+)/i }," +
                "     { code: 'BRL', re: /(?:R\\$|BRL)\\s*([\\d.,]+)/i }," +
                "     { code: 'MYR', re: /(?:RM|MYR)\\s*([\\d.,]+)/i }," +
                "     { code: 'INR', re: /(?:₹|Rs\\.?|INR)\\s*([\\d.,]+)/i }," +
                "     { code: 'EUR', re: /(?:€|EUR)\\s*([\\d.,]+)/i }," +
                "     { code: 'GBP', re: /(?:£|GBP)\\s*([\\d.,]+)/i }," +
                "     { code: 'USD', re: /(?:US\\$|\\$|USD)\\s*([\\d.,]+)/i }" +
                "   ];" +
                "   for (const r of rules) {" +
                "     const m = clean.match(r.re);" +
                "     if (m && m[1] && m[1].replace(/[^\\d]/g, '')) {" +
                "       const v = parseSmartNum(m[1]);" +
                "       if (v >= 0) return { currency: r.code, balance: v };" +
                "     }" +
                "   }" +
                "   const suffixM = clean.match(/([\\d.,]+)\\s*(USD|EUR|GBP|IDR|BRL|MYR|INR|VND|THB|PHP|NGN|TRY|JPY|SGD|AUD|MXN)\\b/i);" +
                "   if (suffixM && suffixM[1] && suffixM[1].replace(/[^\\d]/g, '')) {" +
                "     const v = parseSmartNum(suffixM[1]);" +
                "     if (v >= 0) return { currency: suffixM[2].toUpperCase(), balance: v };" +
                "   }" +
                "   return null;" +
                " }" +

                " function readAccountId() {" +
                "   try {" +
                "     const idEl = document.querySelector('.usermenu__info-id, [class*=\"user-id\"], [class*=\"profile-id\"], [data-user-id]');" +
                "     if (idEl) {" +
                "       const attrId = idEl.getAttribute('data-user-id') || '';" +
                "       if (/^\\d{6,12}$/.test(attrId)) { window.__skDomUid = attrId; return attrId; }" +
                "       const m0 = (idEl.textContent || '').match(/(\\d{6,12})/); " +
                "       if (m0) { window.__skDomUid = m0[1]; return m0[1]; }" +
                "     }" +
                "     const nodes = document.querySelectorAll('div, span, p, b, strong, small');" +
                "     for (const el of nodes) {" +
                "       if (el.children && el.children.length > 2) continue;" +
                "       const r = el.getBoundingClientRect();" +
                "       if (r.width === 0 || r.top < 0 || r.top > 360) continue;" +
                "       const t = (el.textContent || '').replace(/\\s+/g, ' ').trim();" +
                "       if (t.length > 32) continue;" +
                "       const mId = t.match(/^ID\\s*[:#]?\\s*(\\d{6,12})$/i);" +
                "       if (mId) { window.__skDomUid = mId[1]; return mId[1]; }" +
                "     }" +
                "     if (window.__skDomUid) return window.__skDomUid;" +
                "     if (window.__skWsState && window.__skWsState.uid) return window.__skWsState.uid;" +
                "     for (let i = 0; i < localStorage.length; i++) {" +
                "       const rawVal = localStorage.getItem(localStorage.key(i)) || '';" +
                "       const m1 = rawVal.match(/\"(?:user_id|userId|uid)\"\\s*:\\s*\"?(\\d{6,12})\"?/i);" +
                "       if (m1) return m1[1];" +
                "     }" +
                "   } catch (e) {}" +
                "   return '';" +
                " }" +

                " function readAccountAndBalance() {" +
                "   let accType = 'UNKNOWN', currency = window.__skLastKnownCurr || 'USD', balance = -1;" +
                "   const path = (location.pathname || '').toLowerCase();" +
                "   if (path.includes('demo-quick-high-low') || path.includes('try-demo')) accType = 'DEMO';" +
                "   else if (path.includes('quick-high-low')) accType = 'REAL';" +
                "   const poBalEl = document.querySelector('.balance-info-block, .js-hd-balance, [class*=\"balance-info\"], [class*=\"usermenu__info-balance\"]');" +
                "   if (poBalEl) {" +
                "     const bTxt = (poBalEl.textContent || '').replace(/\\s+/g, ' ').trim();" +
                "     if (/\\bdemo\\b/i.test(bTxt)) accType = 'DEMO';" +
                "     else if (/\\b(?:real|riil)\\b/i.test(bTxt)) accType = 'REAL';" +
                "     const currM = bTxt.match(/\\b(USD|EUR|GBP|IDR|BRL|MYR|INR|VND|THB|PHP|NGN|TRY|JPY|SGD|AUD|MXN)\\b/i);" +
                "     if (currM) currency = currM[1].toUpperCase();" +
                "     else if (/Rp\\.?/i.test(bTxt)) currency = 'IDR';" +
                "     const pEl = extractCurrencyAndAmount(bTxt);" +
                "     if (pEl) { balance = pEl.balance; currency = pEl.currency; }" +
                "     else {" +
                "       const stripped = bTxt.replace(/\\b(?:QT|Demo|Real|Riil|Halal|USD|EUR|GBP|IDR|BRL|MYR|INR|VND|THB|PHP|NGN|TRY|JPY|SGD|AUD|MXN)\\b/gi, ' ').trim();" +
                "       const numM = stripped.match(/([\\d.,]+)/);" +
                "       if (numM && numM[1].replace(/[^\\d]/g, '')) {" +
                "         const v = parseSmartNum(numM[1]);" +
                "         if (v >= 0) balance = v;" +
                "       }" +
                "     }" +
                "   }" +
                "   const allTop = document.querySelectorAll('header *, [class*=\"header\"] *, [class*=\"balance\"] *, div, span, b, strong, p, button, a');" +
                "   for (const el of allTop) {" +
                "     const r = el.getBoundingClientRect();" +
                "     if (r.width === 0 || r.top < 0 || r.top > 145) continue;" +
                "     const txt = (el.textContent || '').replace(/\\s+/g, ' ').trim();" +
                "     if (!txt || txt.length > 90) continue;" +
                "     const low = txt.toLowerCase();" +
                "     if (low.length < 55) {" +
                "       if (/\\b(?:qt\\s*demo|demo)\\b/.test(low)) accType = 'DEMO';" +
                "       else if (/\\b(?:qt\\s*real|real|riil)\\b/.test(low)) accType = 'REAL';" +
                "     }" +
                "     if (balance < 0 && el.children.length <= 5) {" +
                "       const p = extractCurrencyAndAmount(txt);" +
                "       if (p) { balance = p.balance; currency = p.currency; }" +
                "     }" +
                "   }" +
                "   const st = window.__skWsState;" +
                "   if (st && balance < 0) {" +
                "     if (accType === 'DEMO' && st.demoBal >= 0) balance = st.demoBal;" +
                "     else if (accType === 'REAL' && st.realBal >= 0) balance = st.realBal;" +
                "     else if (st.demoBal >= 0) { balance = st.demoBal; if (accType === 'UNKNOWN') accType = 'DEMO'; }" +
                "     else if (st.realBal >= 0) { balance = st.realBal; if (accType === 'UNKNOWN') accType = 'REAL'; }" +
                "   }" +
                "   if (balance >= 0) { window.__skLastKnownBal = balance; window.__skLastKnownCurr = currency; }" +
                "   else if (window.__skLastKnownBal >= 0) balance = window.__skLastKnownBal;" +
                "   return { accType, balance, currency };" +
                " }" +

                " function findStakeInput() {" +
                "   const direct = document.querySelector('.block--bet-amount input, [class*=\"bet-amount\"] input, [class*=\"amount\"] input, input[name=\"amount\"]');" +
                "   if (direct && direct.getBoundingClientRect().width > 0) return direct;" +
                "   const winH = window.innerHeight || 800;" +
                "   for (const inp of document.querySelectorAll('input')) {" +
                "     const r = inp.getBoundingClientRect();" +
                "     const tp = (inp.type || 'text').toLowerCase();" +
                "     if (r.width === 0 || r.top < winH * 0.42 || tp === 'hidden' || tp === 'password' || tp === 'email') continue;" +
                "     const cur = (inp.value || '').trim();" +
                "     if (!cur.includes(':') && /[\\d]/.test(cur)) return inp;" +
                "   }" +
                "   return null;" +
                " }" +

                " function findTradeButtons() {" +
                "   const winH = window.innerHeight || 800;" +
                "   let upBtn = document.querySelector('.btn-call, a.btn-call, button.btn-call, [class*=\"btn-call\"], [data-action=\"call\"]');" +
                "   let downBtn = document.querySelector('.btn-put, a.btn-put, button.btn-put, [class*=\"btn-put\"], [data-action=\"put\"]');" +
                "   if (upBtn && upBtn.getBoundingClientRect().width < 30) upBtn = null;" +
                "   if (downBtn && downBtn.getBoundingClientRect().width < 30) downBtn = null;" +
                "   if (!upBtn || !downBtn) {" +
                "     for (const el of document.querySelectorAll('a, button, [role=\"button\"]')) {" +
                "       const r = el.getBoundingClientRect();" +
                "       if (r.width < 60 || r.height < 30 || r.top < winH * 0.50) continue;" +
                "       const txt = (el.textContent || '').trim().toLowerCase();" +
                "       if (!upBtn && /\\b(?:higher|call|buy|beli|naik)\\b/.test(txt)) upBtn = el;" +
                "       if (!downBtn && /\\b(?:lower|put|sell|jual|turun)\\b/.test(txt)) downBtn = el;" +
                "     }" +
                "   }" +
                "   return { upBtn, downBtn };" +
                " }" +

                " function readOrderPanel() {" +
                "   let expirySec = 60, expiryLabel = 'M1', stakeAmt = 0;" +
                "   const inp = findStakeInput();" +
                "   if (inp && inp.value) { const sv = parseSmartNum(inp.value); if (sv >= 1) stakeAmt = sv; }" +
                "   const expBox = document.querySelector('.block--expiration-inputs, [class*=\"expiration\"], [class*=\"time-block\"]');" +
                "   const nodes = expBox ? expBox.querySelectorAll('div, span, b, p, input, a') : document.querySelectorAll('div, span, b, p, input');" +
                "   for (const el of nodes) {" +
                "     if (el.children && el.children.length > 0 && el.tagName !== 'INPUT') continue;" +
                "     const t = ((el.tagName === 'INPUT' ? el.value : el.textContent) || '').trim();" +
                "     const poCode = t.match(/^([SM])(\\d{1,2})$/i);" +
                "     if (poCode) {" +
                "       const u = poCode[1].toUpperCase(), n = parseInt(poCode[2], 10);" +
                "       if (u === 'S' && n >= 5) return { expirySec: n, expiryLabel: 'S' + n, stakeAmt };" +
                "       if (u === 'M' && n >= 1) return { expirySec: n * 60, expiryLabel: 'M' + n, stakeAmt };" +
                "     }" +
                "     const hms = t.match(/^(\\d{2}):(\\d{2}):(\\d{2})$/);" +
                "     if (hms) {" +
                "       const dur = (+hms[1]) * 3600 + (+hms[2]) * 60 + (+hms[3]);" +
                "       if (dur >= 5 && dur <= 3600) return { expirySec: dur, expiryLabel: t, stakeAmt };" +
                "     }" +
                "   }" +
                "   return { expirySec, expiryLabel, stakeAmt };" +
                " }" +

                " function readPairAndPayout() {" +
                "   let pair = (window.__skWsState && window.__skWsState.ric) ? window.__skWsState.ric : 'EUR/USD OTC';" +
                "   let payout = 92;" +
                "   const symEl = document.querySelector('.current-symbol, .pair-number-wrap .pair, [class*=\"current-symbol\"]');" +
                "   if (symEl) { const s = (symEl.textContent || '').replace(/\\s+/g, ' ').trim(); if (s.length >= 3) pair = s.toUpperCase(); }" +
                "   const payEl = document.querySelector('.payout__number, [class*=\"payout__number\"]');" +
                "   if (payEl) { const pm = (payEl.textContent || '').match(/\\+?(\\d{2})%/); if (pm) payout = parseInt(pm[1], 10); }" +
                "   return { pair, payout };" +
                " }" +

                " function emitPriceTick(strPrice, forcedDigits) {" +
                "   const now = Date.now();" +
                "   if (now - lastSent < 100) return;" +
                "   const val = parseFloat(strPrice);" +
                "   if (isNaN(val) || val <= 0) return;" +
                "   lastSent = now;" +
                "   const digits = forcedDigits || (strPrice.includes('.') ? strPrice.split('.')[1].length : 5);" +
                "   const acc = readAccountAndBalance(), meta = readPairAndPayout(), uid = readAccountId(), ord = readOrderPanel(), btns = findTradeButtons();" +
                "   const domReady = (btns.upBtn && btns.downBtn) ? 1 : 0;" +
                "   AndroidBroker.onTick(val, digits, acc.balance, meta.pair, meta.payout, acc.currency, uid, ord.expirySec, ord.expiryLabel, ord.stakeAmt, acc.accType, domReady);" +
                " }" +

                " setInterval(() => {" +
                "   if (!isTradingArea()) return;" +
                "   ensureCanvasHook();" +
                "   const now = Date.now();" +
                "   if (window.__skCanvasPillPrice && (now - window.__skCanvasPillTs) < 2200) { emitPriceTick(window.__skCanvasPillPrice, window.__skCanvasPillDec); return; }" +
                "   const st = window.__skWsState;" +
                "   if (st && st.price > 0 && (now - st.priceTime) < 2500) { emitPriceTick(st.price.toFixed(st.digits), st.digits); return; }" +
                "   if (window.__skCanvasBestPrice && (now - window.__skCanvasFrameTs) < 2200) { emitPriceTick(window.__skCanvasBestPrice, window.__skCanvasBestDec); return; }" +
                "   emitPriceTick('1.00000', 5);" +
                " }, 150);" +

                " function fireRealisticClick(el) {" +
                "   const r = el.getBoundingClientRect();" +
                "   const opts = { bubbles: true, cancelable: true, view: window, clientX: r.left + r.width / 2, clientY: r.top + r.height / 2, button: 0 };" +
                "   try { el.dispatchEvent(new PointerEvent('pointerdown', opts)); } catch (e) {}" +
                "   try { el.dispatchEvent(new MouseEvent('mousedown', opts)); } catch (e) {}" +
                "   try { el.dispatchEvent(new PointerEvent('pointerup', opts)); } catch (e) {}" +
                "   try { el.dispatchEvent(new MouseEvent('mouseup', opts)); } catch (e) {}" +
                "   el.click();" +
                " }" +

                " window.__skSetStake = function(amount) {" +
                "   try {" +
                "     if (!amount || amount <= 0) return 'INVALID_STAKE';" +
                "     const strVal = (amount >= 100) ? String(Math.round(amount)) : String(Number(amount.toFixed(2)));" +
                "     const inp = findStakeInput();" +
                "     if (!inp) return 'STAKE_INPUT_NOT_FOUND';" +
                "     const setter = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value').set;" +
                "     inp.focus(); setter.call(inp, strVal);" +
                "     inp.dispatchEvent(new Event('input', { bubbles: true }));" +
                "     inp.dispatchEvent(new Event('change', { bubbles: true }));" +
                "     try { inp.dispatchEvent(new KeyboardEvent('keyup', { bubbles: true, key: '0' })); } catch (e) {}" +
                "     inp.blur();" +
                "     return 'STAKE_OK_' + strVal;" +
                "   } catch (e) { return 'ERR_STAKE'; }" +
                " };" +

                " window.__skSetExpiry = function(targetSec) {" +
                "   try {" +
                "     const sec = Math.max(5, Math.min(3600, Math.round(Number(targetSec) || 60)));" +
                "     const curOrd = readOrderPanel();" +
                "     if (curOrd.expirySec === sec) return 'EXP_ALREADY_' + sec;" +
                "     const codeLabel = sec < 60 ? ('S' + sec) : (sec % 60 === 0 ? ('M' + (sec / 60)) : '');" +
                "     const hh = String(Math.floor(sec / 3600)).padStart(2, '0');" +
                "     const mm = String(Math.floor((sec % 3600) / 60)).padStart(2, '0');" +
                "     const ss = String(sec % 60).padStart(2, '0');" +
                "     const hmsStr = hh + ':' + mm + ':' + ss;" +
                "     const mmssStr = mm + ':' + ss;" +
                "     const altLabels = new Set([hmsStr.toLowerCase(), mmssStr.toLowerCase(), (sec + 's').toLowerCase(), (sec + ' sec').toLowerCase()]);" +
                "     if (codeLabel) altLabels.add(codeLabel.toLowerCase());" +
                "     if (sec % 60 === 0) {" +
                "       const mins = sec / 60;" +
                "       altLabels.add(mins + 'm');" +
                "       altLabels.add(mins + ' min');" +
                "       altLabels.add(mins + ' menit');" +
                "     }" +
                "     function tryMatchAndClick(rootNode) {" +
                "       if (!rootNode) return false;" +
                "       const byAttr = rootNode.querySelector('[data-time=\"' + sec + '\"], [data-value=\"' + sec + '\"], [data-expiration=\"' + sec + '\"], [data-seconds=\"' + sec + '\"]');" +
                "       if (byAttr && byAttr.getBoundingClientRect().width > 0) {" +
                "         fireRealisticClick(byAttr);" +
                "         return true;" +
                "       }" +
                "       const items = rootNode.querySelectorAll('a, button, li, div, span, b');" +
                "       for (const el of items) {" +
                "         if (el.children && el.children.length > 1) continue;" +
                "         const r = el.getBoundingClientRect();" +
                "         if (r.width === 0 || r.height === 0) continue;" +
                "         const txt = (el.textContent || '').replace(/\\s+/g, ' ').trim().toLowerCase();" +
                "         if (altLabels.has(txt)) {" +
                "           fireRealisticClick(el);" +
                "           return true;" +
                "         }" +
                "       }" +
                "       return false;" +
                "     }" +
                "     const expBox = document.querySelector('.block--expiration-inputs, [class*=\"expiration\"], [class*=\"time-block\"]');" +
                "     if (tryMatchAndClick(expBox)) return 'EXP_CLICKED_' + (codeLabel || sec);" +
                "     if (expBox) {" +
                "       const expInp = expBox.querySelector('input');" +
                "       if (expInp && expInp.getBoundingClientRect().width > 0) {" +
                "         const setter = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value').set;" +
                "         const nextVal = (expInp.value && expInp.value.includes(':')) ? hmsStr : (codeLabel || String(sec));" +
                "         expInp.focus(); setter.call(expInp, nextVal);" +
                "         expInp.dispatchEvent(new Event('input', { bubbles: true }));" +
                "         expInp.dispatchEvent(new Event('change', { bubbles: true }));" +
                "         try { expInp.dispatchEvent(new KeyboardEvent('keydown', { bubbles: true, key: 'Enter', keyCode: 13 })); } catch (e) {}" +
                "         expInp.blur();" +
                "         if (readOrderPanel().expirySec === sec) return 'EXP_INPUT_' + nextVal;" +
                "       }" +
                "       const trigger = expBox.querySelector('.value, [class*=\"value\"], [class*=\"control\"], input') || expBox;" +
                "       fireRealisticClick(trigger);" +
                "       setTimeout(() => {" +
                "         if (!tryMatchAndClick(document.body)) {" +
                "           const afterOrd = readOrderPanel();" +
                "           const diff = sec - afterOrd.expirySec;" +
                "           if (diff !== 0) {" +
                "             const stepBtns = expBox.querySelectorAll('button, a, span, div');" +
                "             let plusBtn = null, minusBtn = null;" +
                "             for (const b of stepBtns) {" +
                "               if (b.children && b.children.length > 1) continue;" +
                "               const t = (b.textContent || '').trim();" +
                "               if (t === '+' || b.className.includes('plus') || b.className.includes('inc')) plusBtn = b;" +
                "               if (t === '-' || t === '−' || b.className.includes('minus') || b.className.includes('dec')) minusBtn = b;" +
                "             }" +
                "             const btnToTap = diff > 0 ? plusBtn : minusBtn;" +
                "             if (btnToTap) {" +
                "               const maxTaps = Math.min(25, Math.max(1, Math.round(Math.abs(diff) / 5)));" +
                "               for (let k = 0; k < maxTaps; k++) {" +
                "                 if (readOrderPanel().expirySec === sec) break;" +
                "                 fireRealisticClick(btnToTap);" +
                "               }" +
                "             }" +
                "           }" +
                "         }" +
                "       }, 140);" +
                "       return 'EXP_TRIGGERED_' + (codeLabel || sec);" +
                "     }" +
                "     return 'EXP_BOX_NOT_FOUND';" +
                "   } catch (e) { return 'ERR_EXP'; }" +
                " };" +

                " window.__skSwitchAccount = function(targetMode) {" +
                "   try {" +
                "     const mode = String(targetMode || '').toUpperCase();" +
                "     const cur = readAccountAndBalance();" +
                "     if (cur.accType === mode) return 'ACC_ALREADY_' + mode;" +
                "     window.__skLastKnownBal = -1;" +
                "     const path = location.pathname || '/en/cabinet/demo-quick-high-low/';" +
                "     const langM = path.match(/^\\/([a-z]{2})\\//i);" +
                "     const prefix = langM ? ('/' + langM[1]) : '/en';" +
                "     const targetPath = mode === 'REAL' ? (prefix + '/cabinet/quick-high-low/') : (prefix + '/cabinet/demo-quick-high-low/');" +
                "     window.location.href = window.location.origin + targetPath;" +
                "     return 'ACC_NAV_' + mode;" +
                "   } catch (e) { return 'ERR_ACC'; }" +
                " };" +

                " window.__skExecuteTrade = function(dir) {" +
                "   const now = Date.now();" +
                "   if (now - window.__skLastClick < 1500) return 'LOCKED_COOLDOWN';" +
                "   const btns = findTradeButtons();" +
                "   const target = dir === 'BUY' ? btns.upBtn : btns.downBtn;" +
                "   if (!target) return 'BTN_NOT_FOUND';" +
                "   window.__skLastClick = now;" +
                "   fireRealisticClick(target);" +
                "   return 'OK_' + dir;" +
                " };" +

                " window.__skDiagnose = function() {" +
                "   const btns = findTradeButtons(), inp = findStakeInput(), ord = readOrderPanel(), acc = readAccountAndBalance(), uid = readAccountId();" +
                "   return JSON.stringify({ uid: uid, ws: !!(window.__skWsState && window.__skWsState.connected), upBtn: !!btns.upBtn, downBtn: !!btns.downBtn, stakeInp: !!inp, stakeVal: ord.stakeAmt, expLabel: ord.expiryLabel, expSec: ord.expirySec, accType: acc.accType, bal: acc.balance, curr: acc.currency });" +
                " };" +
                "})();";
        brokerWebView.evaluateJavascript(js, null);
    }

    public class BrokerBridge {
        @JavascriptInterface
        public void onTick(double price, int digits, double balance, String pair, int payout, String currency,
                           String uid, int expirySec, String expiryLabel, double stakeAmt, String accountType, int domReady) {
            runOnUiThread(() -> {
                String call = String.format(Locale.US,
                        "if(window.onBrokerTick) window.onBrokerTick(%f, %d, %f, '%s', %d, '%s', '%s', %d, '%s', %f, '%s', %d);",
                        price, digits, balance, pair.replace("'", ""), payout, currency.replace("'", ""),
                        uid.replace("'", ""), expirySec, expiryLabel.replace("'", ""), stakeAmt,
                        accountType.replace("'", ""), domReady);
                uiWebView.evaluateJavascript(call, null);
            });
        }
    }

    public class UiBridge {
        @JavascriptInterface
        public void requestWhitelistAsync() {
            new Thread(() -> {
                final String jsonPayload = resolveWhitelistFromMirrors();
                final String b64 = Base64.encodeToString(jsonPayload.getBytes(StandardCharsets.UTF_8), Base64.NO_WRAP);
                runOnUiThread(() -> uiWebView.evaluateJavascript(
                        "if(window.onWhitelistLoadedB64) window.onWhitelistLoadedB64('" + b64 + "');", null));
            }).start();
        }

        @JavascriptInterface
        public void syncGithubWhitelist(String token, String contentJson, String commitMessage) {
            new Thread(() -> {
                boolean ok = false;
                String msg;
                try {
                    String apiUrl = "https://api.github.com/repos/zgmzdiana/SiKucingPocketOption-APK/contents/whitelist.json";
                    String metaStr = httpGetPlain(apiUrl, "application/vnd.github+json");
                    JSONObject meta = new JSONObject(metaStr);
                    String sha = meta.getString("sha");

                    JSONObject bodyObj = new JSONObject();
                    bodyObj.put("message", commitMessage);
                    bodyObj.put("content", Base64.encodeToString(contentJson.getBytes(StandardCharsets.UTF_8), Base64.NO_WRAP));
                    bodyObj.put("sha", sha);

                    HttpURLConnection putConn = (HttpURLConnection) new URL(apiUrl).openConnection();
                    putConn.setRequestMethod("PUT");
                    putConn.setConnectTimeout(10000);
                    putConn.setReadTimeout(10000);
                    putConn.setDoOutput(true);
                    putConn.setRequestProperty("Authorization", "Bearer " + token);
                    putConn.setRequestProperty("Accept", "application/vnd.github+json");
                    putConn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
                    putConn.setRequestProperty("User-Agent", "SiKucingPocketOption-Android/1.0.2");

                    byte[] payloadBytes = bodyObj.toString().getBytes(StandardCharsets.UTF_8);
                    try (OutputStream os = putConn.getOutputStream()) {
                        os.write(payloadBytes);
                    }

                    int respCode = putConn.getResponseCode();
                    if (respCode >= 200 && respCode < 300) {
                        prefs.edit().putString("cached_whitelist_json", contentJson).apply();
                        ok = true;
                        msg = "Berhasil! Kuota Demo Member Pocket Option sudah live di GitHub.";
                    } else {
                        InputStream errStream = putConn.getErrorStream();
                        String errTxt = "";
                        if (errStream != null) {
                            BufferedReader br = new BufferedReader(new InputStreamReader(errStream, StandardCharsets.UTF_8));
                            String l;
                            while ((l = br.readLine()) != null) errTxt += l;
                            br.close();
                        }
                        msg = "Gagal commit HTTP " + respCode + (errTxt.isEmpty() ? "" : ": " + errTxt);
                    }
                    putConn.disconnect();
                } catch (Exception e) {
                    msg = e.getMessage() != null ? e.getMessage() : "Error koneksi GitHub";
                }
                final boolean finalOk = ok;
                final String finalMsgB64 = Base64.encodeToString(msg.getBytes(StandardCharsets.UTF_8), Base64.NO_WRAP);
                runOnUiThread(() -> uiWebView.evaluateJavascript(
                        "if(window.onAdminGithubSyncResult) window.onAdminGithubSyncResult(" + finalOk + ", '" + finalMsgB64 + "');", null));
            }).start();
        }

        @JavascriptInterface
        public void setSheetMode(String mode) {
            runOnUiThread(() -> applySheetMode(mode));
        }

        @JavascriptInterface
        public void openCustomUrl(String url) {
            runOnUiThread(() -> {
                brokerWebView.loadUrl(url);
                applySheetMode("mini");
            });
        }

        @JavascriptInterface
        public void copyText(String label, String text) {
            runOnUiThread(() -> {
                ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null) {
                    cm.setPrimaryClip(ClipData.newPlainText(label, text));
                    Toast.makeText(MainActivity.this, label + " disalin!", Toast.LENGTH_SHORT).show();
                }
            });
        }

        @JavascriptInterface
        public void setBrokerStake(double amount) {
            runOnUiThread(() -> brokerWebView.evaluateJavascript(
                    String.format(Locale.US, "if(window.__skSetStake) window.__skSetStake(%f);", amount), null));
        }

        @JavascriptInterface
        public void setBrokerExpiry(int seconds) {
            runOnUiThread(() -> brokerWebView.evaluateJavascript(
                    String.format(Locale.US, "window.__skSetExpiry ? window.__skSetExpiry(%d) : 'NO_HOOK';", seconds),
                    res -> uiWebView.evaluateJavascript(
                            "if(window.onExpiryAck) window.onExpiryAck(" + res + ");", null)));
        }

        @JavascriptInterface
        public void switchBrokerAccount(String mode) {
            runOnUiThread(() -> {
                String safeMode = "REAL".equalsIgnoreCase(mode) ? "REAL" : "DEMO";
                brokerWebView.evaluateJavascript(
                        "window.__skSwitchAccount ? window.__skSwitchAccount('" + safeMode + "') : 'NO_HOOK';", null);
            });
        }

        @JavascriptInterface
        public void executeOrder(String dir) {
            runOnUiThread(() -> brokerWebView.evaluateJavascript(
                    "window.__skExecuteTrade('" + dir + "');",
                    res -> uiWebView.evaluateJavascript(
                            "if(window.onOrderAck) window.onOrderAck(" + res + ");", null)));
        }

        @JavascriptInterface
        public void runDiagnostics() {
            runOnUiThread(() -> {
                injectPocketOptionHook();
                brokerWebView.evaluateJavascript(
                        "window.__skDiagnose ? window.__skDiagnose() : '{}';",
                        res -> uiWebView.evaluateJavascript(
                                "if(window.onDiagResult) window.onDiagResult(" + res + ");", null));
            });
        }

        @JavascriptInterface
        public void setServiceState(boolean active, String statusText) {
            Intent svc = new Intent(MainActivity.this, BotForegroundService.class);
            if (active) {
                svc.putExtra("status", statusText);
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(svc);
                else startService(svc);
            } else {
                stopService(svc);
            }
        }

        @JavascriptInterface
        public void saveConfig(String jsonStr) {
            prefs.edit().putString("config", jsonStr).apply();
        }

        @JavascriptInterface
        public String loadConfig() {
            return prefs.getString("config", "{}");
        }
    }
}
