package moe.mchdf.web;

import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import io.javalin.Javalin;
import io.javalin.http.Context;
import io.javalin.http.Handler;
import io.javalin.http.NotFoundResponse;
import io.javalin.http.staticfiles.Location;

import java.nio.file.Path;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The dungeon record site. Reads the plugin's dungeon.db (read-only) and renders pages on the server.
 *
 * Settings come from the environment: MCUTIL_DB (path to dungeon.db, default ./dungeon.db),
 * PORT (default 7070) and HOST (default 0.0.0.0).
 * Signing in with Discord is on when DISCORD_CLIENT_ID and DISCORD_CLIENT_SECRET are set; SITE_URL is then the
 * address visitors use (default http://localhost:PORT). The Discord accounts whose ids are in DISCORD_ADMIN_IDS can
 * remove entries, which is the one thing the site writes to dungeon.db.
 * When dungeon.db is missing or cannot be read, every page shows a notice (503) instead, and the site
 * opens the file on a later request once it can.
 */
public final class App {

    /** How long a rendered face is reused before the skin is read again. */
    private static final long HEAD_TTL_MS = 5 * 60_000L;

    /** Entries per page of a player's record list. */
    private static final int PAGE_SIZE = 10;

    /** Entries per page of the list of every entry. */
    private static final int LOG_PAGE_SIZE = 20;

    private record Head(byte[] png, long at) {
    }

    private final Records records;
    /** Null when signing in is not set up; the site then has no login pages or button. */
    private final Login login;
    /** The last read failure that was logged, so a lasting problem is logged once rather than on every request. */
    private volatile String lastLogged;
    /** Rendered faces by player UUID. Only players with a skin get in, so requests cannot grow it. */
    private final Map<String, Head> heads = new ConcurrentHashMap<>();
    private final TemplateEngine templates = TemplateEngine.createPrecompiled(ContentType.Html);

    private App(Records records, Login login) {
        this.records = records;
        this.login = login;
    }

    public static void main(String[] args) {
        Records records = new Records(Path.of(env("MCUTIL_DB", "dungeon.db")));
        int port = Integer.parseInt(env("PORT", "7070"));
        Login login = login(port);
        App app = new App(records, login);
        try {
            records.stats();
        } catch (Records.Unavailable e) {
            // Logged by Records; the site starts anyway and shows the notice page.
        }
        Javalin.create(config -> {
            config.jetty.host = env("HOST", "0.0.0.0");
            config.jetty.port = port;
            config.staticFiles.add("/static", Location.CLASSPATH);
            config.routes.get("/", app.page(app::home));
            config.routes.get("/rankings", app.page(app::rankings));
            config.routes.get("/bosses", app.page(app::bosses));
            config.routes.get("/bosses/{id}", app.page(app::boss));
            config.routes.get("/powers", app.page(app::powers));
            config.routes.get("/players", app.page(app::players));
            config.routes.get("/players/{name}", app.page(app::player));
            config.routes.get("/entries", app.page(app::entries));
            config.routes.get("/entries/{id}", app.page(app::entry));
            config.routes.get("/heads/{uuid}.png", app::head);
            // Only an address without a route ends here: the pages that find no record answer on their own.
            config.routes.exception(NotFoundResponse.class, (e, ctx) -> app.notFound(ctx, "주소가 바뀌었거나 없는 페이지예요."));
            if (login != null) {
                config.routes.get("/login", login::start);
                config.routes.get("/login/callback", app::loginCallback);
                config.routes.post("/logout", login::signOut);
                config.routes.post("/entries/remove", app::removeEntries);
            }
        }).start();
        Runtime.getRuntime().addShutdownHook(new Thread(records::close));
    }

    private static Login login(int port) {
        String id = env("DISCORD_CLIENT_ID", null);
        String secret = env("DISCORD_CLIENT_SECRET", null);
        if (id == null || secret == null) {
            System.err.println(id == null && secret == null
                    ? "Discord login is off: DISCORD_CLIENT_ID and DISCORD_CLIENT_SECRET are not set."
                    : "Discord login is off: set both DISCORD_CLIENT_ID and DISCORD_CLIENT_SECRET.");
            return null;
        }
        Set<String> admins = new HashSet<>();
        for (String admin : env("DISCORD_ADMIN_IDS", "").split("[,\\s]+")) {
            if (admin.matches("\\d{5,20}")) {
                admins.add(admin);
            } else if (!admin.isEmpty()) {
                System.err.println("DISCORD_ADMIN_IDS: \"" + admin + "\" is not a Discord user id (a long number); ignored.");
            }
        }
        Login login = new Login(id, secret, env("SITE_URL", "http://localhost:" + port), admins);
        System.err.println("Discord login is on. Redirect to register in the developer portal: " + login.redirectUri());
        System.err.println("Site admins: " + admins.size());
        return login;
    }

    private void loginCallback(Context ctx) {
        String back = login.back(ctx);
        try {
            login.finish(ctx);
        } catch (Login.Failed e) {
            System.err.println("Discord login failed: " + e.getMessage());
            ctx.status(e.status);
            render(ctx, "loginfailed.jte", Map.of("viewer", viewer(ctx, back)));
        }
    }

    private void home(Context ctx) {
        render(ctx, "home.jte", Map.of(
                "totals", stats().totals(),
                "descent", stats().descent(),
                "records", stats().records(),
                "weekly", stats().personalBests(0, Fmt.weekStart(), 8)));
    }

    private void entries(Context ctx) {
        Model.EntryFilter filter = Model.EntryFilter.of(parseInt(ctx.queryParam("size"), 0, 0, 4),
                ctx.queryParam("result"), ctx.queryParam("zone"), ctx.queryParam("name"));
        int page = parseInt(ctx.queryParam("page"), 1, 1, Integer.MAX_VALUE);
        render(ctx, "entries.jte", Map.of("log", stats().entryLog(filter, page, LOG_PAGE_SIZE)));
    }

    /** An admin removes the entries ticked in the list. Answers entries.js with how many went. */
    private void removeEntries(Context ctx) {
        Model.Account account = login.account(ctx);
        if (!login.isAdmin(account) || !login.fromThisSite(ctx)) {
            ctx.status(403);
            return;
        }
        Set<Long> ids = new LinkedHashSet<>();
        for (String id : ctx.formParams("id")) {
            try {
                ids.add(Long.parseLong(id));
            } catch (NumberFormatException e) {
                ctx.status(400);
                return;
            }
        }
        if (ids.isEmpty() || ids.size() > LOG_PAGE_SIZE) {
            ctx.status(400);
            return;
        }
        try {
            List<Long> removed = Removal.remove(records.file(), ids, account);
            System.err.println("Entries removed by " + account.username() + " (" + account.id() + "): " + removed);
            ctx.result(Integer.toString(removed.size()));
        } catch (SQLException e) {
            System.err.println("Could not remove entries " + ids + ": " + e);
            ctx.status(503);
        }
    }

    private void rankings(Context ctx) {
        int size = parseInt(ctx.queryParam("size"), 0, 0, 4);
        boolean week = "week".equals(ctx.queryParam("period"));
        long since = week ? Fmt.weekStart() : 0;
        render(ctx, "rankings.jte", Map.of(
                "size", size,
                "week", week,
                "entries", stats().topEntries(size, since, 30),
                "bests", stats().personalBests(size, since, 15)));
    }

    private void boss(Context ctx) {
        Model.BossDetail detail = stats().boss(ctx.pathParam("id"));
        if (detail == null) {
            notFound(ctx, "그런 보스는 없어요.");
            return;
        }
        render(ctx, "boss.jte", Map.of("d", detail));
    }

    private void bosses(Context ctx) {
        render(ctx, "bosses.jte", Map.of("bosses", stats().bosses()));
    }

    private void powers(Context ctx) {
        render(ctx, "powers.jte", Map.of("t", stats().powers(Stats.PowerOrder.of(ctx.queryParam("sort")))));
    }

    private void players(Context ctx) {
        String q = ctx.queryParam("q") == null ? "" : ctx.queryParam("q").trim();
        var rows = stats().players(q);
        if (!q.isEmpty() && rows.size() == 1) {
            ctx.redirect(rows.getFirst().player().url());
            return;
        }
        render(ctx, "players.jte", Map.of("q", q, "rows", rows));
    }

    private void player(Context ctx) {
        Model.PlayerRef p = stats().findPlayer(ctx.pathParam("name"));
        if (p == null) {
            notFound(ctx, "그런 이름의 플레이어 기록이 없어요.");
            return;
        }
        Model.Profile profile = stats().profile(p);
        Stats.EntryOrder order = Stats.EntryOrder.of(ctx.queryParam("sort"));
        String dir = ctx.queryParam("dir");
        boolean ascending = dir == null ? order.startsAscending : "asc".equals(dir);
        int pages = (int) Math.max(1, (profile.entries() + PAGE_SIZE - 1) / PAGE_SIZE);
        int page = parseInt(ctx.queryParam("page"), 1, 1, pages);
        Map<String, Object> params = new HashMap<>();
        params.put("profile", profile);
        params.put("weapons", stats().weapons(p));
        params.put("bosses", stats().playerBosses(p));
        params.put("partners", stats().partners(p, 6));
        params.put("powers", stats().playerPowers(p, 8));
        params.put("recent", stats().playerEntries(p, 30));
        params.put("list", new Model.EntryPage(p.url(), stats().playerEntries(p, order, ascending, PAGE_SIZE, (page - 1) * PAGE_SIZE),
                order, ascending, page, pages, profile.entries()));
        render(ctx, "player.jte", params);
    }

    private void entry(Context ctx) {
        long id;
        try {
            id = Long.parseLong(ctx.pathParam("id"));
        } catch (NumberFormatException e) {
            notFound(ctx, "그런 판은 없어요.");
            return;
        }
        Model.Entry entry = stats().entry(id);
        if (entry == null) {
            notFound(ctx, "그런 판은 없어요.");
            return;
        }
        render(ctx, "entry.jte", Map.of("entry", entry, "fights", stats().fights(id), "builds", stats().builds(id)));
    }

    /** A player's face, cut from the skin the plugin stored. 404 when there is none; the page then shows an initial. */
    private void head(Context ctx) {
        String uuid = ctx.pathParam("uuid").toLowerCase();
        long now = System.currentTimeMillis();
        Head head = uuid.matches("[0-9a-f-]{32,36}") ? heads.get(uuid) : null;
        if (head == null || now - head.at() > HEAD_TTL_MS) {
            byte[] skin;
            try {
                skin = uuid.matches("[0-9a-f-]{32,36}") ? stats().skin(uuid) : null;
            } catch (RuntimeException e) {
                skin = null; // The page shows an initial instead; the notice page explains the rest.
            }
            byte[] png = skin == null ? null : Heads.face(skin);
            if (png == null) {
                heads.remove(uuid);
                ctx.status(404);
                return;
            }
            head = new Head(png, now);
            heads.put(uuid, head);
        }
        ctx.header("Cache-Control", "public, max-age=600");
        ctx.contentType("image/png");
        ctx.result(head.png());
    }

    private Stats stats() {
        return records.stats();
    }

    /** Wraps a page so that failing to read the records shows the notice page instead of an error. */
    private Handler page(Handler handler) {
        return ctx -> {
            try {
                handler.handle(ctx);
            } catch (Exception e) {
                unavailable(ctx, e);
            }
        };
    }

    private void unavailable(Context ctx, Exception e) {
        if (!(e instanceof Records.Unavailable)) {
            // Keyed on the root cause, so one missing table is logged once and not once per page's query.
            Throwable root = e;
            while (root.getCause() != null) {
                root = root.getCause();
            }
            String problem = String.valueOf(root);
            if (!problem.equals(lastLogged)) {
                lastLogged = problem;
                System.err.println("Could not read the records for " + ctx.path() + "; showing the notice page.");
                e.printStackTrace();
            }
        }
        ctx.status(503);
        ctx.header("Retry-After", "60");
        ctx.header("Cache-Control", "no-store");
        render(ctx, "unavailable.jte", Map.of());
    }

    private void notFound(Context ctx, String message) {
        ctx.status(404);
        render(ctx, "notfound.jte", Map.of("message", message));
    }

    private void render(Context ctx, String template, Map<String, Object> params) {
        Map<String, Object> all = new HashMap<>(params);
        all.computeIfAbsent("viewer", key -> viewer(ctx));
        if (login != null && ctx.res().getHeader("Cache-Control") == null) {
            ctx.header("Cache-Control", "private, no-cache"); // The header differs per visitor.
        }
        StringOutput out = new StringOutput();
        templates.render(template, all, out);
        ctx.html(out.toString());
    }

    private Model.Viewer viewer(Context ctx) {
        String query = ctx.queryString();
        return viewer(ctx, ctx.path() + (query == null ? "" : "?" + query));
    }

    private Model.Viewer viewer(Context ctx, String here) {
        Model.Account account = login == null ? null : login.account(ctx);
        return new Model.Viewer(login != null, account, login != null && login.isAdmin(account), here);
    }

    private static int parseInt(String value, int fallback, int min, int max) {
        try {
            int v = Integer.parseInt(value);
            return v < min || v > max ? fallback : v;
        } catch (NumberFormatException | NullPointerException e) {
            return fallback;
        }
    }

    private static String env(String key, String fallback) {
        String value = System.getenv(key);
        return value == null || value.isBlank() ? fallback : value;
    }
}
