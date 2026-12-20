package com.lumina.gallery.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.lumina.gallery.data.MediaItem
import com.lumina.gallery.data.Person
import com.lumina.gallery.ui.MainViewModel
import com.lumina.gallery.ui.components.LocalHazeState
import com.lumina.gallery.ui.components.LuminaSubTopBar
import com.lumina.gallery.ui.components.TimelineMediaGrid
import com.lumina.gallery.ui.components.TopBarAction
import com.lumina.gallery.ui.theme.LocalAppSettings
import com.lumina.gallery.ui.theme.LocalLuminaColors
import dev.chrisbanes.haze.hazeSource

@Composable
fun CollectionScreen(
    title: String,
    subtitle: String?,
    items: List<MediaItem>,
    favorites: Set<Long>,
    selectedIds: Set<Long>,
    person: Person? = null,
    isTrash: Boolean = false,
    onBack: () -> Unit,
    onItemClick: (index: Int, item: MediaItem) -> Unit,
    onItemLongClick: (MediaItem) -> Unit,
    onColumnsChange: (Int) -> Unit,
    onPlaySlideshow: (() -> Unit)? = null,
    onRenamePerson: ((String) -> Unit)? = null,
    onHidePerson: (() -> Unit)? = null,
    onRestoreAllTrash: (() -> Unit)? = null,
) {
    val s = LocalAppSettings.current
    val c = LocalLuminaColors.current
    val hazeState = LocalHazeState.current
    val timeline = remember(items, s.groupBy) { MainViewModel.buildTimeline(items, s.groupBy) }
    var showRename by remember { mutableStateOf(false) }

    val topActions = buildList {
        if (person != null && onRenamePerson != null) {
            add(TopBarAction(Icons.Rounded.Edit, "Rename person") { showRename = true })
        }
        if (person != null && onHidePerson != null) {
            add(TopBarAction(Icons.Rounded.VisibilityOff, "Hide person", onClick = onHidePerson))
        }
        if (isTrash && items.isNotEmpty() && onRestoreAllTrash != null) {
            add(TopBarAction(Icons.Rounded.RestoreFromTrash, "Restore all", onClick = onRestoreAllTrash))
        }
        if (!isTrash && items.size >= 3 && onPlaySlideshow != null) {
            add(TopBarAction(Icons.Rounded.PlayArrow, "Play memory", tint = c.accent, onClick = onPlaySlideshow))
        }
    }

    Box(Modifier.fillMaxSize()) {
        val gridMod = if (hazeState != null) Modifier.fillMaxSize().hazeSource(hazeState) else Modifier.fillMaxSize()

        if (items.isEmpty()) {
            EmptyGalleryState(
                title = if (isTrash) "Trash is empty" else "Nothing here yet",
                subtitle = if (isTrash) "Items you move to Trash stay here for 30 days." else "No photos or videos match this collection.",
                modifier = gridMod,
            )
        } else {
            TimelineMediaGrid(
                timeline = timeline,
                favorites = favorites,
                selectedIds = selectedIds,
                onItemClick = onItemClick,
                onItemLongClick = onItemLongClick,
                onColumnsChange = onColumnsChange,
                contentPadding = PaddingValues(top = 112.dp, bottom = 100.dp),
                modifier = gridMod,
            )
        }

        LuminaSubTopBar(
            title = title,
            subtitle = subtitle ?: "${items.size} items",
            onBack = onBack,
            actions = topActions,
            modifier = Modifier.align(Alignment.TopCenter),
        )
    }

    if (showRename && person != null && onRenamePerson != null) {
        var name by remember(person.id) { mutableStateOf(person.name ?: "") }
        AlertDialog(
            onDismissRequest = { showRename = false },
            title = { Text("Name this person") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    placeholder = { Text("e.g. Alex") },
                )
            },
            confirmButton = {
                TextButton(onClick = { onRenamePerson(name); showRename = false }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showRename = false }) { Text("Cancel") }
            },
        )
    }
}
