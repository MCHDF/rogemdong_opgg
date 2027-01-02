"""Crawl the running site and bundle it into a static demo (index.html + pages.json + the pattern viewer).

Usage, with the site running on localhost:7070 over the same dungeon.db:
    python3 tools/demo/export.py dungeon.db docs/demo src/main/resources/static/style.css
"""
import html, json, re, sqlite3, sys, urllib.request
from pathlib import Path

BASE = "http://localhost:7070"
db_path, out_dir, css_path = Path(sys.argv[1]), Path(sys.argv[2]), Path(sys.argv[3])
out_dir.mkdir(parents=True, exist_ok=True)
opener = urllib.request.build_opener(urllib.request.ProxyHandler({}))

db = sqlite3.connect(db_path)
players = db.execute("SELECT uuid, name, nick FROM players ORDER BY name COLLATE NOCASE").fetchall()
entry_ids = [r[0] for r in db.execute("SELECT id FROM entries ORDER BY id")]
pid = {name.lower(): f"player-{i}" for i, (_, name, _) in enumerate(players)}

def route(path):
    """Site path -> hash id (ASCII letters, digits, hyphens)."""
    path, _, anchor = html.unescape(path).partition("#")
    p, _, q = path.partition("?")
    params = dict(kv.split("=", 1) for kv in q.split("&") if "=" in kv)
    if p == "/": return "home"
    if p == "/rankings":
        rid = "rankings-" + params.get("size", "0")
        return rid + ("-week" if params.get("period") == "week" else "")
    if p == "/bosses": return "bosses"
    if p.startswith("/bosses/"): return "boss-" + p[8:].replace("_", "-")
    if p == "/powers": return "powers-" + params.get("sort", "category")
    if p == "/players": return "players"
    if p.startswith("/players/"):
        base = pid.get(urllib.request.unquote(p[9:]).lower(), "players")
        if not q: return base + ("~date~-~1" if anchor == "records" else "")
        return "~".join([base, params.get("sort", "date"), params.get("dir", "-"), params.get("page", "1")])
    if p == "/entries": return "entries"
    if p.startswith("/entries/"): return "entry-" + p[9:]
    return "home"

pages = [("/", "home")]
pages += [(f"/rankings?size={s}" + ("&period=week" if w else ""), None) for s in range(5) for w in (False, True)]
pages += [("/entries", "entries"), ("/bosses", "bosses"), ("/players", "players")]
pages += [(f"/powers?sort={o}", None) for o in ("category", "rate", "depth", "return")]
pages += [(f"/bosses/{b}", "") for b in ("bog_archer", "sand_king", "slime_lord", "gale_caster", "swamp_witch",
          "frost_hunter", "raid_chief", "fang_priest", "bastion_champion", "flame_watcher", "black_knight",
          "pale_tree", "deep_warden", "void_queen")]
pages += [(f"/players/{urllib.request.quote(name)}", "players") for _, name, _ in players]
pages += [(f"/entries/{i}", "") for i in entry_ids]
# Every order and page of each player's record list; only the list part is kept (see "base" below).
ORDERS = [("date", d) for d in ("-", "asc")] + [("time", d) for d in ("-", "desc")] + \
         [(o, d) for o in ("depth", "runs") for d in ("-", "asc")]
