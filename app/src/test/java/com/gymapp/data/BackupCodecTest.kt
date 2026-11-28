package com.gymapp.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

private const val SCHEMA_VERSION = 6
private const val EXPORTED_AT = 1_795_900_000_000L

class BackupCodecTest {

    @Test
    fun emptyTablesRoundTrip() {
        val decoded = roundTrip(emptyMap())

        assertEquals(SCHEMA_VERSION, decoded.schemaVersion)
        assertEquals(EXPORTED_AT, decoded.exportedAtMillis)
        assertTrue(decoded.tables.isEmpty())
    }

    @Test
    fun specialCharactersAndUnicodeRoundTrip() {
        val text = "Comillas \"dobles\", barra \\ invertida, salto\nnueva línea, retorno\r, " +
            "tabulador\t, control \u0001, acentos ñáéíóú, emoji 🏋️"
        val tables = tablesOf("tabla \"rara\" / ñ" to listOf(rowOf("id" to 1L, "texto" to text, "nulo" to null)))

        val json = BackupCodec.encode(SCHEMA_VERSION, EXPORTED_AT, tables)

        assertTrue(json.contains("\\\""))
        assertTrue(json.contains("\\\\"))
        assertTrue(json.contains("\\n"))
        assertTrue(json.contains("\\r"))
        assertTrue(json.contains("\\t"))
        assertTrue(json.contains("\\u0001"))
        assertTrue(json.contains("acentos ñáéíóú"))
        assertTrue(json.contains("🏋️"))

        val row = BackupCodec.decode(json).tables.getValue("tabla \"rara\" / ñ").single()
        assertEquals(text, row["texto"])
        assertNull(row["nulo"])
        assertTrue(row.containsKey("nulo"))
    }

    @Test
    fun scalarTypesRoundTrip() {
        val row = rowOf(
            "intValue" to 60,
            "longValue" to 42L,
            "doubleValue" to 60.5,
            "trueValue" to true,
            "falseValue" to false,
            "nullValue" to null
        )

        val decoded = roundTrip(tablesOf("t" to listOf(row))).tables.getValue("t").single()

        assertEquals(60L, decoded["intValue"])
        assertEquals(42L, decoded["longValue"])
        assertEquals(60.5, decoded["doubleValue"])
        assertEquals(true, decoded["trueValue"])
        assertEquals(false, decoded["falseValue"])
        assertNull(decoded["nullValue"])
        assertTrue(decoded.containsKey("nullValue"))
    }

    @Test
    fun integersEncodeWithoutDecimalAndDecodeAsLong() {
        val tables = tablesOf("t" to listOf(rowOf("intValue" to 60, "longValue" to 42L, "doubleValue" to 60.5)))

        val json = BackupCodec.encode(SCHEMA_VERSION, EXPORTED_AT, tables)

        assertTrue(json.contains("\"intValue\": 60,"))
        assertTrue(json.contains("\"longValue\": 42,"))
        assertTrue(json.contains("\"doubleValue\": 60.5"))

        val decoded = BackupCodec.decode(json).tables.getValue("t").single()
        assertTrue(decoded["intValue"] is Long)
        assertTrue(decoded["longValue"] is Long)
        assertTrue(decoded["doubleValue"] is Double)
        assertEquals(60L, decoded["intValue"])
        assertEquals(42L, decoded["longValue"])
        assertEquals(60.5, decoded["doubleValue"])
    }

    @Test
    fun longAndDoubleBoundaryValuesRoundTrip() {
        val row = rowOf(
            "minLong" to Long.MIN_VALUE,
            "maxLong" to Long.MAX_VALUE,
            "negativeDouble" to -1234.5678,
            "maxDouble" to Double.MAX_VALUE,
            "minDouble" to Double.MIN_VALUE,
            "negativeZero" to -0.0
        )

        val decoded = roundTrip(tablesOf("t" to listOf(row))).tables.getValue("t").single()

        assertEquals(Long.MIN_VALUE, decoded["minLong"])
        assertEquals(Long.MAX_VALUE, decoded["maxLong"])
        assertEquals(-1234.5678, decoded["negativeDouble"])
        assertEquals(Double.MAX_VALUE, decoded["maxDouble"])
        assertEquals(Double.MIN_VALUE, decoded["minDouble"])
        assertEquals(-0.0, decoded["negativeZero"])
    }

    @Test
    fun tableOrderIsPreserved() {
        val tables = tablesOf(
            "exercises" to emptyList(),
            "workouts" to listOf(rowOf("id" to 1L)),
            "settings" to emptyList()
        )

        val decoded = roundTrip(tables)

        assertEquals(listOf("exercises", "workouts", "settings"), decoded.tables.keys.toList())
    }

    @Test
    fun emptyArrayTablesRoundTrip() {
        val decoded = roundTrip(tablesOf("empty" to emptyList(), "filled" to listOf(rowOf("id" to 1L))))

        assertEquals(emptyList<Map<String, Any?>>(), decoded.tables.getValue("empty"))
        assertEquals(1, decoded.tables.getValue("filled").size)
    }

