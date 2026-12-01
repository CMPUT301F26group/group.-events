package com.example.lottcamp.controller

import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.lottcamp.components.formatDate
import com.example.lottcamp.domain.Campsite
import com.example.lottcamp.domain.takenDates
import com.example.lottcamp.ui.components.QrCode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.time.ZoneId
import java.util.Calendar

/** Price without trailing zeros: 65.0 becomes "65", 65.5 becomes "65.50". */
internal fun formatPrice(price: Double): String =
    if (price % 1.0 == 0.0) price.toInt().toString() else "%.2f".format(price)

@RequiresApi(Build.VERSION_CODES.O)
class CampsiteDetailsController(
    private val owner: OwnerController,
    private val campsiteId: String,
    private val appContext: Context,
    private val scope: CoroutineScope,
    private val navigate: (String) -> Unit = {},
    private val back: () -> Unit = {},
) {

    val campsite: Campsite? get() = owner.campsite(campsiteId)

    val capacityAndPrice: String
        get() = campsite?.let { "${it.maxOccupancy} guests · \$${formatPrice(it.pricePerNight)} / night" } ?: ""

    /** The promotional QR code, built from the campsite ID. */
    val qrBitmap: Bitmap by lazy { QrCode.generate(QrCode.campsiteContent(campsiteId)) }

    /** Message shown after tapping Download QR, or null. */
    var notice by mutableStateOf<String?>(null)
        private set

    private val today = Calendar.getInstance()

    var year by mutableIntStateOf(today.get(Calendar.YEAR))
        private set

    var month by mutableIntStateOf(today.get(Calendar.MONTH) + 1)
        private set

    /** Days of the shown month that have an active reservation. Check-out day isn't counted. */
    val bookedDays: Set<Int>
        get() = takenDates(owner.reservations, campsiteId)
            .filter { it.year == year && it.monthValue == month }
            .map { it.dayOfMonth }
            .toSet()

    /** Days of the shown month that winners of the campsite's lotteries can book. */
    val availableDays: Set<Int>
        get() = owner.lotteriesFor(campsiteId)
            .flatMap { lottery -> lottery.stayDates(ZoneId.systemDefault()).dropLast(1).filter(lottery::isAvailableOn) }
            .filter { it.year == year && it.monthValue == month }
            .map { it.dayOfMonth }
            .toSet()

    /** "View lottery" when the campsite already has one, otherwise "Create lottery". */
    val lotteryText: String
        get() = if (owner.lotteryFor(campsiteId) != null) "View lottery" else "Create lottery"

    /** The campsite's lotteries other than the current one, newest first, so their waiting lists stay reachable. */
    val otherLotteries: List<WaitingRow>
        get() {
            val current = owner.lotteryFor(campsiteId)
            return owner.lotteriesFor(campsiteId).filter { it != current }.map {
                WaitingRow(
                    id = it.id,
                    name = "Registration ${formatDate(it.registrationStart.toEpochMilli())}",
                    subtitle = "Stay ${formatDate(it.bookingStart.toEpochMilli())} – ${formatDate(it.bookingEnd.toEpochMilli())}",
                    status = "",
                )
            }
        }

    fun onOtherLotteryClick(id: String) = navigate(OwnerRoutes.waitingList(id))

    fun onPreviousMonth() {
        if (month == 1) { month = 12; year-- } else month--
    }

    fun onNextMonth() {
        if (month == 12) { month = 1; year++ } else month++
    }

    fun onBackClick() = back()
    fun onEditClick() = navigate(OwnerRoutes.editCampsite(campsiteId))
    fun dismissNotice() { notice = null }

    fun onLotteryClick() {
        val lottery = owner.lotteryFor(campsiteId)
        navigate(
            if (lottery != null) OwnerRoutes.waitingList(lottery.id)
            else OwnerRoutes.createLottery(campsiteId)
        )
    }

    /** Saves the QR code to the gallery. */
    fun onDownloadQrClick() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            notice = "Saving to the gallery needs Android 10 or newer."
            return
        }
        scope.launch {
            val saved = QrCode.saveToGallery(appContext, qrBitmap, "lottcamp-campsite-$campsiteId")
            notice = if (saved) "QR code saved to your gallery (Pictures/LottCamp)."
            else "Couldn't save the QR code."
        }
    }
}