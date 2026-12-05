package kr.stonecold.clonemanager.overlay

import java.io.File
import java.util.zip.ZipFile
import org.junit.Assert.*
import org.junit.Test

class ModulePackageTest {
    @Test fun packagesOnlyTheOverlayAndCompatibilityGuard() {
        val dir = java.nio.file.Files.createTempDirectory("module-test-").toFile()
        try {
            val apk = File(dir, "overlay.apk").apply { writeBytes(byteArrayOf(1, 2, 3)) }
            val zip = ModulePackage.create(apk, File(dir, "module.zip"), "Lenovo/device:15/test:user/release-keys", Limits(7, 7, 5))
            ZipFile(zip).use { archive ->
                assertNotNull(archive.getEntry("module.prop"))
                assertNotNull(archive.getEntry("system/product/overlay/CloneManager/CloneManagerOverlay.apk"))
                assertNotNull(archive.getEntry("post-fs-data.sh"))
                assertNull(archive.getEntry("system/framework/framework.jar"))
                val prop = archive.getInputStream(archive.getEntry("module.prop")).bufferedReader().readText()
                assertTrue(prop.contains("id=clonemanager-rro"))
            }
        } finally { dir.deleteRecursively() }
    }
    @Test(expected = IllegalArgumentException::class) fun rejectsShellFingerprint() {
        ModulePackage.create(File("missing"), File("unused"), "x'; reboot", Limits(7, 7, 5))
    }
}
