package com.clean.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class MainActivity extends Activity {
    static class App {
        String pkg, name;
        ApplicationInfo info;
        Intent launch;
    }

    interface Page {
        View view();
        default void tick() {}
    }

    Store store;
    final Map<String, App> apps = new LinkedHashMap<>();
    private String current = "Home";
    private Page page;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable ticker = new Runnable() {
        public void run() {
            if (page != null) page.tick();
            handler.postDelayed(this, 3000);
        }
    };

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        store = new Store(this);
        if (state != null) current = state.getString("page", "Home");
        handleLink(getIntent());
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putString("page", current);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        handleLink(intent);
    }

    private void handleLink(Intent intent) {
        Uri link = intent == null ? null : intent.getData();
        if (link != null && "ekitten".equals(link.getScheme())) {
            current = "spotify".equals(link.getHost()) ? "Spotify" : "Discord";
            OAuth.finish(this, link);
            intent.setData(null);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadApps();
        show(current);
        handler.post(ticker);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(ticker);
    }

    private void loadApps() {
        PackageManager pm = getPackageManager();
        List<App> list = new ArrayList<>();
        for (ApplicationInfo info : pm.getInstalledApplications(0)) {
            if (info.packageName.equals(getPackageName())) continue;
            Intent launch = pm.getLaunchIntentForPackage(info.packageName);
            if (launch == null) {
                Intent vr = new Intent(Intent.ACTION_MAIN)
                        .addCategory("com.oculus.intent.category.VR")
                        .setPackage(info.packageName);
                ResolveInfo r = pm.resolveActivity(vr, 0);
                if (r == null) continue;
                launch = vr.setClassName(info.packageName, r.activityInfo.name);
            }
            App a = new App();
            a.pkg = info.packageName;
            a.name = pm.getApplicationLabel(info).toString();
            a.info = info;
            a.launch = launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            list.add(a);
        }
        list.sort((x, y) -> x.name.compareToIgnoreCase(y.name));
        apps.clear();
        for (App a : list) apps.put(a.pkg, a);
    }

    void launch(App a) {
        try {
            startActivity(a.launch);
        } catch (Exception e) {
            toast("Couldn't open " + a.name);
        }
    }

    void open(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception e) {
            toast("No app can open that link");
        }
    }

    void toast(String text) {
        Toast.makeText(this, text, Toast.LENGTH_LONG).show();
    }

    void show(String name) {
        current = name;
        FrameLayout root = new FrameLayout(this);
        root.setBackground(wallpaper());
        if ("custom".equals(store.wallpaper())) {
            Bitmap b = BitmapFactory.decodeFile(new File(getFilesDir(), "wallpaper").getPath());
            if (b != null) {
                ImageView bg = new ImageView(this);
                bg.setScaleType(ImageView.ScaleType.CENTER_CROP);
                bg.setImageBitmap(b);
                root.addView(bg, new FrameLayout.LayoutParams(-1, -1));
            }
        }
        if (store.decor()) root.addView(new Kitty(this, store.accent()), new FrameLayout.LayoutParams(-1, -1));

        LinearLayout column = column();
        column.setPadding(dp(44), dp(36), dp(56), dp(20));
        if (name.equals("Home")) page = new HomePage(this);
        else if (name.equals("All Apps")) page = new AppsPage(this);
        else if (name.equals("Spotify")) page = new SpotifyPage(this);
        else if (name.equals("Discord")) page = new DiscordPage(this);
        else page = new SettingsPage(this);
        column.addView(page.view(), new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout nav = row();
        nav.setGravity(Gravity.CENTER);
        for (final String n : new String[]{"Home", "All Apps", "Spotify", "Discord", "Settings"}) {
            nav.addView(button(n, n.equals(current), v -> show(n)));
        }
        column.addView(nav);
        root.addView(column, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
        if (store.animate()) {
            column.setAlpha(0f);
            column.animate().alpha(1f).setDuration(220).start();
        }
    }

    private GradientDrawable wallpaper() {
        int[] c;
        switch (store.wallpaper()) {
            case "sakura": c = new int[]{0xFF2A1022, 0xFF5B2A55, 0xFF1C1030}; break;
            case "ocean":  c = new int[]{0xFF071426, 0xFF173A5E, 0xFF140F2E}; break;
            case "black":  c = new int[]{0xFF050507, 0xFF0B0A10, 0xFF050507}; break;
            default:       c = new int[]{0xFF0B0920, 0xFF2A1B4D, 0xFF120E24};
        }
        return new GradientDrawable(GradientDrawable.Orientation.TL_BR, c);
    }

    void pickWallpaper() {
        try {
            startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType("image/*"), 7);
        } catch (Exception e) {
            toast("No file picker found on this headset");
        }
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        if (request != 7 || result != RESULT_OK || data == null || data.getData() == null) return;
        try (InputStream in = getContentResolver().openInputStream(data.getData());
             OutputStream out = new FileOutputStream(new File(getFilesDir(), "wallpaper"))) {
            byte[] buf = new byte[8192];
            for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
            store.put("wallpaper", "custom");
        } catch (Exception e) {
            toast("Couldn't load that picture");
        }
    }

    // ---- shared UI helpers ----

    int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    LinearLayout row() {
        LinearLayout l = new LinearLayout(this);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    TextView text(String s, float size) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(Color.WHITE);
        return t;
    }

    GradientDrawable glass(int border, boolean strong) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(Color.argb(store.glass(), 30, 22, 52));
        d.setCornerRadius(dp(22));
        d.setStroke(dp(strong ? 3 : 1), strong ? border : (border & 0x00FFFFFF) | 0x66000000);
        return d;
    }

    /** Rounded glass look with a glow and small zoom when the pointer is over it. */
    void style(View v, int color, boolean selected) {
        v.setBackground(glass(color, selected));
        v.setClickable(true);
        v.setOnHoverListener((view, e) -> {
            boolean in = e.getAction() != MotionEvent.ACTION_HOVER_EXIT;
            view.setBackground(glass(in ? 0xFFFF9FCF : color, in || selected));
            if (store.animate()) view.animate().scaleX(in ? 1.05f : 1f).scaleY(in ? 1.05f : 1f).setDuration(120).start();
            return false;
        });
    }

    TextView button(String label, boolean selected, View.OnClickListener click) {
        TextView t = text(label, 17);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(22), dp(14), dp(22), dp(14));
        style(t, store.accent(), selected);
        t.setOnClickListener(click);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.setMargins(dp(6), dp(6), dp(6), dp(6));
        t.setLayoutParams(lp);
        return t;
    }

    View appTile(App a) {
        LinearLayout tile = column();
        tile.setGravity(Gravity.CENTER);
        tile.setPadding(dp(8), dp(8), dp(8), dp(8));
        ImageView icon = new ImageView(this);
        icon.setImageDrawable(a.info.loadIcon(getPackageManager()));
        tile.addView(icon, new LinearLayout.LayoutParams(dp(store.iconSize()), dp(store.iconSize())));
        TextView label = text(a.name, 14);
        label.setGravity(Gravity.CENTER);
        label.setSingleLine(true);
        tile.addView(label, new LinearLayout.LayoutParams(-1, -2));
        return tile;
    }

    interface TextResult { void accept(String value); }

    void ask(String title, String initial, TextResult done) {
        final EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setText(initial);
        new AlertDialog.Builder(this).setTitle(title).setView(input)
                .setPositiveButton("Save", (d, i) -> done.accept(input.getText().toString().trim()))
                .setNegativeButton("Cancel", null).show();
    }

    void choose(String title, String[] options, java.util.function.IntConsumer done) {
        new AlertDialog.Builder(this).setTitle(title).setItems(options, (d, i) -> done.accept(i)).show();
    }
}
