package com.example.lottcamp.ui.screens.entrant

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.lottcamp.controller.EntrantMessagesController
import com.example.lottcamp.ui.components.AppAvatar
import com.example.lottcamp.ui.components.AppDivider
import com.example.lottcamp.ui.components.AppListRow
import com.example.lottcamp.ui.components.AppMutedText
import com.example.lottcamp.ui.components.AppSearchBar

/** Entrant inbox: one thread per reservation with the campsite owner. */
@Composable
fun EntrantMessagesScreen(controller: EntrantMessagesController, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(16.dp))
        Text(
            text = "Messages",
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(Modifier.height(16.dp))
        AppSearchBar(
            query = controller.query,
            onQueryChange = controller::onQueryChange,
            placeholder = "Search messages",
        )
        Spacer(Modifier.height(16.dp))

        val rows = controller.shownRows
        when {
            controller.isLoading -> Box(Modifier.fillMaxWidth().weight(1f), Alignment.Center) {
                CircularProgressIndicator()
            }
            rows.isEmpty() -> AppMutedText("No messages yet")
            else -> LazyColumn(Modifier.weight(1f)) {
                itemsIndexed(rows, key = { _, row -> row.reservationId }) { index, row ->
                    if (index > 0) AppDivider(spacing = 12.dp)
                    AppListRow(
                        title = row.thread.otherName,
                        subtitle = row.subtitle,
                        onClick = { controller.onThreadClick(row) },
                    ) { AppAvatar(row.thread.otherName) }
                }
            }
        }
    }
}
