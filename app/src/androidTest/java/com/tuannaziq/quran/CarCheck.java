package com.tuannaziq.quran;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.ComponentName;
import android.content.Context;
import android.media.browse.MediaBrowser;
import android.media.session.MediaController;
import android.os.Bundle;
import android.os.SystemClock;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.json.JSONArray;

/** Connects the way Android Auto does: reads the lists, plays a surah and tries the voice search names. */
public class CarCheck extends Instrumentation {
    private MediaBrowser b;
    private final StringBuilder out = new StringBuilder();
    private String ringer; private boolean widget;
    @Override public void onCreate(Bundle x) { super.onCreate(x); ringer = x == null ? null : x.getString("ringer"); widget = x != null && x.getString("widget") != null; start(); }
    @Override public void onStart() {
        super.onStart();
        Context c = getTargetContext();
        if (ringer != null) { // only sets the phone to silent 0, vibrate 1 or ring 2 for the next test
            android.media.AudioManager am = c.getSystemService(android.media.AudioManager.class);
            startActivitySync(new android.content.Intent(c, MainActivity.class).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)); // Android 17 only allows this from an app on the screen
            am.setRingerMode(Integer.parseInt(ringer)); SystemClock.sleep(1000);
            Bundle r = new Bundle(); r.putString(REPORT_KEY_STREAMRESULT, "ringer " + am.getRingerMode() + "\n"); finish(Activity.RESULT_OK, r); return;
        }
        if (widget) { // draws the big widget in both looks, at a large, a small and a large text size, the way the home screen would
            String res = "drawn"; String was = Store.s(c, "bigGlass", "0"), lang = Store.s(c, "lang", "en");
            try {
                int[][] size = {{360, 400}, {250, 260}};
                for (String l : new String[] {"en", "si", "ta"}) for (int g = 0; g < 2; g++) for (int k = 0; k < 2; k++) {
                    Store.put(c, "bigGlass", "" + g); Store.put(c, "lang", l);
                    int w = (int) Notif.dp(c, size[k][0]), h = (int) Notif.dp(c, size[k][1]); String name = "widget-" + l + g + k + ".png";
                    Throwable[] bad = {null};
                    runOnMainSync(() -> { try {
                        android.widget.FrameLayout p = new android.widget.FrameLayout(c);
                        android.view.View v = Widgets.big(c).apply(c, p);
                        v.measure(android.view.View.MeasureSpec.makeMeasureSpec(w, 0x40000000), android.view.View.MeasureSpec.makeMeasureSpec(h, 0x40000000)); v.layout(0, 0, w, h);
                        v.measure(android.view.View.MeasureSpec.makeMeasureSpec(w, 0x40000000), android.view.View.MeasureSpec.makeMeasureSpec(h, 0x40000000)); v.layout(0, 0, w, h);
                        android.graphics.Bitmap b = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888);
                        android.graphics.Canvas q = new android.graphics.Canvas(b); q.drawColor(0xFF7FA09A); v.draw(q);
                        try (java.io.FileOutputStream o = new java.io.FileOutputStream(new java.io.File(c.getFilesDir(), name))) { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, o); }
                    } catch (Throwable e) { bad[0] = e; } });
                    if (bad[0] != null) throw bad[0];
                }
            } catch (Throwable e) { res = "FAILED " + e; }
            Store.put(c, "bigGlass", was); Store.put(c, "lang", lang);
            Bundle r = new Bundle(); r.putString(REPORT_KEY_STREAMRESULT, "widget " + res + "\n"); finish(Activity.RESULT_OK, r); return;
        }
        boolean ok = false;
        try {
            CountDownLatch up = new CountDownLatch(1);
            runOnMainSync(() -> {
                b = new MediaBrowser(c, new ComponentName(c, PlayerService.class), new MediaBrowser.ConnectionCallback() {
                    @Override public void onConnected() { up.countDown(); }
                }, null);
                b.connect();
            });
            if (!up.await(15, TimeUnit.SECONDS)) throw new Exception("could not connect");
            int root = count("root"), surahs = count("surahs"), rec = count("reciters");
            JSONArray n = new JSONArray(Store.asset(c, "data/names/en.json"));
            StringBuilder wrong = new StringBuilder();
            for (int i = 1; i <= 114; i++) { int f = PlayerService.find(c, "Surah " + n.getString(i - 1).replace('-', ' ')); if (f != i) wrong.append(n.getString(i - 1)).append(">").append(f).append(" "); }
            int voice = PlayerService.find(c, "play surah rahman"), number = PlayerService.find(c, "surah 36"), none = PlayerService.find(c, "some song");
            MediaController m = new MediaController(c, b.getSessionToken());
            m.getTransportControls().playFromMediaId("s112", null);
            boolean playing = false;
            for (int i = 0; i < 40 && !playing; i++) { SystemClock.sleep(500); playing = m.getPlaybackState() != null && m.getPlaybackState().getState() == 3 && PlayerService.state(c).optLong("s") == 112; }
            String title = String.valueOf(m.getMetadata().getDescription().getTitle());
            m.getTransportControls().stop(); SystemClock.sleep(1500);
            boolean stopped = !PlayerService.isPlaying();
            ok = root == 2 && surahs >= 114 && rec >= 6 && wrong.length() == 0 && voice == 55 && number == 36 && none == 0 && playing && stopped;
            out.append(ok ? "PASS" : "FAIL").append(". lists ").append(root).append("/").append(surahs).append("/").append(rec).append(", names not understood: ").append(wrong.length() == 0 ? "none" : wrong)
                .append(", voice ").append(voice).append(" ").append(number).append(" ").append(none).append(", plays: ").append(playing).append(" ").append(title).append(", stops: ").append(stopped);
        } catch (Throwable e) { out.append("FAIL. ").append(e); }
        Bundle r = new Bundle(); r.putString(REPORT_KEY_STREAMRESULT, out + "\n");
        finish(ok ? Activity.RESULT_OK : Activity.RESULT_CANCELED, r);
    }
    private int count(String id) throws Exception {
        CountDownLatch got = new CountDownLatch(1); int[] n = {-1};
        runOnMainSync(() -> b.subscribe(id, new MediaBrowser.SubscriptionCallback() {
            @Override public void onChildrenLoaded(String p, List<MediaBrowser.MediaItem> l) { n[0] = l.size(); got.countDown(); }
        }));
        got.await(15, TimeUnit.SECONDS);
        return n[0];
    }
}
