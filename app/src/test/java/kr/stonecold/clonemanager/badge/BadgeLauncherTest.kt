package kr.stonecold.clonemanager.badge

import org.junit.Assert.*
import org.junit.Test

class BadgeLauncherTest {
    @Test fun onlyActiveScopedSupportedLauncherEnablesControls() {
        assertNull(availableBadgeLauncher("com.zui.launcher", null))
        assertNull(availableBadgeLauncher("com.zui.launcher", emptySet()))
        assertNull(availableBadgeLauncher("other.launcher", setOf("other.launcher")))
        assertEquals("com.zui.launcher", availableBadgeLauncher("com.zui.launcher", setOf("com.zui.launcher"))?.packageName)
    }
}
