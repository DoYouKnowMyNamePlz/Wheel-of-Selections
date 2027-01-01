package com.spinwheel.names.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.spinwheel.names.model.MAX_REPEATS
import com.spinwheel.names.model.WheelEntry
import com.spinwheel.names.model.nextUnusedColor
import com.spinwheel.names.model.readableTextColor
import com.spinwheel.names.model.totalSlices

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NameEditorSheet(
    entries: List<WheelEntry>,
    onAddOrUpdate: (String, Int, Int) -> Unit,
    onUpdateCount: (String, Int) -> Unit,
    onUpdateColor: (String, Int) -> Unit,
    onRename: (String, String) -> Unit,
    onRemove: (String) -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var nameInput by remember { mutableStateOf("") }
    var newCount by remember { mutableIntStateOf(1) }
    var newColor by remember { mutableIntStateOf(nextUnusedColor(entries)) }
    var colorPickerTarget by remember { mutableStateOf<ColorTarget?>(null) }
    var renameTarget by remember { mutableStateOf<WheelEntry?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    val keyboard = LocalSoftwareKeyboardController.current

    val existing = entries.firstOrNull { it.name.equals(nameInput.trim(), ignoreCase = true) }
    val canSubmit = nameInput.trim().isNotEmpty()

    fun submit() {
        if (!canSubmit) return
        onAddOrUpdate(nameInput.trim(), newCount, if (existing != null) existing.color else newColor)
        nameInput = ""
        newCount = 1
        newColor = nextUnusedColor(entries + WheelEntry("__new__", newColor, 1))
        keyboard?.hide()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Names & Colors", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "${entries.size} ${if (entries.size == 1) "name" else "names"} · ${entries.totalSlices()} slices",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Name") },
                        placeholder = { Text("e.g. George") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Words,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(onDone = { submit() }),
                    )
                    if (existing != null) {
                        Text(
                            text = "${existing.name} is already on the wheel — adding updates its copies and color.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            "Copies",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        RepeatStepper(count = newCount, onCountChange = { newCount = it })
                        ColorSwatch(
                            color = existing?.color ?: newColor,
                            onClick = {
                                colorPickerTarget = ColorTarget.NewEntry(existing?.color ?: newColor)
                            },
                        )
                        Button(
                            onClick = { submit() },
                            enabled = canSubmit,
                            modifier = Modifier.height(40.dp),
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (existing != null) "Update" else "Add")
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "ON THE WHEEL",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                if (entries.isNotEmpty()) {
                    TextButton(onClick = { confirmClear = true }) {
                        Text("Clear all", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
            HorizontalDivider()

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            ) {
                items(entries, key = { it.name }) { entry ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ColorSwatch(
                            color = entry.color,
                            onClick = { colorPickerTarget = ColorTarget.Existing(entry.name, entry.color) },
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = entry.name,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                            modifier = Modifier
                                .weight(1f)
                                .clickable { renameTarget = entry },
                            maxLines = 1,
                        )
                        IconButton(onClick = { renameTarget = entry }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Default.Edit, contentDescription = "Rename ${entry.name}", modifier = Modifier.size(18.dp))
                        }
                        RepeatStepper(
                            count = entry.count,
                            onCountChange = { onUpdateCount(entry.name, it) },
                        )
                        IconButton(onClick = { onRemove(entry.name) }, modifier = Modifier.size(34.dp)) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = "Remove ${entry.name}",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    HorizontalDivider(thickness = 0.5.dp)
                }
                if (entries.isEmpty()) {
                    item {
                        Text(
                            text = "No names yet. Add one above to get started.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
            }
            Text(
                text = "Each name can appear up to $MAX_REPEATS times. All copies of a name share its color.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
            )
        }
    }

    colorPickerTarget?.let { target ->
        ColorPickerDialog(
            initialColor = target.color,
            title = "Color for ${target.label}",
            onSelect = { chosen ->
                when (target) {
                    is ColorTarget.NewEntry -> {
                        newColor = chosen
                        existing?.let { onUpdateColor(it.name, chosen) }
                    }
                    is ColorTarget.Existing -> onUpdateColor(target.name, chosen)
                }
            },
            onDismiss = { colorPickerTarget = null },
        )
    }

    renameTarget?.let { entry ->
        var renameInput by remember(entry.name) { mutableStateOf(entry.name) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename") },
            text = {
                OutlinedTextField(
                    value = renameInput,
                    onValueChange = { renameInput = it },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (renameInput.trim().isNotEmpty()) onRename(entry.name, renameInput.trim())
                    renameTarget = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Cancel") } },
        )
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear all names?") },
            text = { Text("This removes every name from the current wheel.") },
            confirmButton = {
                TextButton(onClick = { onClearAll(); confirmClear = false }) {
                    Text("Clear", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } },
        )
    }
}

private sealed interface ColorTarget {
    val color: Int
    val label: String
    data class NewEntry(override val color: Int) : ColorTarget {
        override val label = "this name"
    }
    data class Existing(val name: String, override val color: Int) : ColorTarget {
        override val label = name
    }
}

@Composable
private fun ColorSwatch(color: Int, onClick: () -> Unit) {
    Surface(
        shape = CircleShape,
        border = androidx.compose.foundation.BorderStroke(2.dp, Color(0x33000000)),
        onClick = onClick,
        modifier = Modifier.size(36.dp),
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(Color(color)),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(readableTextColor(color).copy(alpha = 0.55f)),
            )
        }
    }
}
