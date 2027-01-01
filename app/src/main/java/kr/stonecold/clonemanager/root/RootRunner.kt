package kr.stonecold.clonemanager.root

import java.io.File
import java.io.InputStream
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext

data class RootResult(val exitCode: Int, val output: String, val error: String, val timedOut: Boolean = false)

interface RootRunner {
    suspend fun run(command: RootCommand): RootResult
}

class SuRootRunner internal constructor(
    private val timeoutMillis: Long = 20_000,
    private val launch: (String) -> Process = { command -> ProcessBuilder(resolveSuBinary(), "-c", command).start() },
) : RootRunner {
    override suspend fun run(command: RootCommand): RootResult = withContext(Dispatchers.IO) {
        val process = try {
            launch(command.toShell())
        } catch (e: java.io.IOException) {
            return@withContext RootResult(-1, "", e.message.orEmpty())
        }
        val executor = Executors.newFixedThreadPool(2) { runnable -> Thread(runnable, "clonemanager-root-output").apply { isDaemon = true } }
        val stdout = executor.submit<String> { readBounded(process.inputStream) }
        val stderr = executor.submit<String> { readBounded(process.errorStream) }
        try {
            val commandTimeout = if (command is RootCommand.InstallModule) maxOf(timeoutMillis, 180_000L) else timeoutMillis
            val finished = runInterruptible { process.waitFor(commandTimeout, TimeUnit.MILLISECONDS) }
            if (!finished) {
                RootResult(-1, "", "명령 시간이 초과되었습니다. 실제 상태를 다시 확인하세요.", true)
            } else {
                val output = runInterruptible { stdout.get(2, TimeUnit.SECONDS) }
                val error = runInterruptible { stderr.get(2, TimeUnit.SECONDS) }
                RootResult(process.exitValue(), output, error)
            }
        } finally {
            process.destroyForcibly()
            stdout.cancel(true)
            stderr.cancel(true)
            executor.shutdownNow()
        }
    }

    private fun readBounded(input: InputStream): String {
        val result = StringBuilder()
        val buffer = CharArray(8192)
        input.bufferedReader().use { reader ->
            while (true) {
                val count = reader.read(buffer)
                if (count < 0) break
                val remaining = MAX_OUTPUT_CHARS - result.length
                if (remaining > 0) result.append(buffer, 0, minOf(count, remaining))
            }
        }
        return result.toString()
    }

    private companion object {
        const val MAX_OUTPUT_CHARS = 4 * 1024 * 1024

        fun resolveSuBinary(): String {
            val candidates = listOf(
                "/debug_ramdisk/su",
                "/sbin/su",
                "/system/xbin/su",
                "/system/bin/su",
            )
            return candidates.firstOrNull { path ->
                val file = File(path)
                file.exists() && file.canExecute()
            } ?: "su"
        }
    }
}
