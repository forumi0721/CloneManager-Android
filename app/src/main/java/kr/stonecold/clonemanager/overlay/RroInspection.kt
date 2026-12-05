package kr.stonecold.clonemanager.overlay

fun inspectOverlay(output: String, limits: Limits, hasMigration: Boolean): Boolean {
    val lines = output.lineSequence().map(String::trim).toList()
    fun integer(name: String): Int? {
        val index = lines.indexOfFirst { it.contains("integer/$name") }
        if (index < 0) return null
        val valueLine = lines.drop(index + 1).firstOrNull { it.isNotBlank() } ?: return null
        return valueLine.removePrefix("()").trim().toIntOrNull()
    }
    if (integer("config_multiuserMaximumUsers") != limits.totalUsers ||
        integer("config_multiuserMaxRunningUsers") != limits.runningUsers) return false
    if (lines.none { it.contains("Package name=$OVERLAY_PACKAGE ") }) return false
    if (lines.none { it.contains("targetPackage") && it.contains("\"android\"") }) return false
    if (lines.none { it.startsWith("E: user-types") }) return false
    val profileBlocks = lines.joinToString("\n").split(Regex("(?m)^E: "))
        .filter { it.startsWith("profile-type ") }
    val cloneProfiles = profileBlocks.filter { block ->
        block.lineSequence().any { it.contains("name=\"android.os.usertype.profile.CLONE\"") }
    }
    if (cloneProfiles.size != 1 || cloneProfiles.single().lineSequence().none {
        it.matches(Regex("A: max-allowed-per-parent=${limits.cloneProfiles}(?:\\s.*)?"))
    }) return false
    if (hasMigration && lines.none { it.startsWith("E: change-user-type") }) return false
    return true
}
