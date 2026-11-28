#!/usr/bin/env python3
"""Inspección rápida de la DB de GymApp: versión, columnas nuevas y conteos.

Uso: python tools/e2e/check_db.py <ruta/gymapp.db>
"""
import sqlite3
import sys


def main(path: str) -> int:
    conn = sqlite3.connect(path)
    cur = conn.cursor()
    version = cur.execute("PRAGMA user_version").fetchone()[0]
    print("user_version =", version)
    print("slot en exercises:", "slot" in [r[1] for r in cur.execute("PRAGMA table_info(exercises)")])
    print("ejercicios con slot:", cur.execute("SELECT COUNT(*) FROM exercises WHERE slot != ''").fetchone()[0])
    print("prefs cols:", [r[1] for r in cur.execute("PRAGMA table_info(user_preferences)")])
    for table in ("workouts", "workout_sets", "routines", "exercise_prescriptions"):
        count = cur.execute(f"SELECT COUNT(*) FROM {table}").fetchone()[0]
        print(f"{table} = {count}")
    print("prescripciones:", cur.execute("SELECT * FROM exercise_prescriptions").fetchall())
    print("prefs:", cur.execute(
        "SELECT progressionSuggestionsEnabled, autoWarmupPercent, barWeightKg, incrementBarKg, "
        "incrementDumbbellKg, incrementMachineKg FROM user_preferences WHERE id = 1"
    ).fetchone())
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1]))
