package com.example.lottcamp.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog

/**
 * Dialog with a title, message, and two actions.
 *
 * Buttons wrap onto separate lines when they do not fit side by side.
 *
 * @param title Heading at the top of the dialog.
 * @param message Body text describing the decision. Hidden when blank.
 * @param dismissText Label for the secondary, dismissing button, or null for no dismiss button.
 * @param onDismiss Called by the dismiss button and by outside or back dismissal.
 * @param confirmText Label for the confirming button.
 * @param onConfirm Called when the confirming button is pressed.
 * @param confirmVariant Style of the confirming button. Danger by default for destructive actions.
 * @param content Extra content, such as fields, shown under the message.
 */
@Composable
fun AppDialog(
    title: String,
    message: String,
    dismissText: String?,
    onDismiss: () -> Unit,
    confirmText: String,
    onConfirm: () -> Unit,
    confirmVariant: AppButtonVariant = AppButtonVariant.Danger,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
            Column(modifier = Modifier.padding(24.dp)) {

                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                Spacer(Modifier.height(12.dp))

                if (message.isNotBlank()) {
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                content()

                Spacer(Modifier.height(24.dp))

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    dismissText?.let {
                        AppButton(
                            text = it,
                            onClick = onDismiss,
                            variant = AppButtonVariant.Secondary,
                        )
                    }
                    AppButton(
                        text = confirmText,
                        onClick = onConfirm,
                        variant = confirmVariant,
                    )
                }
            }
        }
    }
}

/**
 * [AppDialog] with a single OK button, for errors and notices. Shows nothing while [message] is null.
 *
 * @param message Text to show, or null to hide the dialog.
 * @param onDismiss Called by OK and by outside or back dismissal.
 * @param title Heading at the top of the dialog.
 */
@Composable
fun AppNoticeDialog(message: String?, onDismiss: () -> Unit, title: String = "Something went wrong") {
    message?.let {
        AppDialog(title, it, null, onDismiss, "OK", onDismiss, AppButtonVariant.Primary)
    }
}