package com.neonnoir.Data.search

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.searchDataStore: DataStore<Preferences> by preferencesDataStore(name = "search_prefs")
private val RECENT_SEARCHES_KEY = stringSetPreferencesKey("recent_searches")

@Singleton
class RecentSearchesStore @Inject constructor(
    @ApplicationContext private val context: Context
) {

    // Streams up to 10 recent searches, newest first
    val recent: Flow<List<String>> = context.searchDataStore.data
        .map { prefs -> (prefs[RECENT_SEARCHES_KEY]?.toList() ?: emptyList()).takeLast(10).reversed() }

    // Remembers a completed search
    suspend fun save(text: String) {
        val value = text.trim()
        if (value.isBlank()) return
        context.searchDataStore.edit { prefs ->
            val current = prefs[RECENT_SEARCHES_KEY]?.toMutableSet() ?: mutableSetOf()
            current.remove(value)
            current.add(value)
            prefs[RECENT_SEARCHES_KEY] = current
        }
    }

    // Forgets every recent search
    suspend fun clear() {
        context.searchDataStore.edit { it.remove(RECENT_SEARCHES_KEY) }
    }
}
