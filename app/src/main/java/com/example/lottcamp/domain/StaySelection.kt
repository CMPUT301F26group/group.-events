package com.example.lottcamp.domain

import java.time.LocalDate

/** The nights an entrant has picked on the calendar, from [firstNight] to [lastNight] inclusive. */
data class StaySelection(val firstNight: LocalDate? = null, val lastNight: LocalDate? = null) {
    /** True once both ends of the stay are chosen. */
    val isComplete: Boolean
        get() = firstNight != null && lastNight != null

    /** The day the entrant arrives. */
    val checkIn: LocalDate?
        get() = firstNight

    /** The day after the last night. */
    val checkOut: LocalDate?
        get() = lastNight?.plusDays(1)

    /** Number of nights picked, 0 when the selection is incomplete. */
    val nights: Int
        get() = nightsList().size

    /** Every picked night in order. */
    fun nightsList(): List<LocalDate> {
        val first = firstNight ?: return emptyList()
        val last = lastNight ?: return emptyList()
        return generateSequence(first) { it.plusDays(1) }.takeWhile { !it.isAfter(last) }.toList()
    }

    /** The selection after tapping [day], where only dates in [allowed] can be picked. */
    fun tap(day: LocalDate, allowed: Set<LocalDate>): StaySelection {
        if (day !in allowed) return this
        val first = firstNight
        if (first == null || first != lastNight) return StaySelection(day, day)
        if (day == first) return StaySelection()
        val range = generateSequence(first) { it.plusDays(1) }.takeWhile { !it.isAfter(day) }
        return if (day.isAfter(first) && range.all { it in allowed }) {
            StaySelection(first, day)
        } else {
            StaySelection(day, day)
        }
    }
}
