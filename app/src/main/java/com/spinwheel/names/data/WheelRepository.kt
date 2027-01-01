package com.spinwheel.names.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import com.spinwheel.names.model.SavedWheel
import com.spinwheel.names.model.WHEEL_COLORS
import com.spinwheel.names.model.WheelEntry
import java.util.UUID

enum class ThemeMode { LIGHT, AMOLED_DARK }

data class AppState(
    val wheels: List<SavedWheel>,
    val activeWheelId: String,
    val draft: SavedWheel,
    val soundEnabled: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.LIGHT,
)

class WheelRepository(context: Context) {
    private val prefs = context.getSharedPreferences("wheel_of_names", Context.MODE_PRIVATE)

    fun load(): AppState {
        val wheelsJson = prefs.getString(KEY_WHEELS, null)
        val wheels = if (wheelsJson != null) {
            parseWheels(JSONArray(wheelsJson))
        } else {
            listOf(defaultWheel())
        }
        val activeId = prefs.getString(KEY_ACTIVE_ID, null)
            ?.takeIf { id -> wheels.any { it.id == id } }
            ?: wheels.first().id
        val draftJson = prefs.getString(KEY_DRAFT, null)
        val draft = if (draftJson != null) {
            parseWheel(JSONObject(draftJson))
        } else {
            wheels.first { it.id == activeId }
        }
        val themeName = prefs.getString(KEY_THEME, ThemeMode.LIGHT.name)
        val themeMode = runCatching { ThemeMode.valueOf(themeName ?: ThemeMode.LIGHT.name) }
            .getOrDefault(ThemeMode.LIGHT)
        return AppState(
            wheels = wheels,
            activeWheelId = activeId,
            draft = draft,
            soundEnabled = prefs.getBoolean(KEY_SOUND, true),
            themeMode = themeMode,
        )
    }

    fun saveWheels(wheels: List<SavedWheel>, activeWheelId: String) {
        prefs.edit()
            .putString(KEY_WHEELS, serializeWheels(wheels).toString())
            .putString(KEY_ACTIVE_ID, activeWheelId)
            .apply()
    }

    fun saveDraft(draft: SavedWheel) {
        prefs.edit().putString(KEY_DRAFT, serializeWheel(draft).toString()).apply()
    }

    fun saveSound(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SOUND, enabled).apply()
    }

    fun saveTheme(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME, mode.name).apply()
    }

    private fun defaultWheel(): SavedWheel = SavedWheel(
        id = UUID.randomUUID().toString(),
        title = "My Wheel",
        entries = listOf(
            WheelEntry("George", WHEEL_COLORS[7], 1),
            WheelEntry("Izabel", WHEEL_COLORS[0], 1),
            WheelEntry("Lamai", WHEEL_COLORS[1], 1),
            WheelEntry("Cata", WHEEL_COLORS[2], 1),
            WheelEntry("Vitty", WHEEL_COLORS[3], 1),
            WheelEntry("Severide", WHEEL_COLORS[4], 1),
            WheelEntry("Tacoma", WHEEL_COLORS[5], 1),
        ),
    )

    private fun serializeWheels(wheels: List<SavedWheel>): JSONArray = JSONArray().apply {
        wheels.forEach { put(serializeWheel(it)) }
    }

    private fun serializeWheel(wheel: SavedWheel): JSONObject = JSONObject().apply {
        put("id", wheel.id)
        put("title", wheel.title)
        put("updatedAt", wheel.updatedAt)
        put("entries", JSONArray().apply {
            wheel.entries.forEach { entry ->
                put(JSONObject().apply {
                    put("name", entry.name)
                    put("color", entry.color)
                    put("count", entry.count)
                })
            }
        })
    }

    private fun parseWheels(array: JSONArray): List<SavedWheel> = buildList {
        for (i in 0 until array.length()) {
            runCatching { add(parseWheel(array.getJSONObject(i))) }
        }
    }

    private fun parseWheel(obj: JSONObject): SavedWheel {
        val entriesArray = obj.optJSONArray("entries") ?: JSONArray()
        val entries = buildList {
            for (i in 0 until entriesArray.length()) {
                runCatching {
                    val e = entriesArray.getJSONObject(i)
                    val name = e.optString("name")
                    if (name.isNotBlank()) {
                        add(
                            WheelEntry(
                                name = name,
                                color = e.optInt("color", WHEEL_COLORS[0]),
                                count = e.optInt("count", 1).coerceIn(1, 20),
                            )
                        )
                    }
                }
            }
        }
        return SavedWheel(
            id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
            title = obj.optString("title").ifBlank { "Untitled Wheel" },
            entries = entries,
            updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
        )
    }

    companion object {
        private const val KEY_WHEELS = "wheels"
        private const val KEY_ACTIVE_ID = "active_wheel_id"
        private const val KEY_DRAFT = "draft"
        private const val KEY_SOUND = "sound_enabled"
        private const val KEY_THEME = "theme_mode"
    }
}
