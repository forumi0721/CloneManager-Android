package kr.stonecold.clonemanager.overlay

import org.junit.Assert.*
import org.junit.Test

class ResourceIdTest {
    @Test fun parsesFrameworkResourceDump() {
        assertEquals(0x01170006, parseUserTypesResourceId("    resource 0x01170006 xml/config_user_types\n"))
    }
    @Test fun parsesOnlyTheExpectedSystemResource() {
        assertEquals(0x01170006, parseUserTypesResourceId("Resolution for 0x01170006 android:xml/config_user_types\n"))
        assertNull(parseUserTypesResourceId("Resolution for 0x01170006 android:xml/other"))
        assertNull(parseUserTypesResourceId("No entry"))
    }
}
