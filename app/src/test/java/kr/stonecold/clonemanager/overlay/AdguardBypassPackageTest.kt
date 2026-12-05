package kr.stonecold.clonemanager.overlay

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.nio.file.Files
import java.util.zip.ZipFile

class AdguardBypassPackageTest {
    @Test fun packagesIndependentServiceAndCleanupScripts() {
        val dir = Files.createTempDirectory("bypass-module").toFile()
        try {
            val output = AdguardBypassPackage.create(dir.resolve("module.zip"), "#!/system/bin/sh\nexit 0\n")
            ZipFile(output).use { zip ->
                assertNotNull(zip.getEntry("service.sh"))
                assertNotNull(zip.getEntry("uninstall.sh"))
                assertNotNull(zip.getEntry("customize.sh"))
                assertEquals(true, zip.getInputStream(zip.getEntry("module.prop")).bufferedReader().readText().contains("id=clonemanager-adguard-bypass"))
                assertEquals(null, zip.getEntry("system/product/overlay/CloneManager/CloneManagerOverlay.apk"))
            }
        } finally { dir.deleteRecursively() }
    }
}
