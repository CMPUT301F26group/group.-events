package com.example.lottcamp.controller

import com.example.lottcamp.data.EntryStatus
import com.example.lottcamp.data.ReservationStatus
import com.example.lottcamp.domain.Lottery
import com.example.lottcamp.domain.LotteryEntry
import com.example.lottcamp.domain.Reservation
import com.example.lottcamp.repository.SampleEntrantRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

/**
 * Unit tests for the reserve flow in [ReserveStayController]. Uses [SampleEntrantRepository]
 * so no database is touched.
 */
class ReserveStayControllerTest {

    private val zone = ZoneId.systemDefault()
    private val data = SampleEntrantRepository()
    private val campsite = data.campsites.first()
    private var reservedId: String? = null

    private val controller: ReserveStayController

    init {
        data.lotteries.add(
            Lottery(
                id = "LOT-WIN",
                ownerId = campsite.ownerId,
                campsites = listOf(campsite),
                registrationStart = LocalDate.of(2027, 1, 1).atStartOfDay(zone).toInstant(),
                registrationEnd = LocalDate.of(2027, 2, 1).atStartOfDay(zone).toInstant(),
                bookingStart = LocalDate.of(2027, 8, 1).atStartOfDay(zone).toInstant(),
                bookingEnd = LocalDate.of(2027, 8, 10).atStartOfDay(zone).toInstant(),
                winnerCount = 1,
            )
        )
        data.entries.add(
            LotteryEntry(
                id = "ENTRY-WIN",
                lotteryId = "LOT-WIN",
                entrantId = SampleEntrantRepository.ENTRANT_ID,
                status = EntryStatus.WON,
            )
        )
        controller = ReserveStayController(
            entryId = "ENTRY-WIN",
            scope = CoroutineScope(Dispatchers.Unconfined),
            data = data,
            onReserved = { reservedId = it },
            zoneId = zone,
            today = { LocalDate.of(2027, 7, 1) },
        )
        controller.refresh()
    }

    private fun pickNights(first: Int, last: Int) {
        controller.onDayClick(first)
        controller.onDayClick(last)
        controller.onAgreeToRules()
    }

    @Test
    fun reserve_success_callsOnReservedWithTotal() {
        pickNights(3, 4)
        assertEquals(2, controller.selection.nights)

        controller.onReserveClick()

        assertTrue(!reservedId.isNullOrEmpty())
        assertEquals(2 * campsite.pricePerNight, controller.totalPrice, 0.001)
        assertEquals(EntryStatus.BOOKED, data.entries.first { it.id == "ENTRY-WIN" }.status)
    }

    @Test
    fun allowedDates_onlyIncludeNightsTheOwnerOpened() {
        val open = setOf(LocalDate.of(2027, 8, 6), LocalDate.of(2027, 8, 7))
        data.lotteries.replaceAll { if (it.id == "LOT-WIN") it.copy(availableDates = open) else it }
        controller.refresh()

        assertEquals(open, controller.allowedDates)
        assertEquals(setOf(6, 7), controller.availableDaysInMonth)
    }

    @Test
    fun reserve_datesTaken_showsErrorAndClearsSelection() {
        pickNights(3, 4)
        data.reservations.add(
            Reservation(
                id = "RES-OTHER",
                entrantId = "someone-else",
                campsiteId = campsite.id,
                lotteryId = "LOT-WIN",
                checkIn = LocalDate.of(2027, 8, 4),
                checkOut = LocalDate.of(2027, 8, 6),
                status = ReservationStatus.ACTIVE,
            )
        )

        controller.onReserveClick()

        assertEquals("Those dates were just booked. Pick different dates.", controller.error)
        assertFalse(controller.selection.isComplete)
    }
}
