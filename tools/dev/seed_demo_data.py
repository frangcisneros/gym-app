"""Carga datos de demostración en la base local de GymApp.

Uso:
  1. Cerrar la app y copiar la base desde el dispositivo:
       adb shell am force-stop com.gymapp
       adb exec-out run-as com.gymapp cat databases/gymapp.db > gymapp.db
  2. Ejecutar:  python tools/dev/seed_demo_data.py gymapp.db [routineIdParaForzarHoy]
  3. Devolver la base al dispositivo:
       adb push gymapp.db /data/local/tmp/gymapp.db
       adb shell run-as com.gymapp cp /data/local/tmp/gymapp.db databases/gymapp.db
       adb shell run-as com.gymapp rm -f databases/gymapp.db-wal databases/gymapp.db-shm

Genera 6 semanas de Push/Pull/Leg + una rutina de pecho/tríceps con orden distinto,
una sustitución y un ejercicio ausente en la última sesión. Borra las sesiones previas.
"""
import datetime
import sqlite3
import sys

db_path = sys.argv[1] if len(sys.argv) > 1 else "gymapp.db"
force_routine = int(sys.argv[2]) if len(sys.argv) > 2 else None
today = datetime.date.today()
epoch0 = datetime.date(1970, 1, 1)

con = sqlite3.connect(db_path)
cur = con.cursor()

cur.execute("DELETE FROM workout_sets")
cur.execute("DELETE FROM workouts")
cur.execute("DELETE FROM sqlite_sequence WHERE name IN ('workouts','workout_sets')")


def insert_session(routine_id, title, day_offset, plan, group_id=1, notes=""):
    day = today - datetime.timedelta(days=day_offset)
    start = datetime.datetime.combine(day, datetime.time(18, 10))
    start_ms = int(start.timestamp() * 1000)
    cur.execute(
        "INSERT INTO workouts (routineId,title,startedAt,finishedAt,notes,routineGroupId,logicalEpochDay)"
        " VALUES (?,?,?,?,?,?,?)",
        (routine_id, title, start_ms, start_ms + 55 * 60 * 1000, notes, group_id,
         (day - epoch0).days),
    )
    workout_id = cur.lastrowid
    at = start_ms + 60 * 1000
    for item in plan:
        for index in range(item.get("sets", 3)):
            failure = 1 if item.get("failure") and index == item.get("sets", 3) - 1 else 0
            cur.execute(
                """INSERT INTO workout_sets
                (workoutId,exerciseId,setNumber,weightKg,reps,isWarmup,isCompleted,setType,
                 reachedFailure,rir,manualRmKg,replacedFromExerciseId,completedAt)
                VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?)""",
                (workout_id, item["exerciseId"], index + 1, item["weight"], item["reps"],
                 0, 1, "WORKING", failure, 0 if failure else item.get("rir", 2), None,
                 item.get("replacedFrom"), at),
            )
            at += 3 * 60 * 1000


push = [(1, 72.5, 8), (21, 37.5, 9), (2, 52.5, 10), (23, 10.0, 12), (28, 27.5, 12)]
for week, day in enumerate([38, 31, 24, 17, 10, 3]):
    insert_session(1, "Push Day", day, [
        {"exerciseId": ex, "weight": base + (1.0 if ex in (23, 28) else 2.5) * week,
         "reps": reps if ex not in (1, 21) else max(6, reps - week // 2),
         "failure": ex in (1, 21)}
        for ex, base, reps in push
    ])

pull = [(7, 60.0, 8), (8, 55.0, 10), (10, 50.0, 10), (24, 20.0, 15), (25, 12.0, 12)]
for week, day in enumerate([37, 30, 23, 16, 9, 2]):
    insert_session(2, "Pull Day", day, [
        {"exerciseId": ex, "weight": base + (1.0 if ex in (24, 25) else 2.0) * week,
         "reps": reps, "failure": ex == 7}
        for ex, base, reps in pull
    ])

legs = [(12, 80.0, 6), (13, 70.0, 8), (14, 140.0, 10), (19, 100.0, 10), (18, 50.0, 15)]
for week, day in enumerate([36, 29, 22, 15, 8]):
    insert_session(3, "Leg Day", day, [
        {"exerciseId": ex, "weight": base + (2.0 if ex == 18 else 5.0) * week,
         "reps": reps, "failure": ex == 12}
        for ex, base, reps in legs
    ])

# Rutina 4: normal, orden distinto, sustitución y última sesión sin tríceps.
insert_session(4, "Pecho + Triceps", 40, [
    {"exerciseId": 1, "weight": 75.0, "reps": 8},
    {"exerciseId": 2, "weight": 52.5, "reps": 10},
    {"exerciseId": 28, "weight": 25.0, "reps": 12},
])
insert_session(4, "Pecho + Triceps", 33, [
    {"exerciseId": 1, "weight": 77.5, "reps": 8},
    {"exerciseId": 2, "weight": 55.0, "reps": 10},
    {"exerciseId": 28, "weight": 27.5, "reps": 12},
])
insert_session(4, "Pecho + Triceps", 26, [
    {"exerciseId": 28, "weight": 27.5, "reps": 12},
    {"exerciseId": 1, "weight": 80.0, "reps": 7},
])
insert_session(4, "Pecho + Triceps", 19, [
    {"exerciseId": 2, "weight": 57.5, "reps": 9, "replacedFrom": 1},
    {"exerciseId": 28, "weight": 30.0, "reps": 12},
])
insert_session(4, "Pecho + Triceps", 12, [
    {"exerciseId": 1, "weight": 82.5, "reps": 7, "failure": True},
    {"exerciseId": 28, "weight": 30.0, "reps": 12},
])
insert_session(4, "Pecho + Triceps", 5, [
    {"exerciseId": 1, "weight": 85.0, "reps": 6, "failure": True},
])

insert_session(None, "Entreno Libre", 20, [
    {"exerciseId": 5, "weight": 20.0, "reps": 10},
    {"exerciseId": 30, "weight": 0.0, "reps": 60, "sets": 2},
], group_id=None)

if force_routine is not None:
    cur.execute("DELETE FROM day_overrides")
    cur.execute(
        "INSERT INTO day_overrides (epochDay, overrideType, routineId) VALUES (?,?,?)",
        ((today - epoch0).days, "FORCED_ROUTINE", force_routine),
    )

con.commit()
cur.execute("PRAGMA wal_checkpoint(TRUNCATE)")
con.commit()
con.close()
print("Datos de demo cargados en", db_path)
