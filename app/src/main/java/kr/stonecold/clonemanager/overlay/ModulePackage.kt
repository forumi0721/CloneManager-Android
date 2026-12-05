package kr.stonecold.clonemanager.overlay

import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

const val MODULE_ID = "clonemanager-rro"

object ModulePackage {
    fun create(apk: File, output: File, fingerprint: String, limits: Limits): File {
        require(fingerprint.length in 1..256 && fingerprint.matches(Regex("[A-Za-z0-9_.:/-]+"))) { "Invalid build fingerprint" }
        require(apk.isFile && apk.length() > 0) { "Overlay APK is missing" }
        val manifest = """id=$MODULE_ID
name=CloneManager User Limits
version=v1
versionCode=1
author=CloneManager
description=Device-specific Android user limits
"""
        val install = """#!/system/bin/sh
if [ "${'$'}(getprop ro.build.fingerprint)" != '$fingerprint' ]; then
  abort 'This overlay does not match the installed firmware.'
fi
set_perm_recursive "${'$'}MODPATH" 0 0 0755 0644
set_perm "${'$'}MODPATH/post-fs-data.sh" 0 0 0755
"""
        val boot = """#!/system/bin/sh
MODDIR=${'$'}{0%/*}
if [ "${'$'}(getprop ro.build.fingerprint)" != '$fingerprint' ]; then
  touch "${'$'}MODDIR/disable"
fi
"""
        val metadata = """fingerprint=$fingerprint
total=${limits.totalUsers}
running=${limits.runningUsers}
clone=${limits.cloneProfiles}
"""
        try {
            ZipOutputStream(output.outputStream().buffered()).use { zip ->
                fun entry(name: String, bytes: ByteArray) {
                    zip.putNextEntry(ZipEntry(name))
                    zip.write(bytes)
                    zip.closeEntry()
                }
                entry("module.prop", manifest.toByteArray())
                entry("customize.sh", install.toByteArray())
                entry("post-fs-data.sh", boot.toByteArray())
                entry("clonemanager.properties", metadata.toByteArray())
                entry("system/product/overlay/CloneManager/CloneManagerOverlay.apk", apk.readBytes())
            }
            return output
        } catch (e: Exception) {
            output.delete()
            throw e
        }
    }
}
