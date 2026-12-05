package kr.stonecold.clonemanager.profiles

import org.junit.Assert.*
import org.junit.Test

class CapacityTest {
    @Test fun parsesCloneLimitFromUserDump() {
        val dump = """User types:
    android.os.usertype.profile.MANAGED:
        mMaxAllowedPerParent: 1
    android.os.usertype.profile.CLONE:
        mMaxAllowed: -1
        mMaxAllowedPerParent: 5
        UserProperties:
"""
        assertEquals(5, cloneLimitFromDump(dump))
        assertNull(cloneLimitFromDump("missing"))
    }
    @Test fun computesConservativeEstimate() {
        assertEquals(4, estimateAdditionalClones(7, 5, 3, 1))
        assertEquals(0, estimateAdditionalClones(4, 5, 4, 1))
        assertNull(estimateAdditionalClones(null, 5, 3, 1))
        assertNull(estimateAdditionalClones(7, -1, 3, 1))
    }
}
