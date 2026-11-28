package com.example.lottcamp.domain
import com.example.lottcamp.data.ReservationStatus
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * Domain model representing a confirmed campsite reservation.
 */
data class Reservation(
    val id: String,
    val entrantId: String,
    val campsiteId: String,
    val lotteryId: String,
    val checkIn: LocalDate,
    val checkOut: LocalDate,
    val guests: Int = 1,
    val status: ReservationStatus = ReservationStatus.ACTIVE,
    val createdAt: Instant = Instant.now()
) {
    /** Number of nights between [checkIn] and [checkOut]. */
    val nights: Int
        get() = ChronoUnit.DAYS.between(checkIn, checkOut).toInt()

    /** Each night of the stay, from [checkIn] up to but not including [checkOut]. */
    fun nightDates(): List<LocalDate> = List(nights.coerceAtLeast(0)) { checkIn.plusDays(it.toLong()) }

    /** True if any night of this stay is already taken by another active reservation in [existing]. */
    fun conflictsWith(existing: List<Reservation>): Boolean {
        val taken = takenDates(existing.filter { it.id != id }, campsiteId)
        return nightDates().any { it in taken }
    }

    /** Returns a new cancelled [Reservation] if active. */
    fun cancel(): Reservation {
        check(status == ReservationStatus.ACTIVE) { "Only active reservations can be cancelled." }
        return copy(status = ReservationStatus.CANCELLED)
    }

    /** Returns a new rejected [Reservation] (e.g. by owner due to emergency). */
    fun rejectByOwner(): Reservation {
        check(status == ReservationStatus.ACTIVE) { "Only active reservations can be rejected." }
        return copy(status = ReservationStatus.REJECTED)
    }
}

/** Nights of [campsiteId] occupied by active [reservations]; the check-out day is not counted. */
fun takenDates(reservations: List<Reservation>, campsiteId: String): Set<LocalDate> =
    reservations
        .filter { it.campsiteId == campsiteId && it.status == ReservationStatus.ACTIVE }
        .flatMap { it.nightDates() }
        .toSet()

/** One-row CSV (with header) of this reservation; [campsite] supplies the name, location and price. */
fun Reservation.toCsv(campsite: Campsite?): String {
    val total = nights * (campsite?.pricePerNight ?: 0.0)
    val fields = listOf(
        id, status.name, campsite?.name.orEmpty(), campsite?.locationName.orEmpty(),
        checkIn.toString(), checkOut.toString(), nights.toString(), guests.toString(),
        "%.2f".format(Locale.US, total),
    )
    return "Reservation ID,Status,Campsite,Location,Check-in,Check-out,Nights,Guests,Total\n" +
        fields.joinToString(",") { csvField(it) } + "\n"
}

private fun csvField(value: String): String =
    if (value.any { it == ',' || it == '"' || it == '\n' }) "\"${value.replace("\"", "\"\"")}\"" else value

/** Thrown when a reservation overlaps nights another entrant has already booked. */
class DatesTakenException : IllegalStateException("Those dates were just booked. Pick different dates.")
