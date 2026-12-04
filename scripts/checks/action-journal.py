# MIKO — Action journal SQL check (R1.1/R1.2): runs the real 55.sqm DDL and the action_journal.sq
# queries against an in-memory SQLite with a minimal mangas / categories / mangas_categories schema.
# Usage: python3 scripts/checks/action-journal.py <55.sqm> <action_journal.sq>
import re
import sqlite3
import sys

mig = open(sys.argv[1], encoding="utf-8").read()
q = open(sys.argv[2], encoding="utf-8").read()


def strip_comments(text):
    return "\n".join(l for l in text.splitlines() if not l.strip().startswith("--")).strip()


# 1) the migration DDL must be byte-identical to the DDL block of the .sq
ddl_mig = strip_comments(mig)
ddl_sq = re.search(r"(CREATE TABLE action_journal\(.*?ON action_journal_item\(action_id\);)", q, re.S).group(1).strip()
assert ddl_mig == ddl_sq, "55.sqm DDL differs from action_journal.sq"

db = sqlite3.connect(":memory:", isolation_level=None)
db.execute("PRAGMA foreign_keys=ON")
db.executescript("""
CREATE TABLE mangas(_id INTEGER NOT NULL PRIMARY KEY, source INTEGER NOT NULL, url TEXT NOT NULL, title TEXT NOT NULL,
  favorite INTEGER NOT NULL, date_added INTEGER NOT NULL, chapter_flags INTEGER NOT NULL,
  version INTEGER NOT NULL DEFAULT 0, is_syncing INTEGER NOT NULL DEFAULT 0);
CREATE TABLE categories(_id INTEGER NOT NULL PRIMARY KEY, name TEXT NOT NULL, sort INTEGER NOT NULL);
INSERT INTO categories VALUES (0, '', -1), (1, 'Reading', 0), (2, 'Later', 1);
CREATE TABLE mangas_categories(_id INTEGER NOT NULL PRIMARY KEY, manga_id INTEGER NOT NULL, category_id INTEGER NOT NULL,
  FOREIGN KEY(category_id) REFERENCES categories (_id) ON DELETE CASCADE,
  FOREIGN KEY(manga_id) REFERENCES mangas (_id) ON DELETE CASCADE);
INSERT INTO mangas VALUES (10, 1, '/a', 'A', 0, 0, 7, 0, 0), (11, 1, '/b', 'B', 1, 99, 0, 0, 0);
INSERT INTO mangas_categories(manga_id, category_id) VALUES (10, 2), (11, 0), (11, 1);
""")
db.executescript(ddl_mig)


def named(name):
    m = re.search(r"^" + name + r":\n(.*?);", q, re.S | re.M)
    assert m, name
    return m.group(1)


def run(name, **params):
    sql = named(name)
    for key, value in params.items():
        if isinstance(value, (list, tuple)):
            sql = sql.replace(":" + key, "(" + ",".join(str(int(v)) for v in value) + ")")
    sql = re.sub(r":(\w+)", r":\1", sql)
    return db.execute(sql, {k: v for k, v in params.items() if not isinstance(v, (list, tuple))}).fetchall()


# 2) "before" reads: one IN query per table, category 0 never comes back
states = run("getLibraryStates", mangaIds=[10, 11, 404])
assert sorted(r[0] for r in states) == [10, 11], states
rows = run("getCategoryRows", mangaIds=[10, 11])
assert sorted((r[0], r[1]) for r in rows) == [(10, 2), (11, 1)], rows
assert dict(run("getCategoryNames", categoryIds=[1, 2, 99])) == {1: "Reading", 2: "Later"}
assert run("getMangaIdByUrlAndSource", source=1, url="/b") == [(11,)]

# 3) one transaction: write, journal, then a failure rolls everything back
db.execute("BEGIN")
run("setLibraryState", favorite=1, dateAdded=1000, chapterFlags=256, mangaId=10)
run("insertAction", kind="ADD_TO_LIBRARY", origin="CATALOG", createdAt=1000, itemCount=1, labelArg="Reading", state=0,
    stateReason=None)
action_id = run("selectLastInsertedRowId")[0][0]
run("insertItem", actionId=action_id, mangaId=10, source=1, url="/a", title="A", beforeJson="{}", afterJson="{}")
db.execute("ROLLBACK")
assert db.execute("SELECT favorite FROM mangas WHERE _id = 10").fetchone() == (0,)
assert db.execute("SELECT count(*) FROM action_journal").fetchone() == (0,)

db.execute("BEGIN")
run("setLibraryState", favorite=1, dateAdded=1000, chapterFlags=256, mangaId=10)
run("insertAction", kind="ADD_TO_LIBRARY", origin="CATALOG", createdAt=1000, itemCount=1, labelArg="Reading", state=0,
    stateReason=None)
