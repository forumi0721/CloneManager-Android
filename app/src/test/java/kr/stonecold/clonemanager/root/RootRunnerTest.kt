package kr.stonecold.clonemanager.root

import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class RootRunnerTest {
    @Test fun capturesStdoutAndStderrSeparately() = runBlocking {
        val runner = SuRootRunner(2000) { ProcessBuilder("sh", "-c", "echo out; echo err >&2; exit 7").start() }
        val result = runner.run(RootCommand.Check)
        assertEquals(7, result.exitCode)
        assertEquals("out", result.output.trim())
        assertEquals("err", result.error.trim())
    }
    @Test fun terminatesTimedOutProcess() = runBlocking {
        val runner = SuRootRunner(100) { ProcessBuilder("sh", "-c", "sleep 5").start() }
        assertTrue(runner.run(RootCommand.Check).timedOut)
    }
    @Test fun cancellationDoesNotHang() = runBlocking {
        val runner = SuRootRunner(10000) { ProcessBuilder("sh", "-c", "sleep 5").start() }
        val job = launch { runner.run(RootCommand.Check) }
        delay(100)
        job.cancelAndJoin()
        assertTrue(job.isCancelled)
    }
}
