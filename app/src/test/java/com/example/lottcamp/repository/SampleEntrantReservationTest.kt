package com.example.lottcamp.repository

import com.example.lottcamp.data.EntryStatus
import com.example.lottcamp.domain.DatesTakenException
import com.example.lottcamp.domain.LotteryEntry
import com.example.lottcamp.domain.Reservation
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test

/** Unit tests for [SampleEntrantRepository.reserve]. */
class SampleEntrantReservationTest {

    private val data = SampleEntrantRepository().apply {
        entries.add(
            LotteryEntry(
                id = "ENTRY-WON",
                lotteryId = "LOT-1",
                entrantId = SampleEntrantRepository.ENTRANT_ID,
                status = EntryStatus.WON,
            )
        )
    }

    private fun request(checkIn: LocalDate, checkOut: LocalDate) = Reservation(
        id = "",
        entrantId = "",
        campsiteId = "CAMP-002",
        lotteryId = "",
        checkIn = checkIn,
        checkOut = checkOut,
        guests = 2,
    )

    @Test
    fun reserve_wonEntry_savesReservationAndBooksEntry() = runBlocking {
        val id = data.reserve("ENTRY-WON", request(LocalDate.of(2027, 4, 22), LocalDate.of(2027, 4, 24)))

        val saved = data.getReservation(id)
        assertEquals("LOT-1", saved?.lotteryId)
        assertEquals(2, saved?.nights)
        assertEquals(EntryStatus.BOOKED, data.getLotteryEntry("ENTRY-WON")?.status)
    }

    @Test
    fun reserve_overlappingDates_throwsDatesTaken() = runBlocking {
        // RES-2051 holds CAMP-002 from 12 June to 14 June 2027.
        try {
            data.reserve("ENTRY-WON", request(LocalDate.of(2027, 6, 13), LocalDate.of(2027, 6, 15)))
            fail("Expected DatesTakenException")
        } catch (e: DatesTakenException) {
            assertEquals(EntryStatus.WON, data.getLotteryEntry("ENTRY-WON")?.status)
        }
    }
}
