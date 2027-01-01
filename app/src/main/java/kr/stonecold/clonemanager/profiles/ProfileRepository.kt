package kr.stonecold.clonemanager.profiles

import kotlinx.coroutines.CancellationException
import kr.stonecold.clonemanager.root.RootCommand
import kr.stonecold.clonemanager.root.RootRunner

interface IdentityStore {
    fun find(id: Int): ProfileIdentity?
    fun put(identity: ProfileIdentity)
    fun remove(id: Int)
}

class ProfileRepository(private val root: RootRunner, private val owned: IdentityStore? = null) {
    private suspend fun execute(command: RootCommand): String {
        val result = root.run(command)
        check(result.exitCode == 0 && !result.timedOut) { result.error.ifBlank { result.output.ifBlank { "명령이 실패했습니다." } } }
        return result.output
    }

    suspend fun list(): List<Profile> {
        val users = parseUsers(execute(RootCommand.ListUsers))
        check(users.isNotEmpty()) { "사용자 목록을 읽을 수 없습니다." }
        return users
    }

    suspend fun userDump(): String = execute(RootCommand.UserDetails)
    suspend fun identities(): List<ProfileIdentity> = parseProfileIdentities(userDump())
    suspend fun activeHome(id: Int): String? = parseLauncherPackages(execute(RootCommand.ActiveHome(id))).singleOrNull()
    suspend fun activeInputMethod(id: Int): String? = parseLauncherPackages(execute(RootCommand.ActiveInputMethod(id))).singleOrNull()
    suspend fun currentUser(): Int = execute(RootCommand.CurrentUser).trim().toIntOrNull()
        ?: error("현재 사용자를 확인할 수 없습니다.")

    suspend fun create(parentId: Int, name: String, userType: String = CLONE_USER_TYPE): ProfileIdentity {
        require(userType in SUPPORTED_USER_TYPES) { "지원하지 않는 프로필 유형입니다: $userType" }
        val output = execute(RootCommand.CreateClone(parentId, name, userType))
        val id = Regex("created user id (\\d+)").find(output)?.groupValues?.get(1)?.toIntOrNull()
            ?: error("사용자가 생성되었는지 확인할 수 없습니다: $output")
        val identity = identities().singleOrNull { it.id == id }
            ?: error("생성된 사용자의 신원을 확인할 수 없습니다: $id")
        check(identity.parentId == parentId && identity.type == userType) { "생성된 프로필 유형이 예상과 다릅니다." }
        checkNotNull(owned) { "프로필 저장소를 사용할 수 없습니다." }.put(identity)
        return identity
    }

    suspend fun import(id: Int) {
        val identity = identities().singleOrNull { it.id == id } ?: error("프로필을 찾을 수 없습니다.")
        check(canManage(identity, identity)) { "CLONE 또는 MANAGED 프로필만 관리할 수 있습니다." }
        checkNotNull(owned).put(identity)
    }

    fun managedIds(identities: List<ProfileIdentity>): Set<Int> = identities.filter { canManage(owned?.find(it.id), it) }.map { it.id }.toSet()

    suspend fun isManaged(id: Int): Boolean = canManage(owned?.find(id), identities().singleOrNull { it.id == id })

    private suspend fun requireManaged(id: Int) {
        check(isManaged(id)) { "관리 대상으로 확인된 CLONE 또는 MANAGED 프로필이 아닙니다." }
    }

    suspend fun remove(id: Int) {
        requireManaged(id)
        val output = execute(RootCommand.RemoveUser(id))
        check(output.contains("Success", true)) { output }
        check(identities().none { it.id == id }) { "시스템에서 사용자 삭제를 정리 중입니다. 잠시 후 새로고침하세요." }
        owned?.remove(id)
    }

    suspend fun packages(id: Int, thirdPartyOnly: Boolean = false): List<String> = execute(if (thirdPartyOnly) RootCommand.ListUserApps(id) else RootCommand.ListPackages(id)).lineSequence()
        .mapNotNull { it.trim().takeIf { line -> line.startsWith("package:") }?.removePrefix("package:") }
        .sorted().toList()

