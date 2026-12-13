package kr.stonecold.clonemanager.badge

import org.junit.Assert.*
import org.junit.Test

class BadgeLauncherTest {
    @Test fun onlyActiveScopedSupportedLauncherEnablesControls() {
        assertNull(availableBadgeLauncher("com.zui.launcher", null))
        assertNull(availableBadgeLauncher("com.zui.launcher", emptySet()))
        assertEquals("other.launcher", availableBadgeLauncher("other.launcher", setOf("other.launcher"))?.packageName)
        assertNull(availableBadgeLauncher("other.launcher", setOf("com.android.launcher3")))
        assertEquals("com.zui.launcher", availableBadgeLauncher("com.zui.launcher", setOf("com.zui.launcher"))?.packageName)
        assertEquals("com.android.launcher3", availableBadgeLauncher("com.android.launcher3", setOf("com.android.launcher3"))?.packageName)
        assertEquals("com.android.launcher3", detectedBadgeLauncher("com.android.launcher3")?.packageName)
        assertNull(detectedBadgeLauncher("other.launcher"))
    }
}
