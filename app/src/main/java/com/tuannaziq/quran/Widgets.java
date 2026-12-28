package com.tuannaziq.quran;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.graphics.Bitmap;
import android.os.SystemClock;
import android.view.View;
import android.widget.RemoteViews;
import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.Locale;

public final class Widgets {
    private Widgets() {}
    public static class Big extends Base { }
    public static class Next extends Base { }
    public static class Today extends Base { }
    public static class Verse extends Base { }
    public static class Playing extends Base { }

    public abstract static class Base extends AppWidgetProvider {
        @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { update(c); }
    }
    static void update(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        set(c, m, Big.class); set(c, m, Next.class); set(c, m, Today.class); set(c, m, Verse.class); set(c, m, Playing.class);
    }
    static void playing(Context c) { set(c, AppWidgetManager.getInstance(c), Playing.class); }

    private static void set(Context c, AppWidgetManager m, Class<?> k) {
        ComponentName n = new ComponentName(c, k);
        if (m == null || m.getAppWidgetIds(n).length == 0) return;
        m.updateAppWidget(n, k == Big.class ? big(c) : k == Next.class ? next(c) : k == Today.class ? today(c) : k == Verse.class ? verse(c) : player(c));
    }
    private static final String[] DAY = {"الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت", "الأحد"};

