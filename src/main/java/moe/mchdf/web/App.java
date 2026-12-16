package moe.mchdf.web;

import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import io.javalin.Javalin;
import io.javalin.http.Context;
import io.javalin.http.staticfiles.Location;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The dungeon record site. Reads the plugin's dungeon.db (read-only) and renders pages on the server.
 *
 * Settings come from the environment: MCUTIL_DB (path to dungeon.db, default ./dungeon.db),
 * PORT (default 7070) and HOST (default 0.0.0.0).
 */
public final class App {

    /** How long a rendered face is reused before the skin is read again. */
    private static final long HEAD_TTL_MS = 5 * 60_000L;

    /** Entries per page of a player's record list. */
    private static final int PAGE_SIZE = 10;

    private record Head(byte[] png, long at) {
    }

    private final Stats stats;
    /** Rendered faces by player UUID. Only players with a skin get in, so requests cannot grow it. */
    private final Map<String, Head> heads = new ConcurrentHashMap<>();
    private final TemplateEngine templates = TemplateEngine.createPrecompiled(ContentType.Html);

    private App(Stats stats) {
        this.stats = stats;
    }

    public static void main(String[] args) {
        Path file = Path.of(env("MCUTIL_DB", "dungeon.db"));
        if (!Files.exists(file)) {
            System.err.println("dungeon.db not found at " + file.toAbsolutePath()
                    + ". Set MCUTIL_DB, or run `gradle seed` for sample data.");
            System.exit(1);
        }
        Db db = Db.openReadOnly(file);
        App app = new App(new Stats(db));
        Javalin.create(config -> {
            config.jetty.host = env("HOST", "0.0.0.0");
            config.jetty.port = Integer.parseInt(env("PORT", "7070"));
            config.staticFiles.add("/static", Location.CLASSPATH);
            config.routes.get("/", app::home);
            config.routes.get("/rankings", app::rankings);
            config.routes.get("/bosses", app::bosses);
            config.routes.get("/bosses/{id}", app::boss);
            config.routes.get("/powers", app::powers);
            config.routes.get("/players", app::players);
            config.routes.get("/players/{name}", app::player);
            config.routes.get("/entries/{id}", app::entry);
            config.routes.get("/heads/{uuid}.png", app::head);
        }).start();
        Runtime.getRuntime().addShutdownHook(new Thread(db::close));
    }

    private void home(Context ctx) {
        render(ctx, "home.jte", Map.of(
                "totals", stats.totals(),
                "descent", stats.descent(),
                "records", stats.records(),
                "recent", stats.recentEntries(12),
                "weekly", stats.personalBests(0, Fmt.weekStart(), 8)));
    }

    private void rankings(Context ctx) {
        int size = parseInt(ctx.queryParam("size"), 0, 0, 4);
        boolean week = "week".equals(ctx.queryParam("period"));
        long since = week ? Fmt.weekStart() : 0;
        render(ctx, "rankings.jte", Map.of(
                "size", size,
                "week", week,
                "entries", stats.topEntries(size, since, 30),
                "bests", stats.personalBests(size, since, 15)));
    }

    private void boss(Context ctx) {
        Model.BossDetail detail = stats.boss(ctx.pathParam("id"));
        if (detail == null) {
            notFound(ctx, "그런 보스는 없어요.");
            return;
        }
        render(ctx, "boss.jte", Map.of("d", detail));
    }

    private void bosses(Context ctx) {
        render(ctx, "bosses.jte", Map.of("bosses", stats.bosses()));
    }

    private void powers(Context ctx) {
        render(ctx, "powers.jte", Map.of("t", stats.powers(Stats.PowerOrder.of(ctx.queryParam("sort")))));
    }

    private void players(Context ctx) {
        String q = ctx.queryParam("q") == null ? "" : ctx.queryParam("q").trim();
        var rows = stats.players(q);
        if (!q.isEmpty() && rows.size() == 1) {
            ctx.redirect(rows.getFirst().player().url());
            return;
        }
        render(ctx, "players.jte", Map.of("q", q, "rows", rows));
    }

    private void player(Context ctx) {
        Model.PlayerRef p = stats.findPlayer(ctx.pathParam("name"));
        if (p == null) {
            notFound(ctx, "그런 이름의 플레이어 기록이 없어요.");
            return;
        }
        Model.Profile profile = stats.profile(p);
        Stats.EntryOrder order = Stats.EntryOrder.of(ctx.queryParam("sort"));
        String dir = ctx.queryParam("dir");
        boolean ascending = dir == null ? order.startsAscending : "asc".equals(dir);
        int pages = (int) Math.max(1, (profile.entries() + PAGE_SIZE - 1) / PAGE_SIZE);
        int page = parseInt(ctx.queryParam("page"), 1, 1, pages);
        Map<String, Object> params = new HashMap<>();
        params.put("profile", profile);
        params.put("weapons", stats.weapons(p));
        params.put("bosses", stats.playerBosses(p));
        params.put("partners", stats.partners(p, 6));
        params.put("powers", stats.playerPowers(p, 8));
        params.put("recent", stats.playerEntries(p, 30));
        params.put("list", new Model.EntryPage(p.url(), stats.playerEntries(p, order, ascending, PAGE_SIZE, (page - 1) * PAGE_SIZE),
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
        Model.Entry entry = stats.entry(id);
        if (entry == null) {
            notFound(ctx, "그런 판은 없어요.");
            return;
        }
        render(ctx, "entry.jte", Map.of("entry", entry, "fights", stats.fights(id), "builds", stats.builds(id)));
    }

    /** A player's face, cut from the skin the plugin stored. 404 when there is none; the page then shows an initial. */
    private void head(Context ctx) {
        String uuid = ctx.pathParam("uuid").toLowerCase();
        long now = System.currentTimeMillis();
        Head head = uuid.matches("[0-9a-f-]{32,36}") ? heads.get(uuid) : null;
        if (head == null || now - head.at() > HEAD_TTL_MS) {
            byte[] skin = uuid.matches("[0-9a-f-]{32,36}") ? stats.skin(uuid) : null;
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

    private void notFound(Context ctx, String message) {
        ctx.status(404);
        render(ctx, "notfound.jte", Map.of("message", message));
    }

    private void render(Context ctx, String template, Map<String, Object> params) {
        StringOutput out = new StringOutput();
        templates.render(template, new HashMap<>(params), out);
        ctx.html(out.toString());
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
