package com.clean.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.AudioManager;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.InputStream;
import java.net.URL;

/** Play controls, track, cover art and progress through the Spotify Web API. */
class SpotifyPage implements MainActivity.Page {
    private static final String API = "https://api.spotify.com/v1/me/player";
    private final MainActivity a;
    private final LinearLayout root;
    private final ImageView art;
    private final TextView title, time;
    private final ProgressBar progress;
    private boolean playing, busy;
    private String artUrl = "";

    SpotifyPage(MainActivity a) {
        this.a = a;
        root = a.column();
        root.setGravity(Gravity.CENTER_HORIZONTAL);

        art = new ImageView(a);
        art.setBackground(a.glass(a.store.accent(), true));
        root.addView(art, new LinearLayout.LayoutParams(a.dp(180), a.dp(180)));
        title = a.text("Nothing playing  \u2661", 20);
        title.setGravity(Gravity.CENTER);
        root.addView(title);
        progress = new ProgressBar(a, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(1000);
        root.addView(progress, new LinearLayout.LayoutParams(a.dp(480), a.dp(24)));
        time = a.text("0:00 / 0:00", 14);
        root.addView(time);

        LinearLayout controls = a.row();
        controls.setGravity(Gravity.CENTER);
        controls.addView(a.button("\u23EE Previous", false, v -> control("POST", "/previous", KeyEvent.KEYCODE_MEDIA_PREVIOUS)));
        controls.addView(a.button("\u25B6 Play", false, v -> control("PUT", "/play", KeyEvent.KEYCODE_MEDIA_PLAY)));
        controls.addView(a.button("\u23F8 Pause", false, v -> control("PUT", "/pause", KeyEvent.KEYCODE_MEDIA_PAUSE)));
        controls.addView(a.button("\u23ED Next", false, v -> control("POST", "/next", KeyEvent.KEYCODE_MEDIA_NEXT)));
        controls.addView(a.button("Open Spotify", false, v -> a.open("https://open.spotify.com")));
        root.addView(controls);

        OAuth.controls(a, root, "spotify");
        tick();
    }

    public View view() { return root; }

    private boolean connected() { return !a.store.get("spotify_access").isEmpty(); }

    private void mediaKey(int key) {
        AudioManager audio = (AudioManager) a.getSystemService(Context.AUDIO_SERVICE);
        audio.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, key));
        audio.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, key));
    }

    private void control(String method, String path, int key) {
        if (!connected()) { mediaKey(key); return; }
        OAuth.NET.execute(() -> {
            OAuth.Response r = OAuth.call(a.store, "spotify", method, API + path);
            a.runOnUiThread(() -> {
                if (r.code == 404) a.toast("Start a song in Spotify first");
                else if (r.code == 403) a.toast("Spotify refused. Premium is needed for this.");
                else if (r.code < 200 || r.code >= 300) a.toast("Spotify error " + r.code);
                root.postDelayed(this::tick, 600);
            });
        });
    }

    public void tick() {
        if (!connected() || busy) return;
        busy = true;
        OAuth.NET.execute(() -> {
            OAuth.Response r = OAuth.call(a.store, "spotify", "GET", API);
            try {
                if (r.code != 200) return;
                JSONObject o = new JSONObject(r.body);
                JSONObject item = o.optJSONObject("item");
                if (item == null) return;
                playing = o.optBoolean("is_playing");
                long at = o.optLong("progress_ms"), length = item.optLong("duration_ms", 1);
                JSONArray artists = item.optJSONArray("artists");
                String who = artists == null ? "" : artists.getJSONObject(0).optString("name");
                String name = item.optString("name");
                JSONObject album = item.optJSONObject("album");
                JSONArray images = album == null ? null : album.optJSONArray("images");
                String url = images == null || images.length() == 0 ? "" : images.getJSONObject(0).optString("url");
                Bitmap cover = null;
                if (!url.isEmpty() && !url.equals(artUrl)) {
                    try (InputStream in = new URL(url).openStream()) {
                        cover = BitmapFactory.decodeStream(in);
                        artUrl = url;
                    }
                }
                final Bitmap found = cover;
                a.runOnUiThread(() -> {
                    title.setText((playing ? "\u25B6 " : "\u23F8 ") + name + "\n" + who);
                    progress.setProgress((int) (1000 * at / Math.max(1, length)));
                    time.setText(clock(at) + " / " + clock(length));
                    if (found != null) art.setImageBitmap(found);
                });
            } catch (Exception ignored) {
                // keep the last known track
            } finally {
                busy = false;
            }
        });
    }

    private static String clock(long ms) {
        return String.format(java.util.Locale.US, "%d:%02d", ms / 60000, ms / 1000 % 60);
    }
}
