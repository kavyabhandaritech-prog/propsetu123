package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.PropertyEntity
import com.example.ui.components.AppSpacing
import com.example.ui.components.PropertyGridCard
import com.example.ui.components.SimpleEmptyState

@Composable
fun SavedListingsScreen(
    properties: List<PropertyEntity>,
    savedIds: List<String>,
    compareIds: List<String>,
    showSqMeters: Boolean,
    isGuest: Boolean,
    onOpenProperty: (String) -> Unit,
    onToggleSave: (String) -> Unit,
    onToggleCompare: (String) -> Unit,
    onBrowseHomes: () -> Unit,
    onOpenWorkspace: () -> Unit,
    onSignInClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val savedProperties = properties.filter { it.id in savedIds }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(AppSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
    ) {
        item {
            Text(
                text = "Saved flats",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        }

        if (isGuest) {
            item {
                SimpleEmptyState(
                    icon = Icons.Outlined.BookmarkBorder,
                    title = "Sign in to save flats",
                    subtitle = "Keep your favourite flats, rooms and PGs synced across devices.",
                    actionLabel = "Sign in",
                    onAction = onSignInClick,
                    modifier = Modifier.testTag("saved_guest_empty")
                )
            }
        } else if (savedProperties.isEmpty()) {
            item {
                SimpleEmptyState(
                    icon = Icons.Outlined.BookmarkBorder,
                    title = "No saved flats yet",
                    subtitle = "Tap the bookmark icon on any flat to keep it here for later.",
                    actionLabel = "Browse flats",
                    onAction = onBrowseHomes,
                    modifier = Modifier.testTag("saved_empty_state")
                )
            }
        } else {
            items(savedProperties, key = { it.id }) { prop ->
                PropertyGridCard(
                    property = prop,
                    showSqMeters = showSqMeters,
                    isSaved = true,
                    isCompared = prop.id in compareIds,
                    onClick = { onOpenProperty(prop.id) },
                    onToggleSave = { onToggleSave(prop.id) },
                    onToggleCompare = { onToggleCompare(prop.id) }
                )
            }
        }

        if (!isGuest) {
            item {
                Spacer(Modifier.height(AppSpacing.sm))
                OutlinedButton(
                    onClick = onOpenWorkspace,
                    shape = AppSpacing.cardShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("saved_open_workspace_button")
                ) {
                    Icon(Icons.Outlined.Dashboard, contentDescription = null)
                    Text("  Open my dashboard", modifier = Modifier.padding(start = 4.dp))
                }
            }
        }
    }
}
