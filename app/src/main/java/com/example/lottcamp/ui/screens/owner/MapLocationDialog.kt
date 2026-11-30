package com.example.lottcamp.ui.screens.owner

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.lottcamp.ui.components.AppButtonVariant
import com.example.lottcamp.ui.components.AppDialog
import com.example.lottcamp.ui.components.AppTextField
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager

/** Dialog where the owner types the campsite's coordinates. */
@Composable
fun MapLocationDialog(
    latitude: String,
    onLatitudeChange: (String) -> Unit,
    longitude: String,
    onLongitudeChange: (String) -> Unit,
    error: String?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    // Finish typing in this dialog before it closes, so pending keyboard text can't move to another field
    val focusManager = LocalFocusManager.current
    AppDialog(
        title = "Map location",
        message = "In Google Maps, long-press your campsite and copy the two numbers shown.",
        dismissText = "Cancel",
        onDismiss = { focusManager.clearFocus(); onDismiss() },
        confirmText = "Save",
        onConfirm = { focusManager.clearFocus(); onConfirm() },
        confirmVariant = AppButtonVariant.Primary,
    ) {
        Spacer(Modifier.height(8.dp))
        AppTextField(
            value = latitude,
            onValueChange = onLatitudeChange,
            label = "Latitude",
            placeholder = "e.g. 53.4129",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
        )
        Spacer(Modifier.height(8.dp))
        AppTextField(
            value = longitude,
            onValueChange = onLongitudeChange,
            label = "Longitude",
            placeholder = "e.g. -117.5895",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
        )
        error?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
        }
    }
}
