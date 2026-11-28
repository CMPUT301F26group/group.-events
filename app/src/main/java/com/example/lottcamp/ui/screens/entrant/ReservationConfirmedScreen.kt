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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.lottcamp.controller.ReservationConfirmedController
import com.example.lottcamp.ui.components.AppButton
import com.example.lottcamp.ui.components.AppInfoRow
import com.example.lottcamp.ui.components.AppTopBar

/**
 * Confirmation shown after a winner reserves a stay, backed by [ReservationConfirmedController].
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

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        AppTopBar("Reservation confirmed", controller::onViewBookingsClick)

        if (reservation == null) {
            Box(
                modifier = Modifier.fillMaxSize().padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                val message = controller.error
                if (message == null) {
                    CircularProgressIndicator()
                } else {
                    Text(
                        text = message,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center,
                    )
                }
            }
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
                        text = "You're all set!",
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
                    AppInfoRow("Total", formatTotal(controller.totalPrice, reservation.nights))
                    AppInfoRow("Reservation ID", reservation.id)
                }
            }
        }

        AppButton(
            text = "View my bookings",
            onClick = controller::onViewBookingsClick,
            modifier = Modifier.fillMaxWidth().padding(16.dp),
        )
    }
}
