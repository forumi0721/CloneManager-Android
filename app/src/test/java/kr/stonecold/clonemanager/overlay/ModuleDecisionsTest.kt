package kr.stonecold.clonemanager.overlay

import org.junit.Assert.*
import org.junit.Test

class ModuleDecisionsTest {
    @Test fun reusesOnlyExactAppliedLimits() {
        assertFalse(shouldGenerate(ModuleState.Applied(7, 7, 5), Limits(7, 7, 5)))
        assertTrue(shouldGenerate(ModuleState.Applied(7, 7, 4), Limits(7, 7, 5)))
        assertTrue(shouldGenerate(ModuleState.PendingReboot, Limits(7, 7, 5)))
    }
    @Test fun identifiesInstalledStatusWithMetadata() {
        assertEquals("installed", moduleKind("installed\nfingerprint=x\ntotal=7\n"))
        assertEquals("pending", moduleKind("pending\n"))
    }
}
