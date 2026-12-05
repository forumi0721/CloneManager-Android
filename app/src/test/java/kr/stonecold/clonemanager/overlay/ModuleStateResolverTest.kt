package kr.stonecold.clonemanager.overlay

import org.junit.Assert.*
import org.junit.Test

class ModuleStateResolverTest {
    private val metadata = "installed\nfingerprint=device/build\ntotal=7\nrunning=7\nclone=5\n"
    @Test fun detectsAppliedOnlyWithExactActiveOverlayAndEffectiveValues() {
        val result = resolveModuleState(metadata, "device/build", "[x] kr.stonecold.clonemanager.overlay\n", 7, 7, 5)
        assertEquals(ModuleState.Applied(7, 7, 5), result)
        assertTrue(resolveModuleState(metadata, "device/build", "[x] kr.stonecold.clonemanager.overlay.other", 7, 7, 5) is ModuleState.NotApplied)
        assertTrue(resolveModuleState(metadata, "device/build", "[x] kr.stonecold.clonemanager.overlay", 4, 7, 5) is ModuleState.NotApplied)
    }
    @Test fun detectsPendingAndFingerprintChanges() {
        assertEquals(ModuleState.PendingReboot, resolveModuleState("pending\n", "device/build", "", null, null, null))
        assertTrue(resolveModuleState(metadata, "other/build", "", null, null, null) is ModuleState.NotApplied)
    }
    @Test fun rejectsCorruptMetadata() {
        assertTrue(resolveModuleState("installed\nfingerprint=device/build\ntotal=bad\n", "device/build", "", null, null, null) is ModuleState.NotApplied)
    }
}
