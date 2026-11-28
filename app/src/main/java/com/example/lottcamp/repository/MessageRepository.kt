package com.example.lottcamp.repository

import com.example.lottcamp.data.MessageDoc
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class MessageRepository(
    private val db: FirebaseFirestore = Firebase.firestore
) {
    private val collection = db.collection("messages")

    suspend fun send(doc: MessageDoc) {
        collection.add(doc).await()
    }

    /**
     * The newest [limit] messages about the reservation with [reservationId], sent again every time
     * one is added. Needs a Firestore composite index on reservationId + sentAt (descending).
     */
    fun listenLatest(reservationId: String, limit: Long): Flow<List<MessageDoc>> = callbackFlow {
        val registration = newestFirst(reservationId).limit(limit).addSnapshotListener { snapshot, e ->
            if (e != null) {
                close(e)
                return@addSnapshotListener
            }
            snapshot?.let { trySend(it.documents.mapNotNull { doc -> doc.toObject(MessageDoc::class.java) }) }
        }
        awaitClose { registration.remove() }
    }

    /** Up to [limit] messages about [reservationId] sent before [before], newest first. */
    suspend fun getOlder(reservationId: String, before: Timestamp, limit: Long): List<MessageDoc> =
        newestFirst(reservationId).startAfter(before).limit(limit).get().await().documents
            .mapNotNull { it.toObject(MessageDoc::class.java) }

    /** The newest message about [reservationId], or null if there are none. */
    suspend fun getLatest(reservationId: String): MessageDoc? =
        newestFirst(reservationId).limit(1).get().await().documents.firstOrNull()
            ?.toObject(MessageDoc::class.java)

    private fun newestFirst(reservationId: String) =
        collection.whereEqualTo("reservationId", reservationId).orderBy("sentAt", Query.Direction.DESCENDING)
}
