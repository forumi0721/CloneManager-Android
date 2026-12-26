package kr.stonecold.clonemanager.overlay

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdguardBypassServiceTest {
    @Test fun maintainsOnlyItsOwnRuleAndCleansUp() {
        val dir = Files.createTempDirectory("adguard-service-test").toFile()
        try {
            val source = listOf(File("app/src/main/assets/adguard/service.sh"), File("src/main/assets/adguard/service.sh")).first { it.isFile }
            val bin = File(dir, "bin").apply { mkdirs() }
            val state = File(dir, "rules")
            val installed = File(dir, "adguard-installed").apply { writeText("yes") }
            val module = File(dir, "module").apply { mkdirs() }
            File(module, "module.prop").writeText("id=test\n")
            val iptables = File(bin, "iptables").apply {
                writeText("""#!/bin/sh
case "${'$'}*" in
  *'-S OUTPUT'*) cat "${'$'}TEST_STATE" ;;
  *'-D OUTPUT'*)
    if grep -q clonemanager-adguard-bypass "${'$'}TEST_STATE"; then
      grep -v clonemanager-adguard-bypass "${'$'}TEST_STATE" > "${'$'}TEST_STATE.tmp" || :
      mv "${'$'}TEST_STATE.tmp" "${'$'}TEST_STATE"
    else exit 1; fi ;;
  *'-I OUTPUT 1'*)
    { echo '-A OUTPUT -m owner ! --uid-owner 0-99999 -m comment --comment "clonemanager-adguard-bypass" -j RETURN'; cat "${'$'}TEST_STATE"; } > "${'$'}TEST_STATE.tmp"
    mv "${'$'}TEST_STATE.tmp" "${'$'}TEST_STATE" ;;
  *) exit 1 ;;
esac
"""); setExecutable(true)
            }
            File(bin, "pm").apply {
                writeText("""#!/bin/sh
if [ -f "${'$'}TEST_FAILURE" ]; then exit 1; fi
if [ -f "${'$'}TEST_INSTALLED" ]; then echo package:com.adguard.android; fi
"""); setExecutable(true)
            }
            val service = File(module, "service.sh").apply {
                writeText(source.readText().replace("IPTABLES=/system/bin/iptables", "IPTABLES=\"${iptables.absolutePath}\""))
            }
            fun run(arg: String): Int {
                val process = ProcessBuilder("sh", service.absolutePath, arg).apply {
                    environment()["PATH"] = "${bin.absolutePath}:${System.getenv("PATH")}"
                    environment()["TEST_STATE"] = state.absolutePath
                    environment()["TEST_INSTALLED"] = installed.absolutePath
                    environment()["TEST_FAILURE"] = File(dir, "pm-failure").absolutePath
                    redirectErrorStream(true)
                }.start()
                process.inputStream.copyTo(java.io.OutputStream.nullOutputStream())
                return process.waitFor()
            }
            val original = "-A OUTPUT -m owner ! --uid-owner 0-99999 -j RETURN\n-A OUTPUT -j ADGUARD_OUTPUT\n"
            state.writeText(original)
            assertEquals(0, run("--once"))
            assertTrue(state.readLines().first().contains("clonemanager-adguard-bypass"))
            assertEquals(0, run("--once"))
            assertEquals(1, state.readLines().count { it.contains("clonemanager-adguard-bypass") })
            assertTrue(state.readText().contains(original))
            state.writeText("-A OUTPUT -j OTHER\n" + state.readText())
            assertEquals(0, run("--once"))
            assertTrue(state.readLines().first().contains("clonemanager-adguard-bypass"))
            state.writeText(state.readText().replace("-A OUTPUT -j ADGUARD_OUTPUT\n", ""))
            assertEquals(0, run("--once"))
            assertFalse(state.readText().contains("clonemanager-adguard-bypass"))
            state.writeText(original)
            assertEquals(0, run("--once"))
            val failure = File(dir, "pm-failure").apply { writeText("") }
            assertEquals(1, run("--once"))
            assertTrue(state.readText().contains("clonemanager-adguard-bypass"))
            failure.delete()
            installed.delete()
            assertEquals(2, run("--once"))
            assertEquals(original, state.readText())
            installed.writeText("yes")
            assertEquals(0, run("--once"))
            File(module, "disable").writeText("")
            assertEquals(2, run("--once"))
            assertEquals(original, state.readText())
            File(module, "disable").delete()
            assertEquals(0, run("--once"))
            assertEquals(0, run("--cleanup"))
            assertEquals(original, state.readText())
        } finally { dir.deleteRecursively() }
    }
}
