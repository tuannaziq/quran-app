package com.tuannaziq.quran;

import android.content.Context;
import android.icu.util.IslamicCalendar;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import org.json.JSONObject;

/**
 * Hijri dates. Sri Lanka follows confirmed month starts from hijri/sri-lanka.json (the announced moon sighting).
 * Months not announced yet are estimated and marked expected. Elsewhere Umm al-Qura is used.
 */
final class Hijri {
    final int y, m, d; final boolean expected;
    private Hijri(int y, int m, int d, boolean e) { this.y = y; this.m = m; this.d = d; expected = e; }

    static final String URL = "https://raw.githubusercontent.com/tuannaziq/quran-app/main/hijri/sri-lanka.json";

    static LocalDate ummAlQura(int y, int m) {
        IslamicCalendar c = new IslamicCalendar(android.icu.util.TimeZone.GMT_ZONE);
        c.setCalculationType(IslamicCalendar.CalculationType.ISLAMIC_UMALQURA);
        c.clear();
        c.set(y, m - 1, 1, 12, 0, 0);
        return LocalDate.ofEpochDay(Math.floorDiv(c.getTimeInMillis(), 86400000L));
    }
    private static JSONObject confirmed(Context c) {
        try {
            String s = Store.s(c, "hijriFile", "");
            return new JSONObject(s.isEmpty() ? Store.asset(c, "data/hijri-sri-lanka.json") : s).getJSONObject("starts");
        } catch (Exception e) { return new JSONObject(); }
    }
    static final class Start { final LocalDate date; final boolean expected; Start(LocalDate d, boolean e) { date = d; expected = e; } }

    static Start start(Context c, int y, int m) {
        while (m > 12) { m -= 12; y++; }
        while (m < 1) { m += 12; y--; }
        LocalDate u = ummAlQura(y, m);
        if (!Times.lanka(c)) return new Start(u, false);
        JSONObject f = confirmed(c);
        String s = f.optString(String.format(Locale.US, "%d-%02d", y, m), "");
        if (!s.isEmpty()) return new Start(LocalDate.parse(s), false);
        LocalDate guess = u.plusDays(1);
        String prev = f.optString(m == 1 ? String.format(Locale.US, "%d-12", y - 1) : String.format(Locale.US, "%d-%02d", y, m - 1), "");
        if (!prev.isEmpty()) { // a Hijri month has 29 or 30 days
            LocalDate p = LocalDate.parse(prev);
            if (guess.isBefore(p.plusDays(29))) guess = p.plusDays(29);
            if (guess.isAfter(p.plusDays(30))) guess = p.plusDays(30);
        }
        return new Start(guess, true);
    }
    static Hijri of(Context c, LocalDate day) {
        day = day.plusDays(Store.i(c, "hijriAdj", 0));
        IslamicCalendar i = new IslamicCalendar(android.icu.util.TimeZone.GMT_ZONE);
        i.setCalculationType(IslamicCalendar.CalculationType.ISLAMIC_UMALQURA);
        i.setTimeInMillis(day.toEpochDay() * 86400000L + 43200000L);
        int y = i.get(IslamicCalendar.YEAR), m = i.get(IslamicCalendar.MONTH) + 1;
        Start s = start(c, y, m);
        if (day.isBefore(s.date)) { if (--m < 1) { m = 12; y--; } s = start(c, y, m); }
        else { Start n = start(c, y, m + 1); if (!day.isBefore(n.date)) { if (++m > 12) { m = 1; y++; } s = n; } }
        return new Hijri(y, m, (int) ChronoUnit.DAYS.between(s.date, day) + 1, s.expected);
    }
    String text(Context c) {
        String n = Store.t(c, "hm" + m);
        return "en".equals(Store.s(c, "lang", "en")) ? d + " " + n + " " + y : n + " " + d + ", " + y;
    }
}
