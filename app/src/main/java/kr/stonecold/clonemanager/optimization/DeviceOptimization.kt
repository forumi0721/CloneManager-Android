package kr.stonecold.clonemanager.optimization

import kr.stonecold.clonemanager.root.RootCommand

data class DeviceOptimization(val description: String, val command: (Int) -> RootCommand)

fun deviceOptimizations(manufacturer: String, model: String): List<DeviceOptimization> =
    if (manufacturer.equals("Lenovo", ignoreCase = true) && listOf("TB320FC", "TB371FC").any { model.equals(it, ignoreCase = true) }) {
        listOf(DeviceOptimization("펜 메모 볼 끄기", RootCommand::DisableLenovoMemoBall))
    } else emptyList()
