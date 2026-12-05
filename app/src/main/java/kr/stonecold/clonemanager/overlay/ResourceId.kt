package kr.stonecold.clonemanager.overlay

fun parseUserTypesResourceId(output: String): Int? {
    val match = Regex("(?m)^\\s*resource 0x([0-9a-fA-F]{8}) xml/config_user_types\\s*${'$'}").find(output) ?: Regex("Resolution for 0x([0-9a-fA-F]{8}) android:xml/config_user_types(?:\\s|$)").find(output) ?: return null
    return match.groupValues[1].toLongOrNull(16)?.toInt()?.takeIf { it != 0 }
}
