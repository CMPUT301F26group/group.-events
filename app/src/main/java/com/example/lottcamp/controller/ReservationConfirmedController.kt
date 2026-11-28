package com.example.lottcamp.controller

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.lottcamp.domain.Campsite
import com.example.lottcamp.domain.Reservation
import com.example.lottcamp.repository.EntrantRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Controller for the reservation confirmation screen.
 *
 * @param reservationId Reservation that was just made.
 * @param scope Coroutine scope used for repository operations.
 * @param data Entrant repository providing the reservation and its campsite.
 * @param onViewBookings Called when the entrant asks to see their bookings.
 */
class ReservationConfirmedController(
    private val reservationId: String,
    private val scope: CoroutineScope,
    private val data: EntrantRepository = EntrantRepository(),
    private val onViewBookings: () -> Unit = {},
) {
    var reservation by mutableStateOf<Reservation?>(null)
        private set

    var campsite by mutableStateOf<Campsite?>(null)
        private set

    var error by mutableStateOf<String?>(null)
        private set

    /** Total cost of the stay, nights times the price per night. */
    val totalPrice: Double
        get() = (reservation?.nights ?: 0) * (campsite?.pricePerNight ?: 0.0)

    /** Loads the reservation and its campsite. */
    fun refresh() {
        scope.launch {
            error = null
            try {
                val loaded = data.getReservation(reservationId) ?: throw IllegalStateException("Reservation not found.")
                reservation = loaded
                campsite = data.getCampsite(loaded.campsiteId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: "Couldn't load the reservation."
            }
        }
    }

    fun onViewBookingsClick() {
        onViewBookings()
    }
}
