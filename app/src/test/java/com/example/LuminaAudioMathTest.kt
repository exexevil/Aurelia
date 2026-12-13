package com.example

import com.example.model.AudioSettings
import com.example.ui.components.formatDurationMs
import org.junit.Assert.assertEquals
import org.junit.Test

class LuminaAudioMathTest {

    @Test
    fun `independent pitch preservation keeps pitch unchanged when speed changes`() {
        val base = AudioSettings(speed = 1.75f, pitchSemitones = 0.0f, preservePitch = true)
        assertEquals(1.75f, base.speed, 0.001f)
        assertEquals(1.0f, base.effectivePitch, 0.001f)

        val shifted = AudioSettings(speed = 0.75f, pitchSemitones = 12.0f, preservePitch = true)
        assertEquals(2.0f, shifted.effectivePitch, 0.001f)

        val lowered = AudioSettings(speed = 1.5f, pitchSemitones = -12.0f, preservePitch = true)
        assertEquals(0.5f, lowered.effectivePitch, 0.001f)
    }

    @Test
    fun `linked pitch mode scales pitch proportionally with speed`() {
        val unpreserved = AudioSettings(speed = 1.5f, pitchSemitones = 0.0f, preservePitch = false)
        assertEquals(1.5f, unpreserved.effectivePitch, 0.001f)
    }

    @Test
    fun `formatDurationMs formats minutes and hours accurately`() {
        assertEquals("00:00", formatDurationMs(0L))
        assertEquals("03:45", formatDurationMs(225_000L))
        assertEquals("1:02:05", formatDurationMs(3_725_000L))
    }
}
