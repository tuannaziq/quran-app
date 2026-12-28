package com.tuannaziq.quran;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import java.time.DayOfWeek;
import java.time.LocalDate;
import org.json.JSONArray;

/** Keeps exactly one exact alarm set for each upcoming event. Every alarm that fires sets them all again. */
final class Alarms {
    private Alarms() {}
    static final String DAILY = "daily", JUMUAH = "jumuah";

    static void schedule(Context c) {
        long now = System.currentTimeMillis();
        LocalDate today = LocalDate.now(Times.zone(c));
        for (int i = 0; i < 6; i++) {
            Intent in = new Intent(c, AlarmReceiver.class).setAction("prayer").putExtra("i", i);
            boolean set = false;
            for (int k = 0; k < 2 && !set; k++) {
                LocalDate d = today.plusDays(k);
                int[] t = Times.forDay(c, d);
                if (t == null) break;
                long at = Times.millis(c, d, t[i]);
                if (at > now) { exact(c, 10 + i, at, in.putExtra("at", at).putExtra("min", t[i])); set = true; }
            }
            if (!set) cancel(c, 10 + i, in);
        }
        // Midnight for the dates on the widgets, and quarter hours in the last hour before a prayer for the live countdown
        long tick = Times.millis(c, today.plusDays(1), 0) + 2000;
        Times.Next n = Build.VERSION.SDK_INT >= 36 && Store.on(c, "countdown", true) ? Times.next(c, now) : null;
        if (n != null) for (int q = 4; q >= 1; q--) { long at = n.at - q * 15 * 60000L; if (at > now + 1000) { tick = Math.min(tick, at); break; } }
        exact(c, 22, tick, new Intent(c, AlarmReceiver.class).setAction("tick"));
        Intent v = new Intent(c, AlarmReceiver.class).setAction(DAILY);
        if (Store.on(c, "votd", true)) {
            long at = Times.millis(c, today, 7 * 60);
            if (at <= now) at = Times.millis(c, today.plusDays(1), 7 * 60);
            exact(c, 20, at, v.putExtra("at", at));
        } else cancel(c, 20, v);
        Intent j = new Intent(c, AlarmReceiver.class).setAction(JUMUAH);
        boolean set = false;
        if (Store.on(c, "jumuah", true)) {
            for (int k = 0; k <= 7 && !set; k++) {
                LocalDate d = today.plusDays(k);
                if (d.getDayOfWeek() != DayOfWeek.FRIDAY) continue;
                int[] t = Times.forDay(c, d);
                if (t == null) break;
                long at = Times.millis(c, d, t[2] - 60);
                if (at > now) { exact(c, 21, at, j.putExtra("at", at).putExtra("min", t[2])); set = true; }
            }
        }
        if (!set) cancel(c, 21, j);
    }
    private static PendingIntent pi(Context c, int code, Intent i) {
        return PendingIntent.getBroadcast(c, code, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
    static boolean canExact(Context c) {
        return Build.VERSION.SDK_INT < 31 || c.getSystemService(AlarmManager.class).canScheduleExactAlarms();
    }
    private static void exact(Context c, int code, long at, Intent i) {
        AlarmManager m = c.getSystemService(AlarmManager.class);
        if (canExact(c)) m.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi(c, code, i));
        else m.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi(c, code, i));
    }
    private static void cancel(Context c, int code, Intent i) { c.getSystemService(AlarmManager.class).cancel(pi(c, code, i)); }

    static int[] verseOfDay(Context c) {
        try {
            JSONArray a = new JSONArray(Store.asset(c, "data/votd.json"));
            JSONArray v = a.getJSONArray((int) Math.floorMod(LocalDate.now().toEpochDay(), (long) a.length()));
            return new int[] {v.getInt(0), v.getInt(1)};
        } catch (Exception e) { return new int[] {94, 6}; }
    }
    /** Call after any change to place, settings or time. */
    static void refresh(Context c) { Notif.channels(c); schedule(c); Notif.countdown(c); Widgets.update(c); }
}
