package com.example.core.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.i18n.AppLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.waraqDataStore by preferencesDataStore(name = "waraq_settings")

enum class ThemeMode { SYSTEM, LIGHT, DARK }
enum class PageViewMode { CONTINUOUS, SINGLE, TWO_PAGE }
enum class ReaderBackground { PAPER_WHITE, WARM_SEPIA, SLATE_DARK, NIGHT_INK }

data class WaraqSettings(
    val language: AppLanguage = AppLanguage.AR,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val aiEnabled: Boolean = true,
    val cloudSyncEnabled: Boolean = false,
    val autoSaveIntervalSec: Int = 5,
    val pageViewMode: PageViewMode = PageViewMode.CONTINUOUS,
    val readerBackground: ReaderBackground = ReaderBackground.PAPER_WHITE,
    val readerBrightness: Float = 1.0f,
    val imageExportQuality: Int = 90,
    val stylusPressureSensitivity: Float = 1.0f,
    val penColors: List<Long> = listOf(
        0xFF181B22L, // Graphite Ink
        0xFF2563EBL, // Calm Royal Blue
        0xFFF97316L, // Warm Orange Coral
        0xFFDC2626L, // Crimson Red
        0xFF0D9488L, // Jade Emerald
        0xFFFACC15L  // Highlighter Yellow
    ),
    val favoriteColors: List<Long> = listOf(
        0xFF181B22L,
        0xFF2563EBL,
        0xFFF97316L,
        0xFF0D9488L
    ),
    val redactMetadataOnShare: Boolean = false,
    val keyboardShortcuts: Map<String, String> = defaultShortcuts()
) {
    companion object {
        fun defaultShortcuts(): Map<String, String> = mapOf(
            "undo" to "Ctrl+Z",
            "redo" to "Ctrl+Y",
            "save" to "Ctrl+S",
            "search" to "Ctrl+F",
            "pen" to "P",
            "highlighter" to "H",
            "eraser" to "E",
            "next_page" to "Right / PageDown",
            "prev_page" to "Left / PageUp"
        )
    }
}

