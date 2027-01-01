package com.spinwheel.names.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.spinwheel.names.model.SavedWheel
import com.spinwheel.names.model.totalSlices

@Composable
fun WheelsDialog(
    wheels: List<SavedWheel>,
    activeWheelId: String,
    onLoad: (String) -> Unit,
    onCreate: (String) -> Unit,
    onDuplicate: (String) -> Unit,
    onRename: (String, String) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var newTitle by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<SavedWheel?>(null) }
    var deleteTarget by remember { mutableStateOf<SavedWheel?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Saved Wheels") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Switch between saved wheels or create a new one.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newTitle,
                        onValueChange = { newTitle = it },
                        label = { Text("New wheel name") },
                        placeholder = { Text("e.g. Friday Game Night") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onCreate(newTitle.trim().ifBlank { "Wheel ${wheels.size + 1}" })
                            newTitle = ""
                        },
                        modifier = Modifier.height(56.dp),
                    ) {
                        Text("Create")
                    }
                }
                TextButton(onClick = { onDuplicate(newTitle.trim().ifBlank { "Copy" }) }) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Duplicate current wheel")
                }
                Spacer(Modifier.height(6.dp))
                HorizontalDivider()
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    contentPadding = PaddingValues(vertical = 4.dp),
                ) {
                    items(wheels, key = { it.id }) { wheel ->
                        val isActive = wheel.id == activeWheelId
                        Surface(
                            color = if (isActive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp)
                                .clickable { onLoad(wheel.id) },
                            shape = MaterialTheme.shapes.small,
                            tonalElevation = if (isActive) 0.dp else 1.dp,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        wheel.title,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                    )
                                    Text(
                                        "${wheel.entries.size} ${if (wheel.entries.size == 1) "name" else "names"} · " +
                                            "${wheel.entries.totalSlices()} ${if (wheel.entries.totalSlices() == 1) "slice" else "slices"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (isActive) {
                                    Icon(
                                        Icons.Default.Check,
                                        contentDescription = "Current wheel",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                IconButton(
                                    onClick = { renameTarget = wheel },
                                    modifier = Modifier.size(34.dp),
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "Rename ${wheel.title}", modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = { deleteTarget = wheel },
                                    enabled = wheels.size > 1,
                                    modifier = Modifier.size(34.dp),
                                ) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = "Delete ${wheel.title}",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )

    renameTarget?.let { wheel ->
        var renameInput by remember(wheel.id) { mutableStateOf(wheel.title) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename wheel") },
            text = {
                OutlinedTextField(
                    value = renameInput,
                    onValueChange = { renameInput = it },
                    label = { Text("Wheel name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (renameInput.trim().isNotEmpty()) onRename(wheel.id, renameInput.trim())
                    renameTarget = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Cancel") } },
        )
    }

    deleteTarget?.let { wheel ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete \"${wheel.title}\"?") },
            text = { Text("This saved wheel will be permanently removed.") },
            confirmButton = {
                TextButton(onClick = { onDelete(wheel.id); deleteTarget = null }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancel") } },
        )
    }
}
