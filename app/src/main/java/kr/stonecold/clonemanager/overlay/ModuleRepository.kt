package kr.stonecold.clonemanager.overlay

import android.content.Context
import android.os.Build
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kr.stonecold.clonemanager.profiles.cloneLimitFromDump
import kr.stonecold.clonemanager.root.RootCommand
import kr.stonecold.clonemanager.root.RootRunner

sealed interface ModuleState {
    data object Absent : ModuleState
    data object PendingReboot : ModuleState
    data object PendingRemoval : ModuleState
    data object Disabled : ModuleState
    data class Applied(val total: Int, val running: Int, val clone: Int) : ModuleState
    data class NotApplied(val message: String) : ModuleState
}

class ModuleRepository(private val context: Context, private val root: RootRunner) {

    private suspend fun execute(command: RootCommand): String {
        val result = root.run(command)
        check(result.exitCode == 0 && !result.timedOut) { result.error.ifBlank { result.output.ifBlank { "명령이 실패했습니다." } } }
        return result.output
    }

    suspend fun install(limits: Limits, currentUsers: Int, reinstall: Boolean = false): Boolean = withContext(Dispatchers.IO) {
        require(limits.totalUsers >= currentUsers) { "현재 사용자 수보다 낮게 설정할 수 없습니다." }
        check(canInstallModule(moduleKind(execute(RootCommand.ModuleStatus)))) { "모듈 삭제가 예약되었습니다. 재부팅 후 설치하세요." }
        if (!shouldGenerate(status(), limits, reinstall)) return@withContext false
        val overlay = RroBuilder(context, root).build(limits)
        try {
            val zip = ModulePackage.create(overlay, File(overlay.parentFile, "module.zip"), Build.FINGERPRINT, limits)
            execute(RootCommand.InstallModule(zip, context.cacheDir))
            true
        } finally { overlay.parentFile?.deleteRecursively() }
    }

    suspend fun installAdguardBypass() = withContext(Dispatchers.IO) {
        val state = adguardBypassStatus()
        check(canInstallModule(state.kind)) { "모듈 삭제가 예약되었습니다. 재부팅 후 설치하세요." }
        val dir = File(context.cacheDir, "adguard-${UUID.randomUUID().toString().replace("-", "")}")
        check(dir.mkdirs()) { "작업 디렉터리를 만들 수 없습니다." }
        try {
            val script = context.assets.open("adguard/service.sh").bufferedReader().use { it.readText() }
            val zip = AdguardBypassPackage.create(File(dir, "module.zip"), script)
            execute(RootCommand.InstallModule(zip, context.cacheDir))
        } finally { dir.deleteRecursively() }
    }

    suspend fun adguardBypassStatus(): AdguardBypassStatus {
        val lines = execute(RootCommand.AdguardBypassStatus).lineSequence().map(String::trim).toList()
        val kind = lines.firstOrNull().orEmpty()
        check(kind in setOf("absent", "pending", "installed", "disabled", "remove")) { "우회 모듈 상태를 확인할 수 없습니다." }
        return AdguardBypassStatus(kind, lines.getOrNull(1) == "active", lines.getOrNull(1) == "error")
    }

    suspend fun removeAdguardBypass() {
        check(adguardBypassStatus().kind in setOf("installed", "disabled", "pending")) { "삭제할 우회 모듈을 찾을 수 없습니다." }
        execute(RootCommand.RemoveAdguardBypass)
    }

    suspend fun installMemoryLimit(enableLmkd: Boolean = true, enableVm: Boolean = true) = withContext(Dispatchers.IO) {
        require(enableLmkd || enableVm) { "최소 한 가지 옵션을 선택하세요." }
        val status = memoryLimitStatus()
        check(status.kind != "stonecoldconf") { "StoneColdConf에서 이미 메모리 제한 해제가 적용 중입니다." }
        check(canInstallModule(status.kind)) { "모듈 삭제가 예약되었습니다. 재부팅 후 설치하세요." }
        val dir = File(context.cacheDir, "memory-${UUID.randomUUID().toString().replace("-", "")}")
        check(dir.mkdirs()) { "작업 디렉터리를 만들 수 없습니다." }
        try {
            val zip = MemoryLimitPackage.create(File(dir, "module.zip"), enableLmkd, enableVm)
            execute(RootCommand.InstallModule(zip, context.cacheDir))
        } finally { dir.deleteRecursively() }
    }

