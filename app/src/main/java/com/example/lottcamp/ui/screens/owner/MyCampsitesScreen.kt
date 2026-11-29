package com.example.lottcamp.ui.screens.owner

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.lottcamp.domain.Campsite
import com.example.lottcamp.domain.UserRole
import com.example.lottcamp.ui.components.AppButton
import com.example.lottcamp.ui.components.AppCampsiteThumbnail
import com.example.lottcamp.ui.components.AppDivider
import com.example.lottcamp.ui.components.AppHeader
import com.example.lottcamp.ui.components.AppListRow
import com.example.lottcamp.ui.components.AppMutedText
import com.example.lottcamp.ui.components.AppSectionTitle
import com.example.lottcamp.ui.theme.LottCampTheme

@Composable
fun MyCampsiteScreen(
    campsites: List<Campsite>,
    subtitle: (Campsite) -> String,
    image: @Composable (String) -> Unit,
    role: UserRole,
    availableRoles: List<UserRole>,
    onRoleSelected: (UserRole) -> Unit,
    onRegisterClick: () -> Unit,
    onCampsiteClick: (Campsite) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(start = 16.dp, end = 16.dp, top = 16.dp)
    ) {
        AppHeader(role, availableRoles, onRoleSelected)

        Spacer(Modifier.height(20.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            AppSectionTitle("My campsites")
            AppMutedText("${campsites.size} listings", style = MaterialTheme.typography.bodyMedium)
        }

        Spacer(Modifier.height(20.dp))

        if (campsites.isEmpty()) {
            Column(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    Icons.Outlined.Home,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(64.dp),
                )
                AppMutedText("You have no campsites", style = MaterialTheme.typography.bodyMedium)
            }
        } else {
            LazyColumn(modifier = Modifier.weight(1f)) {
                items(campsites, key = { it.id }) { campsite ->
                    AppListRow(
                        title = campsite.name,
                        subtitle = subtitle(campsite),
                        leading = { AppCampsiteThumbnail(imageId = campsite.imageId, image = image) },
                        onClick = { onCampsiteClick(campsite) },
                    )
                    AppDivider(spacing = 8.dp)
                }
            }
        }

        AppButton(
            text = "Register campsite",
            onClick = onRegisterClick,
            modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp)
        )
    }
}

@Preview(showBackground = true)
@Composable
fun MyCampsiteScreenPreview() {
    LottCampTheme {
        MyCampsiteScreen(
            campsites = listOf(
                Campsite("1", "owner1", "Pine Ridge Camp", "Hinton, AB", maxOccupancy = 6, pricePerNight = 50.0),
                Campsite("2", "owner1", "Bow Valley Retreat", "Canmore, AB", maxOccupancy = 6, pricePerNight = 50.0),
                Campsite("3", "owner1", "Meadow Ridge", "Banff, AB", maxOccupancy = 6, pricePerNight = 50.0),
            ),
            subtitle = { "${it.locationName} · Published" },
            image = {},
            role = UserRole.OWNER,
            availableRoles = UserRole.entries,
            onRoleSelected = {},
            onRegisterClick = {},
            onCampsiteClick = {},
            modifier = Modifier.background(MaterialTheme.colorScheme.background),
        )
    }
}