package com.clean.launcher;

import android.net.Uri;
import android.util.Base64;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Official OAuth sign-in with PKCE. You log in on Spotify's or Discord's own website,
 * so this app never sees or stores a password, only the access tokens they return.
 */
class OAuth {
    static final ExecutorService NET = Executors.newSingleThreadExecutor();

    static class Response {
        int code;
        String body = "";
    }

    private static String authUrl(String service) {
        return service.equals("spotify") ? "https://accounts.spotify.com/authorize" : "https://discord.com/oauth2/authorize";
    }

    private static String tokenUrl(String service) {
        return service.equals("spotify") ? "https://accounts.spotify.com/api/token" : "https://discord.com/api/oauth2/token";
    }

    private static String scopes(String service) {
        return service.equals("spotify") ? "user-read-playback-state user-modify-playback-state" : "identify guilds";
    }

    private static String random() {
        byte[] b = new byte[48];
        new SecureRandom().nextBytes(b);
        return base64(b);
    }

    private static String base64(byte[] b) {
        return Base64.encodeToString(b, Base64.URL_SAFE | Base64.NO_WRAP | Base64.NO_PADDING);
    }

    static void start(MainActivity a, String service) {
        String id = a.store.get(service + "_client");
        if (id.isEmpty()) { a.toast("Add your Client ID first"); return; }
        try {
            String verifier = random(), state = random();
            a.store.put(service + "_verifier", verifier);
            a.store.put(service + "_state", state);
            String challenge = base64(MessageDigest.getInstance("SHA-256")
                    .digest(verifier.getBytes(StandardCharsets.US_ASCII)));
            a.open(Uri.parse(authUrl(service)).buildUpon()
                    .appendQueryParameter("client_id", id)
                    .appendQueryParameter("response_type", "code")
                    .appendQueryParameter("redirect_uri", "ekitten://" + service)
                    .appendQueryParameter("scope", scopes(service))
                    .appendQueryParameter("state", state)
                    .appendQueryParameter("code_challenge_method", "S256")
                    .appendQueryParameter("code_challenge", challenge)
                    .build().toString());
        } catch (Exception e) {
            a.toast("Couldn't start sign in");
        }
    }

    static void finish(MainActivity a, Uri link) {
        String service = link.getHost();
        if (!"spotify".equals(service) && !"discord".equals(service)) return;
        String code = link.getQueryParameter("code");
        String state = link.getQueryParameter("state");
        if (code == null || state == null || !state.equals(a.store.get(service + "_state"))) {
            a.toast("Sign in was cancelled or expired");
            return;
        }
        String form = "grant_type=authorization_code&code=" + Uri.encode(code)
                + "&redirect_uri=" + Uri.encode("ekitten://" + service)
                + "&client_id=" + Uri.encode(a.store.get(service + "_client"))
                + "&code_verifier=" + Uri.encode(a.store.get(service + "_verifier"));
        NET.execute(() -> {
            boolean ok = saveTokens(a.store, service, send("POST", tokenUrl(service), null, form));
            a.runOnUiThread(() -> {
                a.toast(ok ? "Connected \u2661" : "Sign in failed. Check the Client ID and redirect address.");
                if (!a.isDestroyed()) a.show(service.equals("spotify") ? "Spotify" : "Discord");
            });
        });
    }

    private static boolean saveTokens(Store store, String service, Response r) {
        try {
            if (r.code != 200) return false;
            JSONObject o = new JSONObject(r.body);
            store.put(service + "_access", o.getString("access_token"));
            if (o.has("refresh_token")) store.put(service + "_refresh", o.getString("refresh_token"));
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** Call an API with the saved token, refreshing it once if it expired. Run on NET. */
    static Response call(Store store, String service, String method, String url) {
        Response r = send(method, url, store.get(service + "_access"), null);
        if (r.code == 401 && !store.get(service + "_refresh").isEmpty()) {
            String form = "grant_type=refresh_token&refresh_token=" + Uri.encode(store.get(service + "_refresh"))
                    + "&client_id=" + Uri.encode(store.get(service + "_client"));
            if (saveTokens(store, service, send("POST", tokenUrl(service), null, form))) {
                r = send(method, url, store.get(service + "_access"), null);
            }
        }
        return r;
    }

    static byte[] read(InputStream in) throws java.io.IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
        return out.toByteArray();
    }

    private static Response send(String method, String url, String token, String form) {
        Response r = new Response();
        try {
            HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
            c.setRequestMethod(method);
            c.setConnectTimeout(8000);
            c.setReadTimeout(8000);
            c.setRequestProperty("User-Agent", "EKittenLauncher/2.0");
            if (token != null) c.setRequestProperty("Authorization", "Bearer " + token);
            if (!method.equals("GET")) {
                byte[] data = form == null ? new byte[0] : form.getBytes(StandardCharsets.UTF_8);
                if (form != null) c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
                c.setDoOutput(true);
                c.setFixedLengthStreamingMode(data.length);
                try (OutputStream out = c.getOutputStream()) { out.write(data); }
            }
            r.code = c.getResponseCode();
            InputStream in = r.code < 400 ? c.getInputStream() : c.getErrorStream();
            if (in != null) r.body = new String(read(in), StandardCharsets.UTF_8);
            c.disconnect();
        } catch (Exception e) {
            r.code = 0;
        }
        return r;
    }

    /** Shared setup panel: Client ID, sign in, and a fallback if the browser doesn't jump back. */
    static void controls(MainActivity a, android.widget.LinearLayout into, String service) {
        android.widget.LinearLayout row = a.row();
        boolean connected = !a.store.get(service + "_access").isEmpty();
        row.addView(a.button("Set Client ID", false, v ->
                a.ask("Client ID", a.store.get(service + "_client"), s -> a.store.put(service + "_client", s))));
        row.addView(a.button(connected ? "Sign in again" : "Sign in", false, v -> start(a, service)));
        row.addView(a.button("Paste return link", false, v -> a.ask("Paste the ekitten:// link", "", s -> {
            Uri u = Uri.parse(s);
            if ("ekitten".equals(u.getScheme())) finish(a, u);
            else a.toast("The link should start with ekitten://");
        })));
        if (connected) row.addView(a.button("Sign out", false, v -> {
            a.store.put(service + "_access", "");
            a.store.put(service + "_refresh", "");
            a.show(service.equals("spotify") ? "Spotify" : "Discord");
        }));
        into.addView(row);
    }
}
