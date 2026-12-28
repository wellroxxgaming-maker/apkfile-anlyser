package com.example.data

import android.content.Context
import android.net.Uri
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.BufferSizeOption
import com.example.core.OutputMode
import com.example.core.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.apkForgePrefs: DataStore<Preferences> by preferencesDataStore(name = "apk_forge_prefs")

data class UserPreferences(
    val outputMode: OutputMode = OutputMode.APP_VAULT,
    val customTreeUriString: String? = null,
    val customTreeLabel: String = "",
    val bufferSizeBytes: Int = BufferSizeOption.KB_256.bytes,
    val preserveSubfolders: Boolean = true,
    val smartGameGrouping: Boolean = true,
    val unpackNestedArchives: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.DARK
)

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val OUTPUT_MODE = stringPreferencesKey("output_mode")
        val CUSTOM_TREE_URI = stringPreferencesKey("custom_tree_uri")
        val CUSTOM_TREE_LABEL = stringPreferencesKey("custom_tree_label")
        val BUFFER_SIZE = intPreferencesKey("buffer_size_bytes")
        val PRESERVE_SUBFOLDERS = booleanPreferencesKey("preserve_subfolders")
        val SMART_GROUPING = booleanPreferencesKey("smart_game_grouping")
        val UNPACK_NESTED = booleanPreferencesKey("unpack_nested_archives")
        val THEME_MODE = stringPreferencesKey("theme_mode")
    }

    val preferencesFlow: Flow<UserPreferences> = context.apkForgePrefs.data.map { prefs ->
        UserPreferences(
            outputMode = prefs[Keys.OUTPUT_MODE]
                ?.let { runCatching { OutputMode.valueOf(it) }.getOrNull() }
                ?: OutputMode.APP_VAULT,
            customTreeUriString = prefs[Keys.CUSTOM_TREE_URI],
            customTreeLabel = prefs[Keys.CUSTOM_TREE_LABEL].orEmpty(),
            bufferSizeBytes = prefs[Keys.BUFFER_SIZE] ?: BufferSizeOption.KB_256.bytes,
            preserveSubfolders = prefs[Keys.PRESERVE_SUBFOLDERS] ?: true,
            smartGameGrouping = prefs[Keys.SMART_GROUPING] ?: true,
            unpackNestedArchives = prefs[Keys.UNPACK_NESTED] ?: true,
            themeMode = prefs[Keys.THEME_MODE]
                ?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.DARK
        )
    }

    suspend fun setOutputMode(mode: OutputMode) {
        context.apkForgePrefs.edit { it[Keys.OUTPUT_MODE] = mode.name }
    }

    suspend fun setCustomTree(uri: Uri, label: String) {
        context.apkForgePrefs.edit {
            it[Keys.CUSTOM_TREE_URI] = uri.toString()
            it[Keys.CUSTOM_TREE_LABEL] = label
            it[Keys.OUTPUT_MODE] = OutputMode.CUSTOM_SAF.name
        }
    }

    suspend fun clearCustomTree() {
        context.apkForgePrefs.edit {
            it.remove(Keys.CUSTOM_TREE_URI)
            it[Keys.CUSTOM_TREE_LABEL] = ""
            it[Keys.OUTPUT_MODE] = OutputMode.APP_VAULT.name
        }
    }

    suspend fun setBufferSize(bytes: Int) {
        context.apkForgePrefs.edit { it[Keys.BUFFER_SIZE] = bytes }
    }

    suspend fun setPreserveSubfolders(enabled: Boolean) {
        context.apkForgePrefs.edit { it[Keys.PRESERVE_SUBFOLDERS] = enabled }
    }

    suspend fun setSmartGameGrouping(enabled: Boolean) {
        context.apkForgePrefs.edit { it[Keys.SMART_GROUPING] = enabled }
    }

    suspend fun setUnpackNestedArchives(enabled: Boolean) {
        context.apkForgePrefs.edit { it[Keys.UNPACK_NESTED] = enabled }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.apkForgePrefs.edit { it[Keys.THEME_MODE] = mode.name }
    }
}
