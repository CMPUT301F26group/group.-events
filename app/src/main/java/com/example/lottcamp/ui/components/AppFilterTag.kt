package com.example.lottcamp.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.lottcamp.ui.theme.LocalAccessibilityController

/**
 * Pill-shaped tag showing a currently applied filter.
 *
 * Used under the search bar to summarize filters such as location, dates and guest count.
 * The tag is only tappable when [onClick] is provided, and then shows an X to signal it can be removed.
 *
 * @param text Label shown inside the tag.
 * @param modifier Applied to the tag itself.
 * @param onClick Invoked when the tag is pressed, for example to reopen the filter. Null makes the tag display-only.
 */
@Composable
fun AppFilterTag(
    text: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val buttonScale = LocalAccessibilityController.current.settings.buttonSize.buttonScale
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary)
            .then(
                if (onClick != null) {
                    Modifier.clickable(role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                }
            )
            .padding(
                horizontal = 16.dp * buttonScale.coerceAtMost(1.2f),
                vertical = 8.dp * buttonScale,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onPrimary,
        )
        if (onClick != null) {
            Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = "Remove filter",
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(16.dp * buttonScale),
            )
        }
    }
}