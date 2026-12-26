package kr.stonecold.clonemanager.badge

import android.annotation.SuppressLint
import android.content.Context
import androidx.core.net.toUri
import android.os.UserHandle
import android.os.UserManager
import android.util.Log
import io.github.libxposed.api.XposedInterface

/** Clone visibility hooks are separate from badge rendering and other launcher features. */
@SuppressLint("PrivateApi", "DiscouragedPrivateApi")
internal class LauncherCloneHooks(private val xposed: XposedInterface) {
    @Volatile private var lastEnabled = true
    @Volatile private var lastCheckedAt = 0L

    fun install(classLoader: ClassLoader, packageName: String) {
        when (packageName) {
            "com.android.launcher3" -> {
                installMultipleCloneHook(classLoader, packageName, "Launcher3", "com.android.launcher3.util.ItemInfoMatcher")
                installLauncher3PersonalMatcherHook(classLoader)
                installLauncher3AdapterHook(classLoader)
                installLauncher3EmptyProfileHook(classLoader)
            }
            "com.zui.launcher" -> installMultipleCloneHook(
                classLoader, packageName, "ZUI", "com.android.launcher3.util.ItemInfoMatcher",
            )
        }
    }

    private fun enabled(context: Context? = null): Boolean {
        val now = android.os.SystemClock.elapsedRealtime()
        if (lastCheckedAt != 0L && now - lastCheckedAt < 1_000) return lastEnabled
        val caller = context ?: currentApplication() ?: return lastEnabled
        return runCatching {
            val response = caller.contentResolver.call(
                "content://kr.stonecold.clonemanager.badge".toUri(),
                "show_all_launcher_clones", null, null,
            ) ?: return@runCatching lastEnabled
            response.getBoolean("enabled", true).also { lastEnabled = it; lastCheckedAt = now }
        }.getOrDefault(lastEnabled)
    }

    private fun currentApplication(): Context? = runCatching {
        Class.forName("android.app.ActivityThread").getMethod("currentApplication").invoke(null) as? Context
    }.getOrNull()

    private fun installLauncher3AdapterHook(classLoader: ClassLoader) {
        runCatching {
            val container = classLoader.loadClass("com.android.launcher3.allapps.ActivityAllAppsContainerView")
            val holder = classLoader.loadClass("com.android.launcher3.allapps.ActivityAllAppsContainerView\$AdapterHolder")
            val item = classLoader.loadClass("com.android.launcher3.model.data.ItemInfo")
            val typeField = holder.getDeclaredField("mType").apply { isAccessible = true }
            val userField = item.getDeclaredField("user").apply { isAccessible = true }
            val getIdentifier = UserHandle::class.java.getDeclaredMethod("getIdentifier")
            val getUserInfo = UserManager::class.java.getDeclaredMethod("getUserInfo", Int::class.javaPrimitiveType)
            val isClone = getUserInfo.returnType.getDeclaredMethod("isCloneProfile")
            val setup = holder.getDeclaredMethod("setup", android.view.View::class.java, java.util.function.Predicate::class.java)
                .apply { isAccessible = true }
            xposed.hook(setup).intercept { chain ->
                val instance = chain.thisObject ?: return@intercept chain.proceed()
                val view = chain.args[0] as? android.view.View ?: return@intercept chain.proceed()
                if (typeField.getInt(instance) != 0 || !enabled(view.context)) return@intercept chain.proceed()
                @Suppress("UNCHECKED_CAST")
                val original = chain.args[1] as? java.util.function.Predicate<Any?> ?: return@intercept chain.proceed()
                val manager = view.context.getSystemService(UserManager::class.java) ?: return@intercept chain.proceed()
                val filter = java.util.function.Predicate<Any?> { candidate ->
                    original.test(candidate) || runCatching {
                        if (candidate == null || !item.isInstance(candidate)) return@runCatching false
                        val user = userField.get(candidate) as? UserHandle ?: return@runCatching false
                        if (user !in manager.userProfiles) return@runCatching false
                        val info = getUserInfo.invoke(manager, getIdentifier.invoke(user)) ?: return@runCatching false
                        isClone.invoke(info) == true
                    }.getOrDefault(false)
                }
                chain.proceed(arrayOf(view, filter))
            }
            // ART may inline AdapterHolder.setup into the caller before the hook is installed.
            val caller = container.getDeclaredMethod("rebindAdapters", Boolean::class.javaPrimitiveType)
            if (!xposed.deoptimize(caller)) Log.w("CloneManager", "Launcher3 adapter caller could not be deoptimized")
            Log.i("CloneManager", "Launcher3 personal adapter hook installed")
        }.onFailure { Log.w("CloneManager", "Launcher3 personal adapter hook unavailable", it) }
    }

