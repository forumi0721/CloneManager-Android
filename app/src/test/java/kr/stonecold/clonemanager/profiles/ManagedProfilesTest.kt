package kr.stonecold.clonemanager.profiles

import kotlinx.coroutines.runBlocking
import kr.stonecold.clonemanager.root.RootCommand
import kr.stonecold.clonemanager.root.RootResult
import kr.stonecold.clonemanager.root.RootRunner
import org.junit.Assert.*
import org.junit.Test

class ManagedProfilesTest {
    private val dump = "  UserInfo{10:Clone:1010} serialNo=10 isPrimary=false parentId=0\n    Type: android.os.usertype.profile.CLONE\n"
    private class Store : IdentityStore {
        val values = mutableMapOf<Int, ProfileIdentity>()
        override fun find(id: Int) = values[id]
        override fun put(identity: ProfileIdentity) { values[identity.id] = identity }
        override fun remove(id: Int) { values.remove(id) }
    }
    @Test fun refusesUnimportedProfileWithoutSendingDelete() = runBlocking {
        val calls = mutableListOf<RootCommand>()
        val runner = object : RootRunner { override suspend fun run(command: RootCommand): RootResult { calls.add(command); return RootResult(0, dump, "") } }
        val repo = ProfileRepository(runner, Store())
        assertFalse(repo.isManaged(10))
        assertTrue(runCatching { repo.remove(10) }.isFailure)
        assertFalse(calls.any { it is RootCommand.RemoveUser })
    }
    @Test fun detectsReusedIdAfterImport() = runBlocking {
        var current = dump
        val runner = object : RootRunner { override suspend fun run(command: RootCommand) = RootResult(0, current, "") }
        val repo = ProfileRepository(runner, Store())
        repo.import(10)
        assertTrue(repo.isManaged(10))
        current = dump.replace("serialNo=10", "serialNo=12")
        assertFalse(repo.isManaged(10))
    }
    @Test fun reportsRemovalStillInProgress() = runBlocking {
        val store = Store().apply { put(ProfileIdentity(10, 10, 0, "android.os.usertype.profile.CLONE")) }
        val runner = object : RootRunner {
            override suspend fun run(command: RootCommand) = when (command) {
                RootCommand.UserDetails -> RootResult(0, dump, "")
                is RootCommand.RemoveUser -> RootResult(0, "Success: removed user", "")
                else -> RootResult(0, "", "")
            }
        }
        val error = runCatching { ProfileRepository(runner, store).remove(10) }.exceptionOrNull()
        assertTrue(error?.message?.contains("정리 중") == true)
        assertNotNull(store.find(10))
    }
    @Test fun refusesChangingSystemAppForUnmanagedProfile() = runBlocking {
        val calls = mutableListOf<RootCommand>()
        val runner = object : RootRunner { override suspend fun run(command: RootCommand): RootResult { calls.add(command); return RootResult(0, dump, "") } }
        assertTrue(runCatching { ProfileRepository(runner, Store()).setPackageEnabled(10, "com.example.system", false) }.isFailure)
        assertFalse(calls.any { it is RootCommand.SetPackageEnabled })
    }
    @Test fun checksActualDisabledStateAfterCommand() = runBlocking {
        val store = Store().apply { put(ProfileIdentity(10, 10, 0, "android.os.usertype.profile.CLONE")) }
        val runner = object : RootRunner {
            override suspend fun run(command: RootCommand) = when (command) {
                RootCommand.UserDetails -> RootResult(0, dump, "")
                is RootCommand.SetPackageEnabled -> RootResult(0, "new state: disabled-user", "")
                is RootCommand.ListDisabledPackages -> RootResult(0, "", "")
                else -> RootResult(0, "package:com.example.system", "")
            }
        }
        assertTrue(runCatching { ProfileRepository(runner, store).setPackageEnabled(10, "com.example.system", false) }.isFailure)
    }
    @Test fun rejectsStopFailureEvenWithZeroExitCode() = runBlocking {
        val store = Store().apply { put(ProfileIdentity(10, 10, 0, "android.os.usertype.profile.CLONE")) }
        val runner = object : RootRunner {
            override suspend fun run(command: RootCommand) = when (command) {
                RootCommand.UserDetails -> RootResult(0, dump, "")
                is RootCommand.StopUser -> RootResult(0, "Switch failed: -4 (Can't stop user 10)", "")
                else -> RootResult(0, "", "")
            }
        }
        assertTrue(runCatching { ProfileRepository(runner, store).stop(10) }.isFailure)
    }
    @Test fun acceptsBlankStopSuccessOutput() = runBlocking {
        val store = Store().apply { put(ProfileIdentity(10, 10, 0, "android.os.usertype.profile.CLONE")) }
        val runner = object : RootRunner {
            override suspend fun run(command: RootCommand) = when (command) {
                RootCommand.UserDetails -> RootResult(0, dump, "")
                is RootCommand.StopUser -> RootResult(0, "", "")
                else -> RootResult(0, "", "")
            }
        }
        assertTrue(runCatching { ProfileRepository(runner, store).stop(10) }.isSuccess)
    }
    @Test fun rejectsActivityLaunchErrorsEvenWithZeroExitCode() = runBlocking {
        val store = Store()
        val identity = ProfileIdentity(10, 10, 0, "android.os.usertype.profile.CLONE")
        store.put(identity)
        val runner = object : RootRunner {
            override suspend fun run(command: RootCommand) = when (command) {
                RootCommand.UserDetails -> RootResult(0, dump, "")
                is RootCommand.LaunchPackage -> RootResult(0, "Error: Activity not started, unable to resolve Intent", "")
                else -> RootResult(0, "", "")
            }
        }
        assertTrue(runCatching { ProfileRepository(runner, store).launch(10, "com.example.app") }.isFailure)
    }
}
