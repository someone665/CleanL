package com.clean.launcher;

import android.app.AlertDialog;
import android.os.BatteryManager;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Customizable home screen: apps, folders and widgets on a snapping grid. */
class HomePage implements MainActivity.Page {
    private static final String[] WIDGETS = {"clock", "date", "battery", "music", "kitten"};
    private static final int[] COLORS = {0xFFB18CFF, 0xFFFF9FCF, 0xFF89CFF0, 0xFF9DF2C9, 0xFFFFD27F};
    private static final String[] COLOR_NAMES = {"Purple", "Pink", "Blue", "Mint", "Peach"};
    private static final String[] ICONS = {"\uD83D\uDC31", "\uD83D\uDC3E", "\uD83C\uDFAE", "\uD83D\uDC9C", "\uD83C\uDFB5", "\uD83D\uDCAC", "\u2B50", "\uD83D\uDEE0"};
    private static boolean editing;

    private final MainActivity a;
    private final LinearLayout root;
    private FrameLayout canvas;
    private ScrollView scroll;
    private int columns = 6;

    HomePage(MainActivity a) {
        this.a = a;
        root = a.column();
        build();
    }

    public View view() { return root; }

    private void build() {
        root.removeAllViews();
        LinearLayout top = a.row();
        TextView title = a.text(editing ? "Edit Launcher  \u2661" : "e-kitten  ^\u00B7\u03C9\u00B7^", 26);
        title.setTextColor(a.store.accent());
        top.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        if (editing) {
            top.addView(a.button("+ App", false, v -> addApp(null)));
            top.addView(a.button("+ Folder", false, v -> addFolder()));
            top.addView(a.button("+ Widget", false, v -> addWidget()));
        }
        top.addView(a.button(editing ? "Done" : "Edit Launcher", editing, v -> {
            editing = !editing;
            build();
        }));
        root.addView(top);
        if (editing) root.addView(a.text("Drag to move. Drop an app on a folder to add it. Tap an item to resize or remove.", 14));

        scroll = new ScrollView(a);
        canvas = new FrameLayout(a);
        canvas.setClipChildren(false);
        scroll.addView(canvas, new ViewGroup.LayoutParams(-1, -2));
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        canvas.post(this::draw);
    }

    private int cell() { return a.dp(a.store.iconSize() + 56); }

    private void draw() {
        columns = Math.max(3, canvas.getWidth() / cell());
        canvas.removeAllViews();
        if (a.store.items.isEmpty()) {
            canvas.addView(a.text("Your home screen is empty. Press Edit Launcher to add things \uD83D\uDC3E", 18));
        }
        boolean moved = false;
        for (Store.Item it : a.store.items) {
            if (it.col + it.w > columns) {
                a.store.place(it, columns);
                moved = true;
            }
            View v = make(it);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(it.w * cell() - a.dp(12), it.h * cell() - a.dp(12));
            lp.leftMargin = it.col * cell() + a.dp(6);
            lp.topMargin = it.row * cell() + a.dp(6);
            canvas.addView(v, lp);
        }
        if (moved) a.store.save();
    }

    private View make(Store.Item it) {
        View v;
        if (it.type.equals("app")) {
            MainActivity.App app = a.apps.get(it.ref);
            v = app == null ? centered("Missing app") : a.appTile(app);
        } else if (it.type.equals("folder")) {
            v = centered(it.icon + "\n" + it.name + " (" + it.apps.size() + ")");
        } else {
            v = centered(widgetText(it.ref));
            v.setTag(it.ref);
        }
        a.style(v, it.type.equals("folder") ? it.color : a.store.accent(), false);
        if (editing) drag(v, it);
        else v.setOnClickListener(x -> openItem(it));
        return v;
    }

    private TextView centered(String s) {
        TextView t = a.text(s, 17);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    private String widgetText(String kind) {
        Date now = new Date();
        switch (kind) {
            case "clock": return new SimpleDateFormat("HH:mm", Locale.getDefault()).format(now);
            case "date": return new SimpleDateFormat("EEEE\nd MMMM", Locale.getDefault()).format(now);
            case "battery": {
                BatteryManager b = (BatteryManager) a.getSystemService(android.content.Context.BATTERY_SERVICE);
                return "\uD83D\uDD0B " + b.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) + "%";
            }
            case "music": return "\uD83C\uDFB5 Spotify\nTap for controls";
            default: return "/\\_/\\\n( o.o )\n > ^ <";
        }
    }

    public void tick() {
        for (int i = 0; canvas != null && i < canvas.getChildCount(); i++) {
            View v = canvas.getChildAt(i);
            if (v.getTag() != null) ((TextView) v).setText(widgetText((String) v.getTag()));
        }
    }

    private void openItem(Store.Item it) {
        if (it.type.equals("app")) {
            MainActivity.App app = a.apps.get(it.ref);
            if (app != null) a.launch(app);
        } else if (it.type.equals("folder")) {
            openFolder(it);
        } else if (it.ref.equals("music")) {
            a.show("Spotify");
        }
    }

