package kr.stonecold.clonemanager.badge

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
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
        installUserBadgedIconHook(param.classLoader, param.packageName)
        installLauncherHideSettingsHook(param.classLoader, param.packageName)
        installLauncherMergeWorkTabHook(param.classLoader, param.packageName)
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
                    val color = queryBadgeColor(context, user) ?: return@runCatching
                    val badge = ColorBadge(color)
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

    private fun installUserBadgedIconHook(classLoader: ClassLoader, packageName: String) {
        if (packageName != "com.android.settings" && !packageName.contains("launcher", ignoreCase = true)) return
        val pmClass = runCatching { classLoader.loadClass("android.app.ApplicationPackageManager") }.getOrNull() ?: return
        runCatching {
            val contextField = pmClass.getDeclaredField("mContext").apply { isAccessible = true }
            val method = pmClass.getDeclaredMethod("getUserBadgedIcon", Drawable::class.java, UserHandle::class.java).apply { isAccessible = true }
            hook(method).intercept { chain ->
                val result = chain.proceed() as? Drawable ?: return@intercept null
                val pm = chain.thisObject ?: return@intercept result
                val context = runCatching { contextField.get(pm) as? Context }.getOrNull() ?: return@intercept result
                val icon = chain.args[0] as? Drawable ?: return@intercept result
                val user = chain.args[1] as? UserHandle ?: return@intercept result
                val color = queryBadgeColor(context, user) ?: return@intercept result
                BadgedIconDrawable(icon, ColorBadge(color))
            }
            Log.i("CloneManager", "UserBadgedIcon hook installed: $packageName")
        }.onFailure { Log.w("CloneManager", "UserBadgedIcon hook unavailable: $packageName", it) }
    }

    private fun installLauncherHideSettingsHook(classLoader: ClassLoader, packageName: String) {
        if (!packageName.contains("launcher", ignoreCase = true)) return
        val launcherAppsClass = runCatching { classLoader.loadClass("android.content.pm.LauncherApps") }.getOrNull() ?: return
        val lastHide = java.util.concurrent.atomic.AtomicReference<Boolean?>(null)
        runCatching {
            val contextField = launcherAppsClass.getDeclaredField("mContext").apply { isAccessible = true }
            val method = launcherAppsClass.getDeclaredMethod("getActivityList", String::class.java, UserHandle::class.java).apply { isAccessible = true }
            hook(method).intercept { chain ->
                val result = chain.proceed() as? List<*> ?: return@intercept null
                val user = chain.args[1] as? UserHandle ?: return@intercept result
                if (user.hashCode() <= 0) return@intercept result
                val instance = chain.thisObject ?: return@intercept result
                val context = runCatching { contextField.get(instance) as? Context }.getOrNull() ?: return@intercept result
                val shouldHide = runCatching {
                    val response = context.contentResolver.call(
                        Uri.parse("content://kr.stonecold.clonemanager.badge"),
                        "hide_launcher_settings",
                        null,
                        null,
                    ) ?: return@runCatching lastHide.get() ?: false
                    response.getBoolean("hide", false).also { lastHide.set(it) }
                }.getOrDefault(lastHide.get() ?: false)
                if (!shouldHide) return@intercept result
                result.filterNot { info ->
                    val component = runCatching {
                        info?.javaClass?.getMethod("getComponentName")?.invoke(info) as? android.content.ComponentName
                    }.getOrNull()
                    component?.packageName == "com.android.settings"
                }
            }
            Log.i("CloneManager", "Launcher hide settings hook installed: $packageName")
        }.onFailure { Log.w("CloneManager", "Launcher hide settings hook unavailable: $packageName", it) }
    }

    private fun installLauncherMergeWorkTabHook(classLoader: ClassLoader, packageName: String) {
        if (!packageName.contains("launcher", ignoreCase = true)) return
        val managerClass = runCatching {
            classLoader.loadClass("com.android.launcher3.allapps.WorkProfileManager")
        }.getOrNull() ?: return
        val lastMerge = java.util.concurrent.atomic.AtomicReference<Boolean?>(null)
        runCatching {
            val method = managerClass.getDeclaredMethod("getMatcher").apply { isAccessible = true }
            val allAppsField = runCatching { managerClass.getDeclaredField("mAllApps").apply { isAccessible = true } }.getOrNull()
            val contextField = runCatching { managerClass.getDeclaredField("mContext").apply { isAccessible = true } }.getOrNull()
            hook(method).intercept { chain ->
                val result = chain.proceed()
                val instance = chain.thisObject ?: return@intercept result
                val context = runCatching {
                    (contextField?.get(instance) as? Context)
                        ?: (allAppsField?.get(instance) as? android.view.View)?.context
                }.getOrNull() ?: return@intercept result
                val shouldMerge = runCatching {
                    val response = context.contentResolver.call(
                        Uri.parse("content://kr.stonecold.clonemanager.badge"),
                        "merge_launcher_work_tab",
                        null,
                        null,
                    ) ?: return@runCatching lastMerge.get() ?: false
                    response.getBoolean("merge", false).also { lastMerge.set(it) }
                }.getOrDefault(lastMerge.get() ?: false)
                if (shouldMerge) java.util.function.Predicate<Any?> { false } else result
            }
            Log.i("CloneManager", "Launcher merge work tab hook installed: $packageName")
        }.onFailure { Log.w("CloneManager", "Launcher merge work tab hook unavailable: $packageName", it) }
    }

    private fun queryBadgeColor(context: Context, user: UserHandle): Int? {
        val id = user.hashCode()
        if (id <= 0) return null
        val serial = context.getSystemService(UserManager::class.java).getSerialNumberForUser(user)
        if (serial < 0) return null
        val response = context.contentResolver.call(
            Uri.parse("content://kr.stonecold.clonemanager.badge"),
            "color",
            null,
            Bundle().apply { putInt("id", id); putLong("serial", serial) },
        ) ?: return null
        return if (response.containsKey("color")) response.getInt("color") else null
    }
}

private class BadgedIconDrawable(
    private val base: Drawable,
    private val badge: Drawable,
) : Drawable() {
    override fun onBoundsChange(bounds: Rect) {
        base.bounds = bounds
        val size = (minOf(bounds.width(), bounds.height()) * 0.44f).toInt().coerceAtLeast(1)
        badge.setBounds(bounds.right - size, bounds.bottom - size, bounds.right, bounds.bottom)
    }

    override fun draw(canvas: Canvas) {
        base.draw(canvas)
        badge.draw(canvas)
    }

    override fun getIntrinsicWidth(): Int = base.intrinsicWidth
    override fun getIntrinsicHeight(): Int = base.intrinsicHeight
    override fun setAlpha(alpha: Int) { base.alpha = alpha; badge.alpha = alpha }
    @Deprecated("Deprecated in Android") override fun setColorFilter(colorFilter: android.graphics.ColorFilter?) {
        base.colorFilter = colorFilter
        badge.colorFilter = colorFilter
    }
    @Deprecated("Deprecated in Android") override fun getOpacity(): Int = android.graphics.PixelFormat.TRANSLUCENT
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
