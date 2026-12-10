package kr.stonecold.clonemanager.profiles

data class Profile(val id: Int, val name: String, val type: String, val parentId: Int?, val running: Boolean) {
    val isClone: Boolean get() = type == "profile.CLONE"
    val isManaged: Boolean get() = type == "profile.MANAGED"
    val isSupportedProfile: Boolean get() = isClone || isManaged
}

fun parseUsers(output: String): List<Profile> {
    val linePattern = Regex("^\\s*\\d+: id=(\\d+), name=(.*?), type=([^,]+), flags=.*$")
    val parentPattern = Regex("\\(parentId=(\\d+)\\)")
    return output.lineSequence().mapNotNull { line ->
        val match = linePattern.matchEntire(line) ?: return@mapNotNull null
        val id = match.groupValues[1].toIntOrNull() ?: return@mapNotNull null
        Profile(id, match.groupValues[2], match.groupValues[3], parentPattern.find(line)?.groupValues?.get(1)?.toIntOrNull(), line.contains("(running)"))
    }.toList()
}
