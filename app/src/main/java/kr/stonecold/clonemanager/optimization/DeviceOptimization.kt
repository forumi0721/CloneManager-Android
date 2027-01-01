package kr.stonecold.clonemanager.optimization

import kr.stonecold.clonemanager.root.RootCommand

const val POCO_AUTO_INSTALLS_PACKAGE = "android.autoinstalls.config.Xiaomi.beryllium"

data class DeviceOptimization(val description: String, val command: (Int) -> RootCommand)

fun deviceOptimizations(manufacturer: String, model: String): List<DeviceOptimization> =
    if (manufacturer.equals("Lenovo", ignoreCase = true) && listOf("TB320FC", "TB371FC").any { model.equals(it, ignoreCase = true) }) {
        listOf(DeviceOptimization("펜 메모 볼 끄기", RootCommand::DisableLenovoMemoBall))
    } else emptyList()

fun deviceOptimizationDisablePackages(manufacturer: String, model: String): List<String> =
    if (manufacturer.equals("Lenovo", ignoreCase = true) && listOf("TB320FC", "TB371FC").any { model.equals(it, ignoreCase = true) }) {
        listOf(
            "com.lenovo.penservice",
            "com.array.deviceservices",
            "com.zui.udevice",
            "com.lenovo.tbengine",
            "com.motorola.mobiledesktop.core",
            "com.lenovo.ota",
        )
    } else emptyList()
