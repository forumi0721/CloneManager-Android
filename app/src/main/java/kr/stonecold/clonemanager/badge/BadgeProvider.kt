package kr.stonecold.clonemanager.badge

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Intent
import android.database.Cursor
import android.net.Uri
import android.os.Binder
import android.os.Bundle
import android.os.Process

class BadgeProvider : ContentProvider() {
    override fun onCreate() = true
    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        val ctx = context ?: return null
        val uid = Binder.getCallingUid()
        val packages = ctx.packageManager.getPackagesForUid(uid)
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val home = ctx.packageManager.resolveActivity(homeIntent, 0)?.activityInfo?.packageName
        val scope = XposedStatus.scope.value
        val trustedLauncher = uid == Process.myUid() ||
            (home != null && packages?.contains(home) == true && (scope == null || scope.contains(home)))
        val trustedSettings = uid == Process.myUid() || packages?.contains("com.android.settings") == true
        if (method == "hide_cloned_apps" && trustedSettings) {
            return Bundle().apply { putBoolean("hide", BadgeStore(ctx).isHideClonedAppsMenu()) }
        }
        if (method == "hide_launcher_settings" && trustedLauncher) {
            return Bundle().apply { putBoolean("hide", BadgeStore(ctx).isHideLauncherSettings()) }
        }
        if (method == "hide_launcher_playstore" && trustedLauncher) {
            return Bundle().apply { putBoolean("hide", BadgeStore(ctx).isHideLauncherPlayStore()) }
        }
        if (method == "hidden_launcher_packages" && trustedLauncher) {
            val id = extras?.getInt("id", -1) ?: -1
            if (id <= 0) return Bundle.EMPTY
            return Bundle().apply { putStringArrayList("packages", ArrayList(BadgeStore(ctx).hiddenLauncherPackages(id))) }
        }
        if (method == "merge_launcher_work_tab" && trustedLauncher) {
            return Bundle().apply { putBoolean("merge", BadgeStore(ctx).isMergeLauncherWorkTab()) }
        }
        if (method == "show_all_launcher_clones" && trustedLauncher) {
            return Bundle().apply { putBoolean("enabled", BadgeStore(ctx).isShowAllLauncherClones()) }
        }
        if (!trustedLauncher || method != "color") return null
        val id = extras?.getInt("id", -1) ?: return null
        val serial = extras.getLong("serial", -1)
        if (id <= 0 || serial < 0) return null
        val color = BadgeStore(ctx).get(id, serial) ?: return Bundle.EMPTY
        return Bundle().apply { putInt("color", color) }
    }
    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor? = null
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?) = 0
}
