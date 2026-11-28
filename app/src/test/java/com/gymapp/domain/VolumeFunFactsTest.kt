package com.gymapp.domain

import com.gymapp.data.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VolumeFunFactsTest {

    @Test
    fun describe_picksLargestEquivalent() {
        assertEquals("Levantaste el equivalente a 1 elefante", VolumeFunFacts.describe(4_000.0, AppLanguage.ES))
        assertEquals("Levantaste el equivalente a 2 elefantes", VolumeFunFacts.describe(8_000.0, AppLanguage.ES))
        assertEquals("Levantaste el equivalente a 1.2 elefantes", VolumeFunFacts.describe(4_800.0, AppLanguage.ES))
        assertEquals("You lifted the equivalent of 1 car", VolumeFunFacts.describe(1_400.0, AppLanguage.EN))
        assertEquals("You lifted the equivalent of 2.5 cars", VolumeFunFacts.describe(3_500.0, AppLanguage.EN))
    }

    @Test
    fun describe_belowLargestFallsBackToSmallerObjects() {
        assertEquals("Levantaste el equivalente a 2 personas", VolumeFunFacts.describe(150.0, AppLanguage.ES))
        assertEquals("Levantaste el equivalente a 1.2 bolsas de cemento", VolumeFunFacts.describe(30.0, AppLanguage.ES))
        assertEquals("Levantaste el equivalente a 3 kilos", VolumeFunFacts.describe(3.0, AppLanguage.ES))
    }

    @Test
    fun describe_invalidVolumeReturnsNull() {
        assertNull(VolumeFunFacts.describe(0.0, AppLanguage.ES))
        assertNull(VolumeFunFacts.describe(-10.0, AppLanguage.ES))
        assertNull(VolumeFunFacts.describe(Double.NaN, AppLanguage.EN))
    }

    @Test
    fun describe_roundsLargeCountsToIntegers() {
        assertEquals("Levantaste el equivalente a 10 elefantes", VolumeFunFacts.describe(40_000.0, AppLanguage.ES))
    }
}
