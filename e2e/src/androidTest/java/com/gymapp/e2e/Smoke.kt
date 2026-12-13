package com.gymapp.e2e

/**
 * Marca el subconjunto minimo de la suite (hoy: SmokeTest + Issue35CardTest) para correr 1-2
 * casos por comando sin esperar los 12:
 *
 * ```
 * adb shell am instrument -w -e annotation com.gymapp.e2e.Smoke \
 *   com.gymapp.e2e.test/androidx.test.runner.AndroidJUnitRunner
 * ```
 *
 * No cambia el gate: sin filtro corre los 12 tests. Se llama Smoke y no SmokeTest porque esa
 * clase ya existe en el mismo paquete.
 */
@Retention(AnnotationRetention.RUNTIME)
@Target(AnnotationTarget.FUNCTION)
annotation class Smoke
