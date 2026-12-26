package com.happypuppy.paratrooper.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class AudioAndJuiceTest {

    @Test
    fun stepShakeWritesBoundedOffsetsAndDecaysToZero() {
        val juice = AudioAndJuice()
        juice.addTrauma(0.85f)

        var sawNonZero = false
        for (i in 0 until 120) {
            juice.stepShake(1f / 60f, maxOffset = 11f)
            assertTrue("shakeX out of bounds: ${juice.shakeX}", abs(juice.shakeX) <= 11f)
            assertTrue("shakeY out of bounds: ${juice.shakeY}", abs(juice.shakeY) <= 11f)
            if (juice.shakeX != 0f || juice.shakeY != 0f) {
                sawNonZero = true
            }
        }

        assertTrue("Expected active trauma to produce non-zero shake offsets", sawNonZero)
        assertEquals(0f, juice.shakeX, 0.0001f)
        assertEquals(0f, juice.shakeY, 0.0001f)
    }

    @Test
    fun stepShakeStaysZeroWithoutTraumaOrUnderReducedMotion() {
        val juice = AudioAndJuice()
        juice.stepShake(1f / 60f, maxOffset = 11f)
        assertEquals(0f, juice.shakeX, 0.0001f)
        assertEquals(0f, juice.shakeY, 0.0001f)

        juice.reducedMotion = true
        juice.addTrauma(1.0f)
        juice.stepShake(1f / 60f, maxOffset = 11f)
        assertEquals(0f, juice.shakeX, 0.0001f)
        assertEquals(0f, juice.shakeY, 0.0001f)
    }

    @Test
    fun clearTraumaResetsActiveShakeImmediately() {
        val juice = AudioAndJuice()
        juice.addTrauma(0.9f)
        juice.stepShake(1f / 60f, maxOffset = 11f)

        juice.clearTrauma()
        assertEquals(0f, juice.shakeX, 0.0001f)
        assertEquals(0f, juice.shakeY, 0.0001f)

        // Subsequent step after clearTrauma must remain zero (no residual trauma leak).
        juice.stepShake(1f / 60f, maxOffset = 11f)
        assertEquals(0f, juice.shakeX, 0.0001f)
        assertEquals(0f, juice.shakeY, 0.0001f)
    }
}
