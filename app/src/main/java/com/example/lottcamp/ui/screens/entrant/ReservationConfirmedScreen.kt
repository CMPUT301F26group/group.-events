package com.example.lottcamp.ui.screens.entrant

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.lottcamp.controller.ReservationConfirmedController
import com.example.lottcamp.ui.components.AppButton
import com.example.lottcamp.ui.components.AppDialog
import com.example.lottcamp.ui.components.AppInfoRow
import com.example.lottcamp.ui.components.AppTopBar

/**
 * Confirmation shown after a winner reserves a stay, or the summary after a booking is cancelled,
 * backed by [ReservationConfirmedController].
 *
 * @param controller Controller owning the reservation and campsite.
 * @param modifier Applied to the whole screen.
 */
@Composable
fun ReservationConfirmedScreen(
    controller: ReservationConfirmedController,
    modifier: Modifier = Modifier,
) {
    val reservation = controller.reservation
    val campsite = controller.campsite
    val cancelled = controller.isCancelled

    CsvNoticeDialog(controller.notice, controller::dismissNotice)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        AppTopBar(
            if (cancelled) "Reservation cancelled" else "Reservation confirmed",
            controller::onViewBookingsClick,
        )

        if (reservation == null) {
            LoadingOrError(controller.error)
            return
        }

        Column(modifier = Modifier.weight(1f).fillMaxWidth().padding(16.dp)) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(40.dp),
                    )

                    Text(
                        text = if (cancelled) "Booking cancelled" else "You're all set!",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                    )

                    Text(
                        text = listOfNotNull(
                            campsite?.name,
                            campsite?.locationName?.takeIf { it.isNotBlank() },
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )

                    AppInfoRow("Dates", formatStayRange(reservation.checkIn, reservation.checkOut))
                    AppInfoRow("Guests", reservation.guests.toString())
                    AppInfoRow(
                        if (cancelled) "Refund" else "Total",
                        formatTotal(controller.totalPrice, reservation.nights),
                    )
                    AppInfoRow("Reservation ID", reservation.id)
                }
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AppButton(
                text = "Download CSV",
                onClick = controller::onDownloadCsvClick,
                modifier = Modifier.fillMaxWidth(),
            )
            AppButton(
                text = "View my bookings",
                onClick = controller::onViewBookingsClick,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/**
 * Read-only view of an existing reservation that looks like the reserve page, backed by
 * [ReservationConfirmedController]. Offers a Download CSV button and the campsite rules.
 *
 * @param controller Controller owning the reservation and campsite.
 * @param modifier Applied to the whole screen.
 */
@Composable
fun ReservationDetailsScreen(
    controller: ReservationConfirmedController,
    modifier: Modifier = Modifier,
) {
    val reservation = controller.reservation
    val campsite = controller.campsite

    CsvNoticeDialog(controller.notice, controller::dismissNotice)

    if (reservation == null || campsite == null) {
        Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            AppTopBar("Your reservation", controller::onViewBookingsClick)
            LoadingOrError(controller.error)
        }
    } else {
        ReserveStayLayout(
            title = "Your reservation",
            onBack = controller::onViewBookingsClick,
            error = null,
            campsiteNames = listOf(campsite.name),
            selectedCampsite = 0,
            onCampsiteSelect = {},
            year = controller.displayedYearMonth.year,
            month = controller.displayedYearMonth.monthValue,
            bookedDays = controller.bookedDaysInMonth,
            availableDays = emptySet(),
            disabledDays = emptySet(),
            onPreviousMonth = controller::onPreviousMonth,
            onNextMonth = controller::onNextMonth,
            onDayClick = {},
            datesText = formatStayRange(reservation.checkIn, reservation.checkOut),
            totalText = formatTotal(controller.totalPrice, reservation.nights),
            guests = reservation.guests,
            maxGuests = campsite.maxOccupancy,
            onGuestsChange = {},
            guestsEnabled = false,
            onViewRules = controller::onViewRulesClick,
            modifier = modifier,
        ) {
            AppButton(
                text = "Download CSV",
                onClick = controller::onDownloadCsvClick,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    if (controller.showRules) {
        AppDialog(
            title = "Rules and cancellation policy",
            message = rulesMessage(campsite),
            dismissText = "Close",
            onDismiss = controller::dismissRules,
            confirmText = "OK",
            onConfirm = controller::dismissRules,
        )
    }
}

/** Spinner while loading, or [error] in the error colour once loading failed. */
@Composable
private fun LoadingOrError(error: String?) {
    Box(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (error == null) {
            CircularProgressIndicator()
        } else {
            Text(
                text = error,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** Dialog showing the CSV save result [notice]; hidden when it is null. */
@Composable
private fun CsvNoticeDialog(notice: String?, onDismiss: () -> Unit) {
    notice?.let {
        AlertDialog(
            onDismissRequest = onDismiss,
            confirmButton = { TextButton(onClick = onDismiss) { Text("OK") } },
            title = { Text("CSV") },
            text = { Text(it) },
        )
    }
}
