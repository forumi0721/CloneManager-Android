package kr.stonecold.clonemanager.optimization

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceOptimizationTest {
    @Test fun supportsConfiguredLenovoDevices() {
        assertEquals(1, deviceOptimizations("Lenovo", "TB320FC").size)
        assertEquals(1, deviceOptimizations("Lenovo", "TB371FC").size)
        assertTrue(deviceOptimizations("Lenovo", "TB321FC").isEmpty())
        assertTrue(deviceOptimizations("Other", "TB320FC").isEmpty())
    }
}
