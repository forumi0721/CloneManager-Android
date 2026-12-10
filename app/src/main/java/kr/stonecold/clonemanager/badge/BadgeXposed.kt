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
import io.github.libxposed.api.XposedModule
import io.github.libxposed.api.XposedModuleInterface.PackageReadyParam

class BadgeXposed : XposedModule() {
    override fun onPackageReady(param: PackageReadyParam) {
        when (param.packageName) {
            "com.zui.launcher", "com.android.launcher3" -> installLauncher3Hook(param.classLoader)
            "com.android.settings" -> installSettingsHook(param.classLoader)
        }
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

    private fun installLauncher3Hook(classLoader: ClassLoader) {
        runCatching {
            val (itemClass, infoClass) = listOf("com.android.launcher3.model.data", "com.zui.launcher.model.data")
                .firstNotNullOfOrNull { pkg ->
                    runCatching {
                        classLoader.loadClass("$pkg.ItemInfoWithIcon") to classLoader.loadClass("$pkg.ItemInfo")
                    }.getOrNull()
                } ?: return@runCatching
            val userField = infoClass.getDeclaredField("user").apply { isAccessible = true }
            val method = itemClass.getDeclaredMethod("newIcon", Context::class.java, Int::class.javaPrimitiveType).apply { isAccessible = true }
            hook(method).intercept { chain ->
                val result = chain.proceed()
                runCatching {
                    val item = chain.thisObject ?: return@runCatching
                    val context = chain.args[0] as? Context ?: return@runCatching
                    val user = userField.get(item) as? UserHandle ?: return@runCatching
                    val id = user.hashCode()
                    if (id <= 0 || result == null) return@runCatching
                    val bitmap = itemClass.getField("bitmap").get(item)
                    val flags = bitmap.javaClass.getField("flags").getInt(bitmap)
                    if (flags and 4 == 0) return@runCatching
                    val serial = context.getSystemService(UserManager::class.java).getSerialNumberForUser(user)
                    if (serial < 0) return@runCatching
                    val response = context.contentResolver.call(Uri.parse("content://kr.stonecold.clonemanager.badge"), "color", null,
                        Bundle().apply { putInt("id", id); putLong("serial", serial) }) ?: return@runCatching
                    if (!response.containsKey("color")) return@runCatching
                    val badge = ColorBadge(response.getInt("color"))
                    result.javaClass.getMethod("setBadge", Drawable::class.java).invoke(result, badge)
                }
                result
            }
        }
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
