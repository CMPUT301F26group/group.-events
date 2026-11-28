package com.example.lottcamp.ui.screens.entrant

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.lottcamp.controller.ReserveStayController
import com.example.lottcamp.ui.components.AppButton
import com.example.lottcamp.ui.components.AppButtonVariant
import com.example.lottcamp.ui.components.AppCalendar
import com.example.lottcamp.ui.components.AppChipRow
import com.example.lottcamp.ui.components.AppDialog
import com.example.lottcamp.ui.components.AppInfoRow
import com.example.lottcamp.ui.components.AppTopBar
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val monthDayFormatter = DateTimeFormatter.ofPattern("MMM d", Locale.US)
private val monthDayYearFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)

/** Formats a stay as "May 8 – May 10, 2027". */
internal fun formatStayRange(checkIn: LocalDate, checkOut: LocalDate): String =
    "${checkIn.format(monthDayFormatter)} – ${checkOut.format(monthDayYearFormatter)}"

/** Formats [amount] as "$130" when whole, otherwise with two decimals. */
internal fun formatMoney(amount: Double): String =
    if (amount % 1.0 == 0.0) "\$${amount.toLong()}" else "\$%.2f".format(Locale.US, amount)

/** Formats a stay total like "$130 · 2 nights". */
internal fun formatTotal(amount: Double, nights: Int): String =
    "${formatMoney(amount)} · $nights ${if (nights == 1) "night" else "nights"}"

/**
 * Reserve-your-stay screen where a winner picks nights, party size, and agrees to the rules,
 * backed by [ReserveStayController].
 *
 * @param controller Controller owning the selection and reserve actions.
 * @param modifier Applied to the whole screen.
 */
@Composable
fun ReserveStayScreen(
    controller: ReserveStayController,
    modifier: Modifier = Modifier,
) {
    val campsite = controller.selectedCampsite
    val selection = controller.selection

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        AppTopBar("Reserve your stay", controller::onBackClick)

        controller.error?.let { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }

        if (campsite != null) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionLabel("CAMPSITE")
                    AppChipRow(
                        labels = controller.campsites.map { it.name },
                        selected = controller.campsites.indexOfFirst { it.id == campsite.id },
                        onSelect = { controller.onCampsiteSelect(controller.campsites[it].id) },
                    )
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        AppCalendar(
                            year = controller.displayedYearMonth.year,
                            month = controller.displayedYearMonth.monthValue,
                            bookedDays = controller.selectedDaysInMonth,
                            availableDays = controller.availableDaysInMonth,
                            disabledDays = controller.takenDaysInMonth,
                            onPreviousMonth = controller::onPreviousMonth,
                            onNextMonth = controller::onNextMonth,
                            onDayClick = controller::onDayClick,
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                        val checkIn = selection.checkIn
                        val checkOut = selection.checkOut
                        AppInfoRow(
                            label = "Dates",
                            value = if (selection.isComplete && checkIn != null && checkOut != null) {
                                formatStayRange(checkIn, checkOut)
                            } else {
                                "Pick your nights"
                            },
                        )
                        AppInfoRow(
                            label = "Total",
                            value = if (selection.isComplete) {
                                formatTotal(controller.totalPrice, selection.nights)
                            } else {
                                "-"
                            },
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionLabel("GUESTS - Up to ${campsite.maxOccupancy}")
                    GuestStepper(
                        guests = controller.guests,
                        maxGuests = campsite.maxOccupancy,
                        onChange = controller::onGuestsChange,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable(onClick = controller::onViewRulesClick),
                ) {
                    Text(
                        text = "View rules and cancellation policy",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                AppButton(
                    text = "Decline",
                    onClick = controller::onDeclineClick,
                    modifier = Modifier.weight(1f),
                    variant = AppButtonVariant.Secondary,
                )
                AppButton(
                    text = "Reserve",
                    onClick = controller::onReserveClick,
                    modifier = Modifier.weight(1f),
                    enabled = controller.canReserve,
                )
            }
        }
    }

    if (controller.showRules) {
        AppDialog(
            title = "Rules and cancellation policy",
            message = campsite?.rulesAndPolicy?.takeIf { it.isNotBlank() }
                ?: "This campsite hasn't posted rules yet.",
            dismissText = "Close",
            onDismiss = controller::dismissRules,
            confirmText = "I agree",
            onConfirm = controller::onAgreeToRules,
        )
    }

    if (controller.showDeclineDialog) {
        AppDialog(
            title = "Decline reservation?",
            message = "You'll give up your spot and the next entrant on the waiting list " +
                    "may be offered it.",
            dismissText = "Keep it",
            onDismiss = controller::dismissDeclineDialog,
            confirmText = "Decline",
            onConfirm = controller::confirmDecline,
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun GuestStepper(
    guests: Int,
    maxGuests: Int,
    onChange: (Int) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(
            onClick = { onChange(guests - 1) },
            modifier = Modifier.size(32.dp),
            enabled = guests > 1,
        ) {
            Icon(Icons.Filled.Remove, contentDescription = "Fewer guests", modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(16.dp))
        Text(
            text = guests.toString(),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(Modifier.width(16.dp))
        IconButton(
            onClick = { onChange(guests + 1) },
            modifier = Modifier.size(32.dp),
            enabled = guests < maxGuests,
        ) {
            Icon(Icons.Filled.Add, contentDescription = "More guests", modifier = Modifier.size(18.dp))
        }
    }
}
