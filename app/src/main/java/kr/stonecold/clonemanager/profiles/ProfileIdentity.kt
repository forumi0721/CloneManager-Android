package kr.stonecold.clonemanager.profiles

data class ProfileIdentity(val id: Int, val serial: Long, val parentId: Int, val type: String)

fun parseProfileIdentities(output: String): List<ProfileIdentity> {
    val header = Regex("^\\s*UserInfo\\{(\\d+):.*?\\} serialNo=(\\d+) .*?parentId=(\\d+).*$")
    val type = Regex("^\\s*Type: (\\S+)\\s*$")
    val result = mutableListOf<ProfileIdentity>()
    var pending: Triple<Int, Long, Int>? = null
    output.lineSequence().forEach { line ->
        if (line.trimStart().startsWith("UserInfo{")) {
            pending = header.matchEntire(line)?.let {
                val id = it.groupValues[1].toIntOrNull()
                val serial = it.groupValues[2].toLongOrNull()
                val parent = it.groupValues[3].toIntOrNull()
                if (id != null && serial != null && parent != null) Triple(id, serial, parent) else null
            }
        } else {
            val match = type.matchEntire(line)
            if (match != null) {
                pending?.let { result.add(ProfileIdentity(it.first, it.second, it.third, match.groupValues[1])) }
                pending = null
            }
        }
    }
    return result
}

const val CLONE_USER_TYPE = "android.os.usertype.profile.CLONE"
const val MANAGED_USER_TYPE = "android.os.usertype.profile.MANAGED"
val SUPPORTED_USER_TYPES = setOf(CLONE_USER_TYPE, MANAGED_USER_TYPE)

fun canManage(stored: ProfileIdentity?, current: ProfileIdentity?): Boolean =
    stored != null && stored == current && stored.id > 0 && stored.parentId >= 0 &&
        stored.type in SUPPORTED_USER_TYPES
