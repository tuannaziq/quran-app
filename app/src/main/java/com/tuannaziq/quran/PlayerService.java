package com.tuannaziq.quran;

import android.app.Notification;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.content.pm.ServiceInfo;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaDescription;
import android.media.MediaMetadata;
import android.media.MediaPlayer;
import android.media.browse.MediaBrowser;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.service.media.MediaBrowserService;
import java.io.File;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Recitation that carries on in the background and with the screen locked, and can be browsed from Android Auto. */
public class PlayerService extends MediaBrowserService {
    private static PlayerService live;
    private static String error = "";

    private MediaPlayer mp;
    private MediaSession session;
    private AudioManager am;
    private AudioFocusRequest focus;
    private final Handler h = new Handler(Looper.getMainLooper());
    private boolean ready, want, resumeAfterCall, noisyOn;
    /** 0 A'udhu billah, 1 Bismillah, 2 the surah. */
    private int stage = 2, surah = 1, ayah = 1, clipEnd = -1, gen;
    private long[] from = new long[0];
    private String url = "";

    static boolean isPlaying() { return live != null && live.want; }
    static PendingIntent action(Context c, String a) {
        return PendingIntent.getForegroundService(c, a.hashCode(), new Intent(c, PlayerService.class).setAction(a), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
    static JSONObject reciter(Context c) {
        try {
            JSONArray a = new JSONArray(Store.asset(c, "data/reciters.json"));
            String id = Store.s(c, "reciter", "7");
            for (int i = 0; i < a.length(); i++) if (id.equals(a.getJSONObject(i).getString("id"))) return a.getJSONObject(i);
            return a.getJSONObject(0);
        } catch (Exception e) { return new JSONObject(); }
    }
    static String reciterName(Context c) { return reciter(c).optString("name", ""); }
    static File file(Context c, String rec, String name) { return new File(new File(c.getFilesDir(), "audio/" + rec), name + ".mp3"); }

    /** Read by the screen several times a second. */
    static JSONObject state(Context c) {
        JSONObject o = new JSONObject();
        try {
            PlayerService p = live;
            o.put("active", p != null && p.mp != null).put("playing", p != null && p.want).put("loading", p != null && p.want && !p.ready).put("stage", p == null ? 2 : p.stage)
             .put("s", p == null ? Store.i(c, "lastS", 1) : p.surah).put("a", p == null ? Store.i(c, "lastA", 1) : p.ayah)
             .put("pos", p != null && p.ready && p.stage == 2 ? p.mp.getCurrentPosition() : 0)
             .put("dur", p != null && p.ready && p.stage == 2 ? p.mp.getDuration() : 0).put("error", error);
        } catch (JSONException | IllegalStateException ignored) { }
        return o;
    }

    private boolean car;
    @Override public boolean onUnbind(Intent i) { car = false; return super.onUnbind(i); }

    // Android Auto: a list of surahs and a list of reciters
    private static final String AUTO = "com.google.android.projection.gearhead", ASSISTANT = "com.google.android.googlequicksearchbox";
    @Override public BrowserRoot onGetRoot(String client, int uid, Bundle hints) {
        if (client.equals(AUTO)) car = true;
        else if (!client.equals(ASSISTANT) && !client.equals(getPackageName())) return null;
        return new BrowserRoot("root", null);
    }
    @Override public void onLoadChildren(String parent, Result<List<MediaBrowser.MediaItem>> r) {
        List<MediaBrowser.MediaItem> l = new ArrayList<>();
        try {
            if (parent.equals("root")) { l.add(item("surahs", Store.t(this, "surahs"), null, false)); l.add(item("reciters", Store.t(this, "reciter"), null, false)); }
            else if (parent.equals("surahs")) {
                JSONArray n = new JSONArray(Store.asset(this, "data/counts.json"));
                int s = Store.i(this, "lastS", 0);
                if (s > 0) l.add(item("last", Store.t(this, "continue").replace("{x}", Store.surahName(this, s) + " " + s + ":" + Store.i(this, "lastA", 1)), reciterName(this), true));
                for (int i = 1; i <= 114; i++) l.add(item("s" + i, i + ". " + Store.surahName(this, i), Store.t(this, "n_verses").replace("{n}", "" + n.getInt(i - 1)), true));
            } else if (parent.equals("reciters")) {
                JSONArray a = new JSONArray(Store.asset(this, "data/reciters.json"));
                for (int i = 0; i < a.length(); i++) l.add(item("r" + a.getJSONObject(i).getString("id"), a.getJSONObject(i).getString("name"), null, true));
            }
        } catch (JSONException ignored) { }
        r.sendResult(l);
    }
    private static MediaBrowser.MediaItem item(String id, String title, String sub, boolean play) {
        return new MediaBrowser.MediaItem(new MediaDescription.Builder().setMediaId(id).setTitle(title).setSubtitle(sub).build(), play ? MediaBrowser.MediaItem.FLAG_PLAYABLE : MediaBrowser.MediaItem.FLAG_BROWSABLE);
    }
    /** From the car: the service must be started as well as bound, or it would end when the car lets go. */
    private void begin(int s, int a) {
        try { startForegroundService(new Intent(this, PlayerService.class).setAction("open").putExtra("s", s).putExtra("a", a)); }
        catch (IllegalStateException e) { start(s, a); }
    }
    private static String plain(String s) { return Normalizer.normalize(s, Normalizer.Form.NFD).toLowerCase(Locale.ROOT).replaceAll("\\b(surah?|surat|sura)\\b|[^\\p{L}\\p{Nd}]|\\p{M}", ""); }
    /** "Play Al-Mulk": the surah whose English name or number was said, or 0. */
    static int find(Context c, String said) {
        String q = plain(said), n = said.replaceAll("\\D", "");
        if (!n.isEmpty() && n.length() < 4) { int i = Integer.parseInt(n); return i >= 1 && i <= 114 ? i : 0; }
        if (q.length() < 2) return 0;
        try {
            JSONArray e = new JSONArray(Store.asset(c, "data/names/en.json"));
            for (int pass = 0; pass < 2; pass++) for (int i = 1; i <= 114; i++) {
                String full = plain(e.getString(i - 1)), bare = plain(e.getString(i - 1).replaceFirst("^[A-Za-z]{1,3}-", ""));
                if (pass == 0 ? q.equals(full) || q.equals(bare) : bare.length() > 3 && q.contains(bare)) return i;
            }
        } catch (JSONException ignored) { }
        return 0;
    }

    @Override public void onCreate() {
        super.onCreate();
        live = this;
        Notif.channels(this);
        am = getSystemService(AudioManager.class);
        surah = Store.i(this, "lastS", 1); ayah = Store.i(this, "lastA", 1);
        AudioAttributes at = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build();
        focus = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).setAudioAttributes(at).setWillPauseWhenDucked(true).setOnAudioFocusChangeListener(f -> {
            if (f == AudioManager.AUDIOFOCUS_GAIN) { if (resumeAfterCall) { resumeAfterCall = false; play(); } }
            else { resumeAfterCall = f != AudioManager.AUDIOFOCUS_LOSS && want; pause(resumeAfterCall); } // never talk over the Quran
        }, h).build();
        session = new MediaSession(this, "quran");
        session.setCallback(new MediaSession.Callback() {
            @Override public void onPlay() { if (mp == null) begin(surah, ayah); else play(); }
            @Override public void onPlayFromMediaId(String id, Bundle x) {
                if (id.startsWith("r")) Store.put(PlayerService.this, "reciter", id.substring(1));
                if (id.startsWith("s")) begin(Integer.parseInt(id.substring(1)), 1); else begin(surah, ayah);
            }
            @Override public void onPlayFromSearch(String q, Bundle x) {
                if (q == null || q.trim().isEmpty()) { onPlay(); return; }
                int s = find(PlayerService.this, q);
                if (s > 0) begin(s, 1); // nothing else is played if the surah was not understood
            }
            @Override public void onPause() { pause(); }
            @Override public void onStop() { stopAll(); }
            @Override public void onSkipToNext() { verse(ayah + 1); }
            @Override public void onSkipToPrevious() { verse(ayah - 1); }
            @Override public void onSeekTo(long p) { seek(p); }
        });
        session.setSessionActivity(Notif.open(this, "player"));
        session.setActive(true);
        setSessionToken(session.getSessionToken());
        describe();
    }

    @Override public int onStartCommand(Intent in, int flags, int id) {
        foreground();
        String a = in == null ? "" : String.valueOf(in.getAction());
        switch (a) {
            case "open": start(in.getIntExtra("s", 1), in.getIntExtra("a", 1)); break;
            case "toggle": if (want) pause(); else play(); break;
            case "next": verse(ayah + 1); break;
            case "prev": verse(ayah - 1); break;
            case "seek": seek(in.getLongExtra("ms", 0)); break;
            case "stop": stopAll(); break;
            default: if (!want) stopAll();
        }
        return START_NOT_STICKY;
    }

    private void start(int s, int a) {
        error = "";
        surah = s; ayah = a;
        if (!loadTimings()) { fail("no_audio"); return; }
        ayah = Math.max(1, Math.min(ayah, from.length));
        if (focusGranted()) { want = true; noisy(true); load(Store.on(this, "audhu", true) ? 0 : ayah == 1 ? 1 : 2); }
    }
    private boolean focusGranted() { return am.requestAudioFocus(focus) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED; }

    private boolean loadTimings() {
        try {
            JSONObject o = Store.json(this, "data/t/" + Store.s(this, "reciter", "7") + "/" + surah + ".json");
            JSONArray t = o.getJSONArray("t");
            url = o.getString("u");
            from = new long[t.length()];
            for (int i = 0; i < from.length; i++) from[i] = t.getLong(i);
            return from.length > 0;
        } catch (Exception e) { from = new long[0]; return false; }
    }

    private void load(int st) {
        String rec = Store.s(this, "reciter", "7");
        clipEnd = -1;
        String src, name;
        if (st == 0) {
            src = reciter(this).optString("audhu", ""); name = "audhu";
            if (src.isEmpty()) { load(ayah == 1 ? 1 : 2); return; }
        } else if (st == 1) { // Bismillah is verse 1 of Al-Fatihah in the same recording. At-Tawbah has none; Al-Fatihah already begins with it.
            if (surah == 1 || surah == 9) { load(2); return; }
            JSONObject f = Store.json(this, "data/t/" + rec + "/1.json");
            JSONArray t = f == null ? null : f.optJSONArray("t");
            if (t == null || t.length() < 2) { load(2); return; }
            src = f.optString("u"); name = "1"; clipEnd = (int) t.optLong(1);
        } else { src = url; name = "" + surah; }
        stage = st; ready = false;
        release();
        final int g = ++gen;
        final int skip = st == 1 ? (int) firstStart(rec) : st == 2 ? (int) (ayah == 1 ? 0 : from[ayah - 1]) : 0;
        mp = new MediaPlayer();
        mp.setWakeMode(this, PowerManager.PARTIAL_WAKE_LOCK);
        mp.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());
        mp.setOnPreparedListener(p -> {
            if (g != gen) return;
            ready = true;
            if (skip > 0) p.seekTo(skip, MediaPlayer.SEEK_CLOSEST);
            if (want) p.start();
            publish(); tick();
        });
        mp.setOnCompletionListener(p -> { if (g == gen) ended(); });
        mp.setOnErrorListener((p, w, x) -> {
            if (g != gen) return true;
            if (stage < 2) load(stage + 1 == 1 && ayah != 1 ? 2 : stage + 1); else fail("offline");
            return true;
        });
        try {
            File f = file(this, rec, name);
            if (f.exists()) mp.setDataSource(f.getPath()); else mp.setDataSource(this, Uri.parse(src));
            mp.prepareAsync();
        } catch (Exception e) { fail("offline"); }
        publish();
    }
    private long firstStart(String rec) {
        JSONObject f = Store.json(this, "data/t/" + rec + "/1.json");
        return f == null ? 0 : f.optJSONArray("t").optLong(0);
    }
    private void ended() {
        if (stage < 2) { load(stage == 0 && ayah == 1 ? 1 : 2); return; }
        if (Store.on(this, "autonext", false) && surah < 114) { start(surah + 1, 1); return; }
        ayah = 1; want = false; publish(); stopAll();
    }
    private final Runnable ticker = this::tick;
    private void tick() {
        h.removeCallbacks(ticker);
        if (mp == null || !ready || !want) return;
        int pos;
        try { pos = mp.getCurrentPosition(); } catch (IllegalStateException e) { return; }
        if (stage == 1 && clipEnd > 0 && pos >= clipEnd) { load(2); return; }
        if (stage == 2) { int a = at(pos); if (a != ayah) { ayah = a; publish(); } }
        h.postDelayed(ticker, 120);
    }
    private int at(long pos) {
        int a = 1;
        for (int i = 0; i < from.length && from[i] <= pos + 60; i++) a = i + 1;
        return a;
    }
    private void play() {
        if (mp == null || !ready) { if (!want) start(surah, ayah); return; }
        if (!focusGranted()) return;
        want = true; noisy(true); mp.start(); publish(); tick();
    }
    private void pause() { pause(false); }
    private void pause(boolean brief) {
        want = false; noisy(false);
        try { if (mp != null && ready) mp.pause(); } catch (IllegalStateException ignored) { }
        publish();
        if (!brief) stopForeground(STOP_FOREGROUND_DETACH); // for a call or the athaan it stays ready to carry on
    }
    private void verse(int a) {
        if (from.length == 0 && !loadTimings()) return;
        a = Math.max(1, Math.min(a, from.length));
        if (mp == null || stage != 2 || !ready) { start(surah, a); return; }
        seek(from[a - 1]);
        ayah = a; publish();
        if (!want) play();
    }
    private void seek(long ms) {
        if (mp == null || !ready || stage != 2) return;
        mp.seekTo(ms, MediaPlayer.SEEK_CLOSEST);
        ayah = at(ms); publish();
    }
    private void fail(String why) { error = why; want = false; release(); publish(); stopAll(); }
    private void release() {
        h.removeCallbacks(ticker);
        if (mp != null) { try { mp.release(); } catch (Exception ignored) { } mp = null; }
        ready = false;
    }
    private void stopAll() {
        want = false; resumeAfterCall = false; noisy(false); release();
        if (Build.VERSION.SDK_INT >= 26) am.abandonAudioFocusRequest(focus);
        Notif.nm(this).cancel(Notif.VERSE);
        describe();
        stopForeground(STOP_FOREGROUND_REMOVE);
        Notif.nm(this).cancel(Notif.PLAYER); // also when it was left behind by a pause
        Widgets.playing(this);
        stopSelf();
    }
    /** Pause when headphones are unplugged or Bluetooth drops. */
    private final BroadcastReceiver unplugged = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { pause(); }
    };
    private void noisy(boolean on) {
        if (on == noisyOn) return;
        noisyOn = on;
        if (on) registerReceiver(unplugged, new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)); else unregisterReceiver(unplugged);
    }

    /** Surah and verse to the lock screen, Now Bar, Bluetooth, notifications and widget. */
    private void publish() {
        Store.put(this, "lastS", "" + surah); Store.put(this, "lastA", "" + ayah);
        describe();
        String title = Store.surahName(this, surah) + " " + surah + ":" + ayah;
        if (want) foreground(); else Notif.show(this, Notif.PLAYER, notification());
        if (want && Store.on(this, "verseNotif", true)) Notif.show(this, Notif.VERSE, Notif.verse(this, "verse", title, surah, ayah, "player"));
        Widgets.playing(this);
    }
    private void describe() {
        String title = Store.surahName(this, surah) + " " + surah + ":" + ayah;
        long dur = 0, pos = 0;
        try { if (mp != null && ready && stage == 2) { dur = mp.getDuration(); pos = mp.getCurrentPosition(); } } catch (IllegalStateException ignored) { }
        session.setMetadata(new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE, title)
            .putString(MediaMetadata.METADATA_KEY_ARTIST, reciterName(this)).putString(MediaMetadata.METADATA_KEY_ALBUM, Store.surahName(this, surah))
            .putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, art()).putLong(MediaMetadata.METADATA_KEY_DURATION, dur > 0 ? dur : -1).build());
        session.setPlaybackState(new PlaybackState.Builder().setActions(PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE | PlaybackState.ACTION_PLAY_PAUSE
            | PlaybackState.ACTION_SKIP_TO_NEXT | PlaybackState.ACTION_SKIP_TO_PREVIOUS | PlaybackState.ACTION_SEEK_TO | PlaybackState.ACTION_STOP | PlaybackState.ACTION_PLAY_FROM_MEDIA_ID | PlaybackState.ACTION_PLAY_FROM_SEARCH)
            .setState(!want ? PlaybackState.STATE_PAUSED : ready ? PlaybackState.STATE_PLAYING : PlaybackState.STATE_BUFFERING, pos, want && ready ? 1f : 0f).build());
    }
    private Bitmap art;
    private Bitmap art() { if (art == null) art = BitmapFactory.decodeResource(getResources(), R.drawable.art); return art; }

    private void foreground() {
        try {
            if (Build.VERSION.SDK_INT >= 29) startForeground(Notif.PLAYER, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
            else startForeground(Notif.PLAYER, notification());
        } catch (IllegalStateException e) { Notif.show(this, Notif.PLAYER, notification()); }
    }
    private Notification.Action act(int icon, String label, String a) {
        return new Notification.Action.Builder(android.graphics.drawable.Icon.createWithResource(this, icon), Store.t(this, label), action(this, a)).build();
    }
    private Notification notification() {
        return new Notification.Builder(this, "player").setSmallIcon(R.drawable.ic_stat).setColor(Notif.GREEN).setLargeIcon(art())
            .setContentTitle(Store.surahName(this, surah) + " " + surah + ":" + ayah).setContentText(reciterName(this))
            .setVisibility(Notification.VISIBILITY_PUBLIC).setOnlyAlertOnce(true).setOngoing(want).setContentIntent(Notif.open(this, "player"))
            .setDeleteIntent(action(this, "stop"))
            .addAction(act(R.drawable.ic_prev, "prev_verse", "prev")).addAction(act(want ? R.drawable.ic_pause : R.drawable.ic_play, want ? "pause" : "play", "toggle"))
            .addAction(act(R.drawable.ic_next, "next_verse", "next"))
            .setStyle(new Notification.MediaStyle().setMediaSession(session.getSessionToken()).setShowActionsInCompactView(0, 1, 2)).build();
    }
    /** Closing the app from recent apps stops the recitation, unless a car is using it. */
    @Override public void onTaskRemoved(Intent i) { if (!car) stopAll(); }
    @Override public void onDestroy() {
        noisy(false); release(); gen++;
        session.release(); live = null;
        Widgets.playing(this);
        super.onDestroy();
    }
}
