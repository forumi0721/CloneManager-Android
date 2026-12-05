package kr.stonecold.clonemanager.profiles

import kotlinx.coroutines.runBlocking
import kr.stonecold.clonemanager.root.RootCommand
import kr.stonecold.clonemanager.root.RootResult
import kr.stonecold.clonemanager.root.RootRunner
import org.junit.Assert.assertEquals
import org.junit.Test

class ProfileRepositoryTest {
    @Test fun readsUsersFromRoot() = runBlocking {
        val fake = object : RootRunner {
            override suspend fun run(command: RootCommand) = RootResult(0, "0: id=0, name=Owner, type=full.SYSTEM, flags=PRIMARY (running)", "")
        }
        assertEquals(0, ProfileRepository(fake).list().single().id)
    }
}
