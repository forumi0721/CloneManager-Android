package kr.stonecold.clonemanager.overlay

import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

const val MEMORY_LIMIT_MODULE_ID = "clonemanager-memory"

object MemoryLimitPackage {
    fun create(output: File): File {
        val metadata = """id=$MEMORY_LIMIT_MODULE_ID
name=CloneManager Memory Limit
version=v1
versionCode=1
author=CloneManager
description=Relaxes lmkd and VM memory limits for multi-user clones
"""
        val customize = """#!/system/bin/sh
set_perm_recursive "${'$'}MODPATH" 0 0 0755 0644
set_perm "${'$'}MODPATH/service.sh" 0 0 0755
"""
        val systemProp = """ro.lmk.swap_free_low_percentage=5
ro.lmk.psi_complete_stall_ms=150
ro.lmk.kill_heaviest_task=false
ro.lmk.use_minfree_levels=false
"""
        val service = """#!/system/bin/sh
[ -w /proc/sys/vm/swappiness ] && echo 100 > /proc/sys/vm/swappiness
[ -w /proc/sys/vm/watermark_scale_factor ] && echo 10 > /proc/sys/vm/watermark_scale_factor
[ -w /proc/sys/vm/vfs_cache_pressure ] && echo 100 > /proc/sys/vm/vfs_cache_pressure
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
                add("system.prop", systemProp)
                add("service.sh", service)
            }
            return output
        } catch (e: Exception) {
            output.delete()
            throw e
        }
    }
}
