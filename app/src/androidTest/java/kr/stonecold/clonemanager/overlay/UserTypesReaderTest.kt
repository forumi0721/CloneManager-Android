package kr.stonecold.clonemanager.overlay

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class UserTypesReaderTest {
    @Test fun readsEffectiveXmlAndPreservesMigration() {
        val id = android.content.res.Resources.getSystem().getIdentifier("config_user_types", "xml", "android")
        check(id != 0)
        val source = UserTypesReader.readSystemXml(id)
        assertTrue(source.contains("user-types"))
        val transformed = UserTypesXml.setCloneLimit(source, 5)
        assertTrue(transformed.contains("android.os.usertype.profile.CLONE"))
        assertTrue(transformed.contains("max-allowed-per-parent=\"5\""))
    }
}
