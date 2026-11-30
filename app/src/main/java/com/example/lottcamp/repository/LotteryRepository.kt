package com.example.lottcamp.repository

import com.example.lottcamp.data.CampsiteDoc
import com.example.lottcamp.data.EntryStatus
import com.example.lottcamp.data.LotteryDoc
import com.example.lottcamp.domain.Campsite
import com.example.lottcamp.domain.Lottery
import com.google.firebase.Firebase
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await
import java.time.Instant

class LotteryRepository(
    private val db: FirebaseFirestore = Firebase.firestore
) {
    private val collection = db.collection("lotteries")
    private val campsiteCollection = db.collection("campsites")

    suspend fun getLotteryById(id: String): Lottery? {
        val snapshot = collection.document(id).get().await()
        val lotteryDoc = snapshot.toObject(LotteryDoc::class.java) ?: return null
        val campsites = fetchCampsitesByIds(lotteryDoc.campsiteIds)
        return lotteryDoc.toDomain(campsites)
    }

    suspend fun getActiveLotteries(): List<Lottery> {
        val snapshot = collection.get().await()
        val docs = snapshot.documents.mapNotNull { it.toObject(LotteryDoc::class.java) }

        // Gather all unique campsite IDs across all lotteries
        val allCampsiteIds = docs.flatMap { it.campsiteIds }.distinct()
        val campsiteMap = fetchCampsitesByIds(allCampsiteIds).associateBy { it.id }

        return docs.map { doc ->
            val campsites = doc.campsiteIds.mapNotNull { campsiteMap[it] }
            doc.toDomain(campsites)
        }
    }

    suspend fun getLotteriesForCampsite(campsiteId: String): List<Lottery> {
        val snapshot = collection
            .whereArrayContains("campsiteIds", campsiteId)
            .get()
            .await()
        val docs = snapshot.documents.mapNotNull { it.toObject(LotteryDoc::class.java) }

        val allCampsiteIds = docs.flatMap { it.campsiteIds }.distinct()
        val campsiteMap = fetchCampsitesByIds(allCampsiteIds).associateBy { it.id }

        return docs.map { doc ->
            val campsites = doc.campsiteIds.mapNotNull { campsiteMap[it] }
            doc.toDomain(campsites)
        }
    }

    suspend fun saveLottery(lottery: Lottery): String {
        val doc = lottery.toDoc()
        return if (doc.id.isEmpty()) {
            val ref = collection.add(doc).await()
            ref.id
        } else {
            // Merge so editing a lottery keeps its drawn flag
            collection.document(doc.id).set(doc, SetOptions.merge()).await()
            doc.id
        }
    }

    suspend fun deleteLottery(id: String) {
        collection.document(id).delete().await()
    }

    private suspend fun fetchCampsitesByIds(ids: List<String>): List<Campsite> {
        if (ids.isEmpty()) return emptyList()

        // Chunk by 30 to comply with Firestore whereIn limits
        val chunks = ids.chunked(30)
        return coroutineScope {
            val deferreds = chunks.map { chunk ->
                async {
                    campsiteCollection.whereIn(FieldPath.documentId(), chunk)
                        .get()
                        .await()
                        .documents
                        .mapNotNull { it.toObject(CampsiteDoc::class.java)?.toDomain() }
                }
            }
            deferreds.awaitAll().flatten()
        }
    }

    suspend fun getLotteriesByOwner(ownerId: String): List<Lottery> {
        val docs = collection.whereEqualTo("ownerId", ownerId).get().await()
            .documents.mapNotNull { it.toObject(LotteryDoc::class.java) }
        val campsiteMap = fetchCampsitesByIds(docs.flatMap { it.campsiteIds }.distinct()).associateBy { it.id }
        return docs.map { doc -> doc.toDomain(doc.campsiteIds.mapNotNull { campsiteMap[it] }) }
    }

    /** Draws every lottery whose registration has closed and that hasn't been drawn yet. */
    suspend fun drawDueLotteries(now: Instant = Instant.now()) {
        collection.whereLessThanOrEqualTo("registrationEnd", now.toTimestamp()).get().await().documents
            .filter { it.getBoolean("drawn") != true }
            .forEach { drawIfDue(it.id, now) }
    }

    /**
     * Draws the winners of the lottery [lotteryId] if registration has closed and it hasn't been
     * drawn yet, then notifies every entrant of their result. The drawn flag is claimed in a
     * transaction, so only one device ever draws a lottery. Returns whether this call drew it.
     */
    suspend fun drawIfDue(lotteryId: String, now: Instant = Instant.now()): Boolean {
        val lotteryRef = collection.document(lotteryId)
        // Android transactions can't run queries, so list the entries first, then re-read them by ref
        val entryRefs = db.collection("lottery_entries").whereEqualTo("lotteryId", lotteryId).get().await()
            .documents.map { it.reference }

        // Entrant ID and whether they won, for each entry drawn
        val results = db.runTransaction<List<Pair<String, Boolean>>?> { tx ->
            val lottery = tx.get(lotteryRef)
            val regEnd = lottery.getTimestamp("registrationEnd") ?: return@runTransaction null
            if (lottery.getBoolean("drawn") == true || regEnd.toInstant().isAfter(now)) return@runTransaction null
            val waiting = entryRefs.map { tx.get(it) }.filter { it.getString("status") == EntryStatus.WAITING.name }
            val winnerCount = (lottery.getLong("winnerCount") ?: 0L).toInt()
            val winners = waiting.shuffled().take(winnerCount).map { it.id }.toSet()
            tx.update(lotteryRef, "drawn", true)
            waiting.map { doc ->
                val won = doc.id in winners
                tx.update(doc.reference, "status", (if (won) EntryStatus.WON else EntryStatus.LOST).name)
                doc.getString("entrantId").orEmpty() to won
            }
        }.await() ?: return false

        // Tell everyone the result, unless they opted out of notifications
        val names = getLotteryById(lotteryId)?.campsites?.joinToString(", ") { it.name } ?: ""
        val people = EntrantRepository(db).getByIds(results.map { it.first }).associateBy { it.androidId }
        NotificationRepository(db).send(
            results.filter { people[it.first]?.notificationsEnabled != false }.map { (id, won) ->
                lotteryResultNotification(id, people[id]?.name ?: "", names, won)
            }
        )
        return true
    }
}
