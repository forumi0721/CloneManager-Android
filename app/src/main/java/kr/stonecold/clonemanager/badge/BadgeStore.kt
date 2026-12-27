package kr.stonecold.clonemanager.badge

import android.annotation.SuppressLint
import android.content.Context

// KTX edit does not expose the synchronous commit result checked below.
@SuppressLint("UseKtx")
class BadgeStore(context: Context) {
    private val prefs = context.getSharedPreferences("badge_colors", Context.MODE_PRIVATE)
    fun get(id: Int, serial: Long): Int? {
        val value = prefs.getString(id.toString(), null)?.split(':') ?: return null
        if (value.size != 2) return null
        val storedSerial = value[0].toLongOrNull() ?: return null
        val color = value[1].toIntOrNull() ?: return null
        return BadgeChoice(id, storedSerial, color).colorFor(id, serial)
    }
    fun set(id: Int, serial: Long, color: Int?) {
        val edit = prefs.edit()
        if (color == null) edit.remove(id.toString()) else edit.putString(id.toString(), "$serial:$color")
        check(edit.commit()) { "색상을 저장하지 못했습니다." }
    }
    fun isHideClonedAppsMenu(): Boolean = prefs.getBoolean("hide_cloned_apps_menu", false)
    fun setHideClonedAppsMenu(hide: Boolean) {
        check(prefs.edit().putBoolean("hide_cloned_apps_menu", hide).commit()) { "설정을 저장하지 못했습니다." }
    }
    fun isHideLauncherSettings(): Boolean = prefs.getBoolean("hide_launcher_settings", false)
    fun setHideLauncherSettings(hide: Boolean) {
        check(prefs.edit().putBoolean("hide_launcher_settings", hide).commit()) { "설정을 저장하지 못했습니다." }
    }
    fun isHideLauncherPlayStore(): Boolean = prefs.getBoolean("hide_launcher_playstore", false)
    fun setHideLauncherPlayStore(hide: Boolean) {
        check(prefs.edit().putBoolean("hide_launcher_playstore", hide).commit()) { "설정을 저장하지 못했습니다." }
    }
    fun isMergeLauncherWorkTab(): Boolean = prefs.getBoolean("merge_launcher_work_tab", false)
    fun setMergeLauncherWorkTab(merge: Boolean) {
        check(prefs.edit().putBoolean("merge_launcher_work_tab", merge).commit()) { "설정을 저장하지 못했습니다." }
    }
    fun isShowAllLauncherClones(): Boolean = prefs.getBoolean("show_all_launcher_clones", true)
    fun setShowAllLauncherClones(show: Boolean) {
        check(prefs.edit().putBoolean("show_all_launcher_clones", show).commit()) { "설정을 저장하지 못했습니다." }
    }
    fun hiddenLauncherPackages(userId: Int): Set<String> =
        prefs.getStringSet("hidden_launcher_pkgs_$userId", emptySet()).orEmpty().toSet()
    fun setLauncherPackageHidden(userId: Int, packageName: String, hidden: Boolean) {
        val updated = hiddenLauncherPackages(userId).let { if (hidden) it + packageName else it - packageName }
        check(prefs.edit().putStringSet("hidden_launcher_pkgs_$userId", updated).commit()) { "설정을 저장하지 못했습니다." }
    }
}
