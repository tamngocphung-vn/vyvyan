"""Adds sample plans to a copy of the app database pulled from the emulator (dev testing only).

Usage (see CLAUDE.md "Sample data on the emulator"):
    python3 -I tools/sample_data.py <path/to/vyvyan.db> <emulator-date YYYY-MM-DD>

Adds 4 trainees (An, Bao, Chi, Dung), drills on yesterday/today/+2/+7 days, assignments, and history for
Vivian: three recent weeks (trained, missed and excused days; current streak 3), two months of earlier
sessions and one a year ago, so the progress charts and the year grid have something to show.
Smash also gets the Footwork skill. Snapshots link to their drill (drillId, DB version 8 and later).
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
c.execute("UPDATE drill SET otherSkills = 'Footwork' WHERE name = 'Smash'")
minutes = {"Drive": 15, "Clear": 20, "Smash": 30, "Net kill": 10, "Drop shot": 25}
plan = {
    -400: ["Clear"],
    -21: ["Drive", "Clear"], -18: ["Smash"], -14: ["Net kill"], -11: ["Clear", "Drop shot"], -7: ["Drive"], -4: ["Smash", "Net kill"],
    -1: ["Clear", "Smash"], 0: ["Drive", "Drop shot", "Net kill"], 2: ["Smash"], 7: ["Clear", "Drive"],
}
earlier = {off: [["Clear"], ["Clear", "Drive"], ["Clear", "Smash", "Net kill"]][off // 3 % 3] for off in range(-80, -23, 3)}
plan.update(earlier)
for off, drills in plan.items():
    for pos, name in enumerate(drills):
        c.execute("INSERT INTO planned_drill (date, drillId, position, durationMin, reps, notes) VALUES (?, ?, ?, ?, NULL, NULL)", (day(off), ids[name], pos, minutes[name]))
assign = {0: ["Vivian", "An", "Bao", "Chi", "Dung"], 2: ["Vivian", "An"]}
for off, names in assign.items():
    for n in names:
        c.execute("INSERT INTO assignment (traineeId, date) VALUES (?, ?)", (tids[n], day(off)))
# Vivian's past: the session snapshots copy the planned drills, as SetAttendanceUseCase does.
history = {**{off: "trained" for off in earlier}, -400: "trained", -21: "trained", -18: "trained", -14: "missed", -11: "trained", -7: "excused", -4: "trained", -1: "trained"}
for off, outcome in history.items():
    c.execute("INSERT INTO assignment (traineeId, date, excused) VALUES (?, ?, ?)", (tids["Vivian"], day(off), outcome == "excused"))
    if outcome == "trained":
        c.execute("INSERT INTO training_record (traineeId, date, completedAt) VALUES (?, ?, ?)", (tids["Vivian"], day(off), now))
        record = c.lastrowid
        categories = dict(c.execute("SELECT name, category FROM drill").fetchall())
        for pos, name in enumerate(plan[off]):
            other = "Footwork" if name == "Smash" else ""
            c.execute("INSERT INTO training_record_drill (recordId, position, drillName, category, durationMin, reps, otherSkills, drillId) VALUES (?, ?, ?, ?, ?, NULL, ?, ?)", (record, pos, name, categories[name], minutes[name], other, ids[name]))
# Badge testing: An reaches every badge, and Chi has one session with no minutes (First Serve only).
for off, name, mins in [(off, "An", 60) for off in range(-320, -1)] + [(-3, "Chi", None)]:
    c.execute("INSERT INTO assignment (traineeId, date, excused) VALUES (?, ?, 0)", (tids[name], day(off)))
    c.execute("INSERT INTO training_record (traineeId, date, completedAt) VALUES (?, ?, ?)", (tids[name], day(off), now))
    c.execute("INSERT INTO training_record_drill (recordId, position, drillName, category, durationMin, reps, otherSkills, drillId) VALUES (?, 0, 'Clear', 'Clear', ?, NULL, '', ?)", (c.lastrowid, mins, ids["Clear"]))
# Celebration testing: Dung's next hour reaches Court Explorer, and ticking Bao two days ago earns two badges at once.
for off in range(-40, -21):
    c.execute("INSERT INTO assignment (traineeId, date, excused) VALUES (?, ?, 0)", (tids["Dung"], day(off)))
    c.execute("INSERT INTO training_record (traineeId, date, completedAt) VALUES (?, ?, ?)", (tids["Dung"], day(off), now))
    c.execute("INSERT INTO training_record_drill (recordId, position, drillName, category, durationMin, reps, otherSkills, drillId) VALUES (?, 0, 'Clear', 'Clear', 63, NULL, '', ?)", (c.lastrowid, ids["Clear"]))
c.execute("INSERT INTO planned_drill (date, drillId, position, durationMin, reps, notes) VALUES (?, ?, 0, 1200, NULL, NULL)", (day(-2), ids["Clear"]))
c.execute("INSERT INTO assignment (traineeId, date, excused) VALUES (?, ?, 0)", (tids["Bao"], day(-2)))
db.commit()
db.execute("PRAGMA wal_checkpoint(TRUNCATE)")
db.execute("PRAGMA journal_mode=DELETE")
db.close()
print("injected", {k: len(v) for k, v in plan.items()})
