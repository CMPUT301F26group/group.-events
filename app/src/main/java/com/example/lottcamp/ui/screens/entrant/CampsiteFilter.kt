package com.example.lottcamp.ui.screens.entrant

import com.example.lottcamp.domain.Campsite
import com.example.lottcamp.repository.CampsiteRepository
import com.example.lottcamp.repository.LotteryRepository
import java.time.LocalDate
import java.time.ZoneId

data class CampsiteFilter(
    val name: String? = null,
    val locationName: String? = null,
    val minOccupancy: Int? = null,
    val maxPricePerNight: Double? = null,
    val startDate: LocalDate? = null,
    val endDate: LocalDate? = null,
    val tags: List<String> = emptyList(),
) {
    suspend fun getMatches(campsiteRepo: CampsiteRepository, lotteryRepo: LotteryRepository): List<Campsite> {
        var matches = if (name != null)
            campsiteRepo.searchCampsitesByName(name)
        else
            campsiteRepo.getAllCampsites()  // or however you fetch everything

        if (tags.isNotEmpty()) {
            matches = matches.intersect(campsiteRepo.searchCampsitesByTags(tags)).toList()
        }
        minOccupancy?.let { guests ->
            matches = matches.intersect(campsiteRepo.searchCampsitesByOccupancy(guests)).toList()
        }
        maxPricePerNight?.let { price ->
            matches = matches.intersect(campsiteRepo.searchCampsitesByMaxPrice(price)).toList()
        }
        locationName?.let { location ->
            matches = matches.filter { it.locationName.contains(location.trim(), ignoreCase = true) }
        }
        if (startDate != null || endDate != null) {
            val zone = ZoneId.systemDefault()
            val inRange = { date: LocalDate ->
                (startDate == null || !date.isBefore(startDate)) && (endDate == null || !date.isAfter(endDate))
            }
            val lotteries = lotteryRepo.getActiveLotteries()
            // Matches dates the owner opened, or open dates of an active lottery the campsite is in
            matches = matches.filter { campsite ->
                campsite.availableDates.any(inRange) || lotteries.any { lottery ->
                    lottery.campsites.any { it.id == campsite.id } &&
                        lottery.stayDates(zone).any { inRange(it) && campsite.isAvailableOn(it) }
                }
            }
        }
        return matches
    }
}