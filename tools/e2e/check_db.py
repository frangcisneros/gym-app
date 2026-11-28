#!/usr/bin/env python3
"""Inspección rápida de la DB de GymApp: versión, columnas nuevas y conteos.

Uso: python tools/e2e/check_db.py <ruta/gymapp.db>
"""
import sqlite3
import sys

TABLES = (
    "workouts",
    "workout_sets",
    "routines",
    "exercise_prescriptions",
    "exercise_substitutions",
)


def main(path: str) -> int:
    conn = sqlite3.connect(path)
    cur = conn.cursor()
    print("user_version =", cur.execute("PRAGMA user_version").fetchone()[0])

    exercise_cols = [r[1] for r in cur.execute("PRAGMA table_info(exercises)")]
    print("slot en exercises:", "slot" in exercise_cols)
    print("metadata fina en exercises:", {"plane", "length", "unilateral", "resistanceProfile"} <= set(exercise_cols))
    print("ejercicios con metadata:", cur.execute(
        "SELECT COUNT(*) FROM exercises WHERE plane != '' AND length != ''"
    ).fetchone()[0])

    prefs_cols = [r[1] for r in cur.execute("PRAGMA table_info(user_preferences)")]
    print("prefs v7:", {"celebrationsEnabled", "deloadPending", "missedPromptDismissedEpochDay"} <= set(prefs_cols))

    for table in TABLES:
        exists = cur.execute(
            "SELECT COUNT(*) FROM sqlite_master WHERE type='table' AND name=?", (table,)
        ).fetchone()[0]
        count = cur.execute(f"SELECT COUNT(*) FROM {table}").fetchone()[0] if exists else "n/a"
        print(f"{table} = {count}")

    print("prescripciones:", cur.execute(
        "SELECT exerciseId, weightKg, repsMin, stagnantSessions FROM exercise_prescriptions"
    ).fetchall())
    print("prefs:", cur.execute(
        "SELECT celebrationsEnabled, deloadPending, missedPromptDismissedEpochDay "
        "FROM user_preferences WHERE id = 1"
    ).fetchone())
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1]))
