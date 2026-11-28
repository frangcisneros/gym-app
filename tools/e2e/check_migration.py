#!/usr/bin/env python3
"""Verificación de la migración Room 4->5 sobre una base real (gymapp.db).

Uso: python tools/e2e/check_migration.py <ruta/gymapp.db>
Comprueba versión de esquema, columnas nuevas, preferencias por defecto y datos preservados.
"""
import sqlite3
import sys


def main(path: str) -> int:
    conn = sqlite3.connect(path)
    cur = conn.cursor()

    version = cur.execute("PRAGMA user_version").fetchone()[0]
    print(f"user_version = {version}")
    assert version == 5, f"se esperaba 5, vino {version}"

    routine_cols = {r[1] for r in cur.execute("PRAGMA table_info(routine_exercises)")}
    prefs_cols = {r[1] for r in cur.execute("PRAGMA table_info(user_preferences)")}
    print("routine_exercises.warmupSets:", "warmupSets" in routine_cols)
    print("user_preferences.autoAdvanceOnComplete:", "autoAdvanceOnComplete" in prefs_cols)
    print("user_preferences.rememberWarmupSets:", "rememberWarmupSets" in prefs_cols)
    assert {"warmupSets"} <= routine_cols
    assert {"autoAdvanceOnComplete", "rememberWarmupSets"} <= prefs_cols

    prefs = cur.execute(
        "SELECT language, onboardingCompleted, autoAdvanceOnComplete, rememberWarmupSets "
        "FROM user_preferences WHERE id = 1"
    ).fetchone()
    print("prefs (language, onboarding, autoAdvance, remember):", prefs)
    assert prefs is not None
    assert prefs[1] == 1, "onboardingCompleted se perdió"
    assert prefs[2] == 1 and prefs[3] == 1, "los toggles nuevos deben arrancar encendidos"

    workouts = cur.execute(
        "SELECT id, title, finishedAt, logicalEpochDay FROM workouts ORDER BY id"
    ).fetchall()
    print(f"workouts ({len(workouts)}):", workouts)
    assert workouts, "no quedaron sesiones de la versión 4"

    sets = cur.execute(
        "SELECT exerciseId, setNumber, weightKg, reps, isWarmup, setType, isCompleted "
        "FROM workout_sets ORDER BY id"
    ).fetchall()
    print(f"workout_sets ({len(sets)}):")
    for row in sets:
        print("  ", row)
    assert any(r[4] == 1 for r in sets), "no se preservó la serie de calentamiento"
    assert any(r[6] == 1 and r[2] > 0 for r in sets), "no se preservaron series completadas con peso"

    volume = sum(r[2] * r[3] for r in sets if r[6] == 1 and r[4] == 0)
    print("volumen efectivo =", volume, "kg")
    assert abs(volume - 600.0) < 0.01, f"volumen esperado 600, vino {volume}"

    routine_warmups = cur.execute(
        "SELECT exerciseId, defaultSets, warmupSets FROM routine_exercises ORDER BY sortOrder"
    ).fetchall()
    print("routine_exercises (exerciseId, sets, warmupSets):", routine_warmups)
    assert all(r[2] == 0 for r in routine_warmups), "las rutinas viejas deben quedar con warmupSets = 0"

    print("OK: migración 4->5 verificada")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1]))
