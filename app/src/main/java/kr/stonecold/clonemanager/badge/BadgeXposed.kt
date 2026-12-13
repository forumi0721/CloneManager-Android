package kr.stonecold.clonemanager.badge

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Bundle
import android.os.UserHandle
import android.os.UserManager
import android.util.Log
import io.github.libxposed.api.XposedModule
import io.github.libxposed.api.XposedModuleInterface.PackageReadyParam

class BadgeXposed : XposedModule() {
    // Each entry is an independent launcher implementation. Add a new entry only
    // when its classes and behavior have been verified for that implementation.
    private data class LauncherImplementation(val name: String, val matcherClass: String?, val itemPackage: String?)

    private val launcherImplementations = listOf(
        LauncherImplementation("Launcher3", "com.android.launcher3.util.ItemInfoMatcher", "com.android.launcher3.model.data"),
        LauncherImplementation("ZUI", null, "com.zui.launcher.model.data"),
    )

    override fun onPackageReady(param: PackageReadyParam) {
        launcherImplementations.forEach { implementation ->
            implementation.matcherClass?.let { installMultipleCloneHook(param.classLoader, param.packageName, implementation.name, it) }
            implementation.itemPackage?.let { installBadgeHook(param.classLoader, param.packageName, implementation.name, it) }
        }
        if (param.packageName == "com.android.settings") installSettingsHook(param.classLoader)
    }

    private fun installMultipleCloneHook(classLoader: ClassLoader, packageName: String, implementation: String, matcherClass: String) {
        val matcher = runCatching { classLoader.loadClass(matcherClass) }.getOrNull() ?: return
        val method = runCatching {
            matcher.getDeclaredMethod("isDualAppUser", UserManager::class.java, UserHandle::class.java).apply { isAccessible = true }
        }.getOrNull() ?: return
        if (method.returnType != Boolean::class.javaPrimitiveType) return
        runCatching {
            val getIdentifier = UserHandle::class.java.getDeclaredMethod("getIdentifier")
            val getUserInfo = UserManager::class.java.getDeclaredMethod("getUserInfo", Int::class.javaPrimitiveType)
            val isClone = getUserInfo.returnType.getDeclaredMethod("isCloneProfile")
            hook(method).intercept { chain ->
                val original = chain.proceed()
                if (original == true) return@intercept true
                runCatching {
                    val manager = chain.args[0] as UserManager
                    val user = chain.args[1] as UserHandle
                    if (user !in manager.userProfiles) return@runCatching false
                    val info = getUserInfo.invoke(manager, getIdentifier.invoke(user)) ?: return@runCatching false
                    isClone.invoke(info) == true
                }.getOrDefault(false)
            }
            Log.i("CloneManager", "$implementation multiple clone hook installed: $packageName")
        }.onFailure { Log.w("CloneManager", "$implementation multiple clone hook unavailable: $packageName", it) }
    }

    private fun installSettingsHook(classLoader: ClassLoader) {
        runCatching {
            val controllerClass = classLoader.loadClass("com.android.settings.applications.ClonedAppsPreferenceController")
            val contextField = generateSequence<Class<*>>(controllerClass) { it.superclass }
                .mapNotNull { runCatching { it.getDeclaredField("mContext").apply { isAccessible = true } }.getOrNull() }
                .firstOrNull() ?: return@runCatching
            val method = controllerClass.getDeclaredMethod("getAvailabilityStatus").apply { isAccessible = true }
            hook(method).intercept { chain ->
                val result = chain.proceed()
                val shouldHide = runCatching {
                    val controller = chain.thisObject ?: return@runCatching false
                    val context = contextField.get(controller) as? Context ?: return@runCatching false
                    val response = context.contentResolver.call(
                        Uri.parse("content://kr.stonecold.clonemanager.badge"),
                        "hide_cloned_apps",
                        null,
                        null,
                    ) ?: return@runCatching false
                    response.getBoolean("hide", false)
                }.getOrDefault(false)
                if (shouldHide) 3 else result
            }
        }
    }

    private fun installBadgeHook(classLoader: ClassLoader, packageName: String, implementation: String, itemPackage: String) {
        val itemClass = runCatching { classLoader.loadClass("$itemPackage.ItemInfoWithIcon") }.getOrNull() ?: return
        runCatching {
            val infoClass = classLoader.loadClass("$itemPackage.ItemInfo")
            val userField = infoClass.getDeclaredField("user").apply { isAccessible = true }
            val method = itemClass.getDeclaredMethod("newIcon", Context::class.java, Int::class.javaPrimitiveType).apply { isAccessible = true }
            val bitmapField = itemClass.getField("bitmap")
            val flagsField = bitmapField.type.getDeclaredField("flags").apply { isAccessible = true }
            val drawableClass = method.returnType
            val setter = runCatching { drawableClass.getMethod("setBadge", Drawable::class.java) }.getOrNull()
            val badgeField = if (setter == null) runCatching {
                drawableClass.getDeclaredField("badge").apply { isAccessible = true }
                    .takeIf { Drawable::class.java.isAssignableFrom(it.type) }
            }.getOrNull() else null
            if (setter == null && badgeField == null) return@runCatching
            hook(method).intercept { chain ->
                val result = chain.proceed()
                runCatching {
                    val item = chain.thisObject ?: return@runCatching
                    val context = chain.args[0] as? Context ?: return@runCatching
                    val user = userField.get(item) as? UserHandle ?: return@runCatching
                    val id = user.hashCode()
                    if (id <= 0 || result == null) return@runCatching
                    val bitmap = bitmapField.get(item)
                    val flags = flagsField.getInt(bitmap)
                    if (flags and 4 == 0) return@runCatching
                    val serial = context.getSystemService(UserManager::class.java).getSerialNumberForUser(user)
                    if (serial < 0) return@runCatching
                    val response = context.contentResolver.call(Uri.parse("content://kr.stonecold.clonemanager.badge"), "color", null,
                        Bundle().apply { putInt("id", id); putLong("serial", serial) }) ?: return@runCatching
                    if (!response.containsKey("color")) return@runCatching
                    val badge = ColorBadge(response.getInt("color"))
                    if (setter != null) setter.invoke(result, badge) else {
                        badge.callback = result as? Drawable.Callback
                        badgeField!!.set(result, badge)
                        (result as? Drawable)?.invalidateSelf()
                    }
                }
                result
            }
            Log.i("CloneManager", "$implementation badge hook installed: $packageName")
        }.onFailure { Log.w("CloneManager", "$implementation badge hook unavailable: $packageName", it) }
    }
}

private class ColorBadge(private val color: Int) : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun draw(canvas: Canvas) {
        val b = bounds
        val save = canvas.save()
        canvas.translate(b.left.toFloat(), b.top.toFloat())
        canvas.scale(b.width() / 24f, b.height() / 24f)
        paint.color = color; canvas.drawCircle(12f, 12f, 11f, paint)
        paint.color = Color.WHITE; paint.style = Paint.Style.STROKE; paint.strokeWidth = 2f
        canvas.drawRoundRect(6f, 5f, 15f, 14f, 2f, 2f, paint)
        canvas.drawRoundRect(9f, 10f, 18f, 19f, 2f, 2f, paint)
        paint.style = Paint.Style.FILL; canvas.restoreToCount(save)
    }
    override fun setAlpha(alpha: Int) { paint.alpha = alpha }
    @Deprecated("Deprecated in Android") override fun setColorFilter(colorFilter: android.graphics.ColorFilter?) { paint.colorFilter = colorFilter }
    @Deprecated("Deprecated in Android") override fun getOpacity() = android.graphics.PixelFormat.TRANSLUCENT
}
