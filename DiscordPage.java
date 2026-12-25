package com.clean.launcher;

import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import org.json.JSONArray;
import org.json.JSONObject;

/** Your account and server list through Discord's official sign-in. */
class DiscordPage implements MainActivity.Page {
    private final MainActivity a;
    private final ScrollView scroll;
    private final LinearLayout list, servers;
    private final TextView status;

    DiscordPage(MainActivity a) {
        this.a = a;
        scroll = new ScrollView(a);
        list = a.column();
        scroll.addView(list);

        status = a.text("Discord  \u2661", 24);
        list.addView(status);
        LinearLayout top = a.row();
        top.addView(a.button("Open Discord", false, v -> openDiscord()));
        list.addView(top);
        OAuth.controls(a, list, "discord");
        servers = a.column();
        list.addView(servers);
        load();
    }

    public View view() { return scroll; }

    private void openDiscord() {
        MainActivity.App app = a.apps.get("com.discord");
        if (app != null) a.launch(app);
        else a.open("https://discord.com/app");
    }

    private void load() {
        if (a.store.get("discord_access").isEmpty()) return;
        status.setText("Loading your servers...");
        OAuth.NET.execute(() -> {
            OAuth.Response me = OAuth.call(a.store, "discord", "GET", "https://discord.com/api/v10/users/@me");
            OAuth.Response guilds = OAuth.call(a.store, "discord", "GET", "https://discord.com/api/v10/users/@me/guilds");
            a.runOnUiThread(() -> {
                try {
                    String name = new JSONObject(me.body).getString("username");
                    JSONArray all = new JSONArray(guilds.body);
                    status.setText("Hi " + name + "  \u2661  " + all.length() + " servers");
                    for (int i = 0; i < all.length(); i++) {
                        JSONObject g = all.getJSONObject(i);
                        String id = g.getString("id");
                        servers.addView(a.button(g.getString("name"), false,
                                v -> a.open("https://discord.com/channels/" + id)));
                    }
                } catch (Exception e) {
                    status.setText("Couldn't load Discord. Try signing in again.");
                }
            });
        });
    }
}