    @Test
    fun realisticBackupRoundTrips() {
        val tables = tablesOf(
            "exercises" to listOf(
                rowOf(
                    "id" to 1,
                    "nameEn" to "Bench Press",
                    "weightKg" to 60.5,
                    "isCustom" to false,
                    "gifAsset" to null
                ),
                rowOf(
                    "id" to 2,
                    "nameEn" to "Sentadilla",
                    "weightKg" to 100.0,
                    "isCustom" to true,
                    "gifAsset" to "squat.gif"
                )
            ),
            "settings" to listOf(rowOf("key" to "restSeconds", "value" to "90"))
        )

        val decoded = roundTrip(tables)

        assertEquals(SCHEMA_VERSION, decoded.schemaVersion)
        assertEquals(EXPORTED_AT, decoded.exportedAtMillis)
        assertEquals(listOf("exercises", "settings"), decoded.tables.keys.toList())
        val first = decoded.tables.getValue("exercises").first()
        assertEquals(1L, first["id"])
        assertEquals("Bench Press", first["nameEn"])
        assertEquals(60.5, first["weightKg"])
        assertEquals(false, first["isCustom"])
        assertNull(first["gifAsset"])
        assertEquals("squat.gif", decoded.tables.getValue("exercises")[1]["gifAsset"])
    }

    @Test
    fun decodeToleratesWhitespaceBetweenTokens() {
        val json = """
            {
              "schemaVersion" : 6 ,
              "exportedAtMillis" : 1795900000000 ,
              "tables" : {
                "exercises" : [
                  { "id" : 1 , "nameEn" : "Bench Press" , "weightKg" : 60.5 ,
                    "isCustom" : false , "gifAsset" : null }
                ]
              }
            }
        """.trimIndent()

        val decoded = BackupCodec.decode(json)

        assertEquals(SCHEMA_VERSION, decoded.schemaVersion)
        assertEquals(EXPORTED_AT, decoded.exportedAtMillis)
        val row = decoded.tables.getValue("exercises").single()
        assertEquals(1L, row["id"])
        assertEquals("Bench Press", row["nameEn"])
        assertEquals(60.5, row["weightKg"])
        assertEquals(false, row["isCustom"])
        assertNull(row["gifAsset"])
    }

    @Test
    fun malformedJsonThrowsIllegalArgumentException() {
        val malformed = listOf(
            "",
            "no es json",
            "{\"schemaVersion\": 6,",
            "{\"schemaVersion\": 6, \"exportedAtMillis\": 1, \"tables\": {",
            "{\"schemaVersion\": 6, \"exportedAtMillis\": 1, \"tables\": {}} sobra",
            "{\"schemaVersion\": 6, \"exportedAtMillis\": 1, \"tables\": []}",
            "[]",
            "{\"schemaVersion\": \"6\", \"exportedAtMillis\": 1, \"tables\": {}}",
            "{\"schemaVersion\": 6, \"exportedAtMillis\": 1, \"tables\": {\"t\": 5}}",
            "{\"schemaVersion\": 6, \"exportedAtMillis\": 1, \"tables\": {\"t\": [5]}}",
            "{\"exportedAtMillis\": 1, \"tables\": {}}"
        )

        malformed.forEach { json ->
            val error = decodeError(json)
            assertTrue("El mensaje debe explicar el error: $json", !error.message.isNullOrBlank())
        }
    }

    @Test
    fun missingTablesThrowsIllegalArgumentException() {
        val error = decodeError("{\"schemaVersion\": 6, \"exportedAtMillis\": 1795900000000}")

        assertTrue(error.message?.contains("tables") == true)
    }

    @Test
    fun unsupportedCellTypeThrowsOnEncode() {
        val tables = tablesOf("t" to listOf(rowOf("bad" to listOf(1, 2))))

        try {
            BackupCodec.encode(SCHEMA_VERSION, EXPORTED_AT, tables)
            fail("Se esperaba IllegalArgumentException")
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message?.contains("tabla 't'") == true)
        }
    }

    private fun decodeError(json: String): IllegalArgumentException {
        try {
            BackupCodec.decode(json)
        } catch (expected: IllegalArgumentException) {
            return expected
        }
        throw AssertionError("Se esperaba IllegalArgumentException para: $json")
    }

    private fun roundTrip(tables: Map<String, List<Map<String, Any?>>>): BackupData =
        BackupCodec.decode(BackupCodec.encode(SCHEMA_VERSION, EXPORTED_AT, tables))

    private fun rowOf(vararg pairs: Pair<String, Any?>): LinkedHashMap<String, Any?> =
        linkedMapOf(*pairs)

    private fun tablesOf(
        vararg pairs: Pair<String, List<Map<String, Any?>>>
    ): LinkedHashMap<String, List<Map<String, Any?>>> = linkedMapOf(*pairs)
}
