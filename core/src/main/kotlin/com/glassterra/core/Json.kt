package com.glassterra.core

/**
 * core 모듈이 외부 라이브러리 없이 stages.json 을 읽고 시뮬레이션 결과를 쓰기 위한 최소 JSON 파서/직렬화기.
 * 값은 Map<String, Any?>, List<Any?>, String, Long/Double, Boolean, null 로 돌아온다.
 */
object MiniJson {

    fun parse(text: String): Any? {
        val p = Parser(text)
        val value = p.readValue()
        p.skipWhitespace()
        require(p.atEnd()) { "JSON 끝에 불필요한 문자가 있습니다 (위치 ${p.pos})" }
        return value
    }

    fun stringify(value: Any?): String = buildString { writeValue(this, value) }

    private fun writeValue(sb: StringBuilder, value: Any?) {
        when (value) {
            null -> sb.append("null")
            is String -> writeString(sb, value)
            is Boolean -> sb.append(value)
            is Int, is Long -> sb.append(value.toString())
            is Double -> {
                if (value == Math.floor(value) && !value.isInfinite()) sb.append(value.toLong().toString())
                else sb.append(value.toString())
            }
            is Float -> sb.append(value.toString())
            is Map<*, *> -> {
                sb.append('{')
                var first = true
                for ((k, v) in value) {
                    if (!first) sb.append(',')
                    first = false
                    writeString(sb, k.toString())
                    sb.append(':')
                    writeValue(sb, v)
                }
                sb.append('}')
            }
            is Iterable<*> -> {
                sb.append('[')
                var first = true
                for (v in value) {
                    if (!first) sb.append(',')
                    first = false
                    writeValue(sb, v)
                }
                sb.append(']')
            }
            else -> writeString(sb, value.toString())
        }
    }

    private fun writeString(sb: StringBuilder, s: String) {
        sb.append('"')
        for (ch in s) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> if (ch < ' ') sb.append("\\u%04x".format(ch.code)) else sb.append(ch)
            }
        }
        sb.append('"')
    }

    private class Parser(val src: String) {
        var pos = 0

        fun atEnd(): Boolean = pos >= src.length

        fun skipWhitespace() {
            while (pos < src.length && src[pos].isWhitespace()) pos++
        }

        fun readValue(): Any? {
            skipWhitespace()
            require(pos < src.length) { "JSON 이 예상보다 일찍 끝났습니다." }
            return when (src[pos]) {
                '{' -> readObject()
                '[' -> readArray()
                '"' -> readString()
                't', 'f' -> readBoolean()
                'n' -> readNull()
                else -> readNumber()
            }
        }

        private fun readObject(): Map<String, Any?> {
            expect('{')
            val map = LinkedHashMap<String, Any?>()
            skipWhitespace()
            if (peek() == '}') {
                pos++
                return map
            }
            while (true) {
                skipWhitespace()
                val key = readString()
                skipWhitespace()
                expect(':')
                val v = readValue()
                map[key] = v
                skipWhitespace()
                when (peek()) {
                    ',' -> pos++
                    '}' -> {
                        pos++
                        return map
                    }
                    else -> error("JSON 객체에서 ',' 또는 '}' 가 필요합니다 (위치 $pos)")
                }
            }
        }

        private fun readArray(): List<Any?> {
            expect('[')
            val list = ArrayList<Any?>()
            skipWhitespace()
            if (peek() == ']') {
                pos++
                return list
            }
            while (true) {
                list += readValue()
                skipWhitespace()
                when (peek()) {
                    ',' -> pos++
                    ']' -> {
                        pos++
                        return list
                    }
                    else -> error("JSON 배열에서 ',' 또는 ']' 가 필요합니다 (위치 $pos)")
                }
            }
        }

        private fun readString(): String {
            expect('"')
            val sb = StringBuilder()
            while (true) {
                require(pos < src.length) { "JSON 문자열이 닫히지 않았습니다." }
                val ch = src[pos++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        require(pos < src.length) { "JSON 이스케이프가 잘렸습니다." }
                        when (val e = src[pos++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                require(pos + 4 <= src.length) { "JSON \\u 이스케이프가 잘렸습니다." }
                                sb.append(src.substring(pos, pos + 4).toInt(16).toChar())
                                pos += 4
                            }
                            else -> error("알 수 없는 JSON 이스케이프: \\$e")
                        }
                    }
                    else -> sb.append(ch)
                }
            }
        }

        private fun readBoolean(): Boolean = when {
            src.startsWith("true", pos) -> {
                pos += 4
                true
            }
            src.startsWith("false", pos) -> {
                pos += 5
                false
            }
            else -> error("JSON 불리언이 아닙니다 (위치 $pos)")
        }

        private fun readNull(): Any? {
            require(src.startsWith("null", pos)) { "JSON null 이 아닙니다 (위치 $pos)" }
            pos += 4
            return null
        }

        private fun readNumber(): Any {
            val start = pos
            if (peek() == '-') pos++
            while (pos < src.length && (src[pos].isDigit() || src[pos] in ".eE+-")) pos++
            val token = src.substring(start, pos)
            require(token.isNotEmpty()) { "JSON 숫자가 아닙니다 (위치 $start)" }
            return if (token.any { it == '.' || it == 'e' || it == 'E' }) token.toDouble() else token.toLong()
        }

        private fun peek(): Char = if (pos < src.length) src[pos] else '\u0000'

        private fun expect(ch: Char) {
            require(peek() == ch) { "JSON 에서 '$ch' 가 필요합니다 (위치 $pos)" }
            pos++
        }
    }
}

// ---- 편의 접근자 ----
@Suppress("UNCHECKED_CAST")
internal fun Any?.asJsonObject(): Map<String, Any?> = this as? Map<String, Any?> ?: error("JSON 객체가 아닙니다: $this")

internal fun Any?.asJsonArray(): List<Any?> = this as? List<Any?> ?: error("JSON 배열이 아닙니다: $this")

internal fun Any?.asJsonString(): String = this as? String ?: error("JSON 문자열이 아닙니다: $this")

internal fun Any?.asJsonInt(): Int = when (this) {
    is Long -> this.toInt()
    is Int -> this
    is Double -> this.toInt()
    else -> error("JSON 정수가 아닙니다: $this")
}

internal fun Any?.asJsonDouble(): Double = when (this) {
    is Double -> this
    is Long -> this.toDouble()
    is Int -> this.toDouble()
    else -> error("JSON 소수가 아닙니다: $this")
}

internal fun Any?.asJsonBoolean(): Boolean = this as? Boolean ?: error("JSON 불리언이 아닙니다: $this")
