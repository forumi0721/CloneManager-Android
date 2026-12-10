package kr.stonecold.clonemanager.badge

data class BadgeLauncher(val packageName: String, val label: String)

val supportedBadgeLaunchers = listOf(
    BadgeLauncher("com.zui.launcher", "ZUI Launcher"),
    BadgeLauncher("com.android.launcher3", "Launcher3"),
)

fun availableBadgeLauncher(home: String?, scope: Set<String>?): BadgeLauncher? =
    supportedBadgeLaunchers.firstOrNull { it.packageName == home && scope?.contains(it.packageName) == true }

fun detectedBadgeLauncher(home: String?): BadgeLauncher? =
    supportedBadgeLaunchers.firstOrNull { it.packageName == home }
