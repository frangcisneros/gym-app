package com.gymapp.data

/**
 * Contenido de un backup completo de la app.
 *
 * Las tablas y sus filas conservan el orden del JSON (de ahí [LinkedHashMap]) para que el
 * archivo exportado sea legible y diffeable. En las celdas, los enteros se representan como
 * [Long] y los decimales como [Double].
 */
data class BackupData(
    val schemaVersion: Int,
    val exportedAtMillis: Long,
    val tables: LinkedHashMap<String, List<Map<String, Any?>>>
)

/**
 * Serializa y parsea el backup JSON versionado sin dependencias de Android ni librerías externas.
 *
 * Formato: `{ "schemaVersion": Int, "exportedAtMillis": Long, "tables": { "tabla": [ { "columna": valor } ] } }`.
 * Los valores de celda admiten [String], enteros ([Long]/[Int]), [Double], [Boolean] y `null`.
 * El parser es de descenso recursivo y acepta espacios en blanco entre tokens.
 */
object BackupCodec {

    /**
     * Encodea un backup con orden estable de claves: primero la cabecera, después las tablas
     * en el orden de [tables]. Los enteros no llevan decimales y los strings se escapan.
     */
    fun encode(
        schemaVersion: Int,
        exportedAtMillis: Long,
        tables: Map<String, List<Map<String, Any?>>>
    ): String {
        val out = StringBuilder()
        out.append("{\n")
        out.append("  \"schemaVersion\": ").append(schemaVersion).append(",\n")
        out.append("  \"exportedAtMillis\": ").append(exportedAtMillis).append(",\n")
        out.append("  \"tables\": ")
        if (tables.isEmpty()) {
            out.append("{}\n")
        } else {
            out.append("{\n")
            var firstTable = true
            for ((table, rows) in tables) {
                if (!firstTable) out.append(",\n")
                firstTable = false
                out.append("    ")
                appendString(out, table)
                out.append(": [")
                if (rows.isNotEmpty()) {
                    out.append('\n')
                    rows.forEachIndexed { index, row ->
                        if (index > 0) out.append(",\n")
                        appendRow(out, table, index, row)
                    }
                    out.append("\n    ")
                }
                out.append(']')
            }
            out.append("\n  }\n")
        }
        out.append("}\n")
        return out.toString()
    }

    /**
     * Parsea un backup. Devuelve enteros como [Long], decimales como [Double] y el resto igual.
     *
     * @throws IllegalArgumentException si el JSON está malformado, si falta la cabecera
     * (`schemaVersion` o `exportedAtMillis`) o si falta `tables`.
     */
    fun decode(json: String): BackupData {
        val root = Parser(json).parseDocument()
        if (root !is Map<*, *>) {
            throw IllegalArgumentException("JSON inválido: la raíz del backup debe ser un objeto")
        }
        val schemaVersion = integerField(root, "schemaVersion", Int.MIN_VALUE.toLong(), Int.MAX_VALUE.toLong()).toInt()
        val exportedAtMillis = integerField(root, "exportedAtMillis", Long.MIN_VALUE, Long.MAX_VALUE)
        val rawTables = root["tables"]
            ?: throw IllegalArgumentException("JSON inválido: falta \"tables\" en el backup")
        if (rawTables !is Map<*, *>) {
            throw IllegalArgumentException("JSON inválido: \"tables\" debe ser un objeto")
        }

        val tables = LinkedHashMap<String, List<Map<String, Any?>>>()
        for ((tableKey, tableValue) in rawTables) {
            val table = tableKey as String
            if (tableValue !is List<*>) {
                throw IllegalArgumentException("JSON inválido: la tabla \"$table\" debe ser un arreglo")
            }
            tables[table] = tableValue.mapIndexed { index, row ->
                if (row !is Map<*, *>) {
                    throw IllegalArgumentException(
                        "JSON inválido: la fila ${index + 1} de la tabla \"$table\" debe ser un objeto"
                    )
                }
                val cells = LinkedHashMap<String, Any?>(row.size)
                for ((cellKey, cellValue) in row) {
                    val column = cellKey as String
                    if (cellValue != null && cellValue !is String && cellValue !is Long &&
                        cellValue !is Double && cellValue !is Boolean
                    ) {
                        throw IllegalArgumentException(
                            "JSON inválido: la columna \"$column\" de la tabla \"$table\" " +
                                "(fila ${index + 1}) no es un valor primitivo"
                        )
                    }
                    cells[column] = cellValue
                }
                cells
            }
        }
        return BackupData(schemaVersion, exportedAtMillis, tables)
    }