    private void openFolder(Store.Item folder) {
        GridLayout grid = new GridLayout(a);
        grid.setColumnCount(4);
        ScrollView s = new ScrollView(a);
        s.addView(grid);
        AlertDialog dialog = new AlertDialog.Builder(a, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle(folder.icon + "  " + folder.name).setView(s)
                .setPositiveButton("Close", null)
                .setNeutralButton("Add app", (d, i) -> addApp(folder)).create();
        for (String pkg : new ArrayList<>(folder.apps)) {
            MainActivity.App app = a.apps.get(pkg);
            if (app == null) continue;
            View tile = a.appTile(app);
            a.style(tile, folder.color, false);
            tile.setOnClickListener(v -> a.launch(app));
            tile.setOnLongClickListener(v -> {
                folder.apps.remove(pkg);
                a.store.save();
                dialog.dismiss();
                draw();
                a.toast(app.name + " removed from folder");
                return true;
            });
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = cell();
            lp.height = cell();
            lp.setMargins(a.dp(6), a.dp(6), a.dp(6), a.dp(6));
            grid.addView(tile, lp);
        }
        if (grid.getChildCount() == 0) grid.addView(a.text("Empty folder. Press Add app.", 16));
        dialog.show();
        if (a.store.animate()) {
            s.setScaleX(0.8f);
            s.setScaleY(0.8f);
            s.animate().scaleX(1f).scaleY(1f).setDuration(220).start();
        }
    }

    private void drag(View v, Store.Item it) {
        final float[] start = new float[2];
        v.setOnTouchListener((view, e) -> {
            float dx = e.getRawX() - start[0], dy = e.getRawY() - start[1];
            switch (e.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    start[0] = e.getRawX();
                    start[1] = e.getRawY();
                    scroll.requestDisallowInterceptTouchEvent(true);
                    view.bringToFront();
                    break;
                case MotionEvent.ACTION_MOVE:
                    view.setTranslationX(dx);
                    view.setTranslationY(dy);
                    break;
                case MotionEvent.ACTION_UP:
                    if (Math.abs(dx) < a.dp(12) && Math.abs(dy) < a.dp(12)) editItem(it);
                    else drop(it, dx, dy);
                    draw();
                    break;
                case MotionEvent.ACTION_CANCEL:
                    draw();
                    break;
            }
            return true;
        });
    }

    private void drop(Store.Item it, float dx, float dy) {
        int col = Math.max(0, Math.min(columns - it.w, it.col + Math.round(dx / cell())));
        int row = Math.max(0, it.row + Math.round(dy / cell()));
        if (it.type.equals("app")) {
            for (Store.Item f : a.store.items) {
                if (f.type.equals("folder") && col >= f.col && col < f.col + f.w && row >= f.row && row < f.row + f.h) {
                    if (!f.apps.contains(it.ref)) f.apps.add(it.ref);
                    a.store.items.remove(it);
                    a.store.save();
                    return;
                }
            }
        }
        if (a.store.free(it, col, row, it.w, it.h)) {
            it.col = col;
            it.row = row;
            a.store.save();
        }
    }

    private void editItem(Store.Item it) {
        List<String> options = new ArrayList<>();
        options.add("Small (1x1)");
        options.add("Wide (2x1)");
        options.add("Large (2x2)");
        options.add("Remove");
        if (it.type.equals("folder")) {
            options.add("Rename");
            options.add("Change icon");
            options.add("Change colour");
        }
        a.choose("Edit item", options.toArray(new String[0]), i -> {
            if (i < 3) {
                int w = i == 0 ? 1 : 2, h = i == 2 ? 2 : 1;
                boolean fits = it.col + w <= columns && a.store.free(it, it.col, it.row, w, h);
                it.w = w;
                it.h = h;
                if (!fits) a.store.place(it, columns);
                changed();
            } else if (i == 3) {
                a.store.items.remove(it);
                changed();
            } else if (i == 4) {
                a.ask("Folder name", it.name, s -> { if (!s.isEmpty()) it.name = s; changed(); });
            } else if (i == 5) {
                a.choose("Icon", ICONS, n -> { it.icon = ICONS[n]; changed(); });
            } else {
                a.choose("Colour", COLOR_NAMES, n -> { it.color = COLORS[n]; changed(); });
            }
        });
    }

    private void changed() {
        a.store.save();
        draw();
    }

    private void add(Store.Item it) {
        a.store.place(it, columns);
        a.store.items.add(it);
        changed();
    }

    private void addApp(Store.Item folder) {
        List<MainActivity.App> list = new ArrayList<>(a.apps.values());
        String[] names = new String[list.size()];
        for (int i = 0; i < names.length; i++) names[i] = list.get(i).name;
        a.choose("Add an app", names, i -> {
            if (folder != null) {
                if (!folder.apps.contains(list.get(i).pkg)) folder.apps.add(list.get(i).pkg);
                changed();
            } else {
                Store.Item it = new Store.Item();
                it.type = "app";
                it.ref = list.get(i).pkg;
                add(it);
            }
        });
    }

    private void addFolder() {
        a.ask("Folder name", "Games", s -> {
            Store.Item it = new Store.Item();
            it.type = "folder";
            it.name = s.isEmpty() ? "Folder" : s;
            add(it);
        });
    }

    private void addWidget() {
        a.choose("Add a widget", new String[]{"Clock", "Date", "Battery", "Spotify shortcut", "Kitten"}, i -> {
            Store.Item it = new Store.Item();
            it.type = "widget";
            it.ref = WIDGETS[i];
            it.w = 2;
            add(it);
        });
    }
}
