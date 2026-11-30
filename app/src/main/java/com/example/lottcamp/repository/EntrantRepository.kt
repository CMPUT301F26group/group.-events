package com.example.lottcamp.repository

import com.example.lottcamp.data.EntrantDoc
import com.example.lottcamp.data.EntryStatus
import com.example.lottcamp.data.NotificationDoc
import com.example.lottcamp.data.ReservationStatus
import com.example.lottcamp.data.ReviewDoc
import com.example.lottcamp.domain.Campsite
import com.example.lottcamp.domain.DatesTakenException
import com.example.lottcamp.domain.Entrant
import com.example.lottcamp.domain.Lottery
import com.example.lottcamp.domain.LotteryEntry
import com.example.lottcamp.domain.Reservation
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * Everything the entrant screens read from and change in Firestore.
 *
 * The class and its functions are `open` so [SampleEntrantRepository] can replace them
 * with in-memory data for tests and previews. The database is only reached when a
 * function that needs it runs, so a sample repository never touches Firebase.
 *
 * @param dbProvider Gives the Firestore instance to use.
 */
open class EntrantRepository(
    dbProvider: () -> FirebaseFirestore = { Firebase.firestore },
) {
    /** Uses an existing Firestore instance, keeping the original call style. */
    constructor(db: FirebaseFirestore) : this({ db })

    private val db by lazy(dbProvider)
    private val entrants by lazy { db.collection("entrants") }
    private val reviews by lazy { db.collection("reviews") }
    private val campsiteRepo by lazy { CampsiteRepository(db) }
    private val reservationRepo by lazy { ReservationRepository(db) }
    private val lotteryEntryRepo by lazy { LotteryEntryRepository(db) }
    private val lotteryRepo by lazy { LotteryRepository(db) }

    // --- Entrant profile ---

    open suspend fun getEntrantByAndroidId(androidId: String): Entrant? {
        val snapshot = entrants.document(androidId).get().await()
        return snapshot.toObject(EntrantDoc::class.java)?.toDomain()
    }

    open fun observeEntrant(androidId: String): Flow<Entrant?> = callbackFlow {
        val listener = entrants.document(androidId).addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            trySend(snapshot?.toObject(EntrantDoc::class.java)?.toDomain())
        }
        awaitClose { listener.remove() }
    }

    open suspend fun saveEntrant(entrant: Entrant) {
        val doc = entrant.toDoc()
        entrants.document(doc.androidId).set(doc).await()
    }

    /** Deletes the entrant with their profile photo, lottery entries and reservations. */
    open suspend fun deleteEntrant(androidId: String) {
        val doc = entrants.document(androidId).get().await().toObject(EntrantDoc::class.java)
        db.collection("lottery_entries").whereEqualTo("entrantId", androidId).deleteAll()
        db.collection("reservations").whereEqualTo("entrantId", androidId).deleteAll()
        doc?.profilePictureUrl?.let { ImageRepository(db).delete(it) }
        entrants.document(androidId).delete().await()
    }

    open suspend fun getByIds(ids: List<String>): List<Entrant> {
        if (ids.isEmpty()) return emptyList()
        return ids.distinct().chunked(30).flatMap { chunk ->
            entrants.whereIn(FieldPath.documentId(), chunk).get().await().documents
                .mapNotNull { it.toObject(EntrantDoc::class.java)?.toDomain() }
        }
    }

    // --- Campsites ---

    /** Every campsite, used to show names and locations on booking cards. */
    open suspend fun getCampsites(): List<Campsite> = campsiteRepo.getAllCampsites()

    /** The campsite with [campsiteId], or null if it does not exist. */
    open suspend fun getCampsite(campsiteId: String): Campsite? =
        campsiteRepo.getCampsiteById(campsiteId)

    // --- Reviews ---

    /**
     * Every review [entrantId] has written.
     *
     * Queries by author only so Firestore does not need a composite index. An entrant has at
     * most one review per campsite.
     */
    open suspend fun getReviewsByEntrant(entrantId: String): List<ReviewDoc> =
        reviews.whereEqualTo("authorId", entrantId).get().await()
            .toObjects(ReviewDoc::class.java)

    /** [entrantId]'s review of [campsiteId], or null if they have not reviewed it yet. */
    open suspend fun getReview(campsiteId: String, entrantId: String): ReviewDoc? =
        getReviewsByEntrant(entrantId).firstOrNull { it.campsiteId == campsiteId }

    /** IDs of the campsites [entrantId] has already reviewed. */
    open suspend fun getReviewedCampsiteIds(entrantId: String): Set<String> =
        getReviewsByEntrant(entrantId).map { it.campsiteId }.toSet()

    /**
     * Stores [rating] and [comment] as [entrantId]'s review of [campsiteId].
     *
     * The rating is saved as a float and the comment as a string. The campsite's
     * `ratingSum` / `ratingCount` are recalculated from every review in the same batch, so they
     * always match the reviews even if they had drifted before. An entrant has at most one
     * review per campsite; submitting again updates the existing review instead of adding another.
     */
    open suspend fun submitReview(
        campsiteId: String,
        entrantId: String,
        rating: Double,
        comment: String,
    ) {
        require(campsiteId.isNotBlank()) { "Campsite ID cannot be blank" }
        require(entrantId.isNotBlank()) { "Entrant ID cannot be blank" }
        require(rating in 1.0..5.0) { "Rating must be between 1.0 and 5.0" }
        val entrant = getEntrantByAndroidId(entrantId)
        val campsiteReviews = reviews.whereEqualTo("campsiteId", campsiteId)
            .get().await().toObjects(ReviewDoc::class.java)
        val existing = campsiteReviews.firstOrNull { it.authorId == entrantId }
        val reviewId = existing?.id?.takeIf { it.isNotBlank() } ?: "$campsiteId-$entrantId"
        val review = ReviewDoc(
            id = reviewId,
            campsiteId = campsiteId,
            authorId = entrantId,
            authorName = entrant?.name?.takeIf { it.isNotBlank() }
                ?: existing?.authorName?.takeIf { it.isNotBlank() }
                ?: "Anonymous",
            rating = rating,
            comment = comment.trim(),
            createdAt = existing?.createdAt ?: Timestamp.now(),
        )
        val otherRatings = campsiteReviews.filter { it.authorId != entrantId }

        val batch = db.batch()
        batch.set(reviews.document(reviewId), review)
        batch.update(
            db.collection("campsites").document(campsiteId),
            "ratingSum", otherRatings.sumOf { it.rating } + rating,
            "ratingCount", otherRatings.size + 1,
        )
        batch.commit().await()
    }

    // --- Reservations ---

    /** Every reservation belonging to [entrantId]. */
    open suspend fun getReservations(entrantId: String): List<Reservation> =
        reservationRepo.getReservationsForEntrant(entrantId)

    /** The reservation with [reservationId], or null if it does not exist. */
    open suspend fun getReservation(reservationId: String): Reservation? =
        reservationRepo.getReservationById(reservationId)

    /** Every reservation on [campsiteId], whoever made it. */
    open suspend fun getCampsiteReservations(campsiteId: String): List<Reservation> =
        reservationRepo.getReservationsForCampsite(campsiteId)

    /**
     * Reserves [reservation] for the winner of the lottery entry [entryId] and marks the entry booked.
     *
     * Fails if the entry is not a win, the lottery is no longer reservable, or the dates overlap
     * an active reservation. The check and the writes are not atomic, so two winners reserving at
     * the same moment can still overlap. Returns the new reservation's id.
     */
    open suspend fun reserve(entryId: String, reservation: Reservation): String {
        val entry = getLotteryEntry(entryId) ?: error("Lottery entry not found.")
        check(entry.status == EntryStatus.WON) { "Only winners can reserve." }
        val lottery = getLottery(entry.lotteryId) ?: error("Lottery not found.")
        check(lottery.isReservable()) { "The booking window has started." }
        if (reservation.conflictsWith(getCampsiteReservations(reservation.campsiteId))) {
            throw DatesTakenException()
        }
        val id = saveReservation(
            reservation.copy(entrantId = entry.entrantId, lotteryId = entry.lotteryId)
        )
        saveLotteryEntry(entry.book())
        notifyReservation(reservation.copy(entrantId = entry.entrantId), confirmed = true)
        return id
    }

    /** Tells the reservation's entrant it was confirmed or cancelled, unless they turned notifications off. */
    protected open suspend fun notifyReservation(reservation: Reservation, confirmed: Boolean) {
        val name = getCampsite(reservation.campsiteId)?.name ?: "your campsite"
        notify(reservation.entrantId) { reservationNotification(reservation.entrantId, it, name, confirmed) }
    }

    /** Sends the notification [build] makes from the entrant's name, unless they turned notifications off. */
    private suspend fun notify(entrantId: String, build: (String) -> NotificationDoc) {
        val person = getEntrantByAndroidId(entrantId)
        if (person?.notificationsEnabled != false) {
            NotificationRepository(db).send(listOf(build(person?.name ?: "")))
        }
    }

    /** Stores [reservation], returning its id (a new one when it has none). */
    open suspend fun saveReservation(reservation: Reservation): String =
        reservationRepo.saveReservation(reservation)

    /** Marks the reservation with [reservationId] as cancelled. */
    open suspend fun cancelReservation(reservationId: String) {
        reservationRepo.updateReservationStatus(reservationId, ReservationStatus.CANCELLED.name)
        getReservation(reservationId)?.let { notifyReservation(it, confirmed = false) }
    }

    // --- Waiting lists ---

    /** Every lottery entry belonging to [entrantId]. */
    open suspend fun getLotteryEntries(entrantId: String): List<LotteryEntry> =
        lotteryEntryRepo.getEntriesForEntrant(entrantId)

    /** The lottery entry with [entryId], or null if it does not exist. */
    open suspend fun getLotteryEntry(entryId: String): LotteryEntry? =
        lotteryEntryRepo.getEntryById(entryId)

    /**
     * Gives up the win on the entry with [entryId] and, while the lottery can still be reserved,
     * offers the freed spot to a random entrant who wasn't selected, notifying them.
     */
    open suspend fun declineWin(entryId: String) {
        val entry = getLotteryEntry(entryId) ?: error("Lottery entry not found.")
        saveLotteryEntry(entry.decline())

        val lottery = getLottery(entry.lotteryId)?.takeIf { it.isReservable() } ?: return
        val next = lotteryEntryRepo.getEntriesForLottery(entry.lotteryId)
            .filter { it.status == EntryStatus.LOST }.randomOrNull() ?: return
        saveLotteryEntry(next.copy(status = EntryStatus.WON))
        val names = lottery.campsites.joinToString(", ") { it.name }
        notify(next.entrantId) { lotteryResultNotification(next.entrantId, it, names, true) }
    }

    /** Stores [entry] over the existing entry with the same id. */
    open suspend fun saveLotteryEntry(entry: LotteryEntry) {
        lotteryEntryRepo.saveEntry(entry)
    }

    /** The lottery with [lotteryId], or null if it does not exist. */
    open suspend fun getLottery(lotteryId: String): Lottery? =
        lotteryRepo.getLotteryById(lotteryId)

    /** Draws every lottery whose registration has closed and that hasn't been drawn yet. */
    open suspend fun drawDueLotteries() = lotteryRepo.drawDueLotteries()

    /** Number of entrants waiting on the lottery with [lotteryId]. */
    open suspend fun getLotteryEntryCount(lotteryId: String): Int =
        lotteryEntryRepo.getEntriesForLottery(lotteryId).size

    /** Removes the entry with [entryId], taking the entrant off the waiting list. */
    open suspend fun leaveWaitingList(entryId: String) {
        lotteryEntryRepo.deleteEntry(entryId)
    }
}
