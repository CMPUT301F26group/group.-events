package com.example.lottcamp.controller

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.lottcamp.data.MessageDoc
import com.example.lottcamp.repository.MessageRepository
import com.google.firebase.Timestamp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/** One message bubble. [mine] is true for messages the current user sent. */
data class ChatBubble(val id: String, val text: String, val time: String, val mine: Boolean)

/** Who is on each side of a reservation's thread, as seen by the current user. */
data class ChatThread(val myName: String, val otherId: String, val otherName: String, val campsiteName: String)

/**
 * Controller for the message thread between the owner and the entrant of one reservation, used by
 * both sides. Every message is saved in the messages collection, which is also what the admin log reads.
 *
 * Messages arrive in pages of [PAGE_SIZE]. While the screen is showing ([start] to [stop]) the newest
 * page is listened to, so new messages from either side appear on their own. Older pages load when
 * the user scrolls up ([loadOlder]). On [stop] only the newest [KEEP_AFTER_STOP] messages are kept,
 * so a cached thread shows instantly next time without holding a long history in memory.
 *
 * @param myId Android ID of the current user.
 * @param initialThread Names already known on the device, shown right away. Null loads them with [loadThread].
 * @param loadThread Looks up the names and the other user for [reservationId].
 */
class ChatController(
    private val myId: String,
    private val reservationId: String,
    private val messages: MessageRepository,
    private val scope: CoroutineScope,
    private val back: () -> Unit = {},
    initialThread: ChatThread? = null,
    private val loadThread: suspend () -> ChatThread,
) {

    var title by mutableStateOf("")
        private set
    var subtitle by mutableStateOf("")
        private set
    val bubbles = mutableStateListOf<ChatBubble>()
    var draft by mutableStateOf("")
        private set
    var sending by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    /** True while there may be older messages that are not loaded yet. */
    var hasOlder by mutableStateOf(false)
        private set

    private var thread: ChatThread? = null
    private var docs = listOf<MessageDoc>() // oldest first
    private var listener: Job? = null
    private var loadingOlder = false

    init {
        initialThread?.let(::showThread)
    }

    fun onDraftChange(value: String) { draft = value }
    fun onBackClick() = back()
    fun clearError() { error = null }

    /** Starts listening for the newest messages. Call when the screen appears. */
    fun start() {
        if (listener != null) return
        listener = scope.launch {
            try {
                if (thread == null) showThread(loadThread())
                var first = true
                messages.listenLatest(reservationId, PAGE_SIZE).collect { page ->
                    if (first) {
                        val full = page.size >= PAGE_SIZE
                        // A full page newer than everything cached means messages were missed in between
                        val gap = full && docs.isNotEmpty() &&
                                page.none { new -> docs.any { it.id == new.id } }
                        if (docs.isEmpty() || gap) {
                            docs = emptyList()
                            hasOlder = full
                        }
                        first = false
                    }
                    merge(page)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = "Couldn't load the messages: ${e.message}"
            }
        }
    }

    /** Stops listening and trims the cache to the newest messages. Call when the screen leaves. */
    fun stop() {
        listener?.cancel()
        listener = null
        if (docs.size > KEEP_AFTER_STOP) {
            docs = docs.takeLast(KEEP_AFTER_STOP)
            hasOlder = true
            showDocs()
        }
    }

    /** Loads the page of messages before the oldest one shown. */
    fun loadOlder() {
        val oldest = docs.firstOrNull()?.sentAt ?: return
        if (loadingOlder || !hasOlder) return
        loadingOlder = true
        scope.launch {
            try {
                val page = messages.getOlder(reservationId, oldest, PAGE_SIZE)
                hasOlder = page.size >= PAGE_SIZE
                merge(page)
            } catch (e: Exception) {
                error = "Couldn't load older messages: ${e.message}"
            } finally {
                loadingOlder = false
            }
        }
    }

    fun onSendClick() {
        val thread = thread ?: return
        val text = draft.trim()
        if (sending || text.isEmpty()) return
        scope.launch {
            sending = true
            try {
                withTimeout(15_000) {
                    messages.send(
                        MessageDoc(
                            senderId = myId,
                            senderName = thread.myName,
                            recipientId = thread.otherId,
                            recipientName = thread.otherName,
                            campsiteName = thread.campsiteName,
                            reservationId = reservationId,
                            message = text,
                            sentAt = Timestamp.now(),
                        )
                    )
                }
                draft = "" // the listener already shows the new message
            } catch (e: Exception) {
                error = "Couldn't send the message: ${e.message}"
            } finally {
                sending = false
            }
        }
    }

    private fun showThread(loaded: ChatThread) {
        thread = loaded
        title = loaded.otherName
        subtitle = "${loaded.campsiteName} · ${reservationCode(reservationId)}"
    }

    /** Adds [page] to the cached messages, replacing any with the same id. */
    private fun merge(page: List<MessageDoc>) {
        docs = (docs + page)
            .associateBy { it.id }.values
            .sortedWith(compareBy<MessageDoc>({ it.sentAt }, { it.id }))
        showDocs()
    }

    private fun showDocs() {
        val shown = docs.map { ChatBubble(it.id, it.message, formatChatTime(it.sentAt), it.senderId == myId) }
        if (shown != bubbles.toList()) {
            bubbles.clear()
            bubbles.addAll(shown)
        }
    }

    companion object {
        const val PAGE_SIZE = 30L
        const val KEEP_AFTER_STOP = 50
    }
}

/** "Today · 11:02 AM" for today, otherwise "Oct 18 · 8:45 AM". */
fun formatChatTime(sentAt: Timestamp?): String {
    if (sentAt == null) return ""
    val date = sentAt.toDate()
    val now = Calendar.getInstance()
    val then = Calendar.getInstance().apply { time = date }
    val today = now.get(Calendar.YEAR) == then.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) == then.get(Calendar.DAY_OF_YEAR)
    val pattern = if (today) "'Today' · h:mm a" else "MMM d · h:mm a"
    return SimpleDateFormat(pattern, Locale.getDefault()).format(date)
}