    private fun parsePackages(output: String): Set<String> = output.lineSequence()
        .mapNotNull { it.trim().takeIf { line -> line.startsWith("package:") }?.removePrefix("package:") }.toSet()

    suspend fun systemPackageDetails(id: Int) = parseSystemPackageDetails(execute(RootCommand.SystemPackageDetails(id)))
    suspend fun profileActivities(id: Int, home: Boolean = false) = parseLauncherPackages(execute(RootCommand.ProfileActivities(id, home)))
    suspend fun profileKeyboards(id: Int) = parseLauncherPackages(execute(RootCommand.ProfileKeyboards(id)))
    suspend fun systemPackages(id: Int): Set<String> = parsePackages(execute(RootCommand.ListSystemPackages(id)))
    suspend fun disabledPackages(id: Int): Set<String> = parsePackages(execute(RootCommand.ListDisabledPackages(id)))

    suspend fun setPackageEnabled(id: Int, name: String, enabled: Boolean) {
        requireManaged(id)
        val allowedUserPackage = name == "kr.stonecold.clonemanager" ||
            name == kr.stonecold.clonemanager.optimization.POCO_AUTO_INSTALLS_PACKAGE
        val allowed = name in systemPackages(id) || (allowedUserPackage && name in packages(id))
        check(allowed) { "허용된 설치 앱이 아닙니다." }
        execute(RootCommand.SetPackageEnabled(id, name, enabled))
        check((name in disabledPackages(id)) != enabled) { "앱 상태 변경을 확인할 수 없습니다." }
    }

    suspend fun optimize(id: Int, commands: List<RootCommand>) {
        requireManaged(id)
        require(commands.isNotEmpty()) { "이 기기에 적용할 최적화가 없습니다." }
        for (command in commands) {
            require(command == RootCommand.DisableLenovoMemoBall(id)) { "허용되지 않은 최적화입니다." }
            execute(command)
        }
    }

    suspend fun start(id: Int) { requireManaged(id); val result = execute(RootCommand.StartUser(id)); check(result.contains("Success", true)) { result.ifBlank { "프로필 시작을 확인할 수 없습니다." } } }
    suspend fun stop(id: Int) { requireManaged(id); val result = execute(RootCommand.StopUser(id)).trim(); check(result.isEmpty() || result.contains("Success", true)) { result } }
    suspend fun rename(id: Int, name: String, apkPath: String?): Boolean {
        requireManaged(id)
        val output = execute(RootCommand.RenameUser(id, name, apkPath))
        return output.contains("IMMEDIATE")
    }
    suspend fun install(id: Int, name: String) {
        requireManaged(id)
        execute(RootCommand.InstallExisting(id, name))
        check(name in packages(id)) { "앱 설치를 확인할 수 없습니다." }
    }
    suspend fun installAndStart(id: Int, name: String) {
        install(id, name)
        try {
            if (list().firstOrNull { it.id == id }?.running != true) start(id)
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { throw IllegalStateException("$name 복제는 완료됐지만 사용자 시작에 실패했습니다: ${e.message}", e) }
    }
    suspend fun uninstall(id: Int, name: String) {
        requireManaged(id)
        execute(RootCommand.RemovePackage(id, name))
        check(name !in packages(id)) { "앱 제거를 확인할 수 없습니다." }
    }
    suspend fun launch(id: Int, name: String) {
        requireManaged(id)
        val output = execute(RootCommand.LaunchPackage(id, name))
        check(output.lineSequence().any { it.trim() == "Status: ok" }) { output.ifBlank { "앱 실행을 확인할 수 없습니다." } }
    }
    suspend fun resetPlayStore(id: Int) {
        requireManaged(id)
        execute(RootCommand.ClearPackageData(id, "com.google.android.gms"))
        execute(RootCommand.ClearPackageData(id, "com.android.vending"))
    }
}
