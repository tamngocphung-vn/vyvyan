"""Adds sample plans to a copy of the app database pulled from the emulator (dev testing only).

Usage (see CLAUDE.md "Sample data on the emulator"):
    python3 -I tools/sample_data.py <path/to/vyvyan.db> <emulator-date YYYY-MM-DD>

Adds 4 trainees (An, Bao, Chi, Dung), drills on yesterday/today/+2/+7 days, assignments, and three
weeks of history for Vivian (trained, missed and excused days; current streak 3, best 3).
Expects the seeded database (5 drills + Vivian).
"""
import sqlite3, sys, datetime, time
db = sqlite3.connect(sys.argv[1])
today = datetime.date.fromisoformat(sys.argv[2])
day = lambda offset: (today + datetime.timedelta(days=offset)).toordinal() - datetime.date(1970, 1, 1).toordinal()
c = db.cursor()
ids = {name: i for i, name in c.execute("SELECT id, name FROM drill")}
now = int(time.time() * 1000)
for name, avatar in [("An", "raichu"), ("Bao", "snorlax"), ("Chi", "sprigatito"), ("Dung", "mimikyu")]:
    c.execute("INSERT INTO trainee (name, nickname, birthYear, level, dominantHand, avatarKey, createdAt) VALUES (?, NULL, NULL, 'Beginner', 'Right', ?, ?)", (name, avatar, now))
tids = {n: i for i, n in c.execute("SELECT id, name FROM trainee")}
plan = {
    -21: ["Drive", "Clear"], -18: ["Smash"], -14: ["Net kill"], -11: ["Clear", "Drop shot"], -7: ["Drive"], -4: ["Smash", "Net kill"],
    -1: ["Clear", "Smash"], 0: ["Drive", "Drop shot", "Net kill"], 2: ["Smash"], 7: ["Clear", "Drive"],
}
for off, drills in plan.items():
    for pos, name in enumerate(drills):
        c.execute("INSERT INTO planned_drill (date, drillId, position, durationMin, reps, notes) VALUES (?, ?, ?, 10, NULL, NULL)", (day(off), ids[name], pos))
assign = {0: ["Vivian", "An", "Bao", "Chi", "Dung"], 2: ["Vivian", "An"]}
for off, names in assign.items():
    for n in names:
        c.execute("INSERT INTO assignment (traineeId, date) VALUES (?, ?)", (tids[n], day(off)))
# Vivian's past: the session snapshots copy the planned drills, as SetAttendanceUseCase does.
history = {-21: "trained", -18: "trained", -14: "missed", -11: "trained", -7: "excused", -4: "trained", -1: "trained"}
for off, outcome in history.items():
    c.execute("INSERT INTO assignment (traineeId, date, excused) VALUES (?, ?, ?)", (tids["Vivian"], day(off), outcome == "excused"))
    if outcome == "trained":
        c.execute("INSERT INTO training_record (traineeId, date, completedAt) VALUES (?, ?, ?)", (tids["Vivian"], day(off), now))
        record = c.lastrowid
        categories = dict(c.execute("SELECT name, category FROM drill").fetchall())
        for pos, name in enumerate(plan[off]):
            c.execute("INSERT INTO training_record_drill (recordId, position, drillName, category, durationMin, reps) VALUES (?, ?, ?, ?, 10, NULL)", (record, pos, name, categories[name]))
db.commit()
db.execute("PRAGMA wal_checkpoint(TRUNCATE)")
db.execute("PRAGMA journal_mode=DELETE")
db.close()
print("injected", {k: len(v) for k, v in plan.items()})
