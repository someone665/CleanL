package com.clean.launcher;

import android.app.AlertDialog;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

/** All preferences. Every change is saved straight away. */
class SettingsPage implements MainActivity.Page {
    private final MainActivity a;
    private final ScrollView scroll;
    private final LinearLayout list;

    SettingsPage(MainActivity a) {
        this.a = a;
        scroll = new ScrollView(a);
        list = a.column();
        scroll.addView(list);

        section("Accent colour");
        LinearLayout colors = a.row();
        int[] values = {0xFFB18CFF, 0xFFFF9FCF, 0xFF89CFF0, 0xFF9DF2C9};
        String[] names = {"Purple", "Pink", "Blue", "Mint"};
        for (int i = 0; i < values.length; i++) {
            final int c = values[i];
            colors.addView(a.button(names[i], a.store.accent() == c, v -> { a.store.put("accent", c); redraw(); }));
        }
        list.addView(colors);

        section("Wallpaper");
        LinearLayout walls = a.row();
        for (final String w : new String[]{"night", "sakura", "ocean", "black"}) {
            walls.addView(a.button(w, a.store.wallpaper().equals(w), v -> { a.store.put("wallpaper", w); redraw(); }));
        }
        walls.addView(a.button("My picture", a.store.wallpaper().equals("custom"), v -> a.pickWallpaper()));
        list.addView(walls);

        section("Icon size");
        LinearLayout sizes = a.row();
        int[] px = {56, 72, 96};
        String[] labels = {"Small", "Medium", "Large"};
        for (int i = 0; i < px.length; i++) {
            final int s = px[i];
            sizes.addView(a.button(labels[i], a.store.iconSize() == s, v -> { a.store.put("icon", s); redraw(); }));
        }
        list.addView(sizes);

        section("Panel solidness");
        SeekBar bar = new SeekBar(a);
        bar.setMax(215);
        bar.setProgress(a.store.glass() - 40);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int value, boolean fromUser) {}
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {
                a.store.put("glass", s.getProgress() + 40);
                redraw();
            }
        });
        list.addView(bar, new LinearLayout.LayoutParams(a.dp(420), a.dp(48)));

        section("Preferences");
        LinearLayout toggles = a.row();
        toggles.addView(a.button("Animations: " + onOff(a.store.animate()), a.store.animate(),
                v -> { a.store.put("animate", !a.store.animate()); redraw(); }));
        toggles.addView(a.button("Decorations: " + onOff(a.store.decor()), a.store.decor(),
                v -> { a.store.put("decor", !a.store.decor()); redraw(); }));
        toggles.addView(a.button("Clear home screen", false, v ->
                new AlertDialog.Builder(a).setTitle("Remove everything from Home?")
                        .setPositiveButton("Remove", (d, i) -> { a.store.items.clear(); a.store.save(); a.show("Home"); })
                        .setNegativeButton("Cancel", null).show()));
        list.addView(toggles);
    }

    private String onOff(boolean b) { return b ? "on" : "off"; }

    private void section(String title) {
        TextView t = a.text("\u2661 " + title, 18);
        t.setPadding(0, a.dp(14), 0, a.dp(4));
        list.addView(t);
    }

    private void redraw() { a.show("Settings"); }

    public View view() { return scroll; }
}
