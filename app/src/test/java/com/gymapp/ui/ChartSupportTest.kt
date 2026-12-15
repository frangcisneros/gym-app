package com.gymapp.ui

import com.gymapp.data.AppLanguage
import com.gymapp.data.ExerciseEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChartSupportTest {

    private fun point(label: String, weight: Double, rm: Double = weight, outlier: Boolean = false): ProgressPoint =
        ProgressPoint(
            label = label,
            maxWeightKg = weight,
            e1rmKg = rm,
            rirAdjustedRmKg = rm,
            isOutlier = outlier
        )

    private fun exercise(
        id: Long,
        nameEs: String,
        nameEn: String,
        muscleEs: String = "Pecho",
        muscleEn: String = "Chest",
        equipmentEs: String = "Barra",
        equipmentEn: String = "Barbell"
    ): ExerciseEntity = ExerciseEntity(
        id = id,
        slug = "ex-$id",
        nameEn = nameEn,
        nameEs = nameEs,
        muscleGroupEn = muscleEn,
        muscleGroupEs = muscleEs,
        equipmentEn = equipmentEn,
        equipmentEs = equipmentEs
    )

    @Test
    fun escalaDelGraficoUsaPisoDel85PorcientoYNormalizaDentroDeCeroYUno() {
        val points = listOf(
            point("1/1", 100.0),
            point("2/1", 120.0),
            point("3/1", 150.0)
        )

        val scale = chartScaleFor(points)

        assertEquals(85.0, scale.minValue, 1e-9)
        assertEquals(150.0, scale.maxValue, 1e-9)
        assertEquals(65.0, scale.range, 1e-9)
        assertEquals(0f, scale.fractionOf(50.0), 1e-6f)
        assertEquals(1f, scale.fractionOf(200.0), 1e-6f)
        assertEquals((15.0 / 65.0).toFloat(), scale.fractionOf(100.0), 1e-6f)
    }

    @Test
    fun escalaConValoresIgualesMantieneRangoNoCeroYUnPuntoQuedaAlCentro() {
        val points = listOf(point("1/1", 100.0), point("2/1", 100.0))

        assertEquals(15.0, chartScaleFor(points).range, 1e-9)

        val single = normalizeChartPoints(listOf(point("1/1", 100.0)))
        assertEquals(1, single.size)
        assertEquals(0.5f, single.single().xFraction, 1e-6f)
        assertEquals(1f, single.single().weightFraction, 1e-6f)
        assertEquals(0.0, chartScaleFor(emptyList()).minValue, 1e-9)
        assertEquals(1.0, chartScaleFor(emptyList()).maxValue, 1e-9)
    }

    @Test
    fun normalizacionReparteXUniformeYRespetaPesoY1Rm() {
        val points = listOf(
            point("1/1", 100.0, rm = 110.0),
            point("2/1", 120.0, rm = 130.0),
            point("3/1", 150.0, rm = 150.0)
        )

        val normalized = normalizeChartPoints(points)

        assertEquals(listOf(0f, 0.5f, 1f), normalized.map { it.xFraction })
        assertEquals(listOf(0, 1, 2), normalized.map { it.index })
        val scale = chartScaleFor(points)
        assertEquals(scale.fractionOf(110.0), normalized.first().rmFraction, 1e-6f)
        assertEquals(scale.fractionOf(150.0), normalized.last().rmFraction, 1e-6f)
        assertEquals(1f, normalized.last().weightFraction, 1e-6f)
        assertTrue(normalized.all { it.weightFraction in 0f..1f && it.rmFraction in 0f..1f })
    }

    @Test
    fun tendenciaEsDiferenciaDe1RmEntreUltimaYPrimeraSesion() {
        assertEquals(20.0, chartTrendDeltaKg(listOf(point("1/1", 100.0), point("2/1", 120.0))), 1e-9)
        assertEquals(-10.0, chartTrendDeltaKg(listOf(point("1/1", 100.0), point("2/1", 90.0))), 1e-9)
        assertEquals(0.0, chartTrendDeltaKg(listOf(point("1/1", 100.0))), 1e-9)
        assertEquals(0.0, chartTrendDeltaKg(emptyList()), 1e-9)
    }

    @Test
    fun promedioAjustadoAtenuaOutliersYPesaNormalLosDemas() {
        val points = listOf(
            point("1/1", 100.0, outlier = false),
            point("2/1", 100.0, outlier = false),
            point("3/1", 300.0, outlier = true)
        )

        assertEquals(305.0 / 2.35, weightedAvgAdjustedRm(points), 1e-6)
        assertEquals(0.0, weightedAvgAdjustedRm(emptyList()), 1e-9)
    }

    @Test
    fun filtroBuscaPorNombreBilingueSinAcentosYPorPalabras() {
        val exercises = listOf(
            exercise(1, "Press de Banca", "Bench Press"),
            exercise(2, "Sentadilla", "Squat", muscleEs = "Pierna", muscleEn = "Legs"),
            exercise(3, "Curl de Bíceps", "Biceps Curl", muscleEs = "Bíceps", muscleEn = "Biceps"),
            exercise(4, "Extensión de Tríceps", "Triceps Extension", muscleEs = "Tríceps", muscleEn = "Triceps"),
            exercise(5, "Remo con Barra", "Barbell Row", muscleEs = "Espalda", muscleEn = "Back")
        )

        assertEquals(listOf(1L), filterChartExercises(exercises, "banca", AppLanguage.ES).map { it.id })
        assertEquals(listOf(1L), filterChartExercises(exercises, "BENCH", AppLanguage.EN).map { it.id })
        assertEquals(listOf(3L), filterChartExercises(exercises, "biceps", AppLanguage.ES).map { it.id })
        assertEquals(listOf(4L), filterChartExercises(exercises, "triceps", AppLanguage.EN).map { it.id })
        assertEquals(listOf(1L), filterChartExercises(exercises, "press banca", AppLanguage.ES).map { it.id })
        assertEquals(listOf(1L), filterChartExercises(exercises, "pecho", AppLanguage.ES).map { it.id })
        assertTrue(filterChartExercises(exercises, "inventado", AppLanguage.ES).isEmpty())
        assertEquals(exercises, filterChartExercises(exercises, "   ", AppLanguage.ES))
    }

    @Test
    fun seleccionAlternaSinDuplicadosYRespetaOrdenDeLaLista() {
        var selected = toggleChartSelection(emptyList(), 1L)
        assertEquals(listOf(1L), selected)
        selected = toggleChartSelection(selected, 3L)
        selected = toggleChartSelection(selected, 1L)
        assertEquals(listOf(3L), selected)
        selected = toggleChartSelection(selected, 3L)
        assertTrue(selected.isEmpty())
        selected = listOf(3L, 1L)

        val exercises = listOf(
            exercise(1, "Press de Banca", "Bench Press"),
            exercise(2, "Sentadilla", "Squat"),
            exercise(3, "Curl de Bíceps", "Biceps Curl")
        )
        assertEquals(listOf(1L, 3L), selectedChartExercises(exercises, selected).map { it.id })
        assertTrue(selectedChartExercises(exercises, emptyList()).isEmpty())
    }

    @Test
    fun estiloDeGraficoTieneTresOpcionesQueCiclanYPersistenPorClave() {
        assertEquals(3, ChartStyle.entries.size)
        assertEquals(ChartStyle.TECHNICAL, ChartStyle.MINIMAL.next())
        assertEquals(ChartStyle.COMPACT, ChartStyle.TECHNICAL.next())
        assertEquals(ChartStyle.MINIMAL, ChartStyle.COMPACT.next())
        assertEquals(ChartStyle.COMPACT, ChartStyle.fromKey("compact"))
        assertEquals(ChartStyle.TECHNICAL, ChartStyle.fromKey("TECHNICAL"))
        assertEquals(ChartStyle.MINIMAL, ChartStyle.fromKey(null))
        assertEquals(ChartStyle.MINIMAL, ChartStyle.fromKey("desconocido"))
        assertEquals(3, ChartStyle.entries.map { it.label(isEs = true) }.distinct().size)
        assertEquals(3, ChartStyle.entries.map { it.label(isEs = false) }.distinct().size)
        assertEquals("Minimalista", ChartStyle.MINIMAL.label(isEs = true))
        assertEquals("Technical", ChartStyle.TECHNICAL.label(isEs = false))
    }

    @Test
    fun resumenesSeFiltranYAgrupanPorMusculoOrdenadosPorSesiones() {
        val press = exercise(1, "Press de Banca", "Bench Press", muscleEs = "Pecho", muscleEn = "Chest")
        val fly = exercise(2, "Cruces en Polea", "Cable Fly", muscleEs = "Pecho", muscleEn = "Chest")
        val squat = exercise(3, "Sentadilla", "Squat", muscleEs = "Pierna", muscleEn = "Legs")
        val summaries = listOf(
            ChartExerciseSummary(fly, sessionCount = 2, latestWeightKg = 25.0, trendDeltaKg = 5.0),
            ChartExerciseSummary(squat, sessionCount = 4, latestWeightKg = 100.0, trendDeltaKg = 10.0),
            ChartExerciseSummary(press, sessionCount = 8, latestWeightKg = 92.5, trendDeltaKg = 18.5)
        )

        val grouped = groupChartSummariesByMuscle(summaries, AppLanguage.ES)
        assertEquals(listOf("Pecho", "Pierna"), grouped.map { it.first })
        assertEquals(listOf(1L, 2L), grouped[0].second.map { it.exercise.id })

        assertEquals(listOf(1L), filterChartSummaries(summaries, "banca", AppLanguage.ES).map { it.exercise.id })
        assertEquals(3, filterChartSummaries(summaries, "  ", AppLanguage.ES).size)
    }
}
