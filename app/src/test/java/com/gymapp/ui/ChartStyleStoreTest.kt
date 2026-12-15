package com.gymapp.ui

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ChartStyleStoreTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        prefs().edit().clear().commit()
    }

    @After
    fun tearDown() {
        prefs().edit().clear().commit()
    }

    private fun prefs() =
        context.getSharedPreferences(ChartStyleStore.PREFS_NAME, Context.MODE_PRIVATE)

    @Test
    fun sinPreferenciaGuardadaArrancaEnMinimalYGuardaLaElegida() {
        assertEquals(ChartStyle.MINIMAL, ChartStyleStore.load(context))

        ChartStyleStore.save(context, ChartStyle.COMPACT)
        assertEquals(ChartStyle.COMPACT, ChartStyleStore.load(context))

        ChartStyleStore.save(context, ChartStyle.TECHNICAL)
        assertEquals(ChartStyle.TECHNICAL, ChartStyleStore.load(context))
    }

    @Test
    fun claveDesconocidaEnPreferenciasCaeEnMinimal() {
        prefs().edit().putString("selected_style", "invalido").commit()

        assertEquals(ChartStyle.MINIMAL, ChartStyleStore.load(context))
    }
}
