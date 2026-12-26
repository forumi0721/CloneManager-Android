package kr.stonecold.clonemanager.overlay

import java.io.File
import java.util.zip.ZipFile
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MemoryLimitPackageTest {
    @Test fun createsCombinedMemoryLimitModuleArchive() {
        val file = File.createTempFile("memory-limit-", ".zip")
        try {
            MemoryLimitPackage.create(file, enableLmkd = true, enableVm = true)
            ZipFile(file).use { zip ->
                val prop = zip.getInputStream(zip.getEntry("module.prop")).bufferedReader().readText()
                val customize = zip.getInputStream(zip.getEntry("customize.sh")).bufferedReader().readText()
                val systemProp = zip.getInputStream(zip.getEntry("system.prop")).bufferedReader().readText()
                val service = zip.getInputStream(zip.getEntry("service.sh")).bufferedReader().readText()
                val meta = zip.getInputStream(zip.getEntry("clonemanager.properties")).bufferedReader().readText()

                assertTrue(prop.contains("id=clonemanager-memory"))
                assertTrue(customize.contains("stonecold-conf"))
                assertTrue(systemProp.contains("ro.lmk.swap_free_low_percentage=5"))
                assertTrue(service.startsWith("#!/system/bin/sh\n"))
                assertTrue(meta.contains("lmkd=true"))
                assertTrue(meta.contains("vm=true"))
            }
        } finally {
            file.delete()
        }
    }

    @Test fun createsLmkdOnlyArchive() {
        val file = File.createTempFile("memory-lmkd-", ".zip")
        try {
            MemoryLimitPackage.create(file, enableLmkd = true, enableVm = false)
            ZipFile(file).use { zip ->
                assertNotNull(zip.getEntry("system.prop"))
                assertNull(zip.getEntry("service.sh"))
            }
        } finally {
            file.delete()
        }
    }

    @Test fun createsVmOnlyArchive() {
        val file = File.createTempFile("memory-vm-", ".zip")
        try {
            MemoryLimitPackage.create(file, enableLmkd = false, enableVm = true)
            ZipFile(file).use { zip ->
                assertNull(zip.getEntry("system.prop"))
                assertNotNull(zip.getEntry("service.sh"))
            }
        } finally {
            file.delete()
        }
    }
}
