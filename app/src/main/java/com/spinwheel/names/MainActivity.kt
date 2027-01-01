package com.spinwheel.names

import android.os.Bundle
import android.widget.Toast
import androidx.core.view.WindowCompat
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spinwheel.names.data.AppState
import com.spinwheel.names.data.ThemeMode
import com.spinwheel.names.data.WheelRepository
import com.spinwheel.names.model.MAX_REPEATS
import com.spinwheel.names.model.SavedWheel
import com.spinwheel.names.model.SpinSegment
import com.spinwheel.names.model.WheelEntry
import com.spinwheel.names.model.readableTextColor
import com.spinwheel.names.model.toSegments
import com.spinwheel.names.model.totalSlices
import com.spinwheel.names.ui.ColorPickerDialog
import com.spinwheel.names.ui.NameEditorSheet
import com.spinwheel.names.ui.WheelView
import com.spinwheel.names.ui.WheelsDialog
import com.spinwheel.names.ui.computeTargetRotation
import com.spinwheel.names.ui.segmentAtPointer
import com.spinwheel.names.util.TickPlayer
import java.util.UUID
import kotlin.random.Random

private fun amoledDarkColorScheme() = darkColorScheme(
    primary = Color(0xFF7CC4F0),
    onPrimary = Color.Black,
    surface = Color.Black,
    surfaceDim = Color.Black,
    surfaceBright = Color(0xFF0D0D0D),
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color.Black,
    surfaceContainer = Color(0xFF0A0A0A),
    surfaceContainerHigh = Color(0xFF141414),
    surfaceContainerHighest = Color(0xFF1C1C1C),
    onSurface = Color.White,
    onSurfaceVariant = Color(0xFFB3B3B3),
    outline = Color(0xFF555555),
    outlineVariant = Color(0xFF333333),
    error = Color(0xFFFF6B6B),
)

