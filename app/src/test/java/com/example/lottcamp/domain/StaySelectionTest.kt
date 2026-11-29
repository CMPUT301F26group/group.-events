package com.example.lottcamp.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** Unit tests for [StaySelection] taps. */
class StaySelectionTest {

    private fun may(day: Int) = LocalDate.of(2027, 5, day)

    private val allowed = (8..12).filter { it != 10 }.map { may(it) }.toSet()

    @Test
    fun secondTapLater_extendsRange() {
        val selection = StaySelection().tap(may(11), allowed).tap(may(12), allowed)

        assertEquals(2, selection.nights)
        assertEquals(may(13), selection.checkOut)
    }

    @Test
    fun secondTapAcrossDisallowedDay_restarts() {
        val selection = StaySelection().tap(may(8), allowed).tap(may(11), allowed)

        assertEquals(may(11), selection.firstNight)
        assertEquals(may(11), selection.lastNight)
    }

    @Test
    fun tapSameNight_clears() {
        val selection = StaySelection().tap(may(8), allowed).tap(may(8), allowed)

        assertFalse(selection.isComplete)
        assertEquals(StaySelection(), selection)
    }
}
