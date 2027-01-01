package kr.stonecold.clonemanager.ui

import android.app.Application
import android.os.Build
import kr.stonecold.clonemanager.optimization.deviceOptimizations
import kr.stonecold.clonemanager.badge.BadgeStore
import kr.stonecold.clonemanager.badge.BadgeLauncher
import kr.stonecold.clonemanager.badge.XposedStatus
import kr.stonecold.clonemanager.badge.availableBadgeLauncher
import kr.stonecold.clonemanager.badge.detectedBadgeLauncher
import kr.stonecold.clonemanager.profiles.ProfileIdentity
import android.content.pm.PackageManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kr.stonecold.clonemanager.profiles.OwnedProfileStore
import kr.stonecold.clonemanager.profiles.Profile
import kr.stonecold.clonemanager.profiles.ProfileRepository
import kr.stonecold.clonemanager.profiles.cloneLimitFromDump
import kr.stonecold.clonemanager.profiles.estimateAdditionalClones
import kr.stonecold.clonemanager.profiles.parseProfileIdentities
import kr.stonecold.clonemanager.overlay.Limits
import kr.stonecold.clonemanager.overlay.ModuleRepository
import kr.stonecold.clonemanager.overlay.ModuleState
import kr.stonecold.clonemanager.overlay.AdguardBypassStatus
import kr.stonecold.clonemanager.overlay.MemoryLimitStatus
import kr.stonecold.clonemanager.root.RootCommand
import kr.stonecold.clonemanager.root.SuRootRunner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class AppEntry(
    val packageName: String,
    val label: String,
    val protected: Boolean = false,
    val apkPath: String? = null,
    val hasLaunchActivity: Boolean = true,
)

data class LaunchAlert(
    val title: String,
    val message: String,
    val startProfileId: Int? = null,
)

data class BulkProgress(
    val total: Int,
    val processed: Int = 0,
    val succeeded: Int = 0,
    val current: String? = null,
    val failures: List<String> = emptyList(),
    val complete: Boolean = false,
) {
    fun record(packageName: String, error: String?): BulkProgress = copy(
        processed = processed + 1,
        succeeded = succeeded + if (error == null) 1 else 0,
        failures = if (error == null) failures else failures + "$packageName: $error",
    )
}

private val corePackages = setOf("com.google.android.cellbroadcastreceiver", "com.android.cellbroadcastreceiver", "android", "com.android.systemui", "com.google.android.gms", "com.google.android.gsf", "com.android.vending", "com.android.permissioncontroller", "com.google.android.permissioncontroller", "com.android.packageinstaller", "com.google.android.packageinstaller", "com.google.android.inputmethod.latin")

private val profileOptimizationDisablePackages = listOf(
    kr.stonecold.clonemanager.optimization.POCO_AUTO_INSTALLS_PACKAGE,
    "com.google.android.as",
    "com.google.android.as.oss",
    "com.google.android.apps.wellbeing",
    "com.google.android.tts",
    "com.google.android.soundpicker",
    "com.google.android.apps.turbo",
    "com.google.android.partnersetup",
    "com.google.android.syncadapters.calendar",
    "com.google.android.syncadapters.contacts",
    "com.google.android.apps.restore",
    "com.google.android.googlequicksearchbox",
    "com.google.android.marvin.talkback",
    "com.google.android.projection.gearhead",
    "com.android.dreams.basic",
    "com.android.dreams.phototable",
    "com.android.printspooler",
    "com.android.printservice.recommendation",
    "com.android.bips",
    "com.google.android.setupwizard",
    "com.google.android.apps.carrier.carrierwifi",
    "com.google.android.healthconnect.controller",
    "org.lineageos.audiofx",
    "org.omnirom.omnijaws",
    "com.libremobileos.sidebar",
    "com.android.devicediagnostics",
    "com.xiaomi.settings",
    "com.xiaomi.parts",
    "org.lineageos.xiaomiparts",
    "org.lineageos.lineageparts",
)

private const val CLONE_MANAGER_PACKAGE = "kr.stonecold.clonemanager"
private const val SETTINGS_PACKAGE = "com.android.settings"
fun cloneDefaultDisableCandidates(installed: Set<String>): List<String> =
    listOf(SETTINGS_PACKAGE, CLONE_MANAGER_PACKAGE).filter { it in installed }