class MainActivity : ComponentActivity() {
    private lateinit var repository: WheelRepository
    private var darkTheme by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        repository = WheelRepository(this)
        val initialState = repository.load()
        darkTheme = initialState.themeMode == ThemeMode.AMOLED_DARK
        setContent {
            MaterialTheme(colorScheme = if (darkTheme) amoledDarkColorScheme() else lightColorScheme()) {
                WheelApp(
                    initialState = initialState,
                    repository = repository,
                    darkTheme = darkTheme,
                    onToggleTheme = { darkTheme = !darkTheme },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WheelApp(
    initialState: AppState,
    repository: WheelRepository,
    darkTheme: Boolean,
    onToggleTheme: () -> Unit,
) {
    val context = LocalContext.current
    val tickPlayer = remember { TickPlayer(context) }
    val spinDurationMs = remember { tickPlayer.durationMs().coerceAtLeast(1000) }
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { tickPlayer.release() }
    }

    var wheels by remember { mutableStateOf(initialState.wheels) }
    var activeWheelId by remember { mutableStateOf(initialState.activeWheelId) }
    var draft by remember { mutableStateOf(initialState.draft) }
    var soundEnabled by remember { mutableStateOf(initialState.soundEnabled) }

    var showEditor by remember { mutableStateOf(false) }
    var showWheels by remember { mutableStateOf(false) }
    var showTitleEditor by remember { mutableStateOf(false) }
    var pendingSwitchId by remember { mutableStateOf<String?>(null) }
    var winner by remember { mutableStateOf<SpinSegment?>(null) }
    var spinActive by remember { mutableStateOf(false) }
    var pendingSegments by remember { mutableStateOf<List<SpinSegment>>(emptyList()) }
    var targetRotation by remember { mutableFloatStateOf(0f) }

    val segments = remember(draft.entries) { draft.entries.toSegments() }
    val savedCurrent = wheels.firstOrNull { it.id == activeWheelId }
    val isDirty = savedCurrent == null ||
        savedCurrent.title != draft.title ||
        savedCurrent.entries != draft.entries

    val rotation by animateFloatAsState(
        targetValue = targetRotation,
        animationSpec = tween(
            durationMillis = spinDurationMs,
            easing = CubicBezierEasing(0.10f, 0.82f, 0.14f, 1f),
        ),
        finishedListener = { finalAngle ->
            tickPlayer.stop()
            val idx = segmentAtPointer(finalAngle, pendingSegments.size)
            if (idx >= 0) winner = pendingSegments[idx]
            spinActive = false
        },
    )

    LaunchedEffect(draft) { repository.saveDraft(draft) }
    LaunchedEffect(wheels, activeWheelId) { repository.saveWheels(wheels, activeWheelId) }
    LaunchedEffect(soundEnabled) { repository.saveSound(soundEnabled) }
    LaunchedEffect(soundEnabled, spinActive) {
        if (spinActive && !soundEnabled) tickPlayer.stop()
    }
    LaunchedEffect(darkTheme) {
        repository.saveTheme(if (darkTheme) ThemeMode.AMOLED_DARK else ThemeMode.LIGHT)
        (context as? ComponentActivity)?.window?.let { window ->
            window.statusBarColor = (if (darkTheme) Color.Black else Color(0xFF2A82B8)).toArgb()
            window.navigationBarColor = (if (darkTheme) Color.Black else Color(0xFF163E5E)).toArgb()
            val insetsController = WindowCompat.getInsetsController(window, window.decorView)
            insetsController.isAppearanceLightStatusBars = !darkTheme
            insetsController.isAppearanceLightNavigationBars = false
        }
    }

    fun toast(message: String) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    fun saveCurrentWheel(): List<SavedWheel> {
        val updated = draft.copy(updatedAt = System.currentTimeMillis())
        draft = updated
        val next = if (wheels.any { it.id == updated.id }) {
            wheels.map { if (it.id == updated.id) updated else it }
        } else {
            wheels + updated
        }
        wheels = next
        return next
    }

    fun performSwitch(id: String) {
        val wheel = wheels.firstOrNull { it.id == id } ?: return
        activeWheelId = wheel.id
        draft = wheel
        winner = null
        pendingSwitchId = null
        showWheels = false
    }

    fun requestSwitch(id: String) {
        if (id == activeWheelId) {
            showWheels = false
            return
        }
        if (isDirty) pendingSwitchId = id else performSwitch(id)
    }

    fun startSpin() {
        if (spinActive || segments.isEmpty()) return
        winner = null
        pendingSegments = segments
        val winningIndex = Random.nextInt(segments.size)
        val turns = ((spinDurationMs / 800.0).toInt()).coerceAtLeast(8) + Random.nextInt(5)
        val jitter = (Random.nextFloat() - 0.5f) * 0.5f
        targetRotation = computeTargetRotation(rotation, winningIndex, segments.size, turns, jitter)
        if (soundEnabled) tickPlayer.start() else tickPlayer.stop()
        spinActive = true
    }

    fun addOrUpdateEntry(name: String, count: Int, color: Int) {
        val capped = count.coerceIn(1, MAX_REPEATS)
        val existingIndex = draft.entries.indexOfFirst { it.name.equals(name, ignoreCase = true) }
        val updated = if (existingIndex >= 0) {
            val old = draft.entries[existingIndex]
            draft.entries.toMutableList().also {
                it[existingIndex] = old.copy(name = name, count = capped, color = color)
            }
        } else {
            draft.entries + WheelEntry(name, color, capped)
        }
        draft = draft.copy(entries = updated)
        winner = null
    }

    Scaffold(
        containerColor = if (darkTheme) Color.Black else MaterialTheme.colorScheme.surface,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = if (darkTheme) Color.Black else Color(0xFF2A82B8),
                    titleContentColor = Color.White,
                    actionIconContentColor = Color.White,
                ),
                title = {
                    Row(
                        modifier = Modifier.clickableNoRipple { showWheels = true },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text("Wheel of Selections", fontSize = 11.sp, color = Color(0xB3FFFFFF))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    draft.title,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                )
                                Icon(
                                    Icons.Default.ArrowDropDown,
                                    contentDescription = "Choose wheel",
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { showTitleEditor = true }) {
                        Icon(Icons.Default.Edit, contentDescription = "Rename current wheel")
                    }
                    IconButton(onClick = onToggleTheme) {
                        Icon(
                            if (darkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                            contentDescription = if (darkTheme) "Switch to light mode" else "Switch to AMOLED dark mode",
                        )
                    }
                    IconButton(onClick = { soundEnabled = !soundEnabled }) {
                        Icon(
                            if (soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                            contentDescription = if (soundEnabled) "Mute tick sound" else "Enable tick sound",
                        )
                    }
                    TextButton(
                        onClick = {
                            saveCurrentWheel()
                            toast("Saved \"${draft.title}\"")
                        },
                        colors = ButtonDefaults.textButtonColors(contentColor = Color.White),
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isDirty) "Save*" else "Save")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(
                        if (darkTheme) {
                            Brush.linearGradient(listOf(Color.Black, Color.Black))
                        } else {
                            Brush.linearGradient(
                                colors = listOf(Color(0xFF2E8BC0), Color(0xFF1C6AA3)),
                                start = Offset.Zero,
                                end = Offset(0f, 1600f),
                            )
                        }
                    ),
                contentAlignment = Alignment.Center,
            ) {
                WheelView(
                    segments = segments,
                    rotation = rotation,
                    isSpinning = spinActive,
                    darkTheme = darkTheme,
                    onSpin = { startSpin() },
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilledTonalButton(
                        onClick = { showEditor = true },
                        enabled = !spinActive,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.List, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Names (${draft.entries.size})")
                    }
                    OutlinedButton(
                        onClick = { showWheels = true },
                        enabled = !spinActive,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Saved Wheels")
                    }
                }
                Text(
                    text = "${segments.size} slices · Tap the wheel or SPIN to randomize",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
        }
    }

    if (showEditor) {
        NameEditorSheet(
            entries = draft.entries,
            onAddOrUpdate = { name, count, color -> addOrUpdateEntry(name, count, color) },
            onUpdateCount = { name, count ->
                draft = draft.copy(entries = draft.entries.map {
                    if (it.name.equals(name, ignoreCase = true)) it.copy(count = count.coerceIn(1, MAX_REPEATS)) else it
                })
                winner = null
            },
            onUpdateColor = { name, color ->
                draft = draft.copy(entries = draft.entries.map {
                    if (it.name.equals(name, ignoreCase = true)) it.copy(color = color) else it
                })
                winner = null
            },
            onRename = { oldName, newName ->
                val exists = draft.entries.any {
                    it.name != oldName && it.name.equals(newName, ignoreCase = true)
                }
                if (exists) {
                    toast("A name called \"$newName\" is already on the wheel")
                } else {
                    draft = draft.copy(entries = draft.entries.map {
                        if (it.name == oldName) it.copy(name = newName) else it
                    })
                    winner = null
                }
            },
            onRemove = { name ->
                draft = draft.copy(entries = draft.entries.filterNot { it.name == name })
                winner = null
            },
            onClearAll = {
                draft = draft.copy(entries = emptyList())
                winner = null
            },
            onDismiss = { showEditor = false },
        )
    }

    if (showWheels) {
        WheelsDialog(
            wheels = wheels,
            activeWheelId = activeWheelId,
            onLoad = { requestSwitch(it) },
            onCreate = { title ->
                if (isDirty) saveCurrentWheel()
                val created = SavedWheel(id = UUID.randomUUID().toString(), title = title, entries = emptyList())
                wheels = wheels + created
                activeWheelId = created.id
                draft = created
                winner = null
                showWheels = false
                toast("Created \"$title\"")
            },
            onDuplicate = { title ->
                if (isDirty) saveCurrentWheel()
                val copy = draft.copy(
                    id = UUID.randomUUID().toString(),
                    title = title,
                    updatedAt = System.currentTimeMillis(),
                )
                wheels = wheels + copy
                activeWheelId = copy.id
                draft = copy
                winner = null
                showWheels = false
                toast("Duplicated as \"$title\"")
            },
            onRename = { id, newTitle ->
                wheels = wheels.map { if (it.id == id) it.copy(title = newTitle) else it }
                if (id == activeWheelId) draft = draft.copy(title = newTitle)
            },
            onDelete = { id ->
                val remaining = wheels.filterNot { it.id == id }
                if (remaining.isNotEmpty()) {
                    wheels = remaining
                    if (id == activeWheelId) {
                        val next = remaining.first()
                        activeWheelId = next.id
                        draft = next
                        winner = null
                    }
                }
            },
            onDismiss = { showWheels = false },
        )
    }

    if (showTitleEditor) {
        var titleInput by remember(draft.id) { mutableStateOf(draft.title) }
        AlertDialog(
            onDismissRequest = { showTitleEditor = false },
            title = { Text("Rename wheel") },
            text = {
                androidx.compose.material3.OutlinedTextField(
                    value = titleInput,
                    onValueChange = { titleInput = it },
                    label = { Text("Wheel name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (titleInput.trim().isNotEmpty()) draft = draft.copy(title = titleInput.trim())
                    showTitleEditor = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showTitleEditor = false }) { Text("Cancel") } },
        )
    }

    pendingSwitchId?.let { targetId ->
        val targetTitle = wheels.firstOrNull { it.id == targetId }?.title ?: "wheel"
        AlertDialog(
            onDismissRequest = { pendingSwitchId = null },
            title = { Text("Save changes?") },
            text = { Text("You have unsaved changes in \"${draft.title}\". Save before opening \"$targetTitle\"?") },
            confirmButton = {
                TextButton(onClick = {
                    saveCurrentWheel()
                    performSwitch(targetId)
                }) { Text("Save & switch") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { performSwitch(targetId) }) { Text("Discard") }
                    TextButton(onClick = { pendingSwitchId = null }) { Text("Cancel") }
                }
            },
        )
    }

    winner?.let { result ->
        AlertDialog(
            onDismissRequest = { winner = null },
            title = {
                Text(
                    "Winner!",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
            },
            text = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(Color(result.color)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            result.name.take(1).uppercase(),
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Bold,
                            color = readableTextColor(result.color),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(
                        result.name,
                        fontSize = 52.sp,
                        lineHeight = 58.sp,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(onClick = { winner = null; startSpin() }) { Text("Spin again") }
            },
            dismissButton = { TextButton(onClick = { winner = null }) { Text("Close") } },
        )
    }
}

private fun Modifier.clickableNoRipple(onClick: () -> Unit): Modifier =
    this.then(
        clickable(
            interactionSource = null,
            indication = null,
            onClick = onClick,
        )
    )