class SettingsStore(private val context: Context) {
    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val AI_ENABLED = booleanPreferencesKey("ai_enabled")
        val CLOUD_SYNC_ENABLED = booleanPreferencesKey("cloud_sync_enabled")
        val AUTO_SAVE_SEC = intPreferencesKey("auto_save_sec")
        val PAGE_VIEW_MODE = stringPreferencesKey("page_view_mode")
        val READER_BG = stringPreferencesKey("reader_bg")
        val READER_BRIGHTNESS = floatPreferencesKey("reader_brightness")
        val IMAGE_QUALITY = intPreferencesKey("image_quality")
        val STYLUS_SENSITIVITY = floatPreferencesKey("stylus_sensitivity")
        val PEN_COLORS = stringPreferencesKey("pen_colors")
        val FAVORITE_COLORS = stringPreferencesKey("favorite_colors")
        val REDACT_METADATA = booleanPreferencesKey("redact_metadata")
        val SHORTCUTS = stringPreferencesKey("shortcuts")
    }

    val settings: Flow<WaraqSettings> = context.waraqDataStore.data.map { prefs ->
        val colorsRaw = prefs[Keys.PEN_COLORS]
        val colors = if (!colorsRaw.isNullOrBlank()) {
            colorsRaw.split(",").mapNotNull { it.trim().toLongOrNull() }
                .ifEmpty { WaraqSettings().penColors }
        } else {
            WaraqSettings().penColors
        }
        val favRaw = prefs[Keys.FAVORITE_COLORS]
        val favColors = if (!favRaw.isNullOrBlank()) {
            favRaw.split(",").mapNotNull { it.trim().toLongOrNull() }
        } else {
            WaraqSettings().favoriteColors
        }
        val shortcutsRaw = prefs[Keys.SHORTCUTS]
        val shortcuts = if (!shortcutsRaw.isNullOrBlank()) {
            runCatching {
                val obj = JSONObject(shortcutsRaw)
                val map = mutableMapOf<String, String>()
                obj.keys().forEach { k -> map[k] = obj.optString(k) }
                map
            }.getOrElse { WaraqSettings.defaultShortcuts() }
        } else {
            WaraqSettings.defaultShortcuts()
        }

        WaraqSettings(
            language = AppLanguage.fromCode(prefs[Keys.LANGUAGE]),
            themeMode = ThemeMode.entries.firstOrNull { it.name == prefs[Keys.THEME_MODE] } ?: ThemeMode.SYSTEM,
            aiEnabled = prefs[Keys.AI_ENABLED] ?: true,
            cloudSyncEnabled = prefs[Keys.CLOUD_SYNC_ENABLED] ?: false,
            autoSaveIntervalSec = (prefs[Keys.AUTO_SAVE_SEC] ?: 5).coerceIn(2, 60),
            pageViewMode = PageViewMode.entries.firstOrNull { it.name == prefs[Keys.PAGE_VIEW_MODE] } ?: PageViewMode.CONTINUOUS,
            readerBackground = ReaderBackground.entries.firstOrNull { it.name == prefs[Keys.READER_BG] } ?: ReaderBackground.PAPER_WHITE,
            readerBrightness = (prefs[Keys.READER_BRIGHTNESS] ?: 1.0f).coerceIn(0.3f, 1.0f),
            imageExportQuality = (prefs[Keys.IMAGE_QUALITY] ?: 90).coerceIn(40, 100),
            stylusPressureSensitivity = (prefs[Keys.STYLUS_SENSITIVITY] ?: 1.0f).coerceIn(0.3f, 1.8f),
            penColors = colors,
            favoriteColors = favColors,
            redactMetadataOnShare = prefs[Keys.REDACT_METADATA] ?: false,
            keyboardShortcuts = shortcuts
        )
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.waraqDataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.waraqDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAiEnabled(enabled: Boolean) {
        context.waraqDataStore.edit { it[Keys.AI_ENABLED] = enabled }
    }

    suspend fun setCloudSyncEnabled(enabled: Boolean) {
        context.waraqDataStore.edit { it[Keys.CLOUD_SYNC_ENABLED] = enabled }
    }

    suspend fun setAutoSaveIntervalSec(seconds: Int) {
        context.waraqDataStore.edit { it[Keys.AUTO_SAVE_SEC] = seconds.coerceIn(2, 60) }
    }

    suspend fun setPageViewMode(mode: PageViewMode) {
        context.waraqDataStore.edit { it[Keys.PAGE_VIEW_MODE] = mode.name }
    }

    suspend fun setReaderBackground(bg: ReaderBackground) {
        context.waraqDataStore.edit { it[Keys.READER_BG] = bg.name }
    }

    suspend fun setReaderBrightness(value: Float) {
        context.waraqDataStore.edit { it[Keys.READER_BRIGHTNESS] = value.coerceIn(0.3f, 1.0f) }
    }

    suspend fun setImageExportQuality(quality: Int) {
        context.waraqDataStore.edit { it[Keys.IMAGE_QUALITY] = quality.coerceIn(40, 100) }
    }

    suspend fun setStylusPressureSensitivity(value: Float) {
        context.waraqDataStore.edit { it[Keys.STYLUS_SENSITIVITY] = value.coerceIn(0.3f, 1.8f) }
    }

    suspend fun setPenColors(colors: List<Long>) {
        context.waraqDataStore.edit { it[Keys.PEN_COLORS] = colors.joinToString(",") }
    }

    suspend fun toggleFavoriteColor(argb: Long) {
        val current = settings.first().favoriteColors.toMutableList()
        if (current.contains(argb)) {
            if (current.size > 1) current.remove(argb)
        } else {
            current.add(0, argb)
            if (current.size > 10) current.removeAt(current.lastIndex)
        }
        context.waraqDataStore.edit { it[Keys.FAVORITE_COLORS] = current.joinToString(",") }
    }

    suspend fun setRedactMetadataOnShare(redact: Boolean) {
        context.waraqDataStore.edit { it[Keys.REDACT_METADATA] = redact }
    }

    suspend fun updateShortcut(action: String, binding: String) {
        val current = settings.first().keyboardShortcuts.toMutableMap()
        current[action] = binding
        val json = JSONObject()
        current.forEach { (k, v) -> json.put(k, v) }
        context.waraqDataStore.edit { it[Keys.SHORTCUTS] = json.toString() }
    }

    suspend fun exportSettingsJson(): String {
        val s = settings.first()
        return JSONObject().apply {
            put("language", s.language.code)
            put("themeMode", s.themeMode.name)
            put("aiEnabled", s.aiEnabled)
            put("cloudSyncEnabled", s.cloudSyncEnabled)
            put("autoSaveIntervalSec", s.autoSaveIntervalSec)
            put("pageViewMode", s.pageViewMode.name)
            put("readerBackground", s.readerBackground.name)
            put("readerBrightness", s.readerBrightness.toDouble())
            put("imageExportQuality", s.imageExportQuality)
            put("stylusPressureSensitivity", s.stylusPressureSensitivity.toDouble())
            put("redactMetadataOnShare", s.redactMetadataOnShare)
            put("penColors", JSONArray(s.penColors))
            put("favoriteColors", JSONArray(s.favoriteColors))
            put("keyboardShortcuts", JSONObject(s.keyboardShortcuts))
        }.toString(2)
    }

    suspend fun importSettingsJson(rawJson: String): Result<Unit> = runCatching {
        val obj = JSONObject(rawJson)
        val lang = AppLanguage.fromCode(obj.optString("language", "ar"))
        val theme = ThemeMode.entries.firstOrNull { it.name == obj.optString("themeMode") } ?: ThemeMode.SYSTEM
        val viewMode = PageViewMode.entries.firstOrNull { it.name == obj.optString("pageViewMode") } ?: PageViewMode.CONTINUOUS
        val bg = ReaderBackground.entries.firstOrNull { it.name == obj.optString("readerBackground") } ?: ReaderBackground.PAPER_WHITE
        val colorsArr = obj.optJSONArray("penColors")
        val colors = if (colorsArr != null && colorsArr.length() > 0) {
            (0 until colorsArr.length()).map { colorsArr.getLong(it) }
        } else {
            WaraqSettings().penColors
        }
        val favArr = obj.optJSONArray("favoriteColors")
        val favColors = if (favArr != null && favArr.length() > 0) {
            (0 until favArr.length()).map { favArr.getLong(it) }
        } else {
            WaraqSettings().favoriteColors
        }
        val shortcutsObj = obj.optJSONObject("keyboardShortcuts")
        val shortcutsMap = mutableMapOf<String, String>()
        shortcutsObj?.keys()?.forEach { k -> shortcutsMap[k] = shortcutsObj.optString(k) }

        context.waraqDataStore.edit { prefs ->
            prefs[Keys.LANGUAGE] = lang.code
            prefs[Keys.THEME_MODE] = theme.name
            prefs[Keys.AI_ENABLED] = obj.optBoolean("aiEnabled", true)
            prefs[Keys.CLOUD_SYNC_ENABLED] = obj.optBoolean("cloudSyncEnabled", false)
            prefs[Keys.AUTO_SAVE_SEC] = obj.optInt("autoSaveIntervalSec", obj.optInt("auto_save_sec", 5)).coerceIn(2, 60)
            prefs[Keys.PAGE_VIEW_MODE] = viewMode.name
            prefs[Keys.READER_BG] = bg.name
            prefs[Keys.READER_BRIGHTNESS] = obj.optDouble("readerBrightness", 1.0).toFloat().coerceIn(0.3f, 1.0f)
            prefs[Keys.IMAGE_QUALITY] = obj.optInt("imageExportQuality", 90).coerceIn(40, 100)
            prefs[Keys.STYLUS_SENSITIVITY] = obj.optDouble("stylusPressureSensitivity", 1.0).toFloat().coerceIn(0.3f, 1.8f)
            prefs[Keys.PEN_COLORS] = colors.joinToString(",")
            prefs[Keys.FAVORITE_COLORS] = favColors.joinToString(",")
            prefs[Keys.REDACT_METADATA] = obj.optBoolean("redactMetadataOnShare", false)
            if (shortcutsMap.isNotEmpty()) {
                prefs[Keys.SHORTCUTS] = JSONObject(shortcutsMap as Map<*, *>).toString()
            }
        }
    }
}
