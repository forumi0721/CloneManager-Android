package kr.stonecold.clonemanager.profiles

data class SystemPackageDetails(val apkPath: String, val uid: Int)

fun parseSystemPackageDetails(output: String): Map<String, SystemPackageDetails> {
    val pattern = Regex("^package:(/.+)=([A-Za-z][A-Za-z0-9_.]+) uid:(\\d+)$")
    return output.lineSequence().mapNotNull { line ->
        val match = pattern.matchEntire(line.trim()) ?: return@mapNotNull null
        val uid = match.groupValues[3].toIntOrNull() ?: return@mapNotNull null
        match.groupValues[2] to SystemPackageDetails(match.groupValues[1], uid)
    }.toMap()
}

fun parseLauncherPackages(output: String): Set<String> = output.lineSequence()
    .map { it.trim().substringBefore('/') }
    .filter { it.matches(Regex("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+")) }
    .toSet()
