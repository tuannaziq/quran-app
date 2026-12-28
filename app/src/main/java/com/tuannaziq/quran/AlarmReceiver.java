package com.tuannaziq.quran;

import android.app.Notification;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class AlarmReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent in) {
        Notif.channels(c);
        long late = System.currentTimeMillis() - in.getLongExtra("at", 0);
        String a = in.getAction();
        if ("hide".equals(a)) Store.put(c, "liveHide", "" + in.getLongExtra("of", 0));
        else if ("prayer".equals(a)) {
            int i = in.getIntExtra("i", 0);
            if (i != 1 && late < 15 * 60000L) Notif.prayer(c, i, in.getIntExtra("min", 0));
        } else if (Alarms.DAILY.equals(a) && Store.on(c, "votd", true)) {
            int[] v = Alarms.verseOfDay(c);
            Notif.show(c, Notif.DAILY, Notif.verse(c, "daily", Store.t(c, "votd") + "  " + Store.surahName(c, v[0]) + " " + v[0] + ":" + v[1], v[0], v[1], "verse/" + v[0] + "/" + v[1]));
        } else if (Alarms.JUMUAH.equals(a) && Store.on(c, "jumuah", true)) {
            String t = Store.t(c, "jumuah_at") + " " + Times.clock(c, in.getIntExtra("min", 0));
            Notif.show(c, Notif.JUMUAH, new Notification.Builder(c, "daily").setSmallIcon(R.drawable.ic_stat).setColor(Notif.GREEN)
                .setContentTitle(Store.t(c, "jumuah")).setContentText(Store.on(c, "kahf", true) ? t + ". " + Store.t(c, "kahf_nudge") : t)
                .setAutoCancel(true).setVisibility(Notification.VISIBILITY_PUBLIC).setContentIntent(Notif.open(c, "verse/18/1")).build());
        }
        Alarms.schedule(c);
        Notif.countdown(c);
        Widgets.update(c);
    }
}
