package moe.mchdf.web;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import io.javalin.http.Context;
import io.javalin.http.Cookie;
import io.javalin.http.HttpStatus;
import io.javalin.http.SameSite;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Signing in with Discord (OAuth2 authorization code grant, scope "identify").
 *
 * Nothing is stored on the server: who is signed in travels in a cookie signed with a key made from the client
 * secret, so sessions survive a restart. Discord's access token is used once to read the account, then dropped.
 * Admins are the accounts whose Discord ids the site was started with; that is checked on every request.
 */
final class Login {

    /** Signing in failed for a reason the visitor cannot see; the message goes to the log only. */
    static final class Failed extends Exception {
        final HttpStatus status;

        Failed(HttpStatus status, String message) {
            super(message);
            this.status = status;
        }
    }

    /** A sign-in on its way through Discord: the state Discord must send back, and the page to return to. */
    private record Pending(String state, String back) {
    }

    private static final String AUTHORIZE = "https://discord.com/oauth2/authorize";
    private static final String TOKEN = "https://discord.com/api/v10/oauth2/token";
    private static final String ME = "https://discord.com/api/v10/users/@me";

    private static final String SESSION_COOKIE = "rogem_session";
    private static final String PENDING_COOKIE = "rogem_login";
    private static final Duration SESSION_TTL = Duration.ofDays(30);
    private static final Duration PENDING_TTL = Duration.ofMinutes(10);

    private static final Base64.Encoder B64 = Base64.getUrlEncoder().withoutPadding();
    private static final Gson GSON = new Gson();

