package com.parham.bonbastwidget;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Fetches live prices from bonbast.com the same way its own web page does.
 *
 * <p>bonbast has no free public API. Its home page embeds a short-lived access token
 * ({@code param: "hash,salt,yyyy-mm-dd-hh-mm-ss"}) and every 30 seconds its JavaScript POSTs that
 * token to {@code /json}. When the token has expired the endpoint answers {@code {"reset": ...}}
 * and the page reloads. The token is tied to the session cookie the home page sets.
 *
 * <p>The flow, headers and token handling follow the open-source clients
 * SamadiPour/bonbast (Python), Amrzas/bonbast-api and ReturnFI/Bonbast-API-Scraper.
 */
public final class BonbastClient {

    static final String BASE = "https://www.bonbast.com";
    private static final String USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) "
                    + "Chrome/140.0.0.0 Mobile Safari/537.36";
    /** Cookies the site's consent banner sets; the Python client sends them too. */
    private static final String BASE_COOKIES = "cookieconsent_status=true; st_bb=0";

    static final Pattern TOKEN = Pattern.compile("\\bparam\\s*[:=]\\s*[\"']([^\"']+)[\"']");

    private static final int CONNECT_TIMEOUT_MS = 7_000;
    private static final int READ_TIMEOUT_MS = 10_000;
    /**
     * No new attempt starts after this much time. A widget broadcast (goAsync) must finish within
     * Android's background broadcast limit, so retries can't go on forever.
     */
    private static final long RETRY_BUDGET_MS = 20_000;
    /** The Python client caches tokens for 10 minutes; stay a little more conservative. */
    private static final long TOKEN_TTL_MS = 5 * 60_000L;

    private static final String PREFS = "bonbast_session";

    private BonbastClient() {
    }

    /** Session = token + the cookies it belongs to + the origin that issued it. */
    private static final class Session {
        final String token, cookies, origin;
        final long createdAt;

        Session(String token, String cookies, String origin, long createdAt) {
            this.token = token;
            this.cookies = cookies;
            this.origin = origin;
            this.createdAt = createdAt;
        }
    }

    /** Blocking network call. Never call it on the main thread. */
    public static Prices fetch(Context context) throws IOException {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        IOException lastError = null;
        final long start = System.nanoTime();

        // A cached token saves one request (the home page). If bonbast rejects it, start over.
        Session cached = loadSession(prefs);
        if (cached != null) {
            try {
                return fetchWith(cached);
            } catch (IOException e) {
                lastError = e;
                prefs.edit().clear().apply();
            }
        }

        // Fresh token(s). Two tries, like the reference clients, then give up until next refresh.
        for (int attempt = 0; attempt < 2; attempt++) {
            if (lastError != null && (System.nanoTime() - start) / 1_000_000 > RETRY_BUDGET_MS) break;
            try {
                Session fresh = newSession();
                Prices prices = fetchWith(fresh);
                saveSession(prefs, fresh);
                return prices;
            } catch (IOException e) {
                lastError = e;
            }
        }
        throw lastError;
    }

    private static Prices fetchWith(Session session) throws IOException {
        try {
            JSONObject json = postJson(session);
            // The page's own JavaScript reloads itself when it sees "reset" (an expired token).
            if (json.has("reset")) throw new IOException("access token expired");
            return Prices.fromBonbast(json, System.currentTimeMillis());
        } catch (JSONException e) {
            throw new IOException("bonbast.com returned an unexpected response", e);
        }
    }

    // ---------------------------------------------------------------- token

    private static Session newSession() throws IOException {
        Map<String, String> cookies = new LinkedHashMap<>();
        String url = BASE + "/";
        // Follow redirects by hand so cookies set on a redirect response are not lost.
        for (int hop = 0; hop < 5; hop++) {
            HttpURLConnection conn = open(url);
            conn.setInstanceFollowRedirects(false);
            conn.setRequestProperty("Accept", "text/html,application/xhtml+xml,*/*;q=0.8");
            conn.setRequestProperty("Cookie", cookieHeader(cookies));
            try {
                int code = conn.getResponseCode();
                collectCookies(conn, cookies);
                if (code >= 300 && code < 400) {
                    String location = conn.getHeaderField("Location");
                    if (location == null) throw new IOException("redirect without Location");
                    url = new URL(new URL(url), location).toString();
                    continue;
                }
                if (code != 200) throw new IOException("bonbast.com responded with HTTP " + code);
                String html = readBody(conn);
                String token = parseToken(html);
                if (token == null) {
                    throw new IOException("access token not found on bonbast.com; the site may have changed");
                }
                URL finalUrl = new URL(url);
                String origin = finalUrl.getProtocol() + "://" + finalUrl.getHost();
                return new Session(token, cookieHeader(cookies), origin, System.currentTimeMillis());
            } finally {
                conn.disconnect();
            }
        }
        throw new IOException("too many redirects");
    }

    /** Extract the access token the home page embeds for its {@code /json} requests. */
    static String parseToken(String html) {
        Matcher m = TOKEN.matcher(html);
        return m.find() ? m.group(1) : null;
    }

    // ---------------------------------------------------------------- prices

    private static JSONObject postJson(Session session) throws IOException, JSONException {
        HttpURLConnection conn = open(session.origin + "/json");
        try {
            byte[] body = ("param=" + URLEncoder.encode(session.token, "UTF-8"))
                    .getBytes(StandardCharsets.UTF_8);
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setFixedLengthStreamingMode(body.length);
            conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8");
            conn.setRequestProperty("Accept", "application/json, text/javascript, */*; q=0.01");
            conn.setRequestProperty("X-Requested-With", "XMLHttpRequest");
            conn.setRequestProperty("Origin", session.origin);
            conn.setRequestProperty("Referer", session.origin + "/");
            conn.setRequestProperty("Cookie", session.cookies);
            try (OutputStream out = conn.getOutputStream()) {
                out.write(body);
            }
            int code = conn.getResponseCode();
            if (code != 200) throw new IOException("bonbast.com responded with HTTP " + code);
            String text = readBody(conn).trim();
            if (!text.startsWith("{")) throw new IOException("bonbast.com returned an unexpected response");
            return new JSONObject(text);
        } finally {
            conn.disconnect();
        }
    }

    // ---------------------------------------------------------------- http helpers

    private static HttpURLConnection open(String url) throws IOException {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
        conn.setReadTimeout(READ_TIMEOUT_MS);
        conn.setUseCaches(false);
        conn.setRequestProperty("User-Agent", USER_AGENT);
        conn.setRequestProperty("Accept-Language", "en-US,en;q=0.9");
        // Android's HttpURLConnection adds "Accept-Encoding: gzip" and unzips transparently.
        return conn;
    }

    private static void collectCookies(HttpURLConnection conn, Map<String, String> into) {
        for (Map.Entry<String, List<String>> header : conn.getHeaderFields().entrySet()) {
            if (header.getKey() == null || !header.getKey().equalsIgnoreCase("Set-Cookie")) continue;
            for (String value : header.getValue()) {
                String pair = value.split(";", 2)[0].trim();
                int eq = pair.indexOf('=');
                if (eq > 0) into.put(pair.substring(0, eq).trim(), pair.substring(eq + 1).trim());
            }
        }
    }

    private static String cookieHeader(Map<String, String> cookies) {
        StringBuilder sb = new StringBuilder(BASE_COOKIES);
        for (Map.Entry<String, String> c : cookies.entrySet()) {
            if (c.getKey().equals("cookieconsent_status") || c.getKey().equals("st_bb")) continue;
            sb.append("; ").append(c.getKey()).append('=').append(c.getValue());
        }
        return sb.toString();
    }

    private static String readBody(HttpURLConnection conn) throws IOException {
        try (InputStream in = conn.getInputStream()) {
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            byte[] chunk = new byte[16 * 1024];
            int n;
            while ((n = in.read(chunk)) != -1) {
                buffer.write(chunk, 0, n);
                if (buffer.size() > 4 * 1024 * 1024) throw new IOException("response too large");
            }
            return buffer.toString("UTF-8");
        }
    }

    // ---------------------------------------------------------------- session cache

    private static Session loadSession(SharedPreferences prefs) {
        String token = prefs.getString("token", null);
        long createdAt = prefs.getLong("created_at", 0);
        if (token == null || System.currentTimeMillis() - createdAt > TOKEN_TTL_MS
                || System.currentTimeMillis() < createdAt) {
            return null;
        }
        return new Session(token, prefs.getString("cookies", BASE_COOKIES),
                prefs.getString("origin", BASE), createdAt);
    }

    private static void saveSession(SharedPreferences prefs, Session s) {
        prefs.edit()
                .putString("token", s.token)
                .putString("cookies", s.cookies)
                .putString("origin", s.origin)
                .putLong("created_at", s.createdAt)
                .apply();
    }
}
