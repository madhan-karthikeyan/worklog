#!/usr/bin/env python3
"""Verify the actual DAO query with SQLite, without claiming to run Room."""
from pathlib import Path
import re
import sqlite3
import tempfile

ROOT = Path(__file__).resolve().parents[1]
LOCAL = ROOT / "app/src/main/java/com/worklog/app/data/local"


def create_entity(connection, filename, classname, table, extra=""):
    source = (LOCAL / "entity" / filename).read_text()
    fields = re.search(rf"data class {classname}\((.*?)\n\)", source, re.S).group(1)
    columns = []
    for name, kind, nullable in re.findall(r"val (\w+): (String|Long|Int)(\?)?", fields):
        sql_type = "TEXT" if kind == "String" else "INTEGER"
        columns.append(f'"{name}" {sql_type}' + ("" if nullable else " NOT NULL") + (" PRIMARY KEY" if name == "id" else ""))
    connection.execute(f"CREATE TABLE {table} ({', '.join(columns)}{extra})")


with tempfile.TemporaryDirectory() as directory:
    path = Path(directory) / "verification.db"
    db = sqlite3.connect(path)
    db.execute("PRAGMA foreign_keys = ON")
    create_entity(db, "ProjectEntity.kt", "ProjectEntity", "projects")
    create_entity(db, "WorkEntryEntity.kt", "WorkEntryEntity", "work_entries",
                  ", FOREIGN KEY(projectId) REFERENCES projects(id) ON DELETE RESTRICT")
    db.execute("INSERT INTO projects VALUES ('p1', 'Research', NULL, 'ACTIVE', 1, 1)")

    def insert(entry_id, date, project, raw, **details):
        values = dict(id=entry_id, workDate=date, projectId=project, rawNote=raw, createdAt=1, updatedAt=1, **details)
        keys = ",".join(values)
        db.execute(f"INSERT INTO work_entries ({keys}) VALUES ({','.join('?' for _ in values)})", list(values.values()))

    insert("old", "2026-11-24", "p1", "100%_ready", title="design", workCompleted="migration", outcome="confirmed",
           blockers="access", nextSteps="review")
    insert("new", "2026-11-26", None, "100XXready")
    dao = (LOCAL / "dao/WorkEntryDao.kt").read_text()
    query = re.search(r'@Query\("""(.*?)"""\)', dao, re.S).group(1)

    def ids(**overrides):
        bindings = dict(pattern="%%", projectId=None, unassignedOnly=0, fromDate=None, toDate=None)
        bindings.update(overrides)
        return [row[0] for row in db.execute(query, bindings)]

    assert ids() == ["new", "old"]
    assert ids(projectId="p1") == ["old"]
    assert ids(unassignedOnly=1) == ["new"]
    assert ids(fromDate="2026-11-25", toDate="2026-11-26") == ["new"]
    assert ids(fromDate="2026-11-24", toDate="2026-11-24") == ["old"]
    assert ids(pattern=r"%100\%\_ready%") == ["old"]
    for term in ("design", "migration", "confirmed", "access", "review", "100%"):
        escaped = term.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
        assert ids(pattern=f"%{escaped}%") == ["old"]
    db.execute("UPDATE projects SET status = 'ARCHIVED' WHERE id = 'p1'")
    assert ids(projectId="p1") == ["old"]
    try:
        db.execute("DELETE FROM projects WHERE id = 'p1'")
        raise AssertionError("History was not protected")
    except sqlite3.IntegrityError:
        pass
    db.commit()
    db.close()
    db = sqlite3.connect(path)
    assert ids() == ["new", "old"]
    db.close()
    print("PASS: SQLite DAO query, literal search, all search fields, date/project filters, order, archival, foreign key, file reopen")