fun protectedSystemApp(name: String, uid: Int, persistent: Boolean, activeHome: String?, activeInput: String?): Boolean =
    if (name == SETTINGS_PACKAGE || name == CLONE_MANAGER_PACKAGE) false
    else name in corePackages || name == activeHome || name == activeInput || uid % 100000 == 1000 || persistent

fun bulkDisableCandidates(apps: List<AppEntry>, disabled: Set<String>): List<AppEntry> =
    apps.filter { !it.protected && it.packageName !in disabled }

fun orderApps(apps: List<AppEntry>, installed: Set<String>): List<AppEntry> =
    apps.sortedWith(compareByDescending<AppEntry> { it.packageName in installed }
        .thenBy(String.CASE_INSENSITIVE_ORDER) { it.label }
        .thenBy { it.packageName })

data class CloneManagerUiState(
    val deviceOptimizations: List<String> = deviceOptimizations(Build.MANUFACTURER, Build.MODEL).map { it.description },
    val loading: Boolean = false,
    val creationProgress: String? = null,
    val bulkProgress: BulkProgress? = null,
    val rootStatus: String = "확인 전",
    val profiles: List<Profile> = emptyList(),
    val badgeColors: Map<Int, Int> = emptyMap(),
    val badgeLauncher: BadgeLauncher? = null,
    val detectedBadgeLauncher: BadgeLauncher? = null,
    val currentHome: String? = null,
    val managed: Set<Int> = emptySet(),
    val selectedId: Int? = null,
    val ownerApps: List<AppEntry> = emptyList(),
    val profileApps: Set<String> = emptySet(),
    val profileAllPackages: Set<String> = emptySet(),
    val hiddenLauncherPackages: Set<String> = emptySet(),
    val systemApps: List<AppEntry> = emptyList(),
    val disabledSystemApps: Set<String> = emptySet(),
    val launchAlert: LaunchAlert? = null,
    val maxUsers: Int? = null,
    val maxRunning: Int? = null,
    val cloneLimit: Int? = null,
    val remainingClones: Int? = null,
    val moduleStatus: ModuleState = ModuleState.Absent,
    val memoryLimitStatus: MemoryLimitStatus = MemoryLimitStatus(),
    val adguardInstalled: Boolean = false,
    val adguardBypass: AdguardBypassStatus = AdguardBypassStatus(),
    val settingsHideSupported: Boolean = false,
    val settingsHookScoped: Boolean = false,
    val hideClonedAppsMenu: Boolean = false,
    val hideLauncherSettings: Boolean = false,
    val hideLauncherPlayStore: Boolean = false,
    val mergeLauncherWorkTab: Boolean = false,
    val showAllLauncherClones: Boolean = true,
    val restoreStoppedOnBoot: Boolean = false,
    val message: String? = null,
    val error: String? = null,
)

class CloneManagerViewModel(application: Application) : AndroidViewModel(application) {
    private val root = SuRootRunner()
    private val repository = ProfileRepository(root, OwnedProfileStore(application))
    private val modules = ModuleRepository(application, root)
    private val mutableState = MutableStateFlow(CloneManagerUiState())
    val state: StateFlow<CloneManagerUiState> = mutableState.asStateFlow()
    private var ownerId: Int? = null
    private var profileIdentities: Map<Int, ProfileIdentity> = emptyMap()
    private val badgeStore = BadgeStore(application)
    private val bootRestoreStore = kr.stonecold.clonemanager.profiles.BootRestoreStore(application)
    private var currentHome: String? = null

    init {
        viewModelScope.launch {
            XposedStatus.scope.collect { scope ->
                mutableState.value = mutableState.value.copy(badgeLauncher = availableBadgeLauncher(currentHome, scope))
            }
        }
    }

    private fun operation(block: suspend () -> Unit) {
        if (mutableState.value.loading) return
        mutableState.value = mutableState.value.copy(loading = true, error = null, message = null)
        viewModelScope.launch {
            try { block() } catch (e: CancellationException) { throw e } catch (e: Exception) {
                mutableState.value = mutableState.value.copy(error = e.message ?: "작업에 실패했습니다.")
            } finally { mutableState.value = mutableState.value.copy(loading = false, creationProgress = null) }
        }
    }

