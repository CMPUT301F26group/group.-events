package com.example.lottcamp.controller

/** Navigation routes for the entrant screens. */
object EntrantRoutes {
    const val SEARCH = "entrant/search"
    const val FILTER = "entrant/filter"
    const val BOOKINGS = "entrant/bookings"
    const val MESSAGES = "entrant/messages"
    const val PROFILE = "entrant/profile"
    const val CAMPSITE_DETAILS = "entrant/campsite/{campsiteId}"
    const val RATE_CAMPSITE = "entrant/campsite/{campsiteId}/rate"
    const val RATING_SUBMITTED = "entrant/campsite/{campsiteId}/rating-submitted/{rating}"
    const val RESERVE_STAY = "entrant/lottery/{entryId}/reserve"
    const val RESERVATION_CONFIRMED = "entrant/reservation/{reservationId}/confirmed"
    const val VIEW_RESERVATION = "entrant/reservation/{reservationId}"
    const val CHAT = "entrant/messages/{reservationId}"

    /** Route to the message thread with the owner of the reservation [reservationId]. */
    fun chat(reservationId: String) = CHAT.replace("{reservationId}", reservationId)

    /** Route to the details screen for the campsite with [campsiteId]. */
    fun campsiteDetails(campsiteId: String) =
        CAMPSITE_DETAILS.replace("{campsiteId}", campsiteId)

    /** Route to the rating screen for the campsite with [campsiteId]. */
    fun rateCampsite(campsiteId: String) =
        RATE_CAMPSITE.replace("{campsiteId}", campsiteId)

    /** Route to the rating confirmation screen for [campsiteId] and [rating]. */
    fun ratingSubmitted(campsiteId: String, rating: Int) =
        RATING_SUBMITTED
            .replace("{campsiteId}", campsiteId)
            .replace("{rating}", rating.toString())

    /** Route to the reserve-your-stay screen for the entry [entryId]. */
    fun reserveStay(entryId: String) =
        RESERVE_STAY.replace("{entryId}", entryId)

    /** Route to the confirmation or cancellation summary screen for the reservation [reservationId]. */
    fun reservationConfirmed(reservationId: String) =
        RESERVATION_CONFIRMED.replace("{reservationId}", reservationId)

    /** Route to the read-only view of the reservation [reservationId]. */
    fun viewReservation(reservationId: String) =
        VIEW_RESERVATION.replace("{reservationId}", reservationId)
}
