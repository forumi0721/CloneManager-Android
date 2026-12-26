package kr.stonecold.clonemanager.profiles

import android.content.Context
import androidx.core.content.edit

class BootRestoreStore(context: Context) {
    private val prefs = context.getSharedPreferences("boot_restore", Context.MODE_PRIVATE)

    fun isEnabled(): Boolean = prefs.getBoolean(KEY_ENABLED, false)

    fun setEnabled(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_ENABLED, enabled) }
    }

    fun stoppedIds(): Set<Int> =
        prefs.getStringSet(KEY_STOPPED_IDS, emptySet())
            .orEmpty()
            .mapNotNull { it.toIntOrNull() }
            .toSet()

    fun setStoppedIds(ids: Set<Int>) {
        prefs.edit { putStringSet(KEY_STOPPED_IDS, ids.map(Int::toString).toSet()) }
    }

    fun markStopped(id: Int) {
        setStoppedIds(stoppedIds() + id)
    }

    fun markStarted(id: Int) {
        setStoppedIds(stoppedIds() - id)
    }

    private companion object {
        const val KEY_ENABLED = "enabled"
        const val KEY_STOPPED_IDS = "stopped_ids"
    }
}