    private fun integerField(root: Map<*, *>, name: String, min: Long, max: Long): Long {
        val value = root[name]
            ?: throw IllegalArgumentException("JSON inválido: falta \"$name\" en el backup")
        if (value !is Long) {
            throw IllegalArgumentException("JSON inválido: \"$name\" debe ser un entero")
        }
        if (value < min || value > max) {
            throw IllegalArgumentException("JSON inválido: \"$name\" está fuera de rango: $value")
        }
        return value
    }

    private fun appendRow(out: StringBuilder, table: String, rowIndex: Int, row: Map<String, Any?>) {
        out.append("      {")
        var firstCell = true
        for ((column, value) in row) {
            if (!firstCell) out.append(", ")
            firstCell = false
            appendString(out, column)
            out.append(": ")
            appendCell(out, table, rowIndex, column, value)
        }
        out.append('}')
    }

    private fun appendCell(
        out: StringBuilder,
        table: String,
        rowIndex: Int,
        column: String,
        value: Any?
    ) {
        when (value) {
            null -> out.append("null")
            is String -> appendString(out, value)
            is Boolean -> out.append(if (value) "true" else "false")
            is Long -> out.append(value.toString())
            is Int -> out.append(value.toString())
            is Short -> out.append(value.toString())
            is Byte -> out.append(value.toString())
            is Double -> appendDouble(out, table, rowIndex, column, value)
            is Float -> appendDouble(out, table, rowIndex, column, value.toDouble())
            else -> throw IllegalArgumentException(
                "Valor no soportado en la tabla '$table', fila ${rowIndex + 1}, " +
                    "columna '$column': ${value.javaClass.name}"
            )
        }
    }

    private fun appendDouble(
        out: StringBuilder,
        table: String,
        rowIndex: Int,
        column: String,
        value: Double
    ) {
        if (!value.isFinite()) {
            throw IllegalArgumentException(
                "Valor no finito en la tabla '$table', fila ${rowIndex + 1}, columna '$column': $value"
            )
        }
        out.append(value.toString())
    }

    /** Escapa solo lo que JSON exige; acentos, ñ y emoji quedan como UTF-8. */
    private fun appendString(out: StringBuilder, value: String) {
        out.append('"')
        for (c in value) {
            when {
                c == '"' -> out.append("\\\"")
                c == '\\' -> out.append("\\\\")
                c == '\n' -> out.append("\\n")
                c == '\r' -> out.append("\\r")
                c == '\t' -> out.append("\\t")
                c < ' ' -> out.append("\\u").append(c.code.toString(16).padStart(4, '0'))
                else -> out.append(c)
            }
        }
        out.append('"')
    }

    /** Parser JSON mínimo de descenso recursivo: objetos, arreglos y escalares. */
    private class Parser(private val json: String) {

        private val maxDepth = 64
        private var pos = 0
        private var depth = 0

        fun parseDocument(): Any? {
            skipWhitespace()
            val value = parseValue()
            skipWhitespace()
            if (pos < json.length) fail("contenido inesperado después del JSON")
            return value
        }

        private fun parseValue(): Any? {
            if (pos >= json.length) fail("se esperaba un valor")
            val c = json[pos]
            return when {
                c == '{' -> parseObject()
                c == '[' -> parseArray()
                c == '"' -> parseString()
                c == 't' -> {
                    expectLiteral("true")
                    true
                }
                c == 'f' -> {
                    expectLiteral("false")
                    false
                }
                c == 'n' -> {
                    expectLiteral("null")
                    null
                }
                c == '-' || c in '0'..'9' -> parseNumber()
                else -> fail("carácter inesperado '$c'")
            }
        }

