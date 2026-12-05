package kr.stonecold.clonemanager.root

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

class RootCommandTest {
    @Test fun emptyCloneNameIsPassedAsAnEmptyArgument() {
        assertEquals("pm create-user --profileOf 0 --user-type android.os.usertype.profile.CLONE ''", RootCommand.CreateClone(0, "").toShell())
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

    @Test(expected = IllegalArgumentException::class) fun rejectsNegativeUser() {
        RootCommand.ListPackages(-1).toShell()
    }
}
