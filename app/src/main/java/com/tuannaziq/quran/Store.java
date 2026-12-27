package com.tuannaziq.quran;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Settings and bundled data. */
final class Store {
    private Store() {}

    static SharedPreferences p(Context c) { return c.getSharedPreferences("quran", Context.MODE_PRIVATE); }
    static String s(Context c, String k, String d) { return p(c).getString(k, d); }
    static void put(Context c, String k, String v) { p(c).edit().putString(k, v).apply(); }
    static boolean on(Context c, String k, boolean d) { return "1".equals(s(c, k, d ? "1" : "0")); }
    static int i(Context c, String k, int d) {
        try { return Integer.parseInt(s(c, k, "" + d)); } catch (NumberFormatException e) { return d; }
    }
    static double d(Context c, String k) {
        try { return Double.parseDouble(s(c, k, "NaN")); } catch (NumberFormatException e) { return Double.NaN; }
    }
    static boolean hasPlace(Context c) { return !Double.isNaN(d(c, "lat")) && !Double.isNaN(d(c, "lng")); }

    static byte[] bytes(InputStream in) throws IOException {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        byte[] b = new byte[16384];
        for (int n; (n = in.read(b)) > 0; ) o.write(b, 0, n);
        in.close();
        return o.toByteArray();
    }
    static String asset(Context c, String path) {
        try { return new String(bytes(c.getAssets().open(path)), StandardCharsets.UTF_8); }
        catch (IOException e) { return null; }
    }
    static JSONObject json(Context c, String path) {
        String s = asset(c, path);
        try { return s == null ? null : new JSONObject(s); } catch (JSONException e) { return null; }
    }
    /** Verse text, exactly as bundled. set is "ar", "en", "si" or "ta". */
    static String verse(Context c, String set, int surah, int ayah) {
        String s = null;
        if (set.matches("d\\d+")) { // a translation the user downloaded
            try { s = new String(bytes(new java.io.FileInputStream(new java.io.File(c.getFilesDir(), "tr/" + set + "/" + surah + ".json"))), StandardCharsets.UTF_8); } catch (IOException ignored) { }
        } else s = asset(c, "data/" + set + "/" + surah + ".json");
        try { return s == null ? "" : new JSONArray(s).getString(ayah - 1); } catch (JSONException e) { return ""; }
    }
    static String surahName(Context c, int surah) {
        String s = asset(c, "data/names/" + s(c, "lang", "en") + ".json");
        try { return new JSONArray(s).getString(surah - 1); } catch (Exception e) { return "Surah " + surah; }
    }
    /** Interface words for notifications and widgets. */
    static String t(Context c, String key) {
        JSONObject o = json(c, "web/words.json");
        if (o == null) return key;
        JSONObject l = o.optJSONObject(s(c, "lang", "en"));
        String v = l == null ? "" : l.optString(key, "");
        if (v.isEmpty()) { JSONObject en = o.optJSONObject("en"); v = en == null ? key : en.optString(key, key); }
        return v;
    }
}