    private final String clientId;
    private final String clientSecret;
    private final String siteUrl;
    private final Set<String> adminIds;
    private final SecretKeySpec key;
    private final SecureRandom random = new SecureRandom();
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    /**
     * @param siteUrl  the address visitors use, such as https://rogem.mchdf.moe; Discord sends them back there
     * @param adminIds the Discord ids of the site's admins
     */
    Login(String clientId, String clientSecret, String siteUrl, Set<String> adminIds) {
        this.clientId = clientId;
        this.clientSecret = clientSecret;
        this.siteUrl = siteUrl.replaceAll("/+$", "");
        this.adminIds = Set.copyOf(adminIds);
        this.key = new SecretKeySpec(hmac(new SecretKeySpec(clientSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"),
                "rogem cookies"), "HmacSHA256");
    }

    /** The address to register under OAuth2 → Redirects in the Discord developer portal. */
    String redirectUri() {
        return siteUrl + "/login/callback";
    }

    /** The signed-in account, or null. */
    Model.Account account(Context ctx) {
        return open(SESSION_COOKIE, ctx.cookie(SESSION_COOKIE), Model.Account.class);
    }

    /** Whether the account, which may be null, is one of the admins. By id: names can be changed and reused. */
    boolean isAdmin(Model.Account account) {
        return account != null && adminIds.contains(account.id());
    }

    /**
     * Whether a form or script on this site sent the request. SameSite=Lax keeps the session cookie out of posts from
     * other sites, but not out of those from other subdomains of the same domain.
     */
    boolean fromThisSite(Context ctx) {
        return siteUrl.equalsIgnoreCase(ctx.header("Origin"));
    }

    /** Sends the visitor to Discord, remembering the page they came from. */
    void start(Context ctx) {
        byte[] bytes = new byte[24];
        random.nextBytes(bytes);
        Pending pending = new Pending(B64.encodeToString(bytes), localPath(ctx.queryParam("to")));
        setCookie(ctx, PENDING_COOKIE, pending, PENDING_TTL);
        ctx.redirect(AUTHORIZE + "?" + form(Map.of(
                "response_type", "code",
                "client_id", clientId,
                "scope", "identify",
                "redirect_uri", redirectUri(),
                "state", pending.state(),
                "prompt", "none"))); // Discord asks only the first time.
    }

    /** The page a sign-in in progress came from, or the home page. */
    String back(Context ctx) {
        Pending pending = open(PENDING_COOKIE, ctx.cookie(PENDING_COOKIE), Pending.class);
        return pending == null ? "/" : localPath(pending.back());
    }

    /** Discord sent the visitor back: signs them in and returns them to the page they came from. */
    void finish(Context ctx) throws Failed {
        Pending pending = open(PENDING_COOKIE, ctx.cookie(PENDING_COOKIE), Pending.class);
        String back = back(ctx);
        ctx.removeCookie(PENDING_COOKIE, "/");
        // Without this check, someone could hand a visitor a link that signs them in to another account.
        if (pending == null || !pending.state().equals(ctx.queryParam("state"))) {
            throw new Failed(HttpStatus.BAD_REQUEST, "state is missing, expired or does not match");
        }
        String error = ctx.queryParam("error");
        if ("access_denied".equals(error)) { // They pressed Cancel.
            ctx.redirect(back);
            return;
        }
        String code = ctx.queryParam("code");
        if (error != null || code == null) {
            throw new Failed(HttpStatus.BAD_GATEWAY, "Discord sent no code");
        }
        setCookie(ctx, SESSION_COOKIE, fetchAccount(fetchToken(code)), SESSION_TTL);
        ctx.redirect(back);
    }

    void signOut(Context ctx) {
        // The cookie is SameSite=Lax, so a form on another site arrives without it and signs nobody out.
        if (ctx.cookie(SESSION_COOKIE) != null) {
            ctx.removeCookie(SESSION_COOKIE, "/");
        }
        ctx.redirect(localPath(ctx.formParam("to")), HttpStatus.SEE_OTHER);
    }

    private String fetchToken(String code) throws Failed {
        JsonObject token = send(HttpRequest.newBuilder(URI.create(TOKEN))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form(Map.of(
                        "grant_type", "authorization_code",
                        "code", code,
                        "redirect_uri", redirectUri(),
                        "client_id", clientId,
                        "client_secret", clientSecret)))));
        return required(token, "access_token");
    }

    private Model.Account fetchAccount(String accessToken) throws Failed {
        JsonObject me = send(HttpRequest.newBuilder(URI.create(ME)).header("Authorization", "Bearer " + accessToken));
        String username = required(me, "username");
        String name = text(me, "global_name");
        return new Model.Account(required(me, "id"), username, name == null || name.isBlank() ? username : name,
                text(me, "avatar"));
    }

    private JsonObject send(HttpRequest.Builder request) throws Failed {
        // Discord turns away clients without a User-Agent of this form.
        HttpRequest built = request.timeout(Duration.ofSeconds(10))
                .header("User-Agent", "DiscordBot (" + siteUrl + ", 1.0)")
                .build();
        try {
            HttpResponse<String> response = http.send(built, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                throw new Failed(HttpStatus.BAD_GATEWAY, built.uri() + " answered " + response.statusCode());
            }
            return GSON.fromJson(response.body(), JsonObject.class);
        } catch (IOException | JsonParseException e) {
            throw new Failed(HttpStatus.BAD_GATEWAY, built.uri() + ": " + e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new Failed(HttpStatus.BAD_GATEWAY, built.uri() + ": interrupted");
        }
    }

    private static String required(JsonObject json, String field) throws Failed {
        String value = text(json, field);
        if (value == null) {
            throw new Failed(HttpStatus.BAD_GATEWAY, "Discord's answer has no " + field);
        }
        return value;
    }

    private static String text(JsonObject json, String field) {
        JsonElement value = json == null ? null : json.get(field);
        return value == null || !value.isJsonPrimitive() ? null : value.getAsString();
    }

    private static String form(Map<String, String> fields) {
        return fields.entrySet().stream()
                .map(e -> e.getKey() + "=" + URLEncoder.encode(e.getValue(), StandardCharsets.UTF_8))
                .collect(Collectors.joining("&"));
    }

    /** The path when it is one of this site's pages, otherwise "/": a link must not send a visitor elsewhere. */
    private static String localPath(String path) {
        boolean ok = path != null && path.length() <= 1000
                && path.matches("/(?!/)[\\x21-\\x7e&&[^\\\\]]*")
                && !path.startsWith("/login") && !path.startsWith("/logout");
        return ok ? path : "/";
    }

    /* ---- signed cookies: "until.data.signature" ---- */

    private void setCookie(Context ctx, String name, Object value, Duration ttl) {
        String body = (System.currentTimeMillis() + ttl.toMillis()) + "."
                + B64.encodeToString(GSON.toJson(value).getBytes(StandardCharsets.UTF_8));
        ctx.cookie(new Cookie(name, body + "." + sign(name, body), "/", (int) ttl.toSeconds(),
                siteUrl.startsWith("https:"), true, null, SameSite.LAX));
    }

    /** What the cookie holds, or null when it is missing, expired, or not signed by this site for this use. */
    private <T> T open(String name, String cookie, Class<T> type) {
        int end = cookie == null ? -1 : cookie.lastIndexOf('.');
        if (end < 0) {
            return null;
        }
        String body = cookie.substring(0, end);
        if (!MessageDigest.isEqual(sign(name, body).getBytes(StandardCharsets.UTF_8),
                cookie.substring(end + 1).getBytes(StandardCharsets.UTF_8))) {
            return null;
        }
        int dot = body.indexOf('.');
        if (Long.parseLong(body.substring(0, dot)) < System.currentTimeMillis()) {
            return null;
        }
        return GSON.fromJson(new String(Base64.getUrlDecoder().decode(body.substring(dot + 1)), StandardCharsets.UTF_8), type);
    }

    private String sign(String name, String body) {
        return B64.encodeToString(hmac(key, name + "=" + body));
    }

    private static byte[] hmac(SecretKeySpec key, String text) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(key);
            return mac.doFinal(text.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
