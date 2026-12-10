package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.cfpDataStore: DataStore<Preferences> by preferencesDataStore(name = "cfp_desk_prefs")

data class CfpFilterPrefs(
    val fieldTab: FieldTab = FieldTab.ALL,
    val searchQuery: String = "",
    val typeFilter: String = "all",
    val viewFilter: ViewFilter = ViewFilter.OPEN,
    val focusOnly: Boolean = true,
    val lastUpdatedLabel: String = "",
    val failedSources: List<String> = emptyList()
)

class CfpPreferences(private val context: Context) {
    private object Keys {
        val FIELD_TAB = stringPreferencesKey("field_tab")
        val SEARCH = stringPreferencesKey("search_query")
        val TYPE = stringPreferencesKey("type_filter")
        val VIEW = stringPreferencesKey("view_filter")
        val FOCUS_ONLY = booleanPreferencesKey("focus_only")
        val LAST_UPDATED = stringPreferencesKey("last_updated")
        val FAILED_SOURCES = stringPreferencesKey("failed_sources")
    }

    val prefsFlow: Flow<CfpFilterPrefs> = context.cfpDataStore.data.map { p ->
        val failedRaw = p[Keys.FAILED_SOURCES].orEmpty()
        CfpFilterPrefs(
            fieldTab = FieldTab.fromKey(p[Keys.FIELD_TAB] ?: FieldTab.ALL.key),
            searchQuery = p[Keys.SEARCH].orEmpty(),
            typeFilter = p[Keys.TYPE] ?: "all",
            viewFilter = ViewFilter.fromKey(p[Keys.VIEW] ?: ViewFilter.OPEN.key),
            focusOnly = p[Keys.FOCUS_ONLY] ?: true,
            lastUpdatedLabel = p[Keys.LAST_UPDATED].orEmpty(),
            failedSources = if (failedRaw.isBlank()) emptyList() else failedRaw.split("|")
        )
    }

    suspend fun setFieldTab(tab: FieldTab) {
        context.cfpDataStore.edit { it[Keys.FIELD_TAB] = tab.key }
    }

    suspend fun setSearchQuery(query: String) {
        context.cfpDataStore.edit { it[Keys.SEARCH] = query }
    }

    suspend fun setTypeFilter(type: String) {
        context.cfpDataStore.edit { it[Keys.TYPE] = type }
    }

    suspend fun setViewFilter(view: ViewFilter) {
        context.cfpDataStore.edit { it[Keys.VIEW] = view.key }
    }

    suspend fun setFocusOnly(enabled: Boolean) {
        context.cfpDataStore.edit { it[Keys.FOCUS_ONLY] = enabled }
    }

    suspend fun saveSyncStatus(lastUpdatedLabel: String, failedSources: List<String>) {
        context.cfpDataStore.edit {
            it[Keys.LAST_UPDATED] = lastUpdatedLabel
            it[Keys.FAILED_SOURCES] = failedSources.joinToString("|")
        }
    }
}
