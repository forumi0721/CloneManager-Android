package kr.stonecold.clonemanager.badge

data class BadgeChoice(val userId: Int, val serial: Long, val color: Int) {
    fun colorFor(id: Int, currentSerial: Long): Int? = color.takeIf { userId == id && serial == currentSerial }
}
