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
    private String ringer;
    @Override public void onCreate(Bundle x) { super.onCreate(x); ringer = x == null ? null : x.getString("ringer"); start(); }
    @Override public void onStart() {
        super.onStart();
        Context c = getTargetContext();
        if (ringer != null) { // only sets the phone to silent 0, vibrate 1 or ring 2 for the next test
            android.media.AudioManager am = c.getSystemService(android.media.AudioManager.class);
            am.setRingerMode(Integer.parseInt(ringer)); SystemClock.sleep(1000);
            Bundle r = new Bundle(); r.putString(REPORT_KEY_STREAMRESULT, "ringer " + am.getRingerMode() + "\n"); finish(Activity.RESULT_OK, r); return;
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
