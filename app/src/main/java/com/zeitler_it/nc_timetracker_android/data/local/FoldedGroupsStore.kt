package com.zeitler_it.nc_timetracker_android.data.local

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The Timer's folded name groups — a per-device preference, like the web
 * app's per-browser localStorage list. Keys are "<day label>\u0000<name>";
 * only the newest [MAX_FOLDED] are kept.
 */
interface FoldedGroupsStore {
    fun read(): List<String>

    fun write(keys: List<String>)

    companion object {
        const val MAX_FOLDED = 500
    }
}

@Singleton
class SharedPrefsFoldedGroupsStore
    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) : FoldedGroupsStore {
        private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        override fun read(): List<String> =
            prefs
                .getString(KEY, null)
                ?.split(SEPARATOR)
                ?.filter { it.isNotEmpty() }
                ?: emptyList()

        override fun write(keys: List<String>) {
            prefs.edit().putString(KEY, keys.takeLast(FoldedGroupsStore.MAX_FOLDED).joinToString(SEPARATOR)).apply()
        }

        private companion object {
            const val PREFS_NAME = "timer"
            const val KEY = "foldedGroups"

            // keys contain \u0000 already, so a different control character separates them
            const val SEPARATOR = "\u0001"
        }
    }

/** For tests and previews: nothing is persisted. */
class InMemoryFoldedGroupsStore : FoldedGroupsStore {
    private var keys: List<String> = emptyList()

    override fun read(): List<String> = keys

    override fun write(keys: List<String>) {
        this.keys = keys.takeLast(FoldedGroupsStore.MAX_FOLDED)
    }
}