    /** The day in Arabic, both dates side by side, the countdown and all of today's times. */
    static RemoteViews big(Context c) {
        boolean glass = Store.on(c, "bigGlass", false);
        RemoteViews v = new RemoteViews(c.getPackageName(), glass ? R.layout.w_big_glass : R.layout.w_big);
        v.setOnClickPendingIntent(R.id.root, Notif.open(c, "prayers"));
        LocalDate d = LocalDate.now(Times.zone(c));
        Locale l = Locale.forLanguageTag(Store.s(c, "lang", "en"));
        v.setImageViewBitmap(R.id.ar, Notif.arabic(c, DAY[d.getDayOfWeek().getValue() - 1], (int) Notif.dp(c, 260), Notif.dp(c, 44), glass ? Notif.YELLOW : Notif.GREEN, 1));
        String day = d.getDayOfWeek().getDisplayName(TextStyle.FULL_STANDALONE, l), place = Store.s(c, "place", "");
        v.setTextViewText(R.id.a, place.isEmpty() ? day : day + ", " + place);
        v.setTextViewText(R.id.g1, "" + d.getDayOfMonth());
        v.setTextViewText(R.id.g2, d.getMonth().getDisplayName(TextStyle.FULL_STANDALONE, l));
        v.setTextViewText(R.id.g3, "" + d.getYear());
        Hijri h = Hijri.of(c, d);
        v.setTextViewText(R.id.h1, "" + h.d);
        v.setTextViewText(R.id.h2, Store.t(c, "hm" + h.m));
        v.setTextViewText(R.id.h3, "" + h.y);
        Times.Next n = Times.next(c, System.currentTimeMillis());
        v.setViewVisibility(R.id.ch, n == null ? View.GONE : View.VISIBLE);
        v.setTextViewText(R.id.b, n == null ? Store.t(c, "set_place") : Store.t(c, "next_in").replace("{x}", Store.t(c, Times.KEYS[n.index])));
        if (n != null) {
            v.setChronometer(R.id.ch, SystemClock.elapsedRealtime() + n.at - System.currentTimeMillis(), null, true);
            v.setChronometerCountDown(R.id.ch, true);
        }
        int[] t = Times.forDay(c, d);
        int[] col = {R.id.c0, R.id.c1, R.id.c2, R.id.c3, R.id.c4, R.id.c5}, nm = {R.id.n0, R.id.n1, R.id.n2, R.id.n3, R.id.n4, R.id.n5}, tm = {R.id.t0, R.id.t1, R.id.t2, R.id.t3, R.id.t4, R.id.t5};
        for (int i = 0; i < 6; i++) {
            boolean on = n != null && n.index == i && n.day.equals(d);
            v.setTextViewText(nm[i], Store.t(c, Times.KEYS[i]));
            v.setTextViewText(tm[i], t == null ? "" : Times.clock(c, t[i]).replaceAll("[^0-9:]", ""));
            v.setInt(col[i], "setBackgroundResource", on ? R.drawable.bg_yellow : 0);
            v.setTextColor(nm[i], c.getColor(on ? R.color.ink : glass ? R.color.soft : R.color.grey));
            v.setTextColor(tm[i], c.getColor(on || !glass ? R.color.ink : R.color.page));
        }
        return v;
    }
    private static RemoteViews next(Context c) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.w_next);
        Times.Next n = Times.next(c, System.currentTimeMillis());
        v.setOnClickPendingIntent(R.id.root, Notif.open(c, "prayers"));
        if (n == null) { v.setTextViewText(R.id.a, Store.t(c, "set_place")); v.setTextViewText(R.id.b, ""); v.setViewVisibility(R.id.ch, View.GONE); return v; }
        v.setViewVisibility(R.id.ch, View.VISIBLE);
        v.setTextViewText(R.id.a, Store.t(c, Times.KEYS[n.index]));
        v.setChronometer(R.id.ch, SystemClock.elapsedRealtime() + n.at - System.currentTimeMillis(), null, true);
        v.setChronometerCountDown(R.id.ch, true);
        v.setTextViewText(R.id.b, Times.clock(c, n.minutes));
        return v;
    }
    private static RemoteViews today(Context c) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.w_today);
        v.setOnClickPendingIntent(R.id.root, Notif.open(c, "prayers"));
        LocalDate d = LocalDate.now(Times.zone(c));
        int[] t = Times.forDay(c, d);
        v.setTextViewText(R.id.a, Store.s(c, "place", Store.t(c, "set_place")));
        v.setTextViewText(R.id.b, Hijri.of(c, d).text(c));
        Times.Next n = Times.next(c, System.currentTimeMillis());
        int[] col = {R.id.c0, 0, R.id.c2, R.id.c3, R.id.c4, R.id.c5}, nm = {R.id.n0, 0, R.id.n2, R.id.n3, R.id.n4, R.id.n5}, tm = {R.id.t0, 0, R.id.t2, R.id.t3, R.id.t4, R.id.t5};
        for (int i = 0; i < 6; i++) {
            if (i == 1) continue;
            v.setTextViewText(nm[i], Store.t(c, Times.KEYS[i]));
            v.setTextViewText(tm[i], t == null ? "" : Times.clock(c, t[i]).replaceAll("[^0-9:]", ""));
            v.setInt(col[i], "setBackgroundResource", n != null && n.index == i && n.day.equals(d) ? R.drawable.bg_yellow : 0);
        }
        return v;
    }
    private static RemoteViews verse(Context c) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.w_verse);
        int[] r = Alarms.verseOfDay(c);
        v.setOnClickPendingIntent(R.id.root, Notif.open(c, "verse/" + r[0] + "/" + r[1]));
        v.setTextViewText(R.id.a, Store.t(c, "votd"));
        Bitmap b = Notif.arabic(c, Store.verse(c, "ar", r[0], r[1]), (int) Notif.dp(c, 300), Notif.dp(c, 26), Notif.INK, 3);
        if (b == null) v.setViewVisibility(R.id.ar, View.GONE); else { v.setViewVisibility(R.id.ar, View.VISIBLE); v.setImageViewBitmap(R.id.ar, b); }
        v.setTextViewText(R.id.tr, Store.verse(c, Store.s(c, "trans", "en"), r[0], r[1]));
        v.setTextViewText(R.id.b, Store.surahName(c, r[0]) + " " + r[0] + ":" + r[1]);
        return v;
    }
    private static RemoteViews player(Context c) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.w_playing);
        int s = Store.i(c, "lastS", 1), a = Store.i(c, "lastA", 1);
        v.setOnClickPendingIntent(R.id.root, Notif.open(c, "player"));
        v.setTextViewText(R.id.a, Store.surahName(c, s) + " " + s + ":" + a);
        v.setTextViewText(R.id.b, PlayerService.reciterName(c));
        v.setImageViewResource(R.id.play, PlayerService.isPlaying() ? R.drawable.ic_pause : R.drawable.ic_play);
        v.setOnClickPendingIntent(R.id.play, PlayerService.action(c, "toggle"));
        v.setOnClickPendingIntent(R.id.prev, PlayerService.action(c, "prev"));
        v.setOnClickPendingIntent(R.id.next, PlayerService.action(c, "next"));
        return v;
    }
}
