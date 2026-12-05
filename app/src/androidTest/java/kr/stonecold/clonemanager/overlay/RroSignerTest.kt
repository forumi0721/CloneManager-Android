package kr.stonecold.clonemanager.overlay

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import android.content.Context
import com.android.apksig.ApkVerifier
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RroSignerTest {
    @Test fun signsAndVerifiesV2OnDevice() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val input = context.cacheDir.resolve("fixture-overlay.apk")
        val output = context.cacheDir.resolve("fixture-signed.apk")
        androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().context.assets.open("unsigned-overlay.apk").use { it.copyTo(input.outputStream()) }
        RroSigner.sign(input, output)
        val result = ApkVerifier.Builder(output).setMinCheckedPlatformVersion(33).build().verify()
        assertTrue(result.errors.toString(), result.isVerifiedUsingV2Scheme)
        assertTrue(result.errors.toString(), result.isVerified)
    }
}