action_id = run("selectLastInsertedRowId")[0][0]
run("insertItem", actionId=action_id, mangaId=10, source=1, url="/a", title="A", beforeJson="{}", afterJson="{}")
db.execute("COMMIT")
assert db.execute("SELECT favorite, date_added, chapter_flags, is_syncing FROM mangas WHERE _id = 10").fetchone() == (
    1, 1000, 256, 0)
assert run("getAction", actionId=action_id)[0][1:7] == ("ADD_TO_LIBRARY", "CATALOG", 1000, 1, "Reading", 0)
assert len(run("getItems", actionId=action_id)) == 1

# 4) state changes and invalidation after a restore
run("setState", state=1, stateReason=None, revertedBy=None, actionId=action_id)
assert run("getAction", actionId=action_id)[0][6] == 1
run("setState", state=0, stateReason=None, revertedBy=None, actionId=action_id)
run("invalidateBefore", reason="RESTORE", timestamp=1000)
assert run("getAction", actionId=action_id)[0][6:8] == (3, "RESTORE")

# 5) retention: 130 entries -> newest 100, then nothing older than the cut-off; items follow (FK cascade + sweep)
for i in range(130):
    run("insertAction", kind="SET_CATEGORIES", origin="LIBRARY", createdAt=2000 + i, itemCount=1, labelArg=None,
        state=0, stateReason=None)
    aid = run("selectLastInsertedRowId")[0][0]
    run("insertItem", actionId=aid, mangaId=11, source=1, url="/b", title="B", beforeJson="{}", afterJson="{}")
db.execute("BEGIN")
run("deleteOlderThan", minCreatedAt=0)
run("deleteBeyondLimit", keep=100)
run("deleteOrphanItems")
db.execute("COMMIT")
assert db.execute("SELECT count(*) FROM action_journal").fetchone() == (100,)
assert db.execute("SELECT min(created_at) FROM action_journal").fetchone() == (2030,)
assert db.execute("SELECT count(*) FROM action_journal_item").fetchone() == (100,)
run("deleteOlderThan", minCreatedAt=2100)
run("deleteOrphanItems")
assert db.execute("SELECT count(*) FROM action_journal").fetchone() == (30,)
assert db.execute("SELECT count(*) FROM action_journal_item").fetchone() == (30,)
recent = run("getRecent", limit=5)
assert [r[3] for r in recent] == [2129, 2128, 2127, 2126, 2125], recent

# 6) chapter items (SET_READ / SET_BOOKMARK): read through the title's identity, written back on undo
db.executescript("""
CREATE TABLE chapters(_id INTEGER NOT NULL PRIMARY KEY, manga_id INTEGER NOT NULL, url TEXT NOT NULL, name TEXT NOT NULL,
  read INTEGER NOT NULL, bookmark INTEGER NOT NULL, last_page_read INTEGER NOT NULL, chapter_number REAL NOT NULL,
  is_syncing INTEGER NOT NULL DEFAULT 0,
  FOREIGN KEY(manga_id) REFERENCES mangas (_id) ON DELETE CASCADE);
INSERT INTO chapters(_id, manga_id, url, name, read, bookmark, last_page_read, chapter_number)
VALUES (100, 11, '/b/1', 'Ch 1', 0, 0, 7, 1.0), (101, 11, '/b/2', 'Ch 2', 1, 0, 0, 2.0), (102, 10, '/b/1', 'Other', 0, 0, 0, 1.0);
""")
rows = run("getChapterStates", chapterIds=[100, 101, 404])
assert sorted(rows) == [(100, 11, 1, "/b", "B", "/b/1", "Ch 1", 1.0, 0, 0, 7),
                        (101, 11, 1, "/b", "B", "/b/2", "Ch 2", 2.0, 1, 0, 0)], rows
# Same chapter url under another title is not a match: (source, manga url, chapter url).
assert run("getChapterIdByUrls", source=1, mangaUrl="/b", chapterUrl="/b/1") == [(100,)]
assert run("getChapterIdByUrls", source=1, mangaUrl="/a", chapterUrl="/b/1") == [(102,)]
assert run("getChapterIdByUrls", source=2, mangaUrl="/b", chapterUrl="/b/1") == []
run("setChapterState", read=1, bookmark=1, lastPageRead=0, chapterId=100)
assert db.execute("SELECT read, bookmark, last_page_read FROM chapters WHERE _id = 100").fetchone() == (1, 1, 0)
run("insertAction", kind="SET_READ", origin="DETAILS", createdAt=3000, itemCount=1, labelArg="READ", state=0,
    stateReason="DOWNLOADS")
aid = run("selectLastInsertedRowId")[0][0]
chapter_json = '{"level":"chapter","chapterId":100,"chapterUrl":"/b/1","name":"Ch 1","chapterNumber":1.0,' \
    '"read":false,"bookmark":false,"lastPageRead":7}'
run("insertItem", actionId=aid, mangaId=11, source=1, url="/b", title="B", beforeJson=chapter_json,
    afterJson=chapter_json)
assert run("getItems", actionId=aid)[0][6] == chapter_json

print("action-journal: OK")