    suspend fun memoryLimitStatus(): MemoryLimitStatus {
        val lines = execute(RootCommand.MemoryLimitStatus).lineSequence().map(String::trim).toList()
        val kind = lines.firstOrNull().orEmpty()
        check(kind in setOf("absent", "pending", "installed", "disabled", "remove", "stonecoldconf")) { "메모리 제한 모듈 상태를 확인할 수 없습니다." }
        if (kind != "installed" || lines.size == 1) return MemoryLimitStatus(kind)
        val props = java.util.Properties().apply { lines.drop(1).joinToString("\n").reader().use(::load) }
        return MemoryLimitStatus(
            kind = kind,
            lmkd = props.getProperty("lmkd", "true").toBooleanStrictOrNull() ?: true,
            vm = props.getProperty("vm", "true").toBooleanStrictOrNull() ?: true,
        )
    }

    suspend fun removeMemoryLimit() {
        check(memoryLimitStatus().kind in setOf("installed", "disabled", "pending")) { "삭제할 메모리 제한 모듈을 찾을 수 없습니다." }
        execute(RootCommand.RemoveMemoryLimit)
    }

    suspend fun remove() {
        val state = moduleKind(execute(RootCommand.ModuleStatus))
        check(state in setOf("installed", "disabled", "pending")) { "삭제할 모듈을 찾을 수 없습니다." }
        execute(RootCommand.RemoveModule)
    }

    suspend fun status(): ModuleState {
        val raw = execute(RootCommand.ModuleStatus)
        val kind = raw.lineSequence().firstOrNull()?.trim()
        if (kind != "installed") return resolveModuleState(raw, Build.FINGERPRINT, "", null, null, null)
        val overlays = execute(RootCommand.OverlayList)
        val actualTotal = execute(RootCommand.MaxUsers).substringAfterLast(':').trim().toIntOrNull()
        val actualRunning = execute(RootCommand.MaxRunningUsers).substringAfterLast(':').trim().toIntOrNull()
        val dump = execute(RootCommand.UserDetails)
        val actualClone = cloneLimitFromDump(dump)
        return resolveModuleState(raw, Build.FINGERPRINT, overlays, actualTotal, actualRunning, actualClone)
    }
}

fun resolveModuleState(raw: String, fingerprint: String, overlays: String, actualTotal: Int?, actualRunning: Int?, actualClone: Int?): ModuleState {
    val lines = raw.lineSequence().map(String::trim).toList()
    when (lines.firstOrNull()) {
        "absent" -> return ModuleState.Absent
        "pending" -> return ModuleState.PendingReboot
        "remove" -> return ModuleState.PendingRemoval
        "disabled" -> return ModuleState.Disabled
        "installed" -> Unit
        else -> return ModuleState.NotApplied("모듈 상태를 확인할 수 없습니다.")
    }
    val properties = java.util.Properties().apply { lines.drop(1).joinToString("\n").reader().use(::load) }
    if (properties.getProperty("fingerprint") != fingerprint) return ModuleState.NotApplied("펌웨어가 변경되었습니다.")
    val total = properties.getProperty("total")?.toIntOrNull() ?: return ModuleState.NotApplied("설정 기록이 잘못되었습니다.")
    val running = properties.getProperty("running")?.toIntOrNull() ?: return ModuleState.NotApplied("설정 기록이 잘못되었습니다.")
    val clone = properties.getProperty("clone")?.toIntOrNull() ?: return ModuleState.NotApplied("설정 기록이 잘못되었습니다.")
    if (overlays.lineSequence().none { it.trim() == "[x] $OVERLAY_PACKAGE" }) return ModuleState.NotApplied("RRO가 활성화되지 않았습니다. 재부팅 또는 적용 상태를 확인하세요.")
    return if (total == actualTotal && running == actualRunning && clone == actualClone) ModuleState.Applied(total, running, clone)
    else ModuleState.NotApplied("RRO 활성화 후에도 실제 제한이 다릅니다. 전체 $actualTotal / 동시 $actualRunning / CLONE $actualClone")
}

fun moduleKind(raw: String): String = raw.lineSequence().firstOrNull()?.trim().orEmpty()

fun shouldGenerate(state: ModuleState, limits: Limits, reinstall: Boolean = false): Boolean =
    reinstall || state != ModuleState.Applied(limits.totalUsers, limits.runningUsers, limits.cloneProfiles)

fun canInstallModule(kind: String): Boolean = kind in setOf("absent", "installed", "disabled", "pending")

data class AdguardBypassStatus(val kind: String = "absent", val ruleActive: Boolean = false, val ruleError: Boolean = false)

data class MemoryLimitStatus(val kind: String = "absent", val lmkd: Boolean = true, val vm: Boolean = true)
