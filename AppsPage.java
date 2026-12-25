package com.clean.launcher;

import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.GridView;
import android.widget.LinearLayout;
import android.widget.FrameLayout;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** All installed apps with search, A-Z sorting and multi-select. */
class AppsPage implements MainActivity.Page {
    private final MainActivity a;
    private final LinearLayout root;
    private final List<MainActivity.App> shown = new ArrayList<>();
    private final Set<String> picked = new LinkedHashSet<>();
    private final BaseAdapter adapter;
    private String query = "";
    private boolean reverse, selecting;

    AppsPage(MainActivity a) {
        this.a = a;
        root = a.column();

        LinearLayout top = a.row();
        EditText search = new EditText(a);
        search.setHint("Search apps \uD83D\uDC3E");
        search.setTextColor(0xFFFFFFFF);
        search.setHintTextColor(0x99FFFFFF);
        search.setSingleLine(true);
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int x, int y, int z) {}
            public void onTextChanged(CharSequence s, int x, int y, int z) {
                query = s.toString().toLowerCase();
                filter();
            }
            public void afterTextChanged(Editable s) {}
        });
        top.addView(search, new LinearLayout.LayoutParams(0, -2, 1));
        top.addView(a.button("A-Z / Z-A", false, v -> { reverse = !reverse; filter(); }));
        top.addView(a.button("Select", false, v -> {
            selecting = !selecting;
            if (!selecting) picked.clear();
            a.toast(selecting ? "Tap apps to select them" : "Selection cleared");
            filter();
        }));
        top.addView(a.button("Add to Home", false, v -> addToHome()));
        top.addView(a.button("Make folder", false, v -> makeFolder()));
        root.addView(top);

        GridView grid = new GridView(a);
        grid.setNumColumns(GridView.AUTO_FIT);
        grid.setColumnWidth(a.dp(a.store.iconSize() + 60));
        grid.setVerticalSpacing(a.dp(14));
        grid.setHorizontalSpacing(a.dp(14));
        grid.setPadding(a.dp(8), a.dp(8), a.dp(8), a.dp(8));
        adapter = new BaseAdapter() {
            public int getCount() { return shown.size(); }
            public Object getItem(int i) { return shown.get(i); }
            public long getItemId(int i) { return i; }
            public View getView(int i, View old, ViewGroup parent) {
                MainActivity.App app = shown.get(i);
                FrameLayout cell = new FrameLayout(a);
                View tile = a.appTile(app);
                a.style(tile, a.store.accent(), picked.contains(app.pkg));
                tile.setOnClickListener(v -> {
                    if (!selecting) {
                        a.launch(app);
                        return;
                    }
                    if (!picked.remove(app.pkg)) picked.add(app.pkg);
                    notifyDataSetChanged();
                });
                tile.setOnLongClickListener(v -> {
                    selecting = true;
                    picked.add(app.pkg);
                    notifyDataSetChanged();
                    return true;
                });
                cell.addView(tile, new FrameLayout.LayoutParams(-1, a.dp(a.store.iconSize() + 50)));
                return cell;
            }
        };
        grid.setAdapter(adapter);
        root.addView(grid, new LinearLayout.LayoutParams(-1, 0, 1));
        filter();
    }

    public View view() { return root; }

    private void filter() {
        shown.clear();
        for (MainActivity.App app : a.apps.values()) {
            if (app.name.toLowerCase().contains(query)) shown.add(app);
        }
        if (reverse) Collections.reverse(shown);
        adapter.notifyDataSetChanged();
    }

    private void addToHome() {
        if (picked.isEmpty()) { a.toast("Select some apps first"); return; }
        for (String pkg : picked) {
            Store.Item it = new Store.Item();
            it.type = "app";
            it.ref = pkg;
            a.store.place(it, 6);
            a.store.items.add(it);
        }
        a.store.save();
        a.show("Home");
    }

    private void makeFolder() {
        if (picked.isEmpty()) { a.toast("Select some apps first"); return; }
        a.ask("Folder name", "Games", name -> {
            Store.Item it = new Store.Item();
            it.type = "folder";
            it.name = name.isEmpty() ? "Folder" : name;
            it.apps.addAll(picked);
            a.store.place(it, 6);
            a.store.items.add(it);
            a.store.save();
            a.show("Home");
        });
    }
}
