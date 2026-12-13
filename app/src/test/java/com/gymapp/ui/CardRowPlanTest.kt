package com.gymapp.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CardRowPlanTest {

    private val sixRows = listOf(
        RowDemand("title", 1.2f, true, 0),
        RowDemand("values", 2.6f, true, 0),
        RowDemand("extras", 1.1f, true, 0),
        RowDemand("rir", 1.1f, true, 0),
        RowDemand("variants", 1f, true, 3),
        RowDemand("nav", 1f, true, 4)
    )

    private fun totalDp(plan: RowPlan): Float =
        plan.slots.fold(0f) { acc, slot -> acc + slot.heightDp } + plan.gapDp * (plan.slots.size - 1).coerceAtLeast(0)

    private fun touchableKeys(demands: List<RowDemand>): Set<String> =
        demands.filter { it.touchable }.map { it.key }.toSet()

    private fun assertTouchableFloor(plan: RowPlan, demands: List<RowDemand>) {
        val touchable = touchableKeys(demands)
        for (slot in plan.slots) {
            if (slot.key in touchable) {
                assertTrue(
                    "La fila tactil '" + slot.key + "' quedo en " + slot.heightDp + "dp, debajo del minimo de " + MIN_TOUCH_ROW_DP + "dp",
                    slot.heightDp >= MIN_TOUCH_ROW_DP
                )
            }
        }
    }

    @Test
    fun seisFilasReparten520ExactoYLaDeMayorPesoEsLaMasAlta() {
        val plan = planCardRows(sixRows, availableDp = 520f, baseGapDp = 10f)

        assertEquals("Ninguna fila debe descartarse cuando todo entra", 6, plan.slots.size)
        assertTouchableFloor(plan, sixRows)
        assertEquals("La suma de altos mas gaps debe ser el alto disponible", 520f, totalDp(plan), 0.5f)

        val tallest = plan.slots.maxByOrNull { it.heightDp }!!
        assertEquals("La fila de mayor peso (values) debe ser la mas alta", "values", tallest.key)
    }

    @Test
    fun alAgregarUnaSeptimaFilaElRepartoCambiaYLaSumaSigueSiendo520() {
        val sevenRows = sixRows + RowDemand("suggestion", 0.85f, true, 2)
        val planSix = planCardRows(sixRows, availableDp = 520f, baseGapDp = 10f)
        val planSeven = planCardRows(sevenRows, availableDp = 520f, baseGapDp = 10f)

        assertEquals("La septima fila debe entrar", 7, planSeven.slots.size)
        assertTouchableFloor(planSeven, sevenRows)
        assertEquals("La suma debe seguir siendo el alto disponible", 520f, totalDp(planSeven), 0.5f)

        val before = planSix.slots.associate { it.key to it.heightDp }
        val changed = planSeven.slots.any { slot ->
            val prev = before[slot.key] ?: return@any true
            kotlin.math.abs(slot.heightDp - prev) > 0.01f
        }
        assertTrue("El reparto debe ser dinamico: alguna altura tiene que cambiar respecto de seis filas", changed)
    }

    @Test
    fun con330DpCompactaDescartandoTextoYNoRompeElMinimoTactil() {
        val eightRows = sixRows + listOf(
            RowDemand("suggestion", 0.85f, true, 2),
            RowDemand("comparison", 0.75f, false, 2),
            RowDemand("total", 0.35f, false, 1)
        )
        val plan = planCardRows(eightRows, availableDp = 330f, baseGapDp = 10f)

        assertTrue(
            "El plan debe descartar primero las filas de prioridad 1 (total)",
            plan.slots.none { it.key == "total" }
        )
        assertTouchableFloor(plan, eightRows)
        assertTrue(
            "En compactacion el gap debe bajar a 6dp o menos, quedo en " + plan.gapDp + "dp",
            plan.gapDp <= 6f
        )
    }

    @Test
    fun con200DpNingunaFilaTactilBajaDelPisoYElPlanNoQuedaVacio() {
        val demands = sixRows + listOf(
            RowDemand("suggestion", 0.85f, true, 2),
            RowDemand("comparison", 0.75f, false, 2),
            RowDemand("total", 0.35f, false, 1)
        )
        val plan = planCardRows(demands, availableDp = 200f, baseGapDp = 10f)

        assertTrue("El plan no debe quedar sin slots", plan.slots.isNotEmpty())
        assertTouchableFloor(plan, demands)
    }

    @Test
    fun sinFilasDeclaradasDevuelvePlanVacioConElGapBase() {
        val plan = planCardRows(emptyList(), availableDp = 520f, baseGapDp = 10f)

        assertTrue("Sin demands no debe haber slots", plan.slots.isEmpty())
        assertEquals("Sin demands el gap debe ser el base", 10f, plan.gapDp, 0f)
    }

    @Test
    fun filaDeTextoQueNoEstiraQuedaEnSuMinimoYSoloLasQueEstiranRecibenSobrante() {
        val demands = listOf(
            RowDemand("title", 1.2f, true, 0),
            RowDemand("values", 2.6f, true, 0),
            RowDemand("caption", 1f, false, 2, stretch = false)
        )
        val plan = planCardRows(demands, availableDp = 520f, baseGapDp = 10f)

        val caption = plan.slots.single { it.key == "caption" }
        assertEquals(
            "La fila de texto sin estiramiento debe quedar exactamente en su minimo",
            MIN_TEXT_ROW_DP, caption.heightDp, 0.01f
        )
        val title = plan.slots.single { it.key == "title" }
        val values = plan.slots.single { it.key == "values" }
        assertTrue("La fila title que estira debe recibir sobrante", title.heightDp > MIN_TOUCH_ROW_DP)
        assertTrue("La fila values que estira debe recibir sobrante", values.heightDp > MIN_TOUCH_ROW_DP)
        assertTrue("values, de mayor peso, debe quedar mas alta que title", values.heightDp > title.heightDp)
        assertEquals("La suma sigue siendo el alto disponible", 520f, totalDp(plan), 0.5f)
    }

    @Test
    fun allocateHeightsDpSumaExactaYRespetaCadaMinimo() {
        val heights = allocateHeightsDp(
            weights = listOf(1f, 3f),
            mins = listOf(48f, 48f),
            spaceDp = 100.5f
        )

        assertEquals("Debe devolver un alto por fila", 2, heights.size)
        assertEquals("La suma debe ser exactamente el espacio pedido", 100.5f, heights.sum(), 0f)
        assertTrue("La primera fila no debe bajar de su minimo", heights[0] >= 48f)
        assertTrue("La segunda fila no debe bajar de su minimo", heights[1] >= 48f)
        assertTrue("La segunda fila, de mayor peso, debe recibir mas alto", heights[1] > heights[0])
    }
}
