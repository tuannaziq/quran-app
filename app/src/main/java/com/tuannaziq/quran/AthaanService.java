package com.tuannaziq.quran;

import android.app.Notification;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ServiceInfo;
import android.graphics.drawable.Icon;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.VolumeProvider;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;
import java.io.File;

/** Plays the whole athaan at prayer time, with a Stop button. Volume keys silence it too. */
public class AthaanService extends Service {
    static final int ID = 7;
    static boolean sounding;
    private MediaPlayer mp;
    private MediaSession session;
    private AudioManager am;
    private AudioFocusRequest focus;

    static File own(Context c, boolean fajr) { return new File(c.getFilesDir(), fajr ? "athaan/fajr" : "athaan/normal"); }

    /** False if the athaan should not or cannot sound now, so the caller shows an ordinary reminder instead. */
    static boolean start(Context c, int prayer, int minutes, boolean test) {
        AudioManager a = c.getSystemService(AudioManager.class);
        if (a.getMode() != AudioManager.MODE_NORMAL) return false; // never during a call
        if (!test && !Store.on(c, "athaanAlways", false) && a.getRingerMode() != AudioManager.RINGER_MODE_NORMAL) return false;
        try {
            c.startForegroundService(new Intent(c, AthaanService.class).putExtra("i", prayer).putExtra("min", minutes).putExtra("test", test));
            return true;
        } catch (RuntimeException e) { return false; }
    }
    @Override public IBinder onBind(Intent i) { return null; }

    @android.annotation.SuppressLint("MissingOnPlayFromSearch") // this session only stops the athaan; PlayerService answers voice search
    @Override public int onStartCommand(Intent in, int f, int id) {
        int p = in == null ? 4 : in.getIntExtra("i", 4), min = in == null ? 0 : in.getIntExtra("min", 0);
        boolean test = in != null && in.getBooleanExtra("test", false);
        Notif.channels(this);
        try {
            if (Build.VERSION.SDK_INT >= 29) startForeground(ID, note(p, min, test), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
            else startForeground(ID, note(p, min, test));
        } catch (RuntimeException e) { if (!test) Notif.prayer(this, p, min, "sound"); stopSelf(); return START_NOT_STICKY; }
        if (in == null || "stop".equals(in.getAction())) { end(); return START_NOT_STICKY; }
        AudioFocusRequest old = focus; focus = null; // kept until the new one is in place, so the recitation does not start in between
        release();
        AudioAttributes at = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build();
        am = getSystemService(AudioManager.class);
        focus = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT).setAudioAttributes(at).setOnAudioFocusChangeListener(x -> { if (x < 0) end(); }).build();
        am.requestAudioFocus(focus);
        if (old != null) am.abandonAudioFocusRequest(old); // the recitation pauses and carries on afterwards
        mp = new MediaPlayer();
        mp.setAudioAttributes(at);
        mp.setWakeMode(this, PowerManager.PARTIAL_WAKE_LOCK);
        mp.setOnCompletionListener(x -> end());
        mp.setOnErrorListener((x, a, b) -> { if (!test) Notif.prayer(this, p, min, "sound"); end(); return true; });
        try {
            File own = own(this, p == 0);
            if (own.exists()) mp.setDataSource(own.getPath());
            else try (android.content.res.AssetFileDescriptor d = getAssets().openFd(p == 0 ? "athaan/fajr.m4a" : "athaan/makkah.m4a")) { mp.setDataSource(d.getFileDescriptor(), d.getStartOffset(), d.getLength()); }
            mp.prepare();
            mp.start();
            sounding = true;
        } catch (Exception e) { if (!test) Notif.prayer(this, p, min, "sound"); end(); return START_NOT_STICKY; }
        session = new MediaSession(this, "athaan");
        session.setPlaybackToRemote(new VolumeProvider(VolumeProvider.VOLUME_CONTROL_RELATIVE, 10, 5) {
            @Override public void onAdjustVolume(int d) { if (d != 0) end(); }
        });
        session.setPlaybackState(new PlaybackState.Builder().setActions(PlaybackState.ACTION_STOP).setState(PlaybackState.STATE_PLAYING, 0, 1f).build());
        session.setCallback(new MediaSession.Callback() {
            @Override public void onStop() { end(); }
            @Override public void onPause() { end(); }
        });
        session.setActive(true);
        if (!listening) { // some phones change the volume instead of telling the session
            IntentFilter v = new IntentFilter("android.media.VOLUME_CHANGED_ACTION");
            if (Build.VERSION.SDK_INT >= 33) registerReceiver(volume, v, Context.RECEIVER_EXPORTED); else registerReceiver(volume, v);
            listening = true;
        }
        return START_NOT_STICKY;
    }
    private Notification note(int p, int min, boolean test) {
        PendingIntent stop = PendingIntent.getService(this, 70, new Intent(this, AthaanService.class).setAction("stop"), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        String title = Store.t(this, Times.KEYS[p]) + (test ? "" : "  " + Times.clock(this, min));
        return new Notification.Builder(this, "athaan").setSmallIcon(R.drawable.ic_stat).setColor(Notif.GREEN).setContentTitle(title)
            .setContentText(test ? Store.t(this, "athaan") : Store.t(this, "iqamah") + " " + Times.clock(this, min + Times.iqamah(this, p)))
            .setCategory(Notification.CATEGORY_ALARM).setVisibility(Notification.VISIBILITY_PUBLIC).setOngoing(true).setDeleteIntent(stop)
            .setContentIntent(Notif.open(this, "prayers"))
            .addAction(new Notification.Action.Builder(Icon.createWithResource(this, R.drawable.ic_pause), Store.t(this, "stop"), stop).build()).build();
    }
    private boolean listening;
    private final BroadcastReceiver volume = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (i.getIntExtra("android.media.EXTRA_VOLUME_STREAM_VALUE", 0) != i.getIntExtra("android.media.EXTRA_PREV_VOLUME_STREAM_VALUE", 0)) end();
        }
    };
    private void release() {
        sounding = false;
        if (listening) { unregisterReceiver(volume); listening = false; }
        if (mp != null) { try { mp.release(); } catch (Exception ignored) { } mp = null; }
        if (session != null) { session.release(); session = null; }
        if (focus != null) { am.abandonAudioFocusRequest(focus); focus = null; }
    }
    private void end() { release(); stopForeground(STOP_FOREGROUND_REMOVE); stopSelf(); }
    @Override public void onDestroy() { release(); super.onDestroy(); }
}
