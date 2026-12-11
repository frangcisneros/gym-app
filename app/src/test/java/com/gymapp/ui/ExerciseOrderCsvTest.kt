package com.gymapp.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** El alta de ejercicio en sesion activa debe sumar el ejercicio al orden persistido. */
class ExerciseOrderCsvTest {
    @Test
    fun sinOrdenManualNoSeInventaUno() {
        assertNull(appendExerciseToOrderCsv(null, 7L))
        assertNull(appendExerciseToOrderCsv("", 7L))
    }

    @Test
    fun agregaElEjercicioAlFinalDelOrden() {
        assertEquals("1,2,3", appendExerciseToOrderCsv("1,2", 3L))
    }

    @Test
    fun noDuplicaSiYaEstaEnElOrden() {
        assertEquals("1,2,3", appendExerciseToOrderCsv("1,2,3", 2L))
    }
}