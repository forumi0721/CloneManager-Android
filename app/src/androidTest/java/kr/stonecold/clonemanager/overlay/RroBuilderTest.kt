package kr.stonecold.clonemanager.overlay

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.apksig.ApkVerifier
import kotlinx.coroutines.runBlocking
import kr.stonecold.clonemanager.root.RootCommand
import kr.stonecold.clonemanager.root.RootResult
import kr.stonecold.clonemanager.root.RootRunner
import kr.stonecold.clonemanager.root.toShell
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RroBuilderTest {
    @Test fun buildsAndSignsRroOnDevice() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val runner = object : RootRunner {
            override suspend fun run(command: RootCommand): RootResult {
                val handles = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommandRw("su")
                android.os.ParcelFileDescriptor.AutoCloseOutputStream(handles[1]).bufferedWriter().use { writer ->
                    writer.write(command.toShell())
                    writer.write("\nstatus=\$?; echo __CLONEMANAGER_EXIT__\$status; exit \$status\n")
                }
                val text = android.os.ParcelFileDescriptor.AutoCloseInputStream(handles[0]).bufferedReader().use { it.readText() }
                val match = Regex("__CLONEMANAGER_EXIT__(\\d+)").find(text)
                val exitCode = match?.groupValues?.get(1)?.toIntOrNull() ?: -1
                return RootResult(exitCode, text, "")
            }
        }
        val output = RroBuilder(context, runner).build(Limits(totalUsers = 7, runningUsers = 7, cloneProfiles = 5))
        assertTrue(output.isFile)
        val result = ApkVerifier.Builder(output).setMinCheckedPlatformVersion(33).build().verify()
        assertTrue(result.errors.toString(), result.isVerified && result.isVerifiedUsingV2Scheme)
    }
}
