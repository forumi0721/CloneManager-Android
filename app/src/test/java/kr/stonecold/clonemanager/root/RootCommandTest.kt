package kr.stonecold.clonemanager.root

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

class RootCommandTest {
    @Test fun emptyCloneNameIsPassedAsAnEmptyArgument() {
        assertEquals("pm create-user --profileOf 0 --user-type android.os.usertype.profile.CLONE ''", RootCommand.CreateClone(0, "").toShell())
        assertEquals("pm create-user --profileOf 0 --user-type android.os.usertype.profile.MANAGED 'Work'", RootCommand.CreateClone(0, "Work", "android.os.usertype.profile.MANAGED").toShell())
    }
    @Test fun removingAdguardBypassHandlesOnlyItsOwnPendingAndActiveModule() {
        val command = RootCommand.RemoveAdguardBypass.toShell()
        assertEquals(true, command.contains("/data/adb/modules_update/clonemanager-adguard-bypass"))
        assertEquals(true, command.contains("id=clonemanager-adguard-bypass"))
        assertEquals(false, command.contains("/data/adb/modules/clonemanager-rro"))
    }
    @Test fun adguardWorkspaceIsAcceptedButOtherWorkspaceIsRejected() {
        val cache = File("/tmp/clonemanager-cache")
        val dir = File(cache, "adguard-0123456789abcdef0123456789abcdef")
        assertEquals(true, RootCommand.InstallModule(File(dir, "module.zip"), cache).toShell().contains(dir.path))
    }
    @Test(expected = IllegalArgumentException::class) fun rejectsAdguardWorkspaceEscape() {
        RootCommand.InstallModule(File("/tmp/adguard-0123456789abcdef0123456789abcdef/module.zip"), File("/tmp/private-cache")).toShell()
    }
    @Test fun validCommand() {
        assertEquals("pm install-existing --user 10 com.example.app", RootCommand.InstallExisting(10, "com.example.app").toShell())
    }

    @Test(expected = IllegalArgumentException::class) fun rejectsShellInjection() {
        RootCommand.InstallExisting(10, "com.example.app;id").toShell()
    }

    @Test fun acceptsPrivateCacheWorkspace() {
        val cache = File("/tmp/clonemanager-cache")
        val dir = File(cache, "rro-0123456789abcdef0123456789abcdef")
        assertEquals(true, RootCommand.CompileOverlay(dir, cache).toShell().contains(dir.path))
    }

    @Test(expected = IllegalArgumentException::class) fun rejectsWorkspaceOutsideCache() {
        RootCommand.InspectOverlay(File("/tmp/rro-0123456789abcdef0123456789abcdef"), File("/tmp/private-cache")).toShell()
    }

    @Test fun stopUserUsesForceFlag() {
        assertEquals("am stop-user -w -f 15", RootCommand.StopUser(15).toShell())
    }

    @Test fun removingMemoryLimitHandlesOnlyItsOwnPendingAndActiveModule() {
        val command = RootCommand.RemoveMemoryLimit.toShell()
        assertEquals(true, command.contains("/data/adb/modules_update/clonemanager-memory"))
        assertEquals(true, command.contains("id=clonemanager-memory"))
        assertEquals(false, command.contains("/data/adb/modules/clonemanager-rro"))
    }

    @Test fun memoryWorkspaceIsAccepted() {
        val cache = File("/tmp/clonemanager-cache")
        val dir = File(cache, "memory-0123456789abcdef0123456789abcdef")
        assertEquals(true, RootCommand.InstallModule(File(dir, "module.zip"), cache).toShell().contains(dir.path))
    }

    @Test(expected = IllegalArgumentException::class) fun rejectsNegativeUser() {
        RootCommand.ListPackages(-1).toShell()
    }
}
