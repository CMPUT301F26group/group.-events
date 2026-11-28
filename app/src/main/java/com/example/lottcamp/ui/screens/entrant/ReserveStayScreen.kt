package com.example.lottcamp.ui.screens.entrant

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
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
import com.example.lottcamp.domain.Campsite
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
    val checkIn = selection.checkIn
    val checkOut = selection.checkOut

    if (campsite == null) {
        Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            AppTopBar("Reserve your stay", controller::onBackClick)
            controller.error?.let { ErrorText(it) }
        }
    } else {
        ReserveStayLayout(
            title = "Reserve your stay",
            onBack = controller::onBackClick,
            error = controller.error,
            campsiteNames = controller.campsites.map { it.name },
            selectedCampsite = controller.campsites.indexOfFirst { it.id == campsite.id },
            onCampsiteSelect = { controller.onCampsiteSelect(controller.campsites[it].id) },
            year = controller.displayedYearMonth.year,
            month = controller.displayedYearMonth.monthValue,
            bookedDays = controller.selectedDaysInMonth,
            availableDays = controller.availableDaysInMonth,
            disabledDays = controller.takenDaysInMonth,
            onPreviousMonth = controller::onPreviousMonth,
            onNextMonth = controller::onNextMonth,
            onDayClick = controller::onDayClick,
            datesText = if (selection.isComplete && checkIn != null && checkOut != null) {
                formatStayRange(checkIn, checkOut)
            } else {
                "Pick your nights"
            },
            totalText = if (selection.isComplete) {
                formatTotal(controller.totalPrice, selection.nights)
            } else {
                "-"
            },
            guests = controller.guests,
            maxGuests = campsite.maxOccupancy,
            onGuestsChange = controller::onGuestsChange,
            guestsEnabled = true,
            onViewRules = controller::onViewRulesClick,
            modifier = modifier,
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

    if (controller.showRules) {
        AppDialog(
            title = "Rules and cancellation policy",
            message = rulesMessage(campsite),
            dismissText = "Close",
            onDismiss = controller::dismissRules,
            confirmText = "I agree",
            onConfirm = controller::onAgreeToRules,
            confirmVariant = AppButtonVariant.Primary,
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

/** Rules text of [campsite], or a placeholder when it has none. */
internal fun rulesMessage(campsite: Campsite?): String =
    campsite?.rulesAndPolicy?.takeIf { it.isNotBlank() } ?: "This campsite hasn't posted rules yet."

/**
 * Stateless reserve-style page: campsite chips, calendar, dates and total, guest stepper, rules link
 * and a bottom action row.
 *
 * @param title Top bar title.
 * @param onBack Called when the top bar back button is tapped.
 * @param error Error message shown under the top bar, or null.
 * @param campsiteNames Labels of the campsite chips.
 * @param selectedCampsite Index of the selected chip.
 * @param onCampsiteSelect Called with the index of a tapped chip.
 * @param year Year shown by the calendar.
 * @param month Month (1-12) shown by the calendar.
 * @param bookedDays Days of the month drawn as booked or selected.
 * @param availableDays Days of the month that can be picked.
 * @param disabledDays Days of the month that are unavailable.
 * @param onPreviousMonth Called when the previous-month arrow is tapped.
 * @param onNextMonth Called when the next-month arrow is tapped.
 * @param onDayClick Called with the day of month that was tapped.
 * @param datesText Value of the Dates row.
 * @param totalText Value of the Total row.
 * @param guests Current party size.
 * @param maxGuests Largest allowed party size.
 * @param onGuestsChange Called with the requested party size.
 * @param guestsEnabled Whether the guest stepper can be used.
 * @param onViewRules Called when the rules link is tapped.
 * @param modifier Applied to the whole page.
 * @param actions Buttons placed in the bottom row.
 */
@Composable
internal fun ReserveStayLayout(
    title: String,
    onBack: () -> Unit,
    error: String?,
    campsiteNames: List<String>,
    selectedCampsite: Int,
    onCampsiteSelect: (Int) -> Unit,
    year: Int,
    month: Int,
    bookedDays: Set<Int>,
    availableDays: Set<Int>,
    disabledDays: Set<Int>,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onDayClick: (Int) -> Unit,
    datesText: String,
    totalText: String,
    guests: Int,
    maxGuests: Int,
    onGuestsChange: (Int) -> Unit,
    guestsEnabled: Boolean,
    onViewRules: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        AppTopBar(title, onBack)

        error?.let { ErrorText(it) }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel("CAMPSITE")
                AppChipRow(labels = campsiteNames, selected = selectedCampsite, onSelect = onCampsiteSelect)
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
                        year = year,
                        month = month,
                        bookedDays = bookedDays,
                        availableDays = availableDays,
                        disabledDays = disabledDays,
                        onPreviousMonth = onPreviousMonth,
                        onNextMonth = onNextMonth,
                        onDayClick = onDayClick,
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                    AppInfoRow(label = "Dates", value = datesText)
                    AppInfoRow(label = "Total", value = totalText)
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel("GUESTS - Up to $maxGuests")
                GuestStepper(
                    guests = guests,
                    maxGuests = maxGuests,
                    onChange = onGuestsChange,
                    enabled = guestsEnabled,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.clickable(onClick = onViewRules),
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
            content = actions,
        )
    }
}

@Composable
private fun ErrorText(message: String) {
    Text(
        text = message,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.error,
        modifier = Modifier.padding(horizontal = 16.dp),
    )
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
    enabled: Boolean = true,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(
            onClick = { onChange(guests - 1) },
            modifier = Modifier.size(32.dp),
            enabled = enabled && guests > 1,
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
            enabled = enabled && guests < maxGuests,
        ) {
            Icon(Icons.Filled.Add, contentDescription = "More guests", modifier = Modifier.size(18.dp))
        }
    }
}
