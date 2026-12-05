package kr.stonecold.clonemanager.profiles

fun cloneLimitFromDump(dump: String): Int? {
    val block = dump.substringAfter("android.os.usertype.profile.CLONE:", "").substringBefore("UserProperties:")
    return Regex("mMaxAllowedPerParent:\\s*(-?\\d+)").find(block)?.groupValues?.get(1)?.toIntOrNull()
}

fun estimateAdditionalClones(maxUsers: Int?, cloneLimit: Int?, users: Int, clones: Int): Int? {
    if (maxUsers == null || cloneLimit == null || maxUsers < 0 || cloneLimit < 0 || users < 0 || clones < 0 || clones > users) return null
    return minOf((maxUsers - users).coerceAtLeast(0), (cloneLimit - clones).coerceAtLeast(0))
}
