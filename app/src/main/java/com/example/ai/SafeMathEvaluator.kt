package com.example.ai

import kotlin.math.abs

object SafeMathEvaluator {

    /**
     * Evaluates basic arithmetic safely using a recursive-descent parser without dynamic code execution.
     */
    fun evaluate(expression: String): Double? {
        val cleaned = expression
            .lowercase()
            .replace(",", ".")
            .replace("×", "*")
            .replace("x", "*")
            .replace("÷", "/")
            .replace("artı", "+")
            .replace("arti", "+")
            .replace("eksi", "-")
            .replace("çarpı", "*")
            .replace("carpi", "*")
            .replace("kere", "*")
            .replace("bölü", "/")
            .replace("bolu", "/")
            .replace("plus", "+")
            .replace("minus", "-")
            .replace("times", "*")
            .replace("divided by", "/")
            .replace(Regex("[^0-9.+\\-*/()]"), "")

        if (cleaned.isBlank() || !cleaned.any { it.isDigit() }) return null

        return try {
            val parser = Parser(cleaned)
            val result = parser.parseExpression()
            if (parser.pos == cleaned.length && result.isFinite()) result else null
        } catch (_: Exception) {
            null
        }
    }

    fun convertUnit(value: Double, fromUnit: String, toUnit: String): Pair<Double, String>? {
        val from = normalizeUnit(fromUnit)
        val to = normalizeUnit(toUnit)
        if (from == to) return value to to

        // Temperature
        if (from == "C" && to == "F") return (value * 9.0 / 5.0 + 32.0) to "°F"
        if (from == "F" && to == "C") return ((value - 32.0) * 5.0 / 9.0) to "°C"
        if (from == "C" && to == "K") return (value + 273.15) to "K"
        if (from == "K" && to == "C") return (value - 273.15) to "°C"

        // Distance (base: meter)
        val lengthToMeters = mapOf(
            "mm" to 0.001, "cm" to 0.01, "m" to 1.0, "km" to 1000.0,
            "in" to 0.0254, "ft" to 0.3048, "mi" to 1609.344
        )
        if (from in lengthToMeters && to in lengthToMeters) {
            val meters = value * lengthToMeters.getValue(from)
            return (meters / lengthToMeters.getValue(to)) to to
        }

        // Weight (base: gram)
        val weightToGrams = mapOf(
            "mg" to 0.001, "g" to 1.0, "kg" to 1000.0, "ton" to 1_000_000.0,
            "lb" to 453.59237, "oz" to 28.349523125
        )
        if (from in weightToGrams && to in weightToGrams) {
            val grams = value * weightToGrams.getValue(from)
            return (grams / weightToGrams.getValue(to)) to to
        }

        // Volume (base: ml)
        val volToMl = mapOf("ml" to 1.0, "L" to 1000.0, "gal" to 3785.41)
        if (from in volToMl && to in volToMl) {
            val ml = value * volToMl.getValue(from)
            return (ml / volToMl.getValue(to)) to to
        }

        return null
    }

    fun formatNumber(value: Double): String {
        return if (abs(value - value.toLong()) < 1e-6) {
            value.toLong().toString()
        } else {
            String.format(java.util.Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
        }
    }

    private fun normalizeUnit(unit: String): String {
        return when (unit.lowercase().trim()
            .replace('ı', 'i').replace('ü', 'u').replace('ö', 'o').replace('ş', 's').replace('ç', 'c').replace('ğ', 'g')
        ) {
            "km", "kilometre", "kilometer", "kilometers" -> "km"
            "m", "metre", "meter", "meters" -> "m"
            "cm", "santimetre", "santim", "centimeter" -> "cm"
            "mm", "milimetre", "millimeter" -> "mm"
            "mi", "mil", "mile", "miles" -> "mi"
            "ft", "feet", "foot", "fit" -> "ft"
            "in", "inc", "inch" -> "in"
            "kg", "kilo", "kilogram" -> "kg"
            "g", "gr", "gram" -> "g"
            "mg", "miligram" -> "mg"
            "ton" -> "ton"
            "lb", "lbs", "libre", "pound", "pounds" -> "lb"
            "oz", "ons", "ounce" -> "oz"
            "c", "celsius", "santigrat", "derece" -> "C"
            "f", "fahrenheit", "fahrenhayt" -> "F"
            "k", "kelvin" -> "K"
            "l", "lt", "litre", "liter", "liters" -> "L"
            "ml", "mililitre", "milliliter" -> "ml"
            "gal", "galon", "gallon" -> "gal"
            else -> unit
        }
    }

    private class Parser(private val src: String) {
        var pos = 0

        fun parseExpression(): Double {
            var x = parseTerm()
            while (pos < src.length) {
                when (src[pos]) {
                    '+' -> { pos++; x += parseTerm() }
                    '-' -> { pos++; x -= parseTerm() }
                    else -> break
                }
            }
            return x
        }

        private fun parseTerm(): Double {
            var x = parseFactor()
            while (pos < src.length) {
                when (src[pos]) {
                    '*' -> { pos++; x *= parseFactor() }
                    '/' -> {
                        pos++
                        val divisor = parseFactor()
                        if (divisor == 0.0) throw ArithmeticException("Division by zero")
                        x /= divisor
                    }
                    else -> break
                }
            }
            return x
        }

        private fun parseFactor(): Double {
            if (pos >= src.length) throw IllegalArgumentException("Unexpected end")
            return when (src[pos]) {
                '+' -> { pos++; parseFactor() }
                '-' -> { pos++; -parseFactor() }
                '(' -> {
                    pos++
                    val v = parseExpression()
                    if (pos >= src.length || src[pos] != ')') {
                        throw IllegalArgumentException("Missing closing paren")
                    }
                    pos++
                    v
                }
                else -> parseNumber()
            }
        }

        private fun parseNumber(): Double {
            val start = pos
            while (pos < src.length && (src[pos].isDigit() || src[pos] == '.')) {
                pos++
            }
            if (start == pos) throw IllegalArgumentException("Expected number at $pos")
            return src.substring(start, pos).toDouble()
        }
    }
}
