package kr.stonecold.clonemanager.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class AppOrderingTest {
    @Test fun bulkCandidatesExcludeProtectedAndAlreadyDisabledApps() {
        val apps = listOf(AppEntry("com.example.a", "A"), AppEntry("com.example.b", "B", protected = true), AppEntry("com.example.c", "C"))
        assertEquals(listOf("com.example.a"), bulkDisableCandidates(apps, setOf("com.example.c")).map { it.packageName })
    }
    @Test fun installedAppsAppearFirstAndEachGroupIsAlphabetical() {
        val apps = listOf(AppEntry("com.example.z", "Zebra"), AppEntry("com.example.a", "Alpha"), AppEntry("com.example.b", "Beta"))
        val ordered = orderApps(apps, setOf("com.example.z", "com.example.b"))
        assertEquals(listOf("Beta", "Zebra", "Alpha"), ordered.map { it.label })
    }
}

class BulkProgressTest {
    @Test fun tracksSuccessAndFailureSeparately() {
        val start = BulkProgress(total = 2)
        val success = start.record("com.example.one", null)
        val finished = success.record("com.example.two", "denied")
        assertEquals(2, finished.processed)
        assertEquals(1, finished.succeeded)
        assertEquals(listOf("com.example.two: denied"), finished.failures)
    }
    @Test fun defaultCloneCleanupIncludesOnlyRequestedPackagesPresent() {
        assertEquals(listOf("com.android.settings", "kr.stonecold.clonemanager"), cloneDefaultDisableCandidates(setOf("com.android.settings", "kr.stonecold.clonemanager", "com.android.systemui")))
        assertEquals(emptyList<String>(), cloneDefaultDisableCandidates(setOf("com.android.systemui")))
    }
    @Test fun cloneSettingsAndManagerAreEligibleButOtherSystemUidAppsRemainProtected() {
        assertEquals(false, protectedSystemApp("com.android.settings", 1000, true, "com.zui.launcher", "com.google.android.inputmethod.latin"))
        assertEquals(false, protectedSystemApp("kr.stonecold.clonemanager", 10123, false, "com.zui.launcher", "com.google.android.inputmethod.latin"))
        assertEquals(true, protectedSystemApp("com.android.systemui", 1000, true, "com.zui.launcher", "com.google.android.inputmethod.latin"))
    }
    @Test fun onlyActualDefaultsAreProtected() {
        val protected = protectedSystemApp("com.google.android.apps.kids.home", 10123, false, "com.zui.launcher", "com.google.android.inputmethod.latin")
        assertEquals(false, protected)
        assertEquals(false, protectedSystemApp("com.google.android.googlequicksearchbox", 10123, false, "com.zui.launcher", "com.google.android.inputmethod.latin"))
        assertEquals(true, protectedSystemApp("com.zui.launcher", 10123, false, "com.zui.launcher", "com.google.android.inputmethod.latin"))
        assertEquals(true, protectedSystemApp("com.google.android.inputmethod.latin", 10123, false, "com.zui.launcher", "com.google.android.inputmethod.latin"))
    }
}
