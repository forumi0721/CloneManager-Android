package kr.stonecold.clonemanager.profiles

import org.junit.Assert.*
import org.junit.Test

class ProfileParserTest {
    @Test fun parsesOwnerAndClones() {
        val result = parseUsers("""3 users:
0: id=0, name=Owner, type=full.SYSTEM, flags=PRIMARY (running) (current) (visible)
1: id=10, name=DingulClone, type=profile.CLONE, flags=PROFILE (parentId=0) (running) (visible)
2: id=11, name=DingulClone2, type=profile.CLONE, flags=PROFILE (parentId=0) (running) (visible)""")
        assertEquals(listOf(0, 10, 11), result.map { it.id })
        assertEquals(0, result[1].parentId)
        assertTrue(result[1].isClone)
        assertFalse(result[0].isClone)
    }
    @Test fun rejectsMalformedUsers() {
        assertTrue(parseUsers("Error: could not obtain users").isEmpty())
    }
}
