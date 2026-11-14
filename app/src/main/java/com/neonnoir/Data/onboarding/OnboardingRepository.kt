package com.neonnoir.Data.onboarding

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

interface OnboardingRepository {
    fun isDone(): Boolean
    fun markDone()
}

@Singleton
class PrefsOnboardingRepository @Inject constructor(
    @ApplicationContext context: Context
) : OnboardingRepository {

    private val prefs = context.getSharedPreferences("onboarding_prefs", Context.MODE_PRIVATE)

    // Reads the first-run flag synchronously so MainActivity can pick its start screen in onCreate
    override fun isDone(): Boolean = prefs.getBoolean(KEY_DONE, false)

    // Remembers that the onboarding was completed so it is not shown again
    override fun markDone() {
        prefs.edit().putBoolean(KEY_DONE, true).apply()
    }

    private companion object {
        const val KEY_DONE = "onboarding_done"
    }
}
