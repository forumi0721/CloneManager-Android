package kr.stonecold.clonemanager.overlay

import org.junit.Assert.*
import org.junit.Test

class RroInspectionTest {
    private val output = """Package name=kr.stonecold.clonemanager.overlay id=7f
resource 0x7f010000 integer/config_multiuserMaxRunningUsers
  () 7
resource 0x7f010001 integer/config_multiuserMaximumUsers
  () 7
A: package="kr.stonecold.clonemanager.overlay"
A: targetPackage(0x01010021)="android"
E: user-types (line=1)
E: change-user-type (line=1)
E: profile-type (line=1)
A: max-allowed-per-parent=5
A: name="android.os.usertype.profile.CLONE"
"""
    @Test fun acceptsRequestedValuesAndMigration() {
        assertTrue(inspectOverlay(output, Limits(7, 7, 5), hasMigration = true))
    }
    @Test fun rejectsCloneLimitOnAnotherProfile() {
        val misplaced = output.replace("A: max-allowed-per-parent=5\nA: name=\"android.os.usertype.profile.CLONE\"", "A: max-allowed-per-parent=5\nA: name=\"android.os.usertype.profile.MANAGED\"\nE: profile-type (line=1)\nA: max-allowed-per-parent=2\nA: name=\"android.os.usertype.profile.CLONE\"")
        assertFalse(inspectOverlay(misplaced, Limits(7, 7, 5), hasMigration = true))
    }
    @Test fun rejectsWrongValuesAndMissingMigration() {
        assertFalse(inspectOverlay(output.replace("  () 7", "  () 4"), Limits(7, 7, 5), hasMigration = true))
        assertFalse(inspectOverlay(output.replace("E: change-user-type", "E: other"), Limits(7, 7, 5), hasMigration = true))
        assertFalse(inspectOverlay(output.replace("=\"android\"", "=\"other\""), Limits(7, 7, 5), hasMigration = true))
    }
}
