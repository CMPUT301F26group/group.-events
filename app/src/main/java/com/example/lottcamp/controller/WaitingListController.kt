package com.example.lottcamp.controller


import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.lottcamp.components.formatDate
import com.example.lottcamp.data.EntryStatus
import com.example.lottcamp.domain.Lottery
import com.example.lottcamp.repository.EntrantRepository
import com.example.lottcamp.repository.LotteryEntryRepository
import com.example.lottcamp.repository.LotteryRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch


/** One entrant on the waiting list. [status] is empty while they are still waiting. */
data class WaitingRow(val id: String, val name: String, val subtitle: String, val status: String)

/**
 * Controller for the waiting list screen.
 *
 * Shows everyone who joined the lottery [lotteryId]. When registration has closed and no draw
 * has happened yet, it draws the winners and notifies every entrant.
 */
class WaitingListController(
    private val lotteryId: String,
    private val lotteries: LotteryRepository,
    private val entries: LotteryEntryRepository,
    private val entrants: EntrantRepository,
    private val scope: CoroutineScope,
    private val navigate: (String) -> Unit = {},
    private val back: () -> Unit = {},
) {

    var lottery by mutableStateOf<Lottery?>(null)
        private set

    val rows = mutableStateListOf<WaitingRow>()

    var error by mutableStateOf<String?>(null)
        private set

    val campsiteNames: String get() = lottery?.campsites?.joinToString(", ") { it.name } ?: ""

    val summary: String
        get() = lottery?.let { "${rows.size} entrants · Closes ${formatDate(it.registrationEnd.toEpochMilli())}" } ?: ""

    val drawText: String
        get() = lottery?.let {
            "${it.winnerCount} ${if (it.winnerCount == 1) "winner" else "winners"} drawn automatically"
        } ?: ""

    fun refresh() {
        scope.launch {
            try {
                load()
            } catch (e: Exception) {
                error = "Couldn't load the waiting list: ${e.message}"
            }
        }
    }

    fun clearError() { error = null }
    fun onBackClick() = back()
    fun onSendNotificationClick() = navigate(OwnerRoutes.notifications(lotteryId))
    fun onEditClick() = navigate(OwnerRoutes.editLottery(lotteryId))

    private suspend fun load() {
        lotteries.drawIfDue(lotteryId)
        val loaded = lotteries.getLotteryById(lotteryId) ?: throw IllegalStateException("Lottery not found")
        val list = entries.getEntriesForLottery(lotteryId)
        val people = entrants.getByIds(list.map { it.entrantId }).associateBy { it.androidId }

        lottery = loaded
        rows.clear()
        rows.addAll(
            list.sortedBy { it.joinedAt }.map { entry ->
                val person = people[entry.entrantId]
                val joined = "Joined ${formatDate(entry.joinedAt.toEpochMilli(), utc = false)}"
                WaitingRow(
                    id = entry.id,
                    name = person?.name ?: "Unknown entrant",
                    subtitle = if (person?.email.isNullOrBlank()) joined else "$joined · ${person?.email}",
                    status = statusLabel(entry.status),
                )
            }
        )
    }

    private fun statusLabel(status: EntryStatus) = when (status) {
        EntryStatus.WAITING -> ""
        EntryStatus.WON -> "Won"
        EntryStatus.LOST -> "Not selected"
        EntryStatus.DECLINED -> "Declined"
        EntryStatus.BOOKED -> "Booked"
    }
}