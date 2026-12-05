package kr.stonecold.clonemanager.profiles

import kotlinx.coroutines.runBlocking
import kr.stonecold.clonemanager.root.RootCommand
import kr.stonecold.clonemanager.root.RootResult
import kr.stonecold.clonemanager.root.RootRunner
import org.junit.Assert.assertEquals
import org.junit.Test

class ProfileRepositoryTest {
    @Test fun parsesUnnamedCloneProfiles() {
        val profiles = parseUsers("1: id=13, name=, type=profile.CLONE, flags=PROFILE (parentId=0) (running)")
        assertEquals("", profiles.single().name)
        assertEquals(true, profiles.single().running)
    }
    @Test fun readsUsersFromRoot() = runBlocking {
        val fake = object : RootRunner {
            override suspend fun run(command: RootCommand) = RootResult(0, "0: id=0, name=Owner, type=full.SYSTEM, flags=PRIMARY (running)", "")
        }
        assertEquals(0, ProfileRepository(fake).list().single().id)
    }
    @Test fun installingIntoStoppedProfileStartsItAfterInstallation() = runBlocking {
        val identity = ProfileIdentity(10, 21, 0, "android.os.usertype.profile.CLONE")
        val store = object : IdentityStore {
            override fun find(id: Int) = identity.takeIf { it.id == id }
            override fun put(identity: ProfileIdentity) = Unit
            override fun remove(id: Int) = Unit
        }
        val commands = mutableListOf<RootCommand>()
        val fake = object : RootRunner {
            override suspend fun run(command: RootCommand): RootResult {
                commands.add(command)
                val output = when (command) {
                    RootCommand.UserDetails -> "  UserInfo{10:clone:1000} serialNo=21 isPrimary=false parentId=0\n    Type: android.os.usertype.profile.CLONE"
                    RootCommand.ListUsers -> "0: id=0, name=Owner, type=full.SYSTEM, flags=PRIMARY (running)\n1: id=10, name=clone, type=profile.CLONE, flags=PROFILE (parentId=0)"
                    is RootCommand.ListPackages -> "package:com.example.app"
                    is RootCommand.StartUser -> "Success: user started"
                    else -> "Success"
                }
                return RootResult(0, output, "")
            }
        }
        ProfileRepository(fake, store).installAndStart(10, "com.example.app")
        assertEquals(true, commands.indexOf(RootCommand.InstallExisting(10, "com.example.app")) < commands.indexOf(RootCommand.StartUser(10)))
        assertEquals(true, commands.contains(RootCommand.StartUser(10)))
    }
    @Test fun alreadyRunningProfileIsNotStartedAgain() = runBlocking {
        val identity = ProfileIdentity(10, 21, 0, "android.os.usertype.profile.CLONE")
        val store = object : IdentityStore {
            override fun find(id: Int) = identity.takeIf { it.id == id }
            override fun put(identity: ProfileIdentity) = Unit
            override fun remove(id: Int) = Unit
        }
        val commands = mutableListOf<RootCommand>()
        val fake = object : RootRunner {
            override suspend fun run(command: RootCommand): RootResult {
                commands.add(command)
                val output = when (command) {
                    RootCommand.UserDetails -> "UserInfo{10:clone:1000} serialNo=21 isPrimary=false parentId=0\nType: android.os.usertype.profile.CLONE"
                    RootCommand.ListUsers -> "0: id=10, name=clone, type=profile.CLONE, flags=PROFILE (parentId=0) (running)"
                    is RootCommand.ListPackages -> "package:com.example.app"
                    else -> "Success"
                }
                return RootResult(0, output, "")
            }
        }
        ProfileRepository(fake, store).installAndStart(10, "com.example.app")
        assertEquals(false, commands.any { it is RootCommand.StartUser })
    }
}
