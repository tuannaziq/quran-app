package com.tuannaziq.quran;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Insets;
import android.hardware.GeomagneticField;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Build;
import android.os.Bundle;
import android.view.Surface;
import android.view.WindowInsets;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import java.io.IOException;
import java.util.Locale;

/** The screens are drawn from files inside the app. No outside page is ever loaded. */
public class MainActivity extends Activity implements SensorEventListener {
    static final String HOME = "https://app.quran.local/";
    private WebView web;
    private SensorManager sensors;
    private boolean compass;
    private long lastHeading;
    private int accuracy = 3;
    private float top, bottom, left, right;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Notif.channels(this);
        sensors = getSystemService(SensorManager.class);
        web = new WebView(this);
        web.setBackgroundColor(Notif.GREEN);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setAllowFileAccess(false);
        web.getSettings().setAllowContentAccess(false);
        web.addJavascriptInterface(new Bridge(this), "Native");
        web.setWebViewClient(new WebViewClient() {
            @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                String u = r.getUrl().toString();
                if (!u.startsWith(HOME)) return new WebResourceResponse("text/plain", "utf-8", 403, "Blocked", null, null);
                String p = r.getUrl().getPath();
                if (p != null && p.matches("/data/d\\d+/\\d+\\.json")) {
                    try { return new WebResourceResponse("application/json", "utf-8", new java.io.FileInputStream(new java.io.File(getFilesDir(), "tr/" + p.substring(6)))); }
                    catch (IOException e) { return new WebResourceResponse("text/plain", "utf-8", 404, "Not found", null, null); }
                }
                p = p == null || p.equals("/") ? "web/index.html" : p.startsWith("/data/") ? p.substring(1) : "web" + p;
                String type = p.endsWith(".html") ? "text/html" : p.endsWith(".js") ? "text/javascript" : p.endsWith(".css") ? "text/css" : p.endsWith(".json") ? "application/json" : p.endsWith(".woff2") ? "font/woff2" : p.endsWith(".ttf") ? "font/ttf" : "application/octet-stream";
                try { return new WebResourceResponse(type, type.startsWith("font") ? null : "utf-8", getAssets().open(p)); }
                catch (IOException e) { return new WebResourceResponse("text/plain", "utf-8", 404, "Not found", null, null); }
            }
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) { return !r.getUrl().toString().startsWith(HOME); }
            @Override public void onPageFinished(WebView v, String u) { pushInsets(); go(getIntent()); }
        });
        zoom();
        web.setOnApplyWindowInsetsListener((v, in) -> {
            float d = getResources().getDisplayMetrics().density;
            if (Build.VERSION.SDK_INT >= 30) {
                Insets s = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                top = s.top / d; bottom = s.bottom / d; left = s.left / d; right = s.right / d;
            } else { top = in.getSystemWindowInsetTop() / d; bottom = in.getSystemWindowInsetBottom() / d; left = in.getSystemWindowInsetLeft() / d; right = in.getSystemWindowInsetRight() / d; }
            pushInsets();
            return in;
        });
        setContentView(web);
        web.loadUrl(HOME);
        Alarms.refresh(this);
    }
    private long moonCheck;
    private void pushInsets() { js(String.format(Locale.US, "window.insets&&insets(%.1f,%.1f,%.1f,%.1f)", top, right, bottom, left)); }
    void js(String s) { runOnUiThread(() -> { if (web != null) web.evaluateJavascript(s, null); }); }
    /** Follow the phone's own font size, plus the app's large text option. */
    void zoom() { web.getSettings().setTextZoom(Math.round(100 * getResources().getConfiguration().fontScale * (Store.on(this, "large", false) ? 1.25f : 1f))); }
    private void go(Intent i) {
        if (i != null && "android.media.action.MEDIA_PLAY_FROM_SEARCH".equals(i.getAction())) { // "play Al-Mulk" by voice
            String q = i.getStringExtra("query");
            int s = q == null || q.isEmpty() ? Store.i(this, "lastS", 1) : PlayerService.find(this, q);
            if (s > 0) startForegroundService(new Intent(this, PlayerService.class).setAction("open").putExtra("s", s).putExtra("a", q == null || q.isEmpty() ? Store.i(this, "lastA", 1) : 1));
            i.setAction(Intent.ACTION_MAIN);
        }
        String p = i == null ? null : i.getStringExtra("page");
        if (p != null && p.matches("[a-z0-9/]+")) { js("window.openPage&&openPage('" + p + "')"); i.removeExtra("page"); }
    }
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); setIntent(i); go(i); }
    @Override public void onConfigurationChanged(Configuration c) { super.onConfigurationChanged(c); zoom(); }
    @Override protected void onResume() { super.onResume(); web.onResume(); Alarms.refresh(this); js("window.resumed&&resumed()"); if (System.currentTimeMillis() - moonCheck > 6 * 3600000L) { moonCheck = System.currentTimeMillis(); Bridge.fetchHijri(this); } if (compass) compass(true); }
    @Override protected void onPause() { sensors.unregisterListener(this); web.onPause(); super.onPause(); }
    @Override protected void onDestroy() { web.destroy(); web = null; super.onDestroy(); }
    /** While the app is open, one press of a volume key stops the athaan. */
    @Override public boolean dispatchKeyEvent(android.view.KeyEvent e) {
        int k = e.getKeyCode();
        if (AthaanService.sounding && (k == android.view.KeyEvent.KEYCODE_VOLUME_DOWN || k == android.view.KeyEvent.KEYCODE_VOLUME_UP)) { stopService(new Intent(this, AthaanService.class)); return true; }
        return super.dispatchKeyEvent(e);
    }
    @Override public void onBackPressed() { web.evaluateJavascript("window.back?back():false", r -> { if (!"true".equals(r)) moveTaskToBack(true); }); }

    void pickAthaan(boolean fajr) {
        try { startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("audio/*"), fajr ? 11 : 10); }
        catch (RuntimeException e) { js("athaanPicked(false)"); }
    }
    @Override protected void onActivityResult(int code, int result, Intent d) {
        super.onActivityResult(code, result, d);
        if ((code == 10 || code == 11) && result == RESULT_OK && d != null && d.getData() != null) Bridge.copyAthaan(this, d.getData(), code == 11);
    }

    boolean has(String perm) { return checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED; }
    void ask(String what) {
        if (what.equals("location")) requestPermissions(new String[] {Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, 1);
        else if (Build.VERSION.SDK_INT >= 33) requestPermissions(new String[] {Manifest.permission.POST_NOTIFICATIONS}, 2);
        else js("asked('notifications',true)");
    }
    @Override public void onRequestPermissionsResult(int code, String[] p, int[] g) {
        boolean ok = false;
        for (int x : g) ok |= x == PackageManager.PERMISSION_GRANTED;
        js("asked('" + (code == 1 ? "location" : "notifications") + "'," + ok + ")");
        if (ok) Alarms.refresh(this);
    }

    /** False if this phone has no compass. */
    boolean compass(boolean on) {
        compass = on;
        sensors.unregisterListener(this);
        if (!on) return true;
        Sensor s = sensors.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR), m = sensors.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD);
        if (s == null || m == null) return false;
        sensors.registerListener(this, m, SensorManager.SENSOR_DELAY_UI);
        return sensors.registerListener(this, s, SensorManager.SENSOR_DELAY_UI);
    }
    @Override public void onAccuracyChanged(Sensor s, int a) { if (s.getType() == Sensor.TYPE_MAGNETIC_FIELD) { accuracy = a; } }
    @Override public void onSensorChanged(SensorEvent e) {
        if (e.sensor.getType() == Sensor.TYPE_MAGNETIC_FIELD) { accuracy = e.accuracy; return; }
        if (e.timestamp - lastHeading < 50_000_000L) return;
        lastHeading = e.timestamp;
        float[] r = new float[9], q = new float[9], o = new float[3];
        SensorManager.getRotationMatrixFromVector(r, e.values);
        int rot = getWindowManager().getDefaultDisplay().getRotation(), x = SensorManager.AXIS_X, y = SensorManager.AXIS_Y;
        if (rot == Surface.ROTATION_90) { x = SensorManager.AXIS_Y; y = SensorManager.AXIS_MINUS_X; }
        else if (rot == Surface.ROTATION_180) { x = SensorManager.AXIS_MINUS_X; y = SensorManager.AXIS_MINUS_Y; }
        else if (rot == Surface.ROTATION_270) { x = SensorManager.AXIS_MINUS_Y; y = SensorManager.AXIS_X; }
        SensorManager.remapCoordinateSystem(r, x, y, q);
        SensorManager.getOrientation(q, o);
        double deg = Math.toDegrees(o[0]);
        if (Store.hasPlace(this)) deg += new GeomagneticField((float) Store.d(this, "lat"), (float) Store.d(this, "lng"), 0, System.currentTimeMillis()).getDeclination(); // magnetic to true north
        js(String.format(Locale.US, "window.heading&&heading(%.1f,%d,%.0f)", (deg + 360) % 360, accuracy, Math.max(Math.abs(Math.toDegrees(o[1])), Math.abs(Math.toDegrees(o[2])))));
    }
}