    private fun installLauncher3PersonalMatcherHook(classLoader: ClassLoader) {
        runCatching {
            val matcher = classLoader.loadClass("com.android.launcher3.util.ItemInfoMatcher")
            val item = classLoader.loadClass("com.android.launcher3.model.data.ItemInfo")
            val userField = item.getDeclaredField("user").apply { isAccessible = true }
            val factory = matcher.getDeclaredMethod("ofCurrentOrDualUser", UserManager::class.java, UserHandle::class.java)
                .apply { isAccessible = true }
            if (!java.util.function.Predicate::class.java.isAssignableFrom(factory.returnType)) return@runCatching
            val getIdentifier = UserHandle::class.java.getDeclaredMethod("getIdentifier")
            val getUserInfo = UserManager::class.java.getDeclaredMethod("getUserInfo", Int::class.javaPrimitiveType)
            val isClone = getUserInfo.returnType.getDeclaredMethod("isCloneProfile")
            xposed.hook(factory).intercept { chain ->
                val result = chain.proceed()
                if (!enabled()) return@intercept result
                @Suppress("UNCHECKED_CAST")
                val original = result as? java.util.function.Predicate<Any?> ?: return@intercept result
                val manager = chain.args[0] as? UserManager ?: return@intercept original
                java.util.function.Predicate<Any?> { candidate ->
                    original.test(candidate) || runCatching {
                        if (candidate == null || !item.isInstance(candidate)) return@runCatching false
                        val user = userField.get(candidate) as? UserHandle ?: return@runCatching false
                        if (user !in manager.userProfiles) return@runCatching false
                        val info = getUserInfo.invoke(manager, getIdentifier.invoke(user)) ?: return@runCatching false
                        isClone.invoke(info) == true
                    }.getOrDefault(false)
                }
            }
            Log.i("CloneManager", "Launcher3 personal matcher hook installed")
        }.onFailure { Log.w("CloneManager", "Launcher3 personal matcher hook unavailable", it) }
    }

    private fun installLauncher3EmptyProfileHook(classLoader: ClassLoader) {
        runCatching {
            val cache = classLoader.loadClass("com.android.launcher3.pm.UserCache")
            val contextField = cache.getDeclaredField("mContext").apply { isAccessible = true }
            val method = cache.getDeclaredMethod("getUserProfiles").apply { isAccessible = true }
            xposed.hook(method).intercept { chain ->
                val result = chain.proceed()
                val profiles = result as? List<*> ?: return@intercept result
                if (Thread.currentThread().stackTrace.none {
                        it.className == "com.android.launcher3.model.LoaderTask" && it.methodName == "loadAllApps"
                    }) return@intercept result
                val context = runCatching { contextField.get(chain.thisObject) as? Context }.getOrNull()
                    ?: return@intercept result
                if (!enabled(context)) return@intercept result
                val launcherApps = context.getSystemService(android.content.pm.LauncherApps::class.java)
                    ?: return@intercept result
                profiles.filter { profile ->
                    val user = profile as? UserHandle ?: return@filter true
                    runCatching { launcherApps.getActivityList(null, user).isNotEmpty() }.getOrDefault(true)
                }
            }
            Log.i("CloneManager", "Launcher3 empty profile loader hook installed")
        }.onFailure { Log.w("CloneManager", "Launcher3 empty profile loader hook unavailable", it) }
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
            xposed.hook(method).intercept { chain ->
                val original = chain.proceed()
                if (original == true || !enabled()) return@intercept original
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

}
