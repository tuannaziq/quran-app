package com.tuannaziq.quran;

import android.content.Context;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

/** Prayer times for the saved place. Sri Lanka uses the ACJU timetable; everywhere else is calculated. */
final class Times {
    private Times() {}
    static final String[] KEYS = {"fajr", "sunrise", "dhuhr", "asr", "maghrib", "isha"};
    private static JSONObject acju;

    static boolean lanka(Context c) {
        double a = Store.d(c, "lat"), o = Store.d(c, "lng");
        return a >= 5.85 && a <= 9.90 && o >= 79.50 && o <= 82.00;
    }
    static ZoneId zone(Context c) { return ZoneId.systemDefault(); }

    /** ACJU zone "01" to "13": the one the user picked, else that of the nearest listed town. */
    static String acjuZone(Context c) {
        String z = Store.s(c, "zone", "");
        return z.isEmpty() ? nearestZone(c) : z;
    }
    static String nearestZone(Context c) {
        double a = Store.d(c, "lat"), o = Store.d(c, "lng"), best = 1e9;
        String r = "01";
        try {
            JSONArray towns = Store.json(c, "data/acju-zones.json").getJSONArray("towns");
            for (int i = 0; i < towns.length(); i++) {
                JSONArray t = towns.getJSONArray(i);
                double d = Math.hypot(t.getDouble(1) - a, (t.getDouble(2) - o) * Math.cos(Math.toRadians(a)));
                if (d < best) { best = d; r = t.getString(3); }
            }
        } catch (Exception ignored) { }
        return r;
    }

    /** Minutes after midnight in the order of KEYS, or null if there is no place or no answer. */
    static synchronized int[] forDay(Context c, LocalDate day) {
        if (!Store.hasPlace(c)) return null;
        if (lanka(c)) {
            try {
                if (acju == null) acju = Store.json(c, "data/acju.json");
                JSONArray r = acju.getJSONObject(acjuZone(c)).getJSONArray(String.format(Locale.US, "%02d-%02d", day.getMonthValue(), day.getDayOfMonth()));
                int[] o = new int[6];
                for (int i = 0; i < 6; i++) o[i] = r.getInt(i);
                return o;
            } catch (Exception e) { return null; }
        }
        double tz = zone(c).getRules().getOffset(day.atTime(12, 0).atZone(zone(c)).toInstant()).getTotalSeconds() / 3600.0;
        return Calc.times(day.getYear(), day.getMonthValue(), day.getDayOfMonth(), Store.d(c, "lat"), Store.d(c, "lng"), tz, method(c, day), Store.on(c, "hanafi", false));
    }
    static Calc.Method method(Context c, LocalDate day) {
        return Calc.method(Store.s(c, "country", ""), Hijri.of(c, day).m == 9);
    }
    static long millis(Context c, LocalDate day, int minutes) {
        return day.atStartOfDay(zone(c)).toLocalDate().atTime(0, 0).plusMinutes(minutes).atZone(zone(c)).toInstant().toEpochMilli();
    }
    static final class Next { int index; long at; int minutes; LocalDate day; }

    /** Next prayer after `now`. Sunrise is not a prayer, so it is skipped. */
    static Next next(Context c, long now) {
        LocalDate d = ZonedDateTime.ofInstant(Instant.ofEpochMilli(now), zone(c)).toLocalDate();
        for (int k = 0; k < 3; k++, d = d.plusDays(1)) {
            int[] t = forDay(c, d);
            if (t == null) continue;
            for (int i = 0; i < 6; i++) {
                if (i == 1) continue;
                long at = millis(c, d, t[i]);
                if (at > now) { Next n = new Next(); n.index = i; n.at = at; n.minutes = t[i]; n.day = d; return n; }
            }
        }
        return null;
    }
    static String clock(Context c, int minutes) {
        minutes = ((minutes % 1440) + 1440) % 1440;
        int h = minutes / 60, m = minutes % 60;
        if (android.text.format.DateFormat.is24HourFormat(c)) return String.format(Locale.US, "%02d:%02d", h, m);
        String t = String.format(Locale.US, "%d:%02d", h % 12 == 0 ? 12 : h % 12, m), ap = Store.t(c, h < 12 ? "am" : "pm");
        return "en".equals(Store.s(c, "lang", "en")) ? t + " " + ap : ap + " " + t;
    }
    /** Iqamah is set by each masjid, so it is only an offset the user chooses. */
    static int iqamah(Context c, int i) { return Store.i(c, "iq_" + KEYS[i], new int[] {30, 0, 15, 15, 10, 15}[i]); }
}
