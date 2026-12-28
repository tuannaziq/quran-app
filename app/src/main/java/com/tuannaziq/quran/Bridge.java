package com.tuannaziq.quran;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Intent;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.telephony.TelephonyManager;
import android.webkit.JavascriptInterface;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** What the screens may ask the phone to do. Only files inside the app can reach this. */
final class Bridge {
    private final MainActivity a;
    private static final ExecutorService bg = Executors.newSingleThreadExecutor();
    private static volatile String downloading = "";
    private static volatile int percent;
    Bridge(MainActivity a) { this.a = a; }

    @JavascriptInterface public String get(String k, String d) { return Store.s(a, k, d); }
    @JavascriptInterface public void set(String k, String v) {
        Store.put(a, k, v);
        if (k.equals("large")) a.runOnUiThread(a::zoom);
        else if (!k.startsWith("last")) a.runOnUiThread(() -> Alarms.refresh(a));
    }
    @JavascriptInterface public String version() { return BuildInfo.version(a); }

    // Permissions
    @JavascriptInterface public boolean allowed(String what) {
        switch (what) {
            case "location": return a.has(Manifest.permission.ACCESS_COARSE_LOCATION) || a.has(Manifest.permission.ACCESS_FINE_LOCATION);
            case "notifications": return Notif.nm(a).areNotificationsEnabled();
            case "battery": return a.getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(a.getPackageName());
            case "exact": return Alarms.canExact(a);
            case "live": return Build.VERSION.SDK_INT < 36 || Notif.nm(a).canPostPromotedNotifications();
            default: return false;
        }
    }
    @JavascriptInterface public void ask(String what) { a.runOnUiThread(() -> a.ask(what)); }
    @SuppressLint("BatteryLife")
    @JavascriptInterface public void askBattery() { open(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + a.getPackageName()))); }
    @JavascriptInterface public void appSettings() { open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + a.getPackageName()))); }
    @JavascriptInterface public void notificationSettings() { open(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, a.getPackageName())); }
    /** Whether this phone can show live notifications at all (Android 16 and newer). */
    @JavascriptInterface public boolean hasLive() { return Build.VERSION.SDK_INT >= 36; }
    @JavascriptInterface public void liveSettings() {
        if (Build.VERSION.SDK_INT < 36 || !open(new Intent(Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, a.getPackageName()))) notificationSettings();
    }
    private boolean open(Intent i) {
        try { a.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return true; } catch (Exception e) { return false; }
    }

    // Place
    @SuppressLint("MissingPermission")
    @JavascriptInterface public void locate() {
        if (!allowed("location")) { a.js("located(false)"); return; }
        a.runOnUiThread(() -> {
            LocationManager m = a.getSystemService(LocationManager.class);
            Handler h = new Handler(Looper.getMainLooper());
            boolean[] done = {false};
            LocationListener l = new LocationListener() {
                @Override public void onLocationChanged(Location x) {
                    if (done[0]) return;
                    done[0] = true; m.removeUpdates(this); saved(x.getLatitude(), x.getLongitude());
                }
                @Override public void onStatusChanged(String p, int s, Bundle b) { }
                @Override public void onProviderEnabled(String p) { }
                @Override public void onProviderDisabled(String p) { }
            };
            Location best = null;
            for (String p : m.getProviders(true)) {
                try {
                    Location x = m.getLastKnownLocation(p);
                    if (x != null && (best == null || x.getTime() > best.getTime())) best = x;
                    if (!p.equals(LocationManager.PASSIVE_PROVIDER)) m.requestLocationUpdates(p, 0, 0, l, Looper.getMainLooper());
                } catch (SecurityException | IllegalArgumentException ignored) { }
            }
            final Location last = best;
            if (last != null && System.currentTimeMillis() - last.getTime() < 10 * 60000L) { l.onLocationChanged(last); return; }
            h.postDelayed(() -> {
                if (done[0]) return;
                done[0] = true; m.removeUpdates(l);
                if (last != null) saved(last.getLatitude(), last.getLongitude()); else a.js("located(false)");
            }, 20000);
        });
    }
    private void saved(double lat, double lng) {
        bg.execute(() -> {
            String place = "", country = "";
            try {
                List<Address> r = new Geocoder(a, Locale.ENGLISH).getFromLocation(lat, lng, 1);
                if (r != null && !r.isEmpty()) {
                    Address x = r.get(0);
                    country = x.getCountryCode() == null ? "" : x.getCountryCode();
                    place = x.getLocality() != null ? x.getLocality() : x.getSubAdminArea() != null ? x.getSubAdminArea() : x.getAdminArea() != null ? x.getAdminArea() : "";
                }
            } catch (Exception ignored) { }
            if (country.isEmpty()) { TelephonyManager t = a.getSystemService(TelephonyManager.class); if (t != null) country = t.getNetworkCountryIso().toUpperCase(Locale.ROOT); }
            Store.p(a).edit().putString("lat", "" + lat).putString("lng", "" + lng).putString("country", country)
                .putString("place", place.isEmpty() ? String.format(Locale.US, "%.2f, %.2f", lat, lng) : place).putString("zone", "").commit();
            a.runOnUiThread(() -> { Alarms.refresh(a); a.js("located(true)"); });
        });
    }

    // Prayer times and calendar
    @JavascriptInterface public String day(int plus) {
        JSONObject o = new JSONObject();
        try {
            LocalDate d = LocalDate.now(Times.zone(a)).plusDays(plus);
            int[] t = Times.forDay(a, d);
            Hijri h = Hijri.of(a, d);
            o.put("date", d.toString()).put("hijri", h.text(a)).put("expected", h.expected).put("place", Store.s(a, "place", ""));
            boolean lk = Times.lanka(a);
            o.put("lanka", lk).put("zone", lk ? Times.acjuZone(a) : "").put("method", lk || !Store.hasPlace(a) ? "" : Times.method(a, d).name);
            if (t != null) {
                JSONArray x = new JSONArray(), q = new JSONArray();
                for (int i = 0; i < 6; i++) { x.put(Times.clock(a, t[i])); q.put(i == 1 ? "" : Times.clock(a, t[i] + Times.iqamah(a, i))); }
                o.put("times", x).put("iqamah", q);
            }
            Times.Next n = Times.next(a, System.currentTimeMillis());
            if (n != null) o.put("next", n.index).put("nextAt", n.at).put("nextToday", n.day.equals(d)).put("nextClock", Times.clock(a, n.minutes)).put("nextIqamah", Times.clock(a, n.minutes + Times.iqamah(a, n.index)));
        } catch (JSONException ignored) { }
        return o.toString();
    }
    /** Hijri month: first day in the English calendar, length, and whether it is only expected. */
    @JavascriptInterface public String month(int y, int m) {
        try {
            while (m > 12) { m -= 12; y++; }
            while (m < 1) { m += 12; y--; }
            Hijri.Start s = Hijri.start(a, y, m), n = Hijri.start(a, y, m + 1);
            int adj = Store.i(a, "hijriAdj", 0);
            return new JSONObject().put("y", y).put("m", m).put("start", s.date.minusDays(adj).toString()).put("days", n.date.toEpochDay() - s.date.toEpochDay()).put("expected", s.expected).toString();
        } catch (JSONException e) { return "{}"; }
    }
    @JavascriptInterface public String today() {
        Hijri h = Hijri.of(a, LocalDate.now(Times.zone(a)));
        return "{\"y\":" + h.y + ",\"m\":" + h.m + ",\"d\":" + h.d + ",\"date\":\"" + LocalDate.now(Times.zone(a)) + "\"}";
    }
    @JavascriptInterface public String votd() { int[] v = Alarms.verseOfDay(a); return "[" + v[0] + "," + v[1] + "]"; }
    static void fetchHijri(android.content.Context c) {
        android.content.Context x = c.getApplicationContext();
        bg.execute(() -> {
            try {
                HttpURLConnection u = (HttpURLConnection) new URL(Hijri.URL).openConnection();
                u.setConnectTimeout(8000); u.setReadTimeout(8000);
                String s = new String(Store.bytes(u.getInputStream()), StandardCharsets.UTF_8);
                JSONObject st = new JSONObject(s).getJSONObject("starts");
                for (java.util.Iterator<String> i = st.keys(); i.hasNext(); ) { String k = i.next(); if (!k.matches("\\d{4}-\\d{2}")) return; LocalDate.parse(st.getString(k)); }
                if (st.length() > 0 && !s.equals(Store.s(x, "hijriFile", ""))) { Store.p(x).edit().putString("hijriFile", s).commit(); new Handler(Looper.getMainLooper()).post(() -> Widgets.update(x)); }
            } catch (Exception ignored) { } // keep the last good copy
        });
    }

    // Qibla and masjids
    @JavascriptInterface public String qibla() {
        if (!Store.hasPlace(a)) return "";
        double x = Store.d(a, "lat"), y = Store.d(a, "lng");
        return String.format(Locale.US, "{\"deg\":%.1f,\"km\":%.0f}", Calc.qibla(x, y), Calc.kmToMakkah(x, y));
    }
    @JavascriptInterface public boolean compass(boolean on) {
        if (!on) { a.runOnUiThread(() -> a.compass(false)); return true; }
        android.hardware.SensorManager s = a.getSystemService(android.hardware.SensorManager.class);
        boolean ok = s.getDefaultSensor(android.hardware.Sensor.TYPE_ROTATION_VECTOR) != null && s.getDefaultSensor(android.hardware.Sensor.TYPE_MAGNETIC_FIELD) != null;
        if (ok) a.runOnUiThread(() -> a.compass(true));
        return ok;
    }
    @JavascriptInterface public void buzz() {
        android.os.Vibrator v = a.getSystemService(android.os.Vibrator.class);
        if (v != null) v.vibrate(android.os.VibrationEffect.createOneShot(60, android.os.VibrationEffect.DEFAULT_AMPLITUDE));
    }
    @JavascriptInterface public boolean masjids() {
        String g = Store.hasPlace(a) ? Store.s(a, "lat", "0") + "," + Store.s(a, "lng", "0") : "0,0";
        return open(new Intent(Intent.ACTION_VIEW, Uri.parse("geo:" + g + "?q=" + Uri.encode("masjid mosque"))));
    }

    // Recitation
    private void player(String act, java.util.function.Consumer<Intent> x) {
        Intent i = new Intent(a, PlayerService.class).setAction(act);
        x.accept(i);
        a.runOnUiThread(() -> { try { a.startForegroundService(i); } catch (RuntimeException ignored) { } });
    }
    @JavascriptInterface public void play(int s, int v) { player("open", i -> i.putExtra("s", s).putExtra("a", v)); }
    @JavascriptInterface public void player(String act) { if (act.matches("toggle|next|prev|stop")) player(act, i -> { }); }
    @JavascriptInterface public void seek(double ms) { player("seek", i -> i.putExtra("ms", (long) ms)); }
    @JavascriptInterface public String state() {
        JSONObject o = PlayerService.state(a);
        try { o.put("dl", downloading).put("pct", percent); } catch (JSONException ignored) { }
        return o.toString();
    }

    // Athaan
    @JavascriptInterface public void addWidget() {
        android.appwidget.AppWidgetManager m = android.appwidget.AppWidgetManager.getInstance(a);
        if (m.isRequestPinAppWidgetSupported()) m.requestPinAppWidget(new android.content.ComponentName(a, Widgets.Big.class), null, null);
    }
    @JavascriptInterface public void testAthaan(boolean fajr) { a.runOnUiThread(() -> AthaanService.start(a, fajr ? 0 : 4, 0, true)); }
    @JavascriptInterface public void stopAthaan() { a.runOnUiThread(() -> a.stopService(new Intent(a, AthaanService.class))); }
    @JavascriptInterface public void pickAthaan(boolean fajr) { a.runOnUiThread(() -> a.pickAthaan(fajr)); }
    @JavascriptInterface public boolean ownAthaan(boolean fajr) { return AthaanService.own(a, fajr).exists(); }
    @JavascriptInterface public void resetAthaan(boolean fajr) { AthaanService.own(a, fajr).delete(); }
    static void copyAthaan(MainActivity a, Uri u, boolean fajr) {
        bg.execute(() -> {
            boolean ok = false;
            File to = AthaanService.own(a, fajr), tmp = new File(to.getPath() + ".part");
            to.getParentFile().mkdirs();
            try (InputStream in = a.getContentResolver().openInputStream(u); FileOutputStream o = new FileOutputStream(tmp)) {
                byte[] b = new byte[32768]; long n = 0;
                for (int r; (r = in.read(b)) > 0; ) { o.write(b, 0, r); if ((n += r) > 40_000_000L) throw new java.io.IOException("Too big"); }
                android.media.MediaPlayer m = new android.media.MediaPlayer(); // must be a file this phone can play
                try { m.setDataSource(tmp.getPath()); m.prepare(); ok = m.getDuration() > 1000; } finally { m.release(); }
            } catch (Exception ignored) { }
            if (ok) ok = tmp.renameTo(to); else tmp.delete();
            a.js("athaanPicked(" + ok + ")");
        });
    }

    // More translations, from quran.com
    private static String text(String url, String post) throws Exception {
        HttpURLConnection u = (HttpURLConnection) new URL(url).openConnection();
        u.setConnectTimeout(15000); u.setReadTimeout(45000);
        u.setRequestProperty("User-Agent", "tuannaziq-quran-app");
        if (post != null) { u.setDoOutput(true); u.setRequestProperty("Content-Type", "application/x-www-form-urlencoded"); u.getOutputStream().write(("data=" + Uri.encode(post)).getBytes(StandardCharsets.UTF_8)); }
        if (u.getResponseCode() != 200) throw new java.io.IOException("HTTP " + u.getResponseCode());
        return new String(Store.bytes(u.getInputStream()), StandardCharsets.UTF_8);
    }
    @JavascriptInterface public void translations() {
        bg.execute(() -> {
            String r = "null";
            try {
                JSONArray in = new JSONObject(text("https://api.quran.com/api/v4/resources/translations", null)).getJSONArray("translations"), o = new JSONArray();
                for (int i = 0; i < in.length(); i++) { JSONObject x = in.getJSONObject(i); o.put(new JSONArray().put(x.getInt("id")).put(x.optString("language_name")).put(x.optString("name"))); }
                r = o.toString();
            } catch (Exception ignored) { }
            a.js("gotTranslations(" + r + ")");
        });
    }
    @JavascriptInterface public void getTranslation(int id) {
        bg.execute(() -> {
            boolean ok = false;
            File dir = new File(a.getFilesDir(), "tr/d" + id);
            try {
                JSONArray t = new JSONObject(text("https://api.quran.com/api/v4/quran/translations/" + id, null)).getJSONArray("translations"), n = new JSONArray(Store.asset(a, "data/counts.json"));
                if (t.length() != 6236) throw new java.io.IOException("Not all verses");
                dir.mkdirs();
                for (int s = 0, k = 0; s < 114; s++) {
                    JSONArray o = new JSONArray();
                    for (int v = 0; v < n.getInt(s); v++, k++) {
                        String x = t.getJSONObject(k).getString("text").replaceAll("(?s)<sup[^>]*>.*?</sup>", ""); // footnote numbers
                        o.put(x.indexOf('<') >= 0 || x.indexOf('&') >= 0 ? android.text.Html.fromHtml(x, 0).toString().trim() : x.trim());
                    }
                    try (FileOutputStream f = new FileOutputStream(new File(dir, (s + 1) + ".json"))) { f.write(o.toString().getBytes(StandardCharsets.UTF_8)); }
                }
                ok = true;
            } catch (Exception ignored) { }
            a.js("translationDone(" + id + "," + ok + ")");
        });
    }

    // Masjids near the saved place, from OpenStreetMap
    @JavascriptInterface public void nearby() {
        bg.execute(() -> {
            String r = "null";
            try {
                double la = Store.d(a, "lat"), lo = Store.d(a, "lng");
                String q = String.format(Locale.US, "[out:json][timeout:25];nwr(around:6000,%.4f,%.4f)[amenity=place_of_worship][religion=muslim];out center tags 150;", la, lo);
                JSONArray e = new JSONObject(text("https://overpass-api.de/api/interpreter", q)).getJSONArray("elements"), o = new JSONArray();
                for (int i = 0; i < e.length(); i++) {
                    JSONObject x = e.getJSONObject(i), p = x.has("lat") ? x : x.optJSONObject("center"), g = x.optJSONObject("tags");
                    if (p == null) continue;
                    double y = p.getDouble("lat"), z = p.getDouble("lon");
                    float[] d = new float[2];
                    Location.distanceBetween(la, lo, y, z, d);
                    String lang = Store.s(a, "lang", "en"), nm = g == null ? "" : g.optString("name:" + lang, g.optString("name:en", g.optString("name", "")));
                    o.put(new JSONArray().put(nm).put(Math.round(d[0])).put(Math.round((d[1] + 360) % 360)).put(y).put(z));
                }
                r = o.toString();
            } catch (Exception ignored) { }
            a.js("gotMasjids(" + r + ")");
        });
    }
    @JavascriptInterface public boolean directions(double la, double lo, String name) {
        return open(new Intent(Intent.ACTION_VIEW, Uri.parse(String.format(Locale.US, "geo:%f,%f?q=%f,%f(", la, lo, la, lo) + Uri.encode(name) + ")")));
    }

    // Downloads
    @JavascriptInterface public String downloaded() {
        JSONArray r = new JSONArray();
        String[] f = new File(a.getFilesDir(), "audio/" + Store.s(a, "reciter", "7")).list();
        if (f != null) for (String x : f) if (x.matches("\\d+\\.mp3")) r.put(Integer.parseInt(x.replace(".mp3", "")));
        return r.toString();
    }
    @JavascriptInterface public void delete(int s) { PlayerService.file(a, Store.s(a, "reciter", "7"), "" + s).delete(); }
    @JavascriptInterface public void download(int s) {
        String rec = Store.s(a, "reciter", "7"), audhu = PlayerService.reciter(a).optString("audhu", "");
        bg.execute(() -> {
            boolean ok = true;
            try {
                downloading = "" + s; percent = 0;
                // Al-Fatihah comes too, because the Bismillah is taken from it.
                for (int x : s == 1 ? new int[] {1} : new int[] {1, s}) {
                    if (PlayerService.file(a, rec, "" + x).exists()) continue;
                    fetch(Store.json(a, "data/t/" + rec + "/" + x + ".json").getString("u"), PlayerService.file(a, rec, "" + x), x == s);
                }
                if (!audhu.isEmpty() && !PlayerService.file(a, rec, "audhu").exists()) fetch(audhu, PlayerService.file(a, rec, "audhu"), false);
            } catch (Exception e) { ok = PlayerService.file(a, rec, "" + s).exists(); }
            downloading = "";
            a.js("downloadDone(" + s + "," + ok + ")");
        });
    }
    private static void fetch(String url, File to, boolean show) throws Exception {
        to.getParentFile().mkdirs();
        File tmp = new File(to.getPath() + ".part");
        HttpURLConnection u = (HttpURLConnection) new URL(url).openConnection();
        u.setConnectTimeout(15000); u.setReadTimeout(20000);
        if (u.getResponseCode() != 200) throw new java.io.IOException("HTTP " + u.getResponseCode());
        long size = u.getContentLengthLong(), n = 0;
        try (InputStream in = u.getInputStream(); FileOutputStream o = new FileOutputStream(tmp)) {
            byte[] b = new byte[32768];
            for (int r; (r = in.read(b)) > 0; ) { o.write(b, 0, r); n += r; if (show && size > 0) percent = (int) (n * 100 / size); }
        }
        if (size > 0 && n != size || !tmp.renameTo(to)) { tmp.delete(); throw new java.io.IOException("Incomplete"); }
    }
}
