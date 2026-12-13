package kr.stonecold.clonemanager.badge

data class BadgeLauncher(val packageName: String, val label: String)

val supportedBadgeLaunchers = listOf(
    BadgeLauncher("com.zui.launcher", "ZUI Launcher"),
    BadgeLauncher("com.android.launcher3", "Launcher3"),
)

fun availableBadgeLauncher(home: String?, scope: Set<String>?): BadgeLauncher? =
    home?.takeIf { scope?.contains(it) == true }?.let { name ->
        supportedBadgeLaunchers.firstOrNull { it.packageName == name } ?: BadgeLauncher(name, name)
    }

fun detectedBadgeLauncher(home: String?): BadgeLauncher? =
    supportedBadgeLaunchers.firstOrNull { it.packageName == home }
