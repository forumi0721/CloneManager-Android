package kr.stonecold.clonemanager.overlay

import java.io.File
import java.util.zip.ZipFile
import org.junit.Assert.assertTrue
import org.junit.Test

class MemoryLimitPackageTest {
    @Test fun createsMemoryLimitModuleArchive() {
        val file = File.createTempFile("memory-limit-", ".zip")
        try {
            MemoryLimitPackage.create(file)
            ZipFile(file).use { zip ->
                val prop = zip.getInputStream(zip.getEntry("module.prop")).bufferedReader().readText()
                val customize = zip.getInputStream(zip.getEntry("customize.sh")).bufferedReader().readText()
                val systemProp = zip.getInputStream(zip.getEntry("system.prop")).bufferedReader().readText()
                val service = zip.getInputStream(zip.getEntry("service.sh")).bufferedReader().readText()

                assertTrue(prop.contains("id=clonemanager-memory"))
                assertTrue(customize.contains("service.sh"))
                assertTrue(systemProp.contains("ro.lmk.swap_free_low_percentage=5"))
                assertTrue(systemProp.contains("ro.lmk.psi_complete_stall_ms=150"))
                assertTrue(service.startsWith("#!/system/bin/sh\n"))
                assertTrue(service.contains("/proc/sys/vm/swappiness"))
            }
        } finally {
            file.delete()
        }
    }
}
