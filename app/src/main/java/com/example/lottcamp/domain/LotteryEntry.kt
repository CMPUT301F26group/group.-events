package com.example.lottcamp.domain

import java.time.Instant
import java.time.LocalDate
import com.example.lottcamp.data.EntryStatus


/**
 * Represents an entrant's participation entry on a specific lottery's waitlist.
 */
data class LotteryEntry(
    val id: String,
    val lotteryId: String,
    val entrantId: String,
    val status: EntryStatus = EntryStatus.WAITING,
    val joinedAt: Instant = Instant.now(),
    /** Nights the entrant picked when joining, pre-selected if they win. */
    val nights: Set<LocalDate> = emptySet()
) {
    /** Transitions state when entrant declines a win. */
    fun decline(): LotteryEntry {
        check(status == EntryStatus.WON) { "Can only decline if selected as a winner." }
        return copy(status = EntryStatus.DECLINED)
    }

    /** Transitions state when a winner reserves a campsite. */
    fun book(): LotteryEntry {
        check(status == EntryStatus.WON) { "Can only book if selected as a winner." }
        return copy(status = EntryStatus.BOOKED)
    }
}
