package kr.stonecold.clonemanager.overlay

import org.junit.Assert.*
import org.junit.Test

class UserTypesXmlTest {
    private val original = """<user-types version="1"><change-user-type from="android.os.usertype.profile.MANAGED" to="android.os.usertype.profile.CLONE" whenVersionLeq="0"/><profile-type name="android.os.usertype.profile.MANAGED" max-allowed-per-parent="1" vendor="keep"/><profile-type name="android.os.usertype.profile.CLONE" max-allowed-per-parent="4"/></user-types>"""

    @Test fun acceptsEmptyUserTypesWithoutVersion() {
        val xml = UserTypesXml.setCloneLimit("<user-types/>", 5)
        assertTrue(xml.contains("android.os.usertype.profile.CLONE"))
        assertTrue(xml.contains("max-allowed-per-parent=\"5\""))
    }

    @Test(expected = IllegalArgumentException::class) fun refusesUnexpectedRoot() {
        UserTypesXml.setCloneLimit("<other/>", 5)
    }

    @Test fun preservesMigrationAndManagedAndChangesClone() {
        val xml = UserTypesXml.setCloneLimit(original, 5)
        assertTrue(xml.contains("version=\"1\""))
        assertTrue(xml.contains("whenVersionLeq=\"0\""))
        assertTrue(xml.contains("vendor=\"keep\""))
        assertTrue(xml.contains("max-allowed-per-parent=\"5\""))
        assertTrue(xml.contains("max-allowed-per-parent=\"1\""))
    }
    @Test fun addsCloneWithoutDiscardingMigration() {
        val input = """<user-types version="1"><change-user-type from="android.os.usertype.profile.MANAGED" to="android.os.usertype.profile.CLONE" whenVersionLeq="0"/></user-types>"""
        val xml = UserTypesXml.setCloneLimit(input, 5)
        assertTrue(xml.contains("whenVersionLeq=\"0\""))
        assertTrue(xml.contains("max-allowed-per-parent=\"5\""))
    }
    @Test fun raisesExplicitGlobalCloneLimitWhenNeeded() {
        val xml = UserTypesXml.setCloneLimit("""<user-types version="1"><profile-type name="android.os.usertype.profile.CLONE" max-allowed="4" max-allowed-per-parent="4"/></user-types>""", 5)
        assertTrue(xml.contains("max-allowed=\"5\""))
    }
    @Test fun keepsUnboundedGlobalCloneLimit() {
        val xml = UserTypesXml.setCloneLimit("""<user-types version="1"><profile-type name="android.os.usertype.profile.CLONE" max-allowed="-1"/></user-types>""", 5)
        assertTrue(xml.contains("max-allowed=\"-1\""))
    }
    @Test(expected = IllegalArgumentException::class) fun refusesDuplicateCloneTypes() {
        UserTypesXml.setCloneLimit("""<user-types version="1"><profile-type name="android.os.usertype.profile.CLONE"/><profile-type name="android.os.usertype.profile.CLONE"/></user-types>""", 5)
    }
    @Test(expected = IllegalArgumentException::class) fun refusesExternalEntities() {
        UserTypesXml.setCloneLimit("""<!DOCTYPE user-types [<!ENTITY xxe SYSTEM "file:///etc/passwd">]><user-types version="1">&xxe;</user-types>""", 5)
    }
    @Test(expected = IllegalArgumentException::class) fun refusesInvalidLimit() { UserTypesXml.setCloneLimit(original, 0) }
}
