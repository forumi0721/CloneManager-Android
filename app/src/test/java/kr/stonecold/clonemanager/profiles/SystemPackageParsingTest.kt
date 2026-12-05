package kr.stonecold.clonemanager.profiles

import org.junit.Assert.assertEquals
import org.junit.Test

class SystemPackageParsingTest {
    @Test fun parsesPerUserPathsAndUids() {
        val result = parseSystemPackageDetails("package:/product/app/Contacts/Contacts.apk=com.google.android.contacts uid:1510176\n")
        assertEquals(SystemPackageDetails("/product/app/Contacts/Contacts.apk", 1510176), result["com.google.android.contacts"])
    }
    @Test fun parsesAndDeduplicatesLauncherPackages() {
        assertEquals(setOf("com.google.android.contacts"), parseLauncherPackages("com.google.android.contacts/.PeopleActivity\ncom.google.android.contacts/.Alias\n"))
    }
}
