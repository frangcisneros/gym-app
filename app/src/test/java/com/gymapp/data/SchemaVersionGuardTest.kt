package com.gymapp.data

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Guarda la versión de esquema. Al agregar una migración hay que subir
 * [GYM_DB_VERSION] y este test.
 */
class SchemaVersionGuardTest {

    @Test
    fun dbVersionIsExpected() {
        assertEquals(12, GYM_DB_VERSION)
    }

    @Test
    fun schemaVersionMatchesDbVersion() {
        assertEquals(GYM_DB_VERSION, GymDatabase.SCHEMA_VERSION)
    }
}
