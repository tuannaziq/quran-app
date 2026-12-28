package com.tuannaziq.quran;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Typeface;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.os.Build;
import android.os.Bundle;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextDirectionHeuristics;
import android.text.TextPaint;
import android.view.View;
import android.widget.RemoteViews;

final class Notif {
    private Notif() {}
    static final int PLAYER = 1, VERSE = 2, PRAYER = 3, COUNTDOWN = 4, DAILY = 5, JUMUAH = 6;
    static final int GREEN = 0xFF0E5A46, INK = 0xFF123D31, YELLOW = 0xFFFFD35C;
    private static Typeface amiri;

    static NotificationManager nm(Context c) { return c.getSystemService(NotificationManager.class); }

    static void channels(Context c) {
        NotificationManager n = nm(c);
        ch(n, "player", Store.t(c, "ch_player"), NotificationManager.IMPORTANCE_LOW, 0);
        ch(n, "verse", Store.t(c, "ch_verse"), NotificationManager.IMPORTANCE_LOW, 0);
        ch(n, "countdown", Store.t(c, "ch_countdown"), NotificationManager.IMPORTANCE_LOW, 0);
        ch(n, "live", Store.t(c, "ch_countdown") + ", Now Bar", NotificationManager.IMPORTANCE_DEFAULT, 3); // never makes a sound
        ch(n, "athaan", Store.t(c, "athaan"), NotificationManager.IMPORTANCE_HIGH, 3);
        ch(n, "daily", Store.t(c, "ch_daily"), NotificationManager.IMPORTANCE_DEFAULT, 0);
        ch(n, "prayer_sound", Store.t(c, "ch_prayer") + ": " + Store.t(c, "sound"), NotificationManager.IMPORTANCE_HIGH, 1);
        ch(n, "prayer_vibrate", Store.t(c, "ch_prayer") + ": " + Store.t(c, "vibrate"), NotificationManager.IMPORTANCE_HIGH, 2);
        ch(n, "prayer_silent", Store.t(c, "ch_prayer") + ": " + Store.t(c, "silent"), NotificationManager.IMPORTANCE_LOW, 0);
    }
    private static void ch(NotificationManager n, String id, String name, int imp, int kind) {
        NotificationChannel h = new NotificationChannel(id, name, imp);
        h.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        h.setShowBadge(false);
        if (kind == 1) {
            h.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
            h.enableVibration(true);
        } else if (kind == 3) { h.setSound(null, null); // the athaan itself is the sound
        } else if (kind == 2) {
            h.setSound(null, null);
            h.enableVibration(true);
            h.setVibrationPattern(new long[] {0, 600, 300, 600, 300, 600});
        }
        n.createNotificationChannel(h);
    }
    static PendingIntent open(Context c, String page) {
        Intent i = new Intent(c, MainActivity.class).putExtra("page", page).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        return PendingIntent.getActivity(c, page.hashCode(), i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    /**
     * Arabic verses in notifications and widgets are drawn with the app's own Amiri font.
     * The phone's font can misplace Quranic marks, so its text rendering is never used for the Quran.
     */
    static Bitmap arabic(Context c, String text, int widthPx, float sizePx, int color, int maxLines) {
        if (amiri == null) amiri = Typeface.createFromAsset(c.getAssets(), "web/fonts/Amiri-Regular.ttf");
        TextPaint p = new TextPaint(TextPaint.ANTI_ALIAS_FLAG);
        p.setTypeface(amiri); p.setColor(color); p.setTextSize(sizePx);
        StaticLayout l;
        while (true) { // shrink until the whole verse fits; it is never cut off
            l = StaticLayout.Builder.obtain(text, 0, text.length(), p, widthPx).setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setTextDirection(TextDirectionHeuristics.RTL).setLineSpacing(0, 1.05f).setIncludePad(true).build();
            if (l.getLineCount() <= maxLines || p.getTextSize() < sizePx * 0.45f) break;
            p.setTextSize(p.getTextSize() * 0.93f);
        }
        if (l.getLineCount() > maxLines) return null; // too long to show whole
        Bitmap b = Bitmap.createBitmap(widthPx, Math.max(1, l.getHeight()), Bitmap.Config.ARGB_8888);
        l.draw(new Canvas(b));
        return b;
    }
    /** The day of the week for the big widget, trimmed to its ink so that it can be shown large. */
    static Bitmap day(Context c, String text, int color) {
        Bitmap b = arabic(c, text, (int) dp(c, 300), dp(c, 60), color, 1);
        if (b == null) return null;
        int w = b.getWidth(), h = b.getHeight(), l = w, r = 0, t = h, m = 0;
        int[] p = new int[w * h];
        b.getPixels(p, 0, w, 0, 0, w, h);
        for (int i = 0; i < p.length; i++) if (p[i] >>> 24 != 0) { int x = i % w, y = i / w; l = Math.min(l, x); r = Math.max(r, x); t = Math.min(t, y); m = Math.max(m, y); }
        return r < l ? b : Bitmap.createBitmap(b, l, t, r - l + 1, m - t + 1);
    }
    static float dp(Context c, float v) { return v * c.getResources().getDisplayMetrics().density; }

    static Notification verse(Context c, String channel, String title, int s, int a, String page) {
        boolean dark = (c.getResources().getConfiguration().uiMode & 48) == 32;
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.n_verse);
        Bitmap b = arabic(c, Store.verse(c, "ar", s, a), (int) dp(c, 300), dp(c, 22), dark ? 0xFFFFFDF7 : INK, 5);
        if (b == null) v.setViewVisibility(R.id.ar, View.GONE); else v.setImageViewBitmap(R.id.ar, b);
        String tr = Store.verse(c, Store.s(c, "trans", "en"), s, a);
        v.setTextViewText(R.id.ref, title);
        v.setTextViewText(R.id.tr, tr);
        return new Notification.Builder(c, channel).setSmallIcon(R.drawable.ic_stat).setColor(GREEN).setContentTitle(title).setContentText(tr)
            .setStyle(new Notification.DecoratedCustomViewStyle()).setCustomBigContentView(v)
            .setVisibility(Notification.VISIBILITY_PUBLIC).setOnlyAlertOnce(true).setContentIntent(open(c, page)).build();
    }
    static void show(Context c, int id, Notification n) {
        try { nm(c).notify(id, n); } catch (SecurityException ignored) { }
    }

    static final long LIVE = 60 * 60000L; // the last hour before a prayer

    static void countdown(Context c) {
        long now = System.currentTimeMillis();
        Times.Next n = Store.on(c, "countdown", true) ? Times.next(c, now) : null;
        if (n == null || Store.s(c, "liveHide", "").equals("" + n.at)) { nm(c).cancel(COUNTDOWN); return; }
        if (Build.VERSION.SDK_INT >= 36 && n.at - now <= LIVE + 5000) {
            try { live(c, n, now); return; } catch (RuntimeException e) { android.util.Log.w("Quran", "Live countdown not accepted", e); } // some phones may refuse it: the usual countdown is shown instead
        }
        String name = Store.t(c, Times.KEYS[n.index]);
        show(c, COUNTDOWN, new Notification.Builder(c, "countdown").setSmallIcon(R.drawable.ic_stat).setColor(GREEN)
            .setContentTitle(name + "  " + Times.clock(c, n.minutes)).setContentText(Store.t(c, "next_prayer"))
            .setWhen(n.at).setShowWhen(true).setUsesChronometer(true).setChronometerCountDown(true)
            .setOngoing(true).setOnlyAlertOnce(true).setVisibility(Notification.VISIBILITY_PUBLIC).setContentIntent(open(c, "prayers")).build());
    }
    /** Android 16 Live Update: the status bar, and the Now Bar on Samsung phones. Only this standard style is allowed there. */
    @android.annotation.TargetApi(36)
    private static void live(Context c, Times.Next n, long now) {
        int k = n.index == 0 ? 0 : n.index - 1; // 0 Fajr to 4 Isha
        int[] t = Times.forDay(c, n.day);
        long before = k == 0 || t == null ? n.at - 8 * LIVE : Times.millis(c, n.day, t[k == 1 ? 0 : n.index - 1]);
        Notification.ProgressStyle bar = new Notification.ProgressStyle().setProgress(k * 100 + (int) Math.max(0, Math.min(99, 100 * (now - before) / Math.max(1, n.at - before))));
        for (int i = 0; i < 5; i++) bar.addProgressSegment(new Notification.ProgressStyle.Segment(100).setColor(YELLOW));
        PendingIntent hide = PendingIntent.getBroadcast(c, 40, new Intent(c, AlarmReceiver.class).setAction("hide").putExtra("of", n.at), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Bundle ask = new Bundle();
        ask.putBoolean("android.requestPromotedOngoing", true);
        show(c, COUNTDOWN, new Notification.Builder(c, "live").setSmallIcon(R.drawable.ic_stat).setColor(GREEN)
            .setContentTitle(Store.t(c, Times.KEYS[n.index]) + "  " + Times.clock(c, n.minutes)).setContentText(Store.t(c, "next_prayer")).setStyle(bar)
            .setWhen(n.at).setShowWhen(true).setUsesChronometer(true).setChronometerCountDown(true).addExtras(ask)
            .addAction(new Notification.Action.Builder(null, Store.t(c, "hide"), hide).build()).setDeleteIntent(hide)
            .setOngoing(true).setOnlyAlertOnce(true).setVisibility(Notification.VISIBILITY_PUBLIC).setContentIntent(open(c, "prayers")).build());
    }
    static void prayer(Context c, int i, int minutes) {
        String mode = Store.s(c, "m_" + Times.KEYS[i], "athaan");
        if (mode.equals("off")) return;
        if (mode.equals("athaan")) { if (AthaanService.start(c, i, minutes, false)) return; mode = "sound"; }
        prayer(c, i, minutes, mode);
    }
    static void prayer(Context c, int i, int minutes, String mode) {
        String iq = Times.clock(c, minutes + Times.iqamah(c, i));
        show(c, PRAYER, new Notification.Builder(c, "prayer_" + mode).setSmallIcon(R.drawable.ic_stat).setColor(GREEN)
            .setContentTitle(Store.t(c, Times.KEYS[i]) + "  " + Times.clock(c, minutes)).setContentText(Store.t(c, "iqamah") + " " + iq)
            .setCategory(Notification.CATEGORY_ALARM).setVisibility(Notification.VISIBILITY_PUBLIC).setAutoCancel(true)
            .setTimeoutAfter(45 * 60000L).setContentIntent(open(c, "prayers")).build());
    }
}
