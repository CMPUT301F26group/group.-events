package com.example.lottcamp.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

/** Unit tests for [toCsv]. */
class ReservationCsvTest {

    private val header = "Reservation ID,Status,Campsite,Location,Check-in,Check-out,Nights,Guests,Total\n"

    private val reservation = Reservation(
        id = "r1",
        entrantId = "e1",
        campsiteId = "c1",
        lotteryId = "l1",
        checkIn = LocalDate.of(2027, 5, 8),
        checkOut = LocalDate.of(2027, 5, 10),
        guests = 2,
    )

    private fun campsite(name: String) = Campsite(
        id = "c1",
        ownerId = "o1",
        name = name,
        locationName = "Banff",
        maxOccupancy = 4,
        pricePerNight = 65.0,
    )

    @Test
    fun toCsv_twoNightStay_hasFullRow() {
        val csv = reservation.toCsv(campsite("Lakeside"))

        assertEquals(header + "r1,ACTIVE,Lakeside,Banff,2027-05-08,2027-05-10,2,2,130.00\n", csv)
    }

    @Test
    fun toCsv_nameWithCommaAndQuote_isEscaped() {
        val csv = reservation.toCsv(campsite("Pine, \"Best\" Spot"))

        assertEquals(header + "r1,ACTIVE,\"Pine, \"\"Best\"\" Spot\",Banff,2027-05-08,2027-05-10,2,2,130.00\n", csv)
    }
}
