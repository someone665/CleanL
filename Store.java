package com.clean.launcher;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;

/** Everything the launcher saves: preferences and the home screen layout. */
class Store {
    static class Item {
        String type;              // "app", "folder" or "widget"
        String ref = "";          // package name or widget kind
        String name = "";
        String icon = "\uD83D\uDC31";
        int color = 0xFFB18CFF;
        int col, row, w = 1, h = 1;
        final List<String> apps = new ArrayList<>();
    }

    final SharedPreferences prefs;
    final List<Item> items = new ArrayList<>();

    Store(Context c) {
        prefs = c.getSharedPreferences("kitten", Context.MODE_PRIVATE);
        try {
            JSONArray all = new JSONArray(prefs.getString("layout", "[]"));
            for (int i = 0; i < all.length(); i++) {
                JSONObject o = all.getJSONObject(i);
                Item it = new Item();
                it.type = o.getString("type");
                it.ref = o.optString("ref");
                it.name = o.optString("name");
                it.icon = o.optString("icon", it.icon);
                it.color = o.optInt("color", it.color);
                it.col = o.optInt("col");
                it.row = o.optInt("row");
                it.w = o.optInt("w", 1);
                it.h = o.optInt("h", 1);
                JSONArray a = o.optJSONArray("apps");
                for (int j = 0; a != null && j < a.length(); j++) it.apps.add(a.getString(j));
                items.add(it);
            }
        } catch (JSONException e) {
            items.clear();
        }
    }

    void save() {
        JSONArray all = new JSONArray();
        try {
            for (Item it : items) {
                all.put(new JSONObject().put("type", it.type).put("ref", it.ref)
                        .put("name", it.name).put("icon", it.icon).put("color", it.color)
                        .put("col", it.col).put("row", it.row).put("w", it.w).put("h", it.h)
                        .put("apps", new JSONArray(it.apps)));
            }
        } catch (JSONException e) {
            return;
        }
        prefs.edit().putString("layout", all.toString()).apply();
    }

    boolean free(Item self, int col, int row, int w, int h) {
        for (Item o : items) {
            if (o == self) continue;
            if (col < o.col + o.w && col + w > o.col && row < o.row + o.h && row + h > o.row) return false;
        }
        return true;
    }

    /** Puts the item in the first empty space. */
    void place(Item it, int columns) {
        it.w = Math.min(it.w, columns);
        for (int row = 0; ; row++) {
            for (int col = 0; col <= columns - it.w; col++) {
                if (free(it, col, row, it.w, it.h)) {
                    it.col = col;
                    it.row = row;
                    return;
                }
            }
        }
    }

    int accent()      { return prefs.getInt("accent", 0xFFB18CFF); }
    int iconSize()    { return prefs.getInt("icon", 72); }
    int glass()       { return prefs.getInt("glass", 170); }
    boolean animate() { return prefs.getBoolean("animate", true); }
    boolean decor()   { return prefs.getBoolean("decor", true); }
    String wallpaper(){ return prefs.getString("wallpaper", "night"); }
    String get(String k)          { return prefs.getString(k, ""); }
    void put(String k, String v)  { prefs.edit().putString(k, v).apply(); }
    void put(String k, int v)     { prefs.edit().putInt(k, v).apply(); }
    void put(String k, boolean v) { prefs.edit().putBoolean(k, v).apply(); }
}
