package com.example.lottcamp.controller

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.lottcamp.data.ReservationStatus
import com.example.lottcamp.repository.CampsiteOwnerRepository
import com.example.lottcamp.repository.EntrantRepository
import com.example.lottcamp.repository.MessageRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/** One thread in the entrant's inbox, with the names its chat header needs. */
data class InboxRow(val reservationId: String, val subtitle: String, val thread: ChatThread)

/**
 * Controller for the entrant's message inbox. Lists a thread for every active reservation, plus any
 * older reservation that already has messages, newest message first.
 *
 * Meant to be retained, so the inbox and the last [MAX_CACHED_CHATS] opened threads stay in memory.
 *
 * @param entrantId Android ID of the entrant.
 * @param navigate Called with an [EntrantRoutes] route when a thread is opened.
 * @param back Called by a chat's back arrow.
 */
class EntrantMessagesController(
    private val entrantId: String,
    private val scope: CoroutineScope,
    private val data: EntrantRepository,
    private val owners: CampsiteOwnerRepository = CampsiteOwnerRepository(),
    private val messages: MessageRepository = MessageRepository(),
    private val navigate: (String) -> Unit = {},
    private val back: () -> Unit = {},
) {
    private val rows = mutableStateListOf<InboxRow>()

    // Least recently opened chat is dropped first
    private val chats = object : LinkedHashMap<String, ChatController>(MAX_CACHED_CHATS, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ChatController>) =
            size > MAX_CACHED_CHATS
    }

    var query by mutableStateOf("")
        private set
    var isLoading by mutableStateOf(true)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    /** Threads whose owner, campsite or latest message contain [query]. */
    val shownRows: List<InboxRow>
        get() = rows.filter {
            it.thread.otherName.contains(query.trim(), ignoreCase = true) ||
                    it.subtitle.contains(query.trim(), ignoreCase = true)
        }

    fun onQueryChange(value: String) { query = value }
    fun onThreadClick(row: InboxRow) = navigate(EntrantRoutes.chat(row.reservationId))
    fun clearError() { error = null }

    /** The cached chat for [reservationId], created the first time with the names from the inbox. */
    fun chat(reservationId: String): ChatController = chats.getOrPut(reservationId) {
        val known = rows.find { it.reservationId == reservationId }?.thread
        ChatController(entrantId, reservationId, messages, scope, back, known) { loadThread(reservationId) }
    }

    fun refresh() {
        scope.launch {
            try {
                coroutineScope {
                    val me = async { data.getEntrantByAndroidId(entrantId)?.name ?: "Entrant" }
                    val reservations = data.getReservations(entrantId)
                    val latest = reservations.map { async { it.id to messages.getLatest(it.id) } }
                        .awaitAll().toMap()
                    val shown = reservations
                        .filter { it.status == ReservationStatus.ACTIVE || latest[it.id] != null }
                        .sortedByDescending { latest[it.id]?.sentAt }
                    val campsites = shown.map { it.campsiteId }.distinct()
                        .map { async { data.getCampsite(it) } }.awaitAll().filterNotNull()
                        .associateBy { it.id }
                    val ownerNames = campsites.values.map { it.ownerId }.distinct()
                        .map { id -> async { id to (owners.getOwnerById(id)?.name ?: "Campsite owner") } }
                        .awaitAll().toMap()
                    val myName = me.await()

                    val newRows = shown.map { reservation ->
                        val campsite = campsites[reservation.campsiteId]
                        val campsiteName = campsite?.name ?: "Campsite"
                        InboxRow(
                            reservationId = reservation.id,
                            subtitle = "$campsiteName · ${latest[reservation.id]?.message ?: "No messages yet"}",
                            thread = ChatThread(
                                myName = myName,
                                otherId = campsite?.ownerId ?: "",
                                otherName = campsite?.let { ownerNames[it.ownerId] } ?: "Campsite owner",
                                campsiteName = campsiteName,
                            ),
                        )
                    }
                    if (newRows != rows.toList()) {
                        rows.clear()
                        rows.addAll(newRows)
                    }
                }
            } catch (e: Exception) {
                error = "Couldn't load messages: ${e.message}"
            } finally {
                isLoading = false
            }
        }
    }

    /** Looks up the names for [reservationId] when the inbox doesn't have them yet. */
    private suspend fun loadThread(reservationId: String): ChatThread {
        val reservation = data.getReservation(reservationId)
            ?: throw IllegalStateException("Reservation not found")
        val campsite = data.getCampsite(reservation.campsiteId)
        return ChatThread(
            myName = data.getEntrantByAndroidId(entrantId)?.name ?: "Entrant",
            otherId = campsite?.ownerId ?: "",
            otherName = campsite?.let { owners.getOwnerById(it.ownerId)?.name } ?: "Campsite owner",
            campsiteName = campsite?.name ?: "Campsite",
        )
    }

    companion object {
        const val MAX_CACHED_CHATS = 10
    }
}
