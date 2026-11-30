package com.example.lottcamp.repository

import com.example.lottcamp.data.NotificationDoc
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.tasks.await

class NotificationRepository(
    private val db: FirebaseFirestore = Firebase.firestore
) {
    private val collection = db.collection("notifications")

    /** Writes every notification in [docs]. Batches are limited in size, so they are chunked. */
    suspend fun send(docs: List<NotificationDoc>) {
        docs.chunked(400).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { batch.set(collection.document(), it) }
            batch.commit().await()
        }
    }

    /** Every notification sent by the owner with [ownerId]. */
    suspend fun getSentBy(ownerId: String): List<NotificationDoc> {
        val snapshot = collection.whereEqualTo("senderId", ownerId).get().await()
        return snapshot.documents.mapNotNull { it.toObject(NotificationDoc::class.java) }
    }

    /** Calls [onNew] for each notification sent to [recipientId] after [since] (epoch millis), now and as they arrive. */
    fun listen(recipientId: String, since: Long, onNew: (NotificationDoc) -> Unit): ListenerRegistration =
        collection.whereEqualTo("recipientId", recipientId).addSnapshotListener { snapshot, _ ->
            snapshot?.documentChanges.orEmpty()
                .filter { it.type == DocumentChange.Type.ADDED }
                .map { it.document.toObject(NotificationDoc::class.java) }
                .filter { (it.sentAt?.toDate()?.time ?: 0) > since }
                .forEach(onNew)
        }
}

/** System notification telling [recipientId] their reservation at [campsiteName] was confirmed or cancelled. */
fun reservationNotification(recipientId: String, recipientName: String, campsiteName: String, confirmed: Boolean) =
    NotificationDoc(
        title = if (confirmed) "Reservation confirmed" else "Reservation cancelled",
        senderName = "System",
        recipientId = recipientId,
        recipientName = recipientName,
        message = "Your reservation at $campsiteName was ${if (confirmed) "confirmed" else "cancelled"}.",
        sentAt = Timestamp.now(),
    )

/** System notification telling [recipientId] whether they won the lottery for [campsiteNames]. */
fun lotteryResultNotification(recipientId: String, recipientName: String, campsiteNames: String, won: Boolean) =
    NotificationDoc(
        title = if (won) "You won the lottery" else "Lottery result",
        senderId = null,
        senderName = "System",
        recipientId = recipientId,
        recipientName = recipientName,
        message = if (won) "You won a spot at $campsiteNames. Open Bookings to reserve your dates."
        else "You weren't selected for $campsiteNames this time.",
        sentAt = Timestamp.now(),
    )
