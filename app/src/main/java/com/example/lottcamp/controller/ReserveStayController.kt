package com.example.lottcamp.controller

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.lottcamp.domain.Campsite
import com.example.lottcamp.domain.DatesTakenException
import com.example.lottcamp.domain.Reservation
import com.example.lottcamp.domain.StaySelection
import com.example.lottcamp.domain.takenDates
import com.example.lottcamp.repository.EntrantRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/**
 * Controller for the reserve-your-stay screen, where a lottery winner picks nights
 * and party size, then reserves or declines.
 *
 * @param entryId Winning lottery entry being reserved.
 * @param scope Coroutine scope used for repository operations.
 * @param data Entrant repository providing the lottery, campsites, and reservations.
 * @param onReserved Called with the new reservation's id once it is saved.
 * @param onDeclined Called after the entrant gives up the win.
 * @param back Navigation callback to return to the previous screen.
 * @param zoneId Time zone used when mapping lottery instants to calendar dates.
 * @param today Clock used to hide days that have already passed.
 */
class ReserveStayController(
    private val entryId: String,
    private val scope: CoroutineScope,
    private val data: EntrantRepository = EntrantRepository(),
    private val onReserved: (String) -> Unit = {},
    private val onDeclined: () -> Unit = {},
    private val back: () -> Unit = {},
    private val zoneId: ZoneId = ZoneId.systemDefault(),
    private val today: () -> LocalDate = { LocalDate.now(zoneId) },
) {
    val campsites = mutableStateListOf<Campsite>()

    var selectedCampsite by mutableStateOf<Campsite?>(null)
        private set

    var displayedYearMonth by mutableStateOf(YearMonth.now(zoneId))
        private set

    var selection by mutableStateOf(StaySelection())
        private set

    var guests by mutableIntStateOf(1)
        private set

    var agreedToRules by mutableStateOf(false)
        private set

    var showRules by mutableStateOf(false)
        private set

    var showDeclineDialog by mutableStateOf(false)
        private set

    var isSubmitting by mutableStateOf(false)
        private set

    var error by mutableStateOf<String?>(null)
        private set

    private var lotteryId = ""
    private var stayDates: List<LocalDate> = emptyList()
    private var takenNights by mutableStateOf<Set<LocalDate>>(emptySet())

    /** Nights the entrant can still pick: inside the stay window, opened by the owner, not past, and not taken. */
    val allowedDates: Set<LocalDate>
        get() {
            val earliest = today()
            return stayDates.filter { !it.isBefore(earliest) && it !in takenNights }.toSet()
        }

    /** Days of [displayedYearMonth] that can be picked. */
    val availableDaysInMonth: Set<Int>
        get() = allowedDates.daysIn(displayedYearMonth)

    /** Days of [displayedYearMonth] in the current selection. */
    val selectedDaysInMonth: Set<Int>
        get() = selection.nightsList().toSet().daysIn(displayedYearMonth)

    /** Days of [displayedYearMonth] inside the stay window that another entrant has booked. */
    val takenDaysInMonth: Set<Int>
        get() = stayDates.filter { it in takenNights }.toSet().daysIn(displayedYearMonth)

    /** Total cost of the selected nights. */
    val totalPrice: Double
        get() = selection.nights * (selectedCampsite?.pricePerNight ?: 0.0)

    /** True once a full stay is picked, the rules are accepted, and nothing is being saved. */
    val canReserve: Boolean
        get() = selection.isComplete && agreedToRules && !isSubmitting

    /** Loads the lottery, its campsites, and the nights already taken. */
    fun refresh() {
        scope.launch {
            error = null
            try {
                val entry = data.getLotteryEntry(entryId)
                    ?: throw IllegalStateException("Lottery entry not found.")
                val lottery = data.getLottery(entry.lotteryId)
                    ?: throw IllegalStateException("Lottery not found.")
                lotteryId = lottery.id
                // The last stay date is the final check-out day, not a night that can be booked.
                stayDates = lottery.stayDates(zoneId).dropLast(1).filter(lottery::isAvailableOn)
                val loaded = lottery.campsites.map { data.getCampsite(it.id) ?: it }
                val chosen = loaded.firstOrNull { it.id == selectedCampsite?.id }
                    ?: loaded.firstOrNull()
                    ?: throw IllegalStateException("Campsite not found.")
                loadTakenNights(chosen.id)
                campsites.clear()
                campsites.addAll(loaded)
                selectedCampsite = chosen
                // Start with the nights picked when joining, if they're one unbroken stay that's still free
                val picked = StaySelection(entry.nights.minOrNull(), entry.nights.maxOrNull())
                if (picked.nightsList() == entry.nights.sorted() && picked.nightsList().all { it in allowedDates }) selection = picked
                val first = selection.firstNight ?: allowedDates.minOrNull() ?: stayDates.firstOrNull()
                if (first != null) displayedYearMonth = YearMonth.from(first)
                guests = guests.coerceIn(1, chosen.maxOccupancy)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: "Couldn't load the lottery."
            }
        }
    }

    /** Switches to the campsite with [campsiteId] and reloads its taken nights. */
    fun onCampsiteSelect(campsiteId: String) {
        val chosen = campsites.firstOrNull { it.id == campsiteId } ?: return
        selectedCampsite = chosen
        selection = StaySelection()
        agreedToRules = false
        guests = guests.coerceIn(1, chosen.maxOccupancy)
        error = null
        scope.launch {
            try {
                loadTakenNights(chosen.id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: "Couldn't load the campsite."
            }
        }
    }

    fun onDayClick(day: Int) {
        selection = selection.tap(displayedYearMonth.atDay(day), allowedDates)
    }

    fun onPreviousMonth() {
        displayedYearMonth = displayedYearMonth.minusMonths(1)
    }

    fun onNextMonth() {
        displayedYearMonth = displayedYearMonth.plusMonths(1)
    }

    fun onGuestsChange(value: Int) {
        guests = value.coerceIn(1, selectedCampsite?.maxOccupancy ?: 1)
    }

    /** Records agreement to the rules and closes the rules dialog. */
    fun onAgreeToRules() {
        agreedToRules = true
        showRules = false
    }

    fun onViewRulesClick() {
        showRules = true
    }

    fun dismissRules() {
        showRules = false
    }

    fun onDeclineClick() {
        showDeclineDialog = true
    }

    fun dismissDeclineDialog() {
        showDeclineDialog = false
    }

    fun onBackClick() {
        back()
    }

    /** Gives up the win, then reports it through [onDeclined]. */
    fun confirmDecline() {
        showDeclineDialog = false
        scope.launch {
            try {
                data.declineWin(entryId)
                onDeclined()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: "Couldn't decline."
            }
        }
    }

    /** Saves the reservation for the picked nights and reports its id through [onReserved]. */
    fun onReserveClick() {
        if (!canReserve) return
        val campsite = selectedCampsite ?: return
        val checkIn = selection.checkIn ?: return
        val checkOut = selection.checkOut ?: return
        isSubmitting = true
        error = null
        scope.launch {
            try {
                val id = data.reserve(
                    entryId,
                    Reservation(
                        id = "",
                        entrantId = "",
                        campsiteId = campsite.id,
                        lotteryId = lotteryId,
                        checkIn = checkIn,
                        checkOut = checkOut,
                        guests = guests,
                    ),
                )
                onReserved(id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: DatesTakenException) {
                error = e.message
                selection = StaySelection()
                try {
                    loadTakenNights(campsite.id)
                } catch (reload: CancellationException) {
                    throw reload
                } catch (_: Exception) {
                    // The error above already tells the entrant to pick again.
                }
            } catch (e: Exception) {
                error = e.message ?: "Couldn't reserve."
            } finally {
                isSubmitting = false
            }
        }
    }

    private suspend fun loadTakenNights(campsiteId: String) {
        takenNights = takenDates(data.getCampsiteReservations(campsiteId), campsiteId)
    }
}

/** Day-of-month numbers of the dates in this set that fall within [month]. */
internal fun Set<LocalDate>.daysIn(month: YearMonth): Set<Int> =
    filter { YearMonth.from(it) == month }.map { it.dayOfMonth }.toSet()
