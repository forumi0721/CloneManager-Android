package kr.stonecold.clonemanager.profiles

import org.junit.Assert.*
import org.junit.Test

class ProfileIdentityTest {
    private val dump = """Users:
  UserInfo{0:Owner:4c13} serialNo=0 isPrimary=true
    Type: android.os.usertype.full.SYSTEM
  UserInfo{10:DingulClone:1010} serialNo=13 isPrimary=false parentId=0
    Type: android.os.usertype.profile.CLONE
    State: RUNNING_UNLOCKED
  UserInfo{11:Work:1010} serialNo=15 isPrimary=false parentId=0
    Type: android.os.usertype.profile.MANAGED
"""
    @Test fun readsSerialTypeAndParent() {
        val identities = parseProfileIdentities(dump)
        assertEquals(ProfileIdentity(10, 13, 0, "android.os.usertype.profile.CLONE"), identities.single { it.id == 10 })
    }
    @Test fun protectsOwnerManagedAndReusedIds() {
        val stored = ProfileIdentity(10, 13, 0, "android.os.usertype.profile.CLONE")
        assertTrue(canManage(stored, stored))
        assertFalse(canManage(stored, stored.copy(serial = 14)))
        assertFalse(canManage(stored.copy(id = 0), stored.copy(id = 0)))
        assertTrue(canManage(stored.copy(type = MANAGED_USER_TYPE), stored.copy(type = MANAGED_USER_TYPE)))
        assertFalse(canManage(stored.copy(type = "android.os.usertype.full.SECONDARY"), stored.copy(type = "android.os.usertype.full.SECONDARY")))
    }
}
