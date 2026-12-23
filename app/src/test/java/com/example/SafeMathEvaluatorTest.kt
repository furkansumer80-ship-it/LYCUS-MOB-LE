package com.example

import com.example.ai.SafeMathEvaluator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SafeMathEvaluatorTest {

    @Test
    fun `evaluates Turkish spoken arithmetic`() {
        assertEquals(100.0, SafeMathEvaluator.evaluate("25 çarpı 4")!!, 0.001)
        assertEquals(15.0, SafeMathEvaluator.evaluate("10 artı 5")!!, 0.001)
        assertEquals(5.0, SafeMathEvaluator.evaluate("20 bölü 4")!!, 0.001)
        assertEquals(14.0, SafeMathEvaluator.evaluate("(3 + 4) * 2")!!, 0.001)
    }

    @Test
    fun `rejects division by zero and non-math input`() {
        assertNull(SafeMathEvaluator.evaluate("10 / 0"))
        assertNull(SafeMathEvaluator.evaluate("merhaba dünya"))
    }

    @Test
    fun `converts distance weight and temperature units`() {
        val miles = SafeMathEvaluator.convertUnit(10.0, "km", "mil")
        assertNotNull(miles)
        assertEquals(6.21, miles!!.first, 0.02)

        val f = SafeMathEvaluator.convertUnit(0.0, "C", "F")
        assertNotNull(f)
        assertEquals(32.0, f!!.first, 0.01)

        val lb = SafeMathEvaluator.convertUnit(1.0, "kg", "lb")
        assertNotNull(lb)
        assertEquals(2.2046, lb!!.first, 0.01)
    }
}
