package com.neonnoir.util

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Persists the set of "imdbId::reviewId" keys the user has already marked helpful,
 * so the Helpful button stays locked across sessions.
 */
@Singleton
class HelpfulStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val prefs = context.getSharedPreferences("helpful_reviews", Context.MODE_PRIVATE)

    fun getHelpedKeys(): Set<String> =
        prefs.getStringSet(KEY, emptySet()) ?: emptySet()

    fun markHelped(imdbId: String, reviewId: String) {
        val updated = getHelpedKeys().toMutableSet().also { it.add(key(imdbId, reviewId)) }
        prefs.edit().putStringSet(KEY, updated).apply()
    }

    fun hasHelped(imdbId: String, reviewId: String): Boolean =
        getHelpedKeys().contains(key(imdbId, reviewId))

    private fun key(imdbId: String, reviewId: String) = "$imdbId::$reviewId"

    private companion object {
        const val KEY = "helped"
    }
}
