package kr.stonecold.clonemanager.overlay

import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

const val ADGUARD_BYPASS_MODULE_ID = "clonemanager-adguard-bypass"

object AdguardBypassPackage {
    fun create(output: File, service: String): File {
        require(service.startsWith("#!/system/bin/sh\n")) { "Invalid service script" }
        val metadata = """id=$ADGUARD_BYPASS_MODULE_ID
name=CloneManager AdGuard Profile Bypass
version=v1
versionCode=1
author=CloneManager
description=Bypasses subsequent IPv4 NAT OUTPUT rules for secondary users
"""
        val customize = """#!/system/bin/sh
set_perm_recursive "${'$'}MODPATH" 0 0 0755 0644
set_perm "${'$'}MODPATH/service.sh" 0 0 0755
set_perm "${'$'}MODPATH/uninstall.sh" 0 0 0755
"""
        val uninstall = """#!/system/bin/sh
while /system/bin/iptables -w -t nat -D OUTPUT -m owner ! --uid-owner 0-99999 -m comment --comment clonemanager-adguard-bypass -j RETURN 2>/dev/null; do :; done
"""
        try {
            ZipOutputStream(output.outputStream().buffered()).use { zip ->
                fun add(name: String, text: String) {
                    zip.putNextEntry(ZipEntry(name))
                    zip.write(text.toByteArray())
                    zip.closeEntry()
                }
                add("module.prop", metadata)
                add("customize.sh", customize)
                add("service.sh", service)
                add("uninstall.sh", uninstall)
            }
            return output
        } catch (e: Exception) {
            output.delete()
            throw e
        }
    }
}
