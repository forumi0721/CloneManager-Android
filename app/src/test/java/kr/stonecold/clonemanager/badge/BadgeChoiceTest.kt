package kr.stonecold.clonemanager.badge

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BadgeChoiceTest {
    @Test fun storedChoiceOnlyAppliesToTheSameProfileIdentity() {
        val choice = BadgeChoice(10, 21, 0xff1976d2.toInt())
        assertEquals(0xff1976d2.toInt(), choice.colorFor(10, 21))
        assertNull(choice.colorFor(10, 22))
        assertNull(choice.colorFor(11, 21))
    }
}
