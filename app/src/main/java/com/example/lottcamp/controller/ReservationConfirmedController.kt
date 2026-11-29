package com.example.lottcamp.controller

import android.content.Context
import android.os.Build
import android.provider.MediaStore
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.lottcamp.data.ReservationStatus
import com.example.lottcamp.domain.Campsite
import com.example.lottcamp.domain.Reservation
import com.example.lottcamp.domain.toCsv
import com.example.lottcamp.repository.EntrantRepository
import com.example.lottcamp.ui.components.FileSaver
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.time.YearMonth

/**
 * Controller for the reservation confirmation and cancellation screen, and for the read-only
 * reservation details page that shows an existing reservation.
 *
 * @param reservationId Reservation that was just made or cancelled.
 * @param appContext Application context used to save the CSV.
 * @param scope Coroutine scope used for repository operations.
 * @param data Entrant repository providing the reservation and its campsite.
 * @param onViewBookings Called when the entrant asks to see their bookings.
 */
class ReservationConfirmedController(
    private val reservationId: String,
    private val appContext: Context,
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

    /** Message shown after tapping Download CSV, or null. */
    var notice by mutableStateOf<String?>(null)
        private set

    /** Month shown by the details page calendar. */
    var displayedYearMonth by mutableStateOf(YearMonth.now())
        private set

    /** True while the rules and cancellation policy dialog is showing. */
    var showRules by mutableStateOf(false)
        private set

    /** True when the reservation was cancelled, so the screen shows the cancellation summary. */
    val isCancelled: Boolean get() = reservation?.status == ReservationStatus.CANCELLED

    /** Total cost of the stay, nights times the price per night. */
    val totalPrice: Double
        get() = (reservation?.nights ?: 0) * (campsite?.pricePerNight ?: 0.0)

    /** Days of [displayedYearMonth] covered by the reservation's nights. */
    val bookedDaysInMonth: Set<Int>
        get() = reservation?.nightDates().orEmpty().toSet().daysIn(displayedYearMonth)

    /** Loads the reservation and its campsite. */
    fun refresh() {
        scope.launch {
            error = null
            try {
                val loaded = data.getReservation(reservationId) ?: throw IllegalStateException("Reservation not found.")
                reservation = loaded
                campsite = data.getCampsite(loaded.campsiteId)
                displayedYearMonth = YearMonth.from(loaded.checkIn)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: "Couldn't load the reservation."
            }
        }
    }

    /** Shows the previous month of the details calendar. */
    fun onPreviousMonth() {
        displayedYearMonth = displayedYearMonth.minusMonths(1)
    }

    /** Shows the next month of the details calendar. */
    fun onNextMonth() {
        displayedYearMonth = displayedYearMonth.plusMonths(1)
    }

    /** Opens the rules and cancellation policy dialog. */
    fun onViewRulesClick() {
        showRules = true
    }

    /** Closes the rules and cancellation policy dialog. */
    fun dismissRules() {
        showRules = false
    }

    fun dismissNotice() {
        notice = null
    }

    /** Saves the reservation as a CSV file in Downloads. */
    fun onDownloadCsvClick() {
        val r = reservation ?: return
        scope.launch { notice = FileSaver.saveReservationCsv(appContext, r, campsite) }
    }

    fun onViewBookingsClick() {
        onViewBookings()
    }
}