        private fun parseObject(): LinkedHashMap<String, Any?> {
            enter()
            pos++
            val result = LinkedHashMap<String, Any?>()
            skipWhitespace()
            if (peek() == '}') {
                pos++
                depth--
                return result
            }
            while (true) {
                skipWhitespace()
                if (peek() != '"') fail("se esperaba el nombre de una clave")
                val key = parseString()
                skipWhitespace()
                expect(':')
                skipWhitespace()
                result[key] = parseValue()
                skipWhitespace()
                when (peek()) {
                    ',' -> pos++
                    '}' -> {
                        pos++
                        depth--
                        return result
                    }
                    else -> fail("se esperaba ',' o '}'")
                }
            }
        }

        private fun parseArray(): MutableList<Any?> {
            enter()
            pos++
            val result = ArrayList<Any?>()
            skipWhitespace()
            if (peek() == ']') {
                pos++
                depth--
                return result
            }
            while (true) {
                skipWhitespace()
                result.add(parseValue())
                skipWhitespace()
                when (peek()) {
                    ',' -> pos++
                    ']' -> {
                        pos++
                        depth--
                        return result
                    }
                    else -> fail("se esperaba ',' o ']'")
                }
            }
        }

        private fun parseString(): String {
            pos++
            val result = StringBuilder()
            while (true) {
                if (pos >= json.length) fail("string sin cerrar")
                val c = json[pos++]
                when (c) {
                    '"' -> return result.toString()
                    '\\' -> {
                        if (pos >= json.length) fail("escape sin terminar")
                        when (val escaped = json[pos++]) {
                            '"' -> result.append('"')
                            '\\' -> result.append('\\')
                            '/' -> result.append('/')
                            'b' -> result.append('\b')
                            'f' -> result.append('\u000C')
                            'n' -> result.append('\n')
                            'r' -> result.append('\r')
                            't' -> result.append('\t')
                            'u' -> {
                                if (pos + 4 > json.length) fail("escape \\u incompleto")
                                val hex = json.substring(pos, pos + 4)
                                val code = hex.toIntOrNull(16)
                                    ?: fail("escape \\u inválido: $hex")
                                result.append(code.toChar())
                                pos += 4
                            }
                            else -> fail("escape inválido: \\$escaped")
                        }
                    }
                    else -> {
                        if (c < ' ') fail("carácter de control sin escapar en un string")
                        result.append(c)
                    }
                }
            }
        }

        private fun parseNumber(): Any {
            val start = pos
            if (json[pos] == '-') pos++
            if (pos >= json.length || json[pos] !in '0'..'9') fail("número inválido")
            if (json[pos] == '0') {
                pos++
            } else {
                while (pos < json.length && json[pos] in '0'..'9') pos++
            }
            var isDecimal = false
            if (pos < json.length && json[pos] == '.') {
                isDecimal = true
                pos++
                if (pos >= json.length || json[pos] !in '0'..'9') fail("número inválido")
                while (pos < json.length && json[pos] in '0'..'9') pos++
            }
            if (pos < json.length && (json[pos] == 'e' || json[pos] == 'E')) {
                isDecimal = true
                pos++
                if (pos < json.length && (json[pos] == '+' || json[pos] == '-')) pos++
                if (pos >= json.length || json[pos] !in '0'..'9') fail("número inválido")
                while (pos < json.length && json[pos] in '0'..'9') pos++
            }
            val text = json.substring(start, pos)
            return if (isDecimal) {
                text.toDoubleOrNull() ?: fail("número inválido '$text'")
            } else {
                text.toLongOrNull() ?: fail("entero fuera de rango '$text'")
            }
        }

        private fun skipWhitespace() {
            while (pos < json.length) {
                val c = json[pos]
                if (c == ' ' || c == '\n' || c == '\r' || c == '\t') pos++ else return
            }
        }

        private fun peek(): Char = if (pos < json.length) json[pos] else fail("fin de JSON inesperado")

        private fun expect(expected: Char) {
            if (pos >= json.length || json[pos] != expected) fail("se esperaba '$expected'")
            pos++
        }

        private fun expectLiteral(literal: String) {
            if (!json.startsWith(literal, pos)) fail("se esperaba '$literal'")
            pos += literal.length
        }

        private fun enter() {
            depth++
            if (depth > maxDepth) fail("JSON demasiado anidado")
        }

        private fun fail(message: String): Nothing =
            throw IllegalArgumentException("JSON malformado en la posición $pos: $message")
    }
}