for uuid, name, _ in players:
    n = db.execute("SELECT COUNT(*) FROM entry_players WHERE uuid = ?", (uuid,)).fetchone()[0]
    for o, d in ORDERS:
        for pg in range(1, (n + 9) // 10 + 1):
            q = (f"&sort={o}" if o != "date" else "") + (f"&dir={d}" if d != "-" else "") + (f"&page={pg}" if pg > 1 else "")
            if q: pages.append((f"/players/{urllib.request.quote(name)}?{q[1:]}", "variant"))

def all_entries(doc):
    """The entry list with the rows of every page in it, plus the "nothing found" note: shell.html filters and pages it."""
    rows = re.compile(r'(<div class="card entry-log">)(.*?)(</div>)', re.S)
    last = max([1] + [int(n) for n in re.findall(r'href="/entries\?page=(\d+)"', doc)])
    found = [rows.search(opener.open(f"{BASE}/entries?page={n}").read().decode()).group(2) for n in range(1, last + 1)]
    nothing = opener.open(f"{BASE}/entries?name={'-' * 20}").read().decode()
    note = re.search(r'<p class="card entry-none">.*?</p>', nothing, re.S).group(0)
    doc = re.sub(r'<nav class="pager".*?</nav>', "", doc, flags=re.S)
    return rows.sub(lambda m: m.group(1) + "".join(found) + m.group(3) + note + '<nav class="pager"></nav>', doc, count=1)

records = []
MARK = '<h2 class="section-title" id="records">'
for path, kind in pages:
    doc = opener.open(BASE + path).read().decode()
    if kind == "entries": doc = all_entries(doc)
    title = html.unescape(re.search(r"<title>(.*?) · ", doc).group(1))
    nav = re.search(r'<a href="(/\w*)" class="on">', doc)
    nav = route(nav.group(1)).split("-")[0] if nav else ""
    main = re.search(r'<main class="wrap">(.*)</main>', doc, re.S).group(1)
    # Heads come from an in-page map (remote images can't load in the preview).
    main = re.sub(r'src="/heads/([0-9a-f-]+)\.png"', r'data-head="\1"', main)
    main = re.sub(r' onerror="[^"]*"', "", main)
    # The pattern viewer is a file of its own next to index.html; scripts in a page don't run in the preview.
    main = re.sub(r'(src|href)="/boss-viewer\.html', r'\1="boss-viewer.html', main)
    main = re.sub(r"<script[^>]*>.*?</script>", "", main, flags=re.S)
    main = re.sub(r'href="(/[^"]*)"', lambda m: f'href="#{route(m.group(1))}"', main)
    main = re.sub(r'action="/players"', 'action="#players"', main)
    main = re.sub(r"\n\s*\n+", "\n", main)
    main = re.sub(r"[ \t]+", " ", main).strip()
    rec = {"id": route(path), "title": title, "nav": nav, "html": main}
    if kind == "variant":
        rec = {"id": rec["id"], "base": rec["id"].split("~")[0], "part": main[main.index(MARK):]}
    records.append(rec)

with open(out_dir / "pages.json", "w", encoding="utf-8") as f:
    f.write("[\n" + ",\n".join(json.dumps(r, ensure_ascii=False) for r in records) + "\n]\n")

css = css_path.read_text(encoding="utf-8")
import base64
heads = {}
for uuid, _, _ in players:
    try:
        png = opener.open(f"{BASE}/heads/{uuid}.png").read()
        heads[uuid] = "data:image/png;base64," + base64.b64encode(png).decode()
    except Exception:
        pass
people = [{"id": pid[n.lower()], "name": n, "nick": k or ""} for _, n, k in players]
shell = (Path(__file__).with_name("shell.html").read_text(encoding="utf-8")
         .replace("/*CSS*/", css)
         .replace("/*PLAYERS*/[]", json.dumps(people, ensure_ascii=False))
         .replace("/*HEADS*/{}", json.dumps(heads)))
(out_dir / "index.html").write_text(shell, encoding="utf-8")
viewer = (css_path.parent / "boss-viewer.html").read_text(encoding="utf-8")
(out_dir / "boss-viewer.html").write_text(viewer.replace('href="/bosses"', 'href="index.html#bosses"'), encoding="utf-8")
(out_dir / "vendor").mkdir(exist_ok=True)
for f in (css_path.parent / "vendor").iterdir():
    (out_dir / "vendor" / f.name).write_bytes(f.read_bytes())
print(len(records), "pages,", (out_dir / "pages.json").stat().st_size // 1024, "KB")