    private suspend fun reload() {
        withContext(Dispatchers.IO) { XposedStatus.refresh() }
        val check = root.run(RootCommand.Check)
        check(check.exitCode == 0 && check.output.trim() == "0") { check.error.ifBlank { check.output.ifBlank { "root 권한이 없거나 거부되었습니다. (종료 코드 ${check.exitCode})" } } }
        val adguardInstalled = withContext(Dispatchers.IO) {
            try {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                    getApplication<Application>().packageManager.getApplicationInfo("com.adguard.android", PackageManager.ApplicationInfoFlags.of(PackageManager.MATCH_DISABLED_COMPONENTS.toLong()))
                } else {
                    @Suppress("DEPRECATION")
                    getApplication<Application>().packageManager.getApplicationInfo("com.adguard.android", PackageManager.MATCH_DISABLED_COMPONENTS)
                }
                true
            } catch (_: PackageManager.NameNotFoundException) { false }
        }
        val bypassStatus = if (adguardInstalled) modules.adguardBypassStatus() else AdguardBypassStatus()
        val profiles = repository.list()
        val owner = repository.currentUser()
        check(profiles.any { it.id == owner && it.type.startsWith("full.") }) { "현재 사용자가 프로필을 만들 수 있는 기본 사용자인지 확인할 수 없습니다." }
        ownerId = owner
        currentHome = try { repository.activeHome(owner) } catch (e: CancellationException) { throw e } catch (_: Exception) { null }
        val dump = repository.userDump()
        val identities = parseProfileIdentities(dump)
        profileIdentities = identities.associateBy { it.id }
        val badgeColors = withContext(Dispatchers.IO) { identities.mapNotNull { identity -> badgeStore.get(identity.id, identity.serial)?.let { identity.id to it } }.toMap() }
        val cloneLimit = cloneLimitFromDump(dump)
        val managed = repository.managedIds(identities)
        val max = root.run(RootCommand.MaxUsers).output.substringAfterLast(':').trim().toIntOrNull()
        val running = root.run(RootCommand.MaxRunningUsers).output.substringAfterLast(':').trim().toIntOrNull()
        val selected = mutableState.value.selectedId?.takeIf { id -> profiles.any { it.id == id && it.isSupportedProfile } }
        val packageNames = repository.packages(owner, true).filterNot { it == getApplication<Application>().packageName }
        val apps = withContext(Dispatchers.IO) {
            val packageManager = getApplication<Application>().packageManager
            packageNames.map { name ->
                val label = try {
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                        packageManager.getApplicationInfo(name, PackageManager.ApplicationInfoFlags.of(0))
                    } else {
                        @Suppress("DEPRECATION")
                        packageManager.getApplicationInfo(name, 0)
                    }.loadLabel(packageManager).toString()
                } catch (_: PackageManager.NameNotFoundException) { name }
                val hasLaunch = packageManager.getLaunchIntentForPackage(name) != null
                AppEntry(name, label, hasLaunchActivity = hasLaunch)
            }.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.label })
        }
        val settingsHideSupported = withContext(Dispatchers.IO) {
            val intent = android.content.Intent("android.settings.MANAGE_CLONED_APPS_SETTINGS")
            val resolved = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                getApplication<Application>().packageManager.resolveActivity(intent, PackageManager.ResolveInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                getApplication<Application>().packageManager.resolveActivity(intent, 0)
            }
            resolved?.activityInfo?.packageName == SETTINGS_PACKAGE
        }
        val settingsHookScoped = XposedStatus.scope.value?.contains(SETTINGS_PACKAGE) == true
        val hideClonedAppsMenu = withContext(Dispatchers.IO) { badgeStore.isHideClonedAppsMenu() }
        val hideLauncherSettings = withContext(Dispatchers.IO) { badgeStore.isHideLauncherSettings() }
        val hideLauncherPlayStore = withContext(Dispatchers.IO) { badgeStore.isHideLauncherPlayStore() }
        val mergeLauncherWorkTab = withContext(Dispatchers.IO) { badgeStore.isMergeLauncherWorkTab() }
        val showAllLauncherClones = withContext(Dispatchers.IO) { badgeStore.isShowAllLauncherClones() }
        val restoreStoppedOnBoot = withContext(Dispatchers.IO) { bootRestoreStore.isEnabled() }
        val system = selected?.let { systemAppState(it) } ?: (emptyList<AppEntry>() to emptySet())
        mutableState.value = mutableState.value.copy(rootStatus = "사용 가능", profiles = profiles, badgeColors = badgeColors, badgeLauncher = availableBadgeLauncher(currentHome, XposedStatus.scope.value), detectedBadgeLauncher = detectedBadgeLauncher(currentHome), currentHome = currentHome, managed = managed,
            ownerApps = apps, selectedId = selected, systemApps = system.first, disabledSystemApps = system.second,
            profileApps = selected?.let { repository.packages(it, true).toSet() } ?: emptySet(),
            profileAllPackages = selected?.let { repository.packages(it).toSet() } ?: emptySet(),
            hiddenLauncherPackages = selected?.let { withContext(Dispatchers.IO) { badgeStore.hiddenLauncherPackages(it) } } ?: emptySet(),
            maxUsers = max, maxRunning = running,
            cloneLimit = cloneLimit, remainingClones = estimateAdditionalClones(max, cloneLimit, profiles.size, profiles.count { it.isClone }), moduleStatus = modules.status(), memoryLimitStatus = modules.memoryLimitStatus(), adguardInstalled = adguardInstalled, adguardBypass = bypassStatus,
            settingsHideSupported = settingsHideSupported, settingsHookScoped = settingsHookScoped, hideClonedAppsMenu = hideClonedAppsMenu, hideLauncherSettings = hideLauncherSettings, hideLauncherPlayStore = hideLauncherPlayStore, mergeLauncherWorkTab = mergeLauncherWorkTab, showAllLauncherClones = showAllLauncherClones, restoreStoppedOnBoot = restoreStoppedOnBoot)
    }

    private suspend fun systemAppState(id: Int): Pair<List<AppEntry>, Set<String>> {
        val details = repository.systemPackageDetails(id)
        val launchers = repository.profileActivities(id)
        val owner = ownerId ?: error("기본 사용자를 확인할 수 없습니다.")
        val activeHome = repository.activeHome(owner)
        val activeInput = repository.activeInputMethod(owner)
        val homePackages = if (activeHome == null) repository.profileActivities(id, home = true) else emptySet()
        val keyboards = if (activeInput == null) repository.profileKeyboards(id) else emptySet()
        val disabled = repository.disabledPackages(id)
        val installed = repository.packages(id).toSet()
        val candidates = launchers + cloneDefaultDisableCandidates(installed)
        val apps = withContext(Dispatchers.IO) {
            val pm = getApplication<Application>().packageManager
            candidates.mapNotNull { name ->
                if (name == CLONE_MANAGER_PACKAGE) {
                    val app = getApplication<Application>().applicationInfo
                    return@mapNotNull AppEntry(name, app.loadLabel(pm).toString(), false, app.sourceDir)
                }
                val detail = details[name] ?: return@mapNotNull null
                val archive = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageArchiveInfo(detail.apkPath, PackageManager.PackageInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageArchiveInfo(detail.apkPath, 0)
                }
                val appInfo = archive?.applicationInfo?.apply { sourceDir = detail.apkPath; publicSourceDir = detail.apkPath }
                val label = appInfo?.loadLabel(pm)?.toString()?.takeIf { it.isNotBlank() } ?: name
                val protected = name !in setOf(SETTINGS_PACKAGE, CLONE_MANAGER_PACKAGE) && (name in homePackages || name in keyboards || appInfo == null ||
                    protectedSystemApp(name, detail.uid, appInfo.flags and android.content.pm.ApplicationInfo.FLAG_PERSISTENT != 0, activeHome, activeInput))
                AppEntry(name, label, protected, detail.apkPath)
            }.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.label })
        }
        return apps to disabled
    }

    fun setHideClonedAppsMenu(hide: Boolean) = operation {
        withContext(Dispatchers.IO) { badgeStore.setHideClonedAppsMenu(hide) }
        mutableState.value = mutableState.value.copy(
            hideClonedAppsMenu = hide,
            message = if (hide) "순정 설정의 클론 앱 메뉴를 숨깁니다. 설정 앱을 다시 열면 적용됩니다." else "순정 설정의 클론 앱 메뉴 숨김을 해제했습니다.",
        )
    }

    fun setHideLauncherSettings(hide: Boolean) = operation {
        withContext(Dispatchers.IO) { badgeStore.setHideLauncherSettings(hide) }
        mutableState.value = mutableState.value.copy(
            hideLauncherSettings = hide,
            message = if (hide) "런처에서 클론 프로필의 설정 앱을 숨깁니다. 런처를 다시 시작하면 적용됩니다." else "런처에서 클론 프로필의 설정 앱 숨김을 해제했습니다.",
        )
    }

    fun setHideLauncherPlayStore(hide: Boolean) = operation {
        withContext(Dispatchers.IO) { badgeStore.setHideLauncherPlayStore(hide) }
        restartLauncherBestEffort()
        mutableState.value = mutableState.value.copy(
            hideLauncherPlayStore = hide,
            message = if (hide) "런처에서 클론 프로필의 PlayStore를 숨기고 런처를 다시 시작했습니다." else "런처에서 클론 프로필의 PlayStore 숨김을 해제하고 런처를 다시 시작했습니다.",
        )
    }

    fun setLauncherPackageHidden(id: Int, packageName: String, hidden: Boolean) = operation {
        withContext(Dispatchers.IO) { badgeStore.setLauncherPackageHidden(id, packageName, hidden) }
        restartLauncherBestEffort()
        val updated = withContext(Dispatchers.IO) { badgeStore.hiddenLauncherPackages(id) }
        mutableState.value = mutableState.value.copy(
            hiddenLauncherPackages = updated,
            message = if (hidden) "런처에서 $packageName 앱을 숨기고 런처를 다시 시작했습니다." else "런처에서 $packageName 앱을 다시 표시하고 런처를 다시 시작했습니다.",
        )
    }

    fun setMergeLauncherWorkTab(merge: Boolean) = operation {
        withContext(Dispatchers.IO) { badgeStore.setMergeLauncherWorkTab(merge) }
        mutableState.value = mutableState.value.copy(
            mergeLauncherWorkTab = merge,
            message = if (merge) "런처에서 직장 앱 탭을 하나로 합칩니다. 런처를 다시 시작하면 적용됩니다." else "런처에서 직장 앱 탭 분리를 다시 사용합니다.",
        )
    }

    fun setShowAllLauncherClones(show: Boolean) = operation {
        withContext(Dispatchers.IO) { badgeStore.setShowAllLauncherClones(show) }
        mutableState.value = mutableState.value.copy(
            showAllLauncherClones = show,
            message = "설정을 저장했습니다. 런처를 다시 시작하면 적용됩니다.",
        )
    }

    fun setBadgeColor(id: Int, color: Int?) = operation {
        val identities = parseProfileIdentities(repository.userDump())
        val current = identities.firstOrNull { it.id == id && it.type in kr.stonecold.clonemanager.profiles.SUPPORTED_USER_TYPES }
        check(current != null && current == profileIdentities[id]) { "프로필이 변경되었습니다. 새로고침 후 다시 시도하세요." }
        withContext(Dispatchers.IO) { badgeStore.set(id, current.serial, color) }
        restartLauncherBestEffort()
        mutableState.value = mutableState.value.copy(badgeColors = if (color == null) mutableState.value.badgeColors - id else mutableState.value.badgeColors + (id to color), message = "색상을 저장하고 런처를 다시 시작했습니다.")
    }

    private suspend fun restartLauncherBestEffort() {
        val owner = ownerId ?: return
        val home = currentHome ?: runCatching { repository.activeHome(owner) }.getOrNull() ?: return
        try {
            root.run(RootCommand.RestartLauncher(owner, home))
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }

    fun refreshLauncher() = operation {
        val owner = ownerId ?: error("기본 사용자를 확인할 수 없습니다.")
        val home = repository.activeHome(owner) ?: error("현재 기본 런처를 확인할 수 없습니다.")
        val result = root.run(RootCommand.RestartLauncher(owner, home))
        check(result.exitCode == 0) { result.error.ifBlank { "런처를 다시 시작하지 못했습니다." } }
        mutableState.value = mutableState.value.copy(message = "런처를 종료했습니다. 홈 화면으로 돌아가면 다시 실행됩니다.")
    }

    fun refresh() = operation { reload() }
    fun select(id: Int) = operation {
        val system = systemAppState(id)
        mutableState.value = mutableState.value.copy(
            selectedId = id,
            profileApps = repository.packages(id, true).toSet(),
            profileAllPackages = repository.packages(id).toSet(),
            hiddenLauncherPackages = withContext(Dispatchers.IO) { badgeStore.hiddenLauncherPackages(id) },
            systemApps = system.first,
            disabledSystemApps = system.second,
        )
    }
    fun create(name: String, userType: String = kr.stonecold.clonemanager.profiles.CLONE_USER_TYPE) = operation {
        mutableState.value = mutableState.value.copy(creationProgress = "프로필 생성 중")
        val owner = ownerId ?: error("먼저 사용자를 확인하세요.")
        val created = repository.create(owner, name, userType)
        mutableState.value = mutableState.value.copy(selectedId = created.id)
        val failures = mutableListOf<String>()
        try {
            mutableState.value = mutableState.value.copy(creationProgress = "기본 앱 설정 중")
            val installed = repository.packages(created.id).toSet()
            for (pkg in cloneDefaultDisableCandidates(installed)) {
                try { repository.setPackageEnabled(created.id, pkg, false) }
                catch (e: CancellationException) { throw e }
                catch (e: Exception) { failures.add("$pkg 비활성화: ${e.message}") }
            }
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { failures.add("사전 설치 앱 확인: ${e.message}") }
        mutableState.value = mutableState.value.copy(creationProgress = "프로필 시작 중")
        try { repository.start(created.id) }
        catch (e: CancellationException) { throw e }
        catch (e: Exception) { failures.add("사용자 시작: ${e.message}") }
        mutableState.value = mutableState.value.copy(creationProgress = "사용자 상태 확인 중")
        reload()
        mutableState.value = mutableState.value.copy(message = "사용자 ${created.id}을 만들었습니다.", error = failures.takeIf { it.isNotEmpty() }?.joinToString("\n"))
    }
    fun import(id: Int) = operation { repository.import(id); reload(); mutableState.value = mutableState.value.copy(message = "사용자 $id 관리가 활성화되었습니다.") }
    fun remove(id: Int) = operation { repository.remove(id); reload(); mutableState.value = mutableState.value.copy(message = "사용자 $id 및 데이터가 삭제되었습니다.") }
    fun setSystemAppEnabled(id: Int, pkg: String, enabled: Boolean) = operation {
        check(mutableState.value.selectedId == id && mutableState.value.systemApps.any { it.packageName == pkg }) { "사전 설치 앱을 찾을 수 없습니다." }
        repository.setPackageEnabled(id, pkg, enabled)
        reload()
        mutableState.value = mutableState.value.copy(message = "$pkg ${if (enabled) "활성화" else "비활성화"} 완료")
    }
    fun disableSystemApps(id: Int, requested: List<String>) = operation {
        val current = mutableState.value
        check(current.selectedId == id && id in current.managed) { "관리 중인 프로필이 아닙니다." }
        val allowed = bulkDisableCandidates(current.systemApps, current.disabledSystemApps).map { it.packageName }.toSet()
        check(requested.isNotEmpty() && requested.toSet().size == requested.size && requested.all { it in allowed }) { "앱 상태가 변경되었습니다. 목록을 새로고침하세요." }
        var progress = BulkProgress(total = requested.size)
        mutableState.value = mutableState.value.copy(bulkProgress = progress)
        for (pkg in requested) {
            val label = current.systemApps.firstOrNull { it.packageName == pkg }?.label ?: pkg
            progress = progress.copy(current = label)
            mutableState.value = mutableState.value.copy(bulkProgress = progress)
            val error = try { repository.setPackageEnabled(id, pkg, false); null }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { e.message ?: "실패" }
            progress = progress.record(pkg, error)
            mutableState.value = mutableState.value.copy(
                bulkProgress = progress,
                disabledSystemApps = if (error == null) mutableState.value.disabledSystemApps + pkg else mutableState.value.disabledSystemApps,
            )
        }
        mutableState.value = mutableState.value.copy(bulkProgress = progress.copy(current = null))
        try { reload() } finally {
            mutableState.value = mutableState.value.copy(bulkProgress = progress.copy(current = null, complete = true))
        }
    }
    fun dismissBulkProgress() { if (mutableState.value.bulkProgress?.complete == true) mutableState.value = mutableState.value.copy(bulkProgress = null) }
    fun dismissMessage() { mutableState.value = mutableState.value.copy(message = null, error = null) }
    fun setRestoreStoppedOnBoot(enabled: Boolean) = operation {
        withContext(Dispatchers.IO) {
            bootRestoreStore.setEnabled(enabled)
            if (enabled) {
                val stoppedManaged = mutableState.value.profiles
                    .filter { it.id in mutableState.value.managed && !it.running }
                    .map { it.id }
                    .toSet()
                bootRestoreStore.setStoppedIds(stoppedManaged)
            }
        }
        mutableState.value = mutableState.value.copy(
            restoreStoppedOnBoot = enabled,
            message = if (enabled) "재부팅 시 현재 중지된 프로필 상태를 복구합니다." else "재부팅 시 중지 상태 복구를 해제했습니다.",
        )
    }

    fun start(id: Int) = operation {
        repository.start(id)
        withContext(Dispatchers.IO) { bootRestoreStore.markStarted(id) }
        restartLauncherBestEffort()
        reload()
    }
    fun stop(id: Int) = operation {
        repository.stop(id)
        withContext(Dispatchers.IO) { bootRestoreStore.markStopped(id) }
        restartLauncherBestEffort()
        reload()
    }
    fun rename(id: Int, name: String) = operation {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "새 이름을 입력하세요." }
        val immediate = repository.rename(id, trimmed, getApplication<Application>().packageCodePath)
        reload()
        mutableState.value = mutableState.value.copy(
            message = if (immediate) "사용자 이름을 변경했습니다." else "이름을 저장했습니다. 재부팅 후 반영됩니다.",
        )
    }
    fun install(id: Int, pkg: String) = operation {
        try { repository.installAndStart(id, pkg) }
        catch (e: CancellationException) { throw e }
        catch (e: Exception) { reload(); throw e }
        reload()
        mutableState.value = mutableState.value.copy(message = "$pkg 복제 및 사용자 시작 완료")
    }
    fun uninstall(id: Int, pkg: String) = operation { repository.uninstall(id, pkg); reload(); mutableState.value = mutableState.value.copy(message = "$pkg 제거 완료") }
    fun resetPlayStore(id: Int) = operation {
        repository.resetPlayStore(id)
        reload()
        mutableState.value = mutableState.value.copy(message = "사용자 $id PlayStore 및 Google 계정을 초기화했습니다.")
    }
    fun dismissLaunchAlert() {
        mutableState.value = mutableState.value.copy(launchAlert = null)
    }

    fun launch(id: Int, pkg: String) = operation {
        val profile = repository.list().firstOrNull { it.id == id }
        if (profile == null) {
            mutableState.value = mutableState.value.copy(
                launchAlert = LaunchAlert("실행 불가", "사용자 $id 정보를 찾을 수 없습니다."),
            )
            return@operation
        }
        if (!profile.running) {
            mutableState.value = mutableState.value.copy(
                launchAlert = LaunchAlert(
                    title = "사용자 비활성화 상태",
                    message = "사용자 ${profile.name} (ID $id)가 실행 중이 아닙니다(비활성화 또는 대기 상태). 사용자를 시작한 뒤 다시 시도하세요.",
                    startProfileId = id,
                ),
            )
            return@operation
        }
        try {
            repository.launch(id, pkg)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            mutableState.value = mutableState.value.copy(
                launchAlert = LaunchAlert(
                    title = "앱을 실행할 수 없습니다",
                    message = e.message ?: "실행에 실패했습니다.",
                ),
            )
        }
    }
    fun installLimits(total: Int, running: Int, clones: Int) = operation {
        check(mutableState.value.rootStatus == "사용 가능") { "먼저 root와 사용자 상태를 확인하세요." }
        val profiles = repository.list()
        require(clones >= profiles.count { it.isClone }) { "현재 CLONE 수보다 낮게 설정할 수 없습니다." }
        val installed = modules.install(Limits(total, running, clones), profiles.size, reinstall = true)
        if (installed) {
            mutableState.value = mutableState.value.copy(moduleStatus = ModuleState.PendingReboot, message = "모듈이 설치되었습니다. 기기 재부팅 후 적용 상태를 확인하세요.")
        } else {
            mutableState.value = mutableState.value.copy(message = "요청한 제한이 이미 적용되어 있습니다.")
        }
    }
    fun installAdguardBypass() = operation {
        check(mutableState.value.adguardInstalled) { "AdGuard 설치 상태를 다시 확인하세요." }
        modules.installAdguardBypass()
        mutableState.value = mutableState.value.copy(adguardBypass = AdguardBypassStatus("pending"), message = "AdGuard 우회 모듈이 설치되었습니다. 재부팅 후 적용됩니다.")
    }

    fun removeAdguardBypass() = operation {
        modules.removeAdguardBypass()
        val status = modules.adguardBypassStatus()
        mutableState.value = mutableState.value.copy(adguardBypass = status, message = if (status.kind == "absent") "재부팅 전 우회 모듈 설치를 취소했습니다." else "우회 규칙을 정리하고 모듈 삭제를 예약했습니다. 재부팅 후 제거 상태를 확인하세요.")
    }

    fun installMemoryLimit(enableLmkd: Boolean, enableVm: Boolean) = operation {
        modules.installMemoryLimit(enableLmkd, enableVm)
        val status = modules.memoryLimitStatus()
        mutableState.value = mutableState.value.copy(memoryLimitStatus = status, message = "메모리 제한 해제 모듈이 설치되었습니다. 재부팅 후 적용됩니다.")
    }

    fun removeMemoryLimit() = operation {
        modules.removeMemoryLimit()
        val status = modules.memoryLimitStatus()
        mutableState.value = mutableState.value.copy(memoryLimitStatus = status, message = if (status.kind == "absent") "재부팅 전 메모리 제한 해제 모듈 설치를 취소했습니다." else "메모리 제한 해제 모듈 삭제를 예약했습니다. 재부팅 후 제거 상태를 확인하세요.")
    }

    fun removeModule() = operation {
        modules.remove()
        val status = modules.status()
        mutableState.value = mutableState.value.copy(moduleStatus = status, message = if (status == ModuleState.Absent) "재부팅 전 모듈 설치를 취소했습니다." else "모듈 삭제가 예약되었습니다. 재부팅 후 확인하세요.")
    }
    fun installPlayStore(id: Int) = operation {
        val installResults = listOf("com.google.android.gms", "com.android.vending", "com.google.android.gsf").map { pkg ->
            try { repository.install(id, pkg); "$pkg: 설치됨" } catch (e: CancellationException) { throw e } catch (e: Exception) { "$pkg: ${e.message ?: "실패"}" }
        }
        val disabledCoreApps = repository.disabledPackages(id).filter { it in corePackages }
        val enableResults = disabledCoreApps.map { pkg ->
            try { repository.setPackageEnabled(id, pkg, true); "$pkg: 활성화됨" } catch (e: CancellationException) { throw e } catch (e: Exception) { "$pkg: ${e.message ?: "실패"}" }
        }
        reload()
        mutableState.value = mutableState.value.copy(message = (installResults + enableResults).joinToString("\n"))
    }
    fun optimizeProfile(id: Int) = operation {
        val installed = repository.systemPackages(id) + repository.packages(id).filter {
            it == kr.stonecold.clonemanager.optimization.POCO_AUTO_INSTALLS_PACKAGE
        }
        val disabled = repository.disabledPackages(id)
        val candidates = profileOptimizationDisablePackages +
            kr.stonecold.clonemanager.optimization.deviceOptimizationDisablePackages(Build.MANUFACTURER, Build.MODEL)
        val targets = candidates.filter { it in installed && it !in disabled }
        val disableResults = targets.map { pkg ->
            try { repository.setPackageEnabled(id, pkg, false); "$pkg: 비활성화됨" }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { "$pkg: ${e.message ?: "실패"}" }
        }
        val optimizations = deviceOptimizations(Build.MANUFACTURER, Build.MODEL)
        val deviceResults = if (optimizations.isNotEmpty()) {
            try {
                repository.optimize(id, optimizations.map { it.command(id) })
                optimizations.map { "${it.description}: 적용됨" }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                listOf("기기별 최적화: ${e.message ?: "실패"}")
            }
        } else emptyList()
        reload()
        val summary = disableResults + deviceResults
        mutableState.value = mutableState.value.copy(
            message = if (summary.isEmpty()) "사용자 ${id}에 추가로 적용할 최적화 항목이 없습니다." else summary.joinToString("\n"),
        )
    }
}
