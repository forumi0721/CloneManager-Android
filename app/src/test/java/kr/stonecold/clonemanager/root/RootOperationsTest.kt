package kr.stonecold.clonemanager.root

import org.junit.Assert.assertEquals
import org.junit.Test

class RootOperationsTest {
    @Test fun createsCloneWithQuotedName() {
        assertEquals("pm create-user --profileOf 0 --user-type android.os.usertype.profile.CLONE '복제 1'", RootCommand.CreateClone(0, "복제 1").toShell())
    }
    @Test(expected = IllegalArgumentException::class) fun rejectsShellName() { RootCommand.CreateClone(0, "a';id").toShell() }
    @Test(expected = IllegalArgumentException::class) fun rejectsOwnerDeletion() { RootCommand.RemoveUser(0).toShell() }
    @Test(expected = IllegalArgumentException::class) fun rejectsOwnerStart() { RootCommand.StartUser(0).toShell() }
    @Test(expected = IllegalArgumentException::class) fun rejectsOwnerInstall() { RootCommand.InstallExisting(0, "com.example.app").toShell() }
    @Test fun removesAppOnlyForTargetUser() {
        assertEquals("pm uninstall --user 10 com.example.app", RootCommand.RemovePackage(10, "com.example.app").toShell())
    }
    @Test(expected = IllegalArgumentException::class) fun rejectsOwnerPackageRemoval() { RootCommand.RemovePackage(0, "com.example.app").toShell() }
}
