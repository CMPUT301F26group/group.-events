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
            val ids = lotteryRepo.getActiveLotteries()
                .filter { lottery ->
                    lottery.stayDates(zone).any { date ->
                        (startDate == null || !date.isBefore(startDate)) &&
                            (endDate == null || !date.isAfter(endDate))
                    }
                }
                .flatMap { it.campsites.map { campsite -> campsite.id } }
                .toSet()
            matches = matches.filter { it.id in ids }
        }
        return matches
    }
}