package kr.stonecold.clonemanager.badge

import android.content.ContentProvider
import android.content.ContentValues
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
        val trusted = uid == Process.myUid() || ctx.packageManager.getPackagesForUid(uid)?.any { pkg -> supportedBadgeLaunchers.any { it.packageName == pkg } } == true
        if (!trusted || method != "color") return null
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
