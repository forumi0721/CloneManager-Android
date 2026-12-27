package kr.stonecold.clonemanager.ui

import android.content.pm.PackageManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.IconButton
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Tab
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import kotlinx.serialization.Serializable
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import kr.stonecold.clonemanager.AppUpdateMenuDialog
import kr.stonecold.clonemanager.overlay.ModuleState
import kr.stonecold.clonemanager.ui.components.AppTabItem
import kr.stonecold.clonemanager.ui.components.SwipeableTabScaffold

private data class Confirmation(val title: String, val message: String, val confirm: () -> Unit)

@Composable
fun CloneManagerScreen(state: CloneManagerUiState, model: CloneManagerViewModel) {
    val currentState by rememberUpdatedState(state)
    var confirmation by remember { mutableStateOf<Confirmation?>(null) }
    var menuExpanded by remember { mutableStateOf(false) }
    var showUpdateDialog by remember { mutableStateOf(false) }
    val tabs = remember {
        listOf(
            AppTabItem(id = "users", label = "사용자"),
            AppTabItem(id = "apps", label = "프로필"),
            AppTabItem(id = "settings", label = "설정"),
        )
    }
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { tabs.size })
    val coroutineScope = rememberCoroutineScope()
    fun navigate(page: Int) {
        if (pagerState.currentPage != page) {
            coroutineScope.launch { pagerState.animateScrollToPage(page) }
        }
    }
    LaunchedEffect(Unit) { if (state.rootStatus == "확인 전") model.refresh() }
    state.launchAlert?.let { alert ->
        AlertDialog(
            onDismissRequest = model::dismissLaunchAlert,
            title = { Text(alert.title) },
            text = { Text(alert.message) },
            confirmButton = {
                if (alert.startProfileId != null) {
                    TextButton(onClick = {
                        val id = alert.startProfileId
                        model.dismissLaunchAlert()
                        model.start(id)
                    }) { Text("사용자 시작") }
                } else {
                    TextButton(onClick = model::dismissLaunchAlert) { Text("확인") }
                }
            },
            dismissButton = if (alert.startProfileId != null) {
                { TextButton(onClick = model::dismissLaunchAlert) { Text("닫기") } }
            } else null,
        )
    }
    AppUpdateMenuDialog(
        visible = showUpdateDialog,
        onDismiss = { showUpdateDialog = false },
    )
    SwipeableTabScaffold(
        tabs = tabs,
        pagerState = pagerState,
        topBar = {
            Surface(color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.statusBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Default.Group, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(42.dp).background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(14.dp)).padding(9.dp))
                        Column(Modifier.weight(1f)) {
                            Text("CloneManager", style = MaterialTheme.typography.titleLarge)
                            Text("Root ${state.rootStatus} · 전체 ${state.maxUsers ?: "–"} · 동시 ${state.maxRunning ?: "–"}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Box {
                            TextButton(onClick = { menuExpanded = true }) {
                                Text("⋮", style = MaterialTheme.typography.titleLarge)
                            }
                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text("앱 업데이트") },
                                    onClick = {
                                        menuExpanded = false
                                        showUpdateDialog = true
                                    },
                                )
                            }
                        }
                    }
                    state.error?.let {
                        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.Top) {
                            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            TextButton(onClick = model::dismissMessage) { Text("닫기") }
                        }
                    }
                    state.message?.let {
                        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.Top) {
                            Text(it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            TextButton(onClick = model::dismissMessage) { Text("닫기") }
                        }
                    }
                    state.creationProgress?.let { progress ->
                        Column(Modifier.fillMaxWidth().padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text("사용자 추가 중 · $progress", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                    }
                    state.bulkProgress?.let { progress ->
                        Column(Modifier.fillMaxWidth().padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(if (progress.complete) "일괄 비활성화 완료 · ${progress.succeeded}/${progress.total}개 성공" else "사전 설치 앱 비활성화 중 · ${progress.processed}/${progress.total}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            LinearProgressIndicator(progress = { if (progress.total == 0) 0f else progress.processed.toFloat() / progress.total }, modifier = Modifier.fillMaxWidth())
                            progress.current?.let { Text("처리 중: $it", style = MaterialTheme.typography.bodySmall) }
                            if (progress.failures.isNotEmpty()) Text("실패 ${progress.failures.size}개: ${progress.failures.joinToString("; ")}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                            if (progress.complete) TextButton(onClick = model::dismissBulkProgress) { Text("닫기") }
                        }
                    }
                }
            }
        },
    ) { pageIndex, padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (pageIndex) {
                0 -> UsersScreen(currentState, model, { navigate(1) }) { confirmation = it }
                1 -> AppsScreen(currentState, model, { navigate(0) }) { confirmation = it }
                else -> LimitsScreen(currentState, model) { confirmation = it }
            }
        }
    }
    confirmation?.let { action ->
        AlertDialog(onDismissRequest = { confirmation = null }, title = { Text(action.title) }, text = { Text(action.message, modifier = Modifier.verticalScroll(rememberScrollState())) },
            confirmButton = { TextButton(onClick = { confirmation = null; action.confirm() }) { Text("확인") } },
            dismissButton = { TextButton(onClick = { confirmation = null }) { Text("취소") } })
    }
}

@Composable
private fun ScreenColumn(content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) {
    Column(Modifier.fillMaxSize().imePadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        LazyColumn(Modifier.fillMaxWidth().widthIn(max = 960.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UsersScreen(state: CloneManagerUiState, model: CloneManagerViewModel, openApps: () -> Unit, confirm: (Confirmation) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var specifyName by rememberSaveable { mutableStateOf(false) }
    val enabled = !state.loading && state.rootStatus == "사용 가능"
    ScreenColumn {
        item {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("사용자", style = MaterialTheme.typography.headlineMedium)
                Text("소유자와 CLONE · MANAGED 프로필을 관리합니다.", style = MaterialTheme.typography.bodyMedium)
                state.badgeLauncher?.let { launcher ->
                    Text("${launcher.label} Xposed 범위 선택됨 · 배지 적용은 런처 호환성에 따라 다릅니다", style = MaterialTheme.typography.bodySmall)
                }
                LauncherRestartButton(state, model, confirm)
                state.cloneLimit?.let { Text("CLONE 한도 $it · 추가 가능 추정 ${state.remainingClones?.toString() ?: "확인 불가"}개") }
                if (state.remainingClones != null) Text("추정치는 사용자 유형과 ROM 정책에 따라 달라질 수 있습니다.", style = MaterialTheme.typography.bodySmall)
                OutlinedButton(onClick = model::refresh, enabled = !state.loading) { Text(if (state.loading) "확인 중" else "새로고침") }
                var selectedUserType by remember { mutableStateOf(kr.stonecold.clonemanager.profiles.CLONE_USER_TYPE) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    androidx.compose.material3.FilterChip(
                        selected = selectedUserType == kr.stonecold.clonemanager.profiles.CLONE_USER_TYPE,
                        onClick = { selectedUserType = kr.stonecold.clonemanager.profiles.CLONE_USER_TYPE },
                        label = { Text("CLONE") },
                        enabled = enabled,
                    )
                    androidx.compose.material3.FilterChip(
                        selected = selectedUserType == kr.stonecold.clonemanager.profiles.MANAGED_USER_TYPE,
                        onClick = { selectedUserType = kr.stonecold.clonemanager.profiles.MANAGED_USER_TYPE },
                        label = { Text("MANAGED") },
                        enabled = enabled,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.Checkbox(checked = specifyName, onCheckedChange = { specifyName = it })
                    Text("새 프로필 이름 지정")
                }
                if (specifyName) OutlinedTextField(name, { name = it }, modifier = Modifier.fillMaxWidth(), label = { Text("새 프로필 이름") }, singleLine = true)
                else Text("이름을 지정하지 않고 생성합니다.", style = MaterialTheme.typography.bodySmall)
                Button(onClick = { model.create(if (specifyName) name.trim() else "", selectedUserType); name = "" }, enabled = enabled && (!specifyName || name.isNotBlank())) { Text("프로필 만들기") }
            }
        }
        items(state.profiles, key = { it.id }) { profile ->
            Card(Modifier.fillMaxWidth().padding(horizontal = 20.dp), shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${profile.name.ifBlank { "이름 없음" }} · ${profile.id}", style = MaterialTheme.typography.titleMedium)
                    val typeLabel = when {
                        profile.isClone -> "CLONE"
                        profile.isManaged -> "MANAGED"
                        profile.type == "profile.PRIVATE" -> "PRIVATE"
                        profile.type == "full.SYSTEM" -> "SYSTEM"
                        else -> profile.type
                    }
                    Text("$typeLabel · ${if (profile.running) "실행 중" else "중지됨"}${if (profile.id in state.managed) " · 관리 중" else ""}")
                    if (profile.isSupportedProfile && state.badgeLauncher != null) {
                        var showColors by remember(profile.id) { mutableStateOf(false) }
                        val selectedColor = state.badgeColors[profile.id]
                        TextButton(onClick = { showColors = !showColors }, enabled = enabled) {
                            if (selectedColor != null) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("배지 색상:")
                                    Box(Modifier.size(16.dp).background(Color(selectedColor), CircleShape).border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape))
                                }
                            } else {
                                Text("배지 색상: 기본")
                            }
                        }
                        if (showColors) {
                            val choices = listOf(
                                "빨강" to 0xffc62828.toInt(), "파랑" to 0xff1976d2.toInt(),
                                "초록" to 0xff008577.toInt(), "주황" to 0xffb45a00.toInt(),
                                "보라" to 0xff7542a8.toInt(), "청록" to 0xff007c91.toInt(),
                                "분홍" to 0xffad1457.toInt(), "연두" to 0xff558b2f.toInt(),
                                "남색" to 0xff3949ab.toInt(), "갈색" to 0xff795548.toInt(),
                                "회색" to 0xff546e7a.toInt(),
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                TextButton(onClick = { model.setBadgeColor(profile.id, null); showColors = false }) { Text(if (profile.id !in state.badgeColors) "✓ 기본" else "기본") }
                                choices.forEach { (label, color) ->
                                    IconButton(onClick = { model.setBadgeColor(profile.id, color); showColors = false }, modifier = Modifier.semantics { contentDescription = "$label 배지 색상${if (state.badgeColors[profile.id] == color) ", 선택됨" else ""}" }) {
                                        Box(Modifier.size(32.dp).background(Color(color), CircleShape).border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape), contentAlignment = Alignment.Center) {
                                            if (state.badgeColors[profile.id] == color) Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (profile.isSupportedProfile) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { model.select(profile.id); openApps() }, enabled = enabled) { Text("앱 관리") }
                        if (profile.id in state.managed) {
                            var showRename by remember(profile.id) { mutableStateOf(false) }
                            var newName by remember(profile.id) { mutableStateOf(profile.name) }
                            TextButton(onClick = { model.start(profile.id) }, enabled = enabled && !profile.running) { Text("사용자 시작") }
                            TextButton(onClick = { model.stop(profile.id) }, enabled = enabled && profile.running) { Text("사용자 중지") }
                            TextButton(onClick = { newName = profile.name; showRename = true }, enabled = enabled) { Text("이름 바꾸기") }
                            if (showRename) {
                                AlertDialog(
                                    onDismissRequest = { showRename = false },
                                    title = { Text("사용자 이름 바꾸기") },
                                    text = {
                                        OutlinedTextField(
                                            value = newName,
                                            onValueChange = { newName = it },
                                            label = { Text("새 이름") },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    },
                                    confirmButton = {
                                        TextButton(
                                            onClick = {
                                                model.rename(profile.id, newName)
                                                showRename = false
                                            },
                                            enabled = newName.isNotBlank(),
                                        ) { Text("변경") }
                                    },
                                    dismissButton = {
                                        TextButton(onClick = { showRename = false }) { Text("취소") }
                                    },
                                )
                            }
                        }
                        if (profile.id !in state.managed) {
                            TextButton(onClick = { confirm(Confirmation("관리 대상으로 가져오기", "사용자 ${profile.id}의 앱과 데이터에 대한 관리 기능을 활성화합니다.") { model.import(profile.id) }) }, enabled = enabled) { Text("가져오기") }
                        } else {
                            TextButton(onClick = { confirm(Confirmation("사용자 삭제", "사용자 ${profile.id}의 모든 앱 데이터가 삭제됩니다. 이 작업은 되돌릴 수 없습니다.") { model.remove(profile.id) }) }, enabled = enabled) { Text("삭제") }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.padding(12.dp)) }
    }
}

@Composable
private fun AppsScreen(state: CloneManagerUiState, model: CloneManagerViewModel, openUsers: () -> Unit, confirm: (Confirmation) -> Unit) {
    var search by rememberSaveable { mutableStateOf("") }
    var showSystem by rememberSaveable { mutableStateOf(false) }
    val selected = state.selectedId
    val profiles = state.profiles.filter { it.isSupportedProfile }
    val managed = selected != null && selected in state.managed
    val enabled = !state.loading && managed
    ScreenColumn {
        item {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("프로필 관리", style = MaterialTheme.typography.headlineMedium)
                var showUserMenu by remember { mutableStateOf(false) }
                Box {
                    val current = profiles.firstOrNull { it.id == selected }
                    OutlinedButton(onClick = { showUserMenu = true }, enabled = !state.loading && profiles.isNotEmpty()) {
                        Text(current?.let { "${it.name.ifBlank { "이름 없음" }} · ${it.id}" } ?: "사용자 선택")
                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = null)
                    }
                    DropdownMenu(expanded = showUserMenu, onDismissRequest = { showUserMenu = false }) {
                        profiles.forEach { profile ->
                            DropdownMenuItem(
                                text = { Text("${profile.name.ifBlank { "이름 없음" }} · ${profile.id} · ${if (profile.isClone) "CLONE" else "MANAGED"}${if (profile.id in state.managed) "" else " · 읽기 전용"}") },
                                onClick = { showUserMenu = false; if (profile.id != selected) model.select(profile.id) },
                            )
                        }
                    }
                }
                if (selected == null) {
                    Text(if (profiles.isEmpty()) "선택할 CLONE 또는 MANAGED 프로필이 없습니다." else "관리할 프로필을 선택하세요.")
                    OutlinedButton(onClick = model::refresh, enabled = !state.loading) { Text("앱 목록 새로고침") }
                    if (profiles.isEmpty()) OutlinedButton(onClick = openUsers) { Text("사용자 화면") }
                } else {
                    Text("사용자 $selected · ${if (managed) "관리 중" else "읽기 전용"}")
                    if (!managed) Text("앱을 변경하려면 사용자 화면에서 관리 대상으로 가져오세요.")
                    val playStoreInstalled = "com.android.vending" in state.profileAllPackages
                    val playStoreActive = playStoreInstalled && "com.android.vending" !in state.disabledSystemApps
                    val settingsInstalled = "com.android.settings" in state.profileAllPackages
                    val settingsActive = settingsInstalled && "com.android.settings" !in state.disabledSystemApps
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilledTonalButton(
                                    onClick = { model.launch(selected, "com.android.settings") },
                                    enabled = enabled && settingsActive,
                                    modifier = Modifier.weight(1f),
                                ) { Text("설정 열기") }
                                FilledTonalButton(
                                    onClick = { model.launch(selected, "com.android.vending") },
                                    enabled = enabled && playStoreActive,
                                    modifier = Modifier.weight(1f),
                                ) { Text("PlayStore 열기") }
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                OutlinedButton(
                                    onClick = { model.setSystemAppEnabled(selected, "com.android.settings", !settingsActive) },
                                    enabled = enabled && settingsInstalled,
                                ) { Text(if (settingsActive) "설정 비활성화" else "설정 활성화") }
                                when {
                                    !playStoreInstalled -> OutlinedButton(
                                        onClick = {
                                            confirm(
                                                Confirmation(
                                                    "PlayStore 설치",
                                                    "Google Play 서비스, Play 스토어, Google Services Framework를 사용자 ${selected}에 설치하고 비활성화된 필수 시스템 앱을 활성화합니다. 로그인과 알림 작동은 별도로 확인해야 합니다.",
                                                ) { model.installPlayStore(selected) },
                                            )
                                        },
                                        enabled = enabled,
                                    ) { Text("PlayStore 설치") }
                                    playStoreActive -> OutlinedButton(
                                        onClick = { model.setSystemAppEnabled(selected, "com.android.vending", false) },
                                        enabled = enabled,
                                    ) { Text("PlayStore 비활성화") }
                                    else -> OutlinedButton(
                                        onClick = { model.setSystemAppEnabled(selected, "com.android.vending", true) },
                                        enabled = enabled,
                                    ) { Text("PlayStore 활성화") }
                                }
                                OutlinedButton(
                                    onClick = {
                                        val extra = if (state.deviceOptimizations.isNotEmpty()) "\n기기별 최적화: " + state.deviceOptimizations.joinToString(", ") else ""
                                        confirm(Confirmation("프로필 최적화", "사용자 ${selected}에서 메모리를 많이 사용하는 불필요한 백그라운드 앱(as, wellbeing, tts, turbo 등)을 비활성화하고 기기별 최적화를 함께 적용합니다.$extra") { model.optimizeProfile(selected) })
                                    },
                                    enabled = enabled,
                                ) { Text("프로필 최적화") }
                                if (playStoreInstalled) {
                                    OutlinedButton(
                                        onClick = {
                                            confirm(
                                                Confirmation(
                                                    "구글 초기화",
                                                    "사용자 ${selected}의 Play Store와 Google Play 서비스 데이터를 초기화해 Google 계정을 로그아웃합니다. 0번 사용자 계정에는 영향을 주지 않습니다.",
                                                ) { model.resetPlayStore(selected) },
                                            )
                                        },
                                        enabled = enabled,
                                    ) { Text("구글 초기화") }
                                }
                            }
                        }
                    }
                    OutlinedButton(onClick = model::refresh, enabled = !state.loading) { Text("앱 목록 새로고침") }
                    OutlinedTextField(search, { search = it }, modifier = Modifier.fillMaxWidth(), label = { Text("앱 이름 또는 패키지 검색") }, singleLine = true)
                    PrimaryTabRow(selectedTabIndex = if (showSystem) 1 else 0) {
                        Tab(selected = !showSystem, onClick = { showSystem = false }, text = { Text("일반 앱") })
                        Tab(selected = showSystem, onClick = { showSystem = true }, text = { Text("사전 설치 앱") })
                    }
                    if (showSystem) Text("프로필의 사전 설치 앱과 CloneManager입니다. 비활성화하면 관련 기능이 동작하지 않을 수 있습니다.", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        if (selected != null && showSystem) {
            val systemApps = state.systemApps.filter { it.label.contains(search, ignoreCase = true) || it.packageName.contains(search, ignoreCase = true) }
            val candidates = bulkDisableCandidates(systemApps, state.disabledSystemApps)
            item {
                Column(Modifier.padding(horizontal = 20.dp)) {
                    Text("사전 설치 앱", style = MaterialTheme.typography.titleLarge)
                    Text("기본 홈·입력기, Gboard, 설정, Play 스토어 등 주요 앱과 비활성화된 앱은 제외합니다. 검색 결과에만 적용됩니다.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedButton(onClick = {
                        val names = candidates.joinToString("\n") { "• ${it.label} (${it.packageName})" }
                        confirm(Confirmation("사전 설치 앱 일괄 비활성화", "사용자 ${selected}의 앱 ${candidates.size}개를 비활성화합니다. 앱과 관련 기능이 작동하지 않을 수 있습니다.\n\n$names") { model.disableSystemApps(selected, candidates.map { it.packageName }) })
                    }, enabled = enabled && candidates.isNotEmpty()) { Text("표시된 앱 ${candidates.size}개 일괄 비활성화") }
                }
            }
            items(systemApps, key = { "system:${it.packageName}" }) { app ->
                val disabled = app.packageName in state.disabledSystemApps
                Card(Modifier.fillMaxWidth().padding(horizontal = 20.dp), shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            AppIcon(app.packageName, app.apkPath)
                            Column {
                                Text(app.label, style = MaterialTheme.typography.titleMedium)
                                Text(app.packageName, style = MaterialTheme.typography.bodySmall)
                                Text((if (disabled) "비활성화됨" else "활성화됨") + if (app.protected) " · 일괄 제외" else "", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        TextButton(onClick = {
                            if (disabled) model.setSystemAppEnabled(selected, app.packageName, true)
                            else confirm(Confirmation("사전 설치 앱 비활성화", "사용자 ${selected}의 ${app.label}을 비활성화합니다. 관련 기능이 동작하지 않을 수 있으며, 나중에 다시 활성화할 수 있습니다.") { model.setSystemAppEnabled(selected, app.packageName, false) })
                        }, enabled = enabled) { Text(if (disabled) "활성화" else "비활성화") }
                    }
                }
            }
        }
        if (selected != null && !showSystem) {
            val filtered = orderApps(state.ownerApps.filter { it.label.contains(search, ignoreCase = true) || it.packageName.contains(search, ignoreCase = true) }, state.profileApps)
            items(filtered, key = { it.packageName }) { app ->
                val installed = app.packageName in state.profileApps
                Card(Modifier.fillMaxWidth().padding(horizontal = 20.dp), shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            AppIcon(app.packageName, app.apkPath)
                            Column {
                                Text(app.label, style = MaterialTheme.typography.titleMedium)
                                Text(app.packageName, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (installed) {
                                val hiddenInLauncher = app.packageName in state.hiddenLauncherPackages
                                if (app.hasLaunchActivity) {
                                    TextButton(onClick = { model.launch(selected, app.packageName) }, enabled = enabled) { Text("열기") }
                                    if (state.badgeLauncher != null) {
                                        TextButton(
                                            onClick = { model.setLauncherPackageHidden(selected, app.packageName, !hiddenInLauncher) },
                                            enabled = enabled,
                                        ) { Text(if (hiddenInLauncher) "보이기" else "숨기기") }
                                    }
                                }
                                TextButton(onClick = { confirm(Confirmation("복제 앱 삭제", "사용자 ${selected}의 ${app.label} 데이터가 삭제될 수 있습니다.") { model.uninstall(selected, app.packageName) }) }, enabled = enabled) { Text("제거") }
                            } else TextButton(onClick = { model.install(selected, app.packageName) }, enabled = enabled) { Text("복제") }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.padding(12.dp)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LimitsScreen(state: CloneManagerUiState, model: CloneManagerViewModel, confirm: (Confirmation) -> Unit) {
    var total by rememberSaveable { mutableIntStateOf(7) }
    var running by rememberSaveable { mutableIntStateOf(7) }
    var clones by rememberSaveable { mutableIntStateOf(5) }
    var initialized by rememberSaveable { mutableStateOf(false) }
    val minClones = maxOf(1, state.profiles.count { it.isClone })
    val minTotal = maxOf(2, state.profiles.size, minClones + 1)
    val enabled = !state.loading && state.rootStatus == "사용 가능"
    LaunchedEffect(state.rootStatus, state.maxUsers, state.maxRunning, state.cloneLimit, minTotal, minClones) {
        if (!initialized && state.rootStatus == "사용 가능" && minTotal <= 100) {
            total = (state.maxUsers ?: 7).coerceIn(minTotal, 100)
            running = (state.maxRunning ?: 7).coerceIn(1, total)
            clones = (state.cloneLimit ?: 5).coerceIn(minClones, total - 1)
            initialized = true
        } else if (initialized && minTotal <= 100) {
            total = total.coerceAtLeast(minTotal)
            clones = clones.coerceIn(minClones, total - 1)
        }
    }
    ScreenColumn {
        item { Text("설정", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 8.dp)) }
        item { Text("제한 해제", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) }
        item {
            Card(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp)) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("사용자 제한", style = MaterialTheme.typography.titleLarge)
                    Text("기기 설정에 맞는 RRO를 생성합니다. 설치 또는 재설치 후 재부팅해야 합니다.")
                    Text(when (val module = state.moduleStatus) {
                        ModuleState.Absent -> "설치되지 않음"
                        ModuleState.PendingReboot -> "설치됨 · 재부팅 필요"
                        ModuleState.PendingRemoval -> "삭제 예약 · 재부팅 필요"
                        ModuleState.Disabled -> "모듈 비활성화됨"
                        is ModuleState.Applied -> "적용됨 · 전체 ${module.total} · 동시 ${module.running} · CLONE ${module.clone}"
                        is ModuleState.NotApplied -> module.message
                    }, style = MaterialTheme.typography.bodySmall)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        LimitPicker("전체 사용자", total, minTotal, 100, enabled) {
                            total = it
                            running = running.coerceAtMost(it)
                            clones = clones.coerceAtMost(it - 1)
                        }
                        LimitPicker("동시 실행", running, 1, total, enabled) { running = it }
                        LimitPicker("CLONE", clones, minClones, total - 1, enabled) { clones = it }
                    }
                    ModuleButtons(
                        installEnabled = enabled && initialized && minTotal <= 100 && state.moduleStatus != ModuleState.PendingRemoval,
                        deleteEnabled = enabled && state.moduleStatus != ModuleState.Absent && state.moduleStatus != ModuleState.PendingRemoval,
                        onInstall = { confirm(Confirmation("사용자 제한 모듈 설치", "전체 $total · 동시 $running · CLONE $clones 설정으로 모듈을 설치하거나 재설치합니다. 재부팅 후 적용 여부를 확인합니다.") { model.installLimits(total, running, clones) }) },
                        onDelete = { confirm(Confirmation("사용자 제한 모듈 삭제", "사용자 제한 모듈을 삭제합니다. 기존 프로필은 삭제되지 않으며 설치된 모듈은 재부팅 후 제거됩니다.") { model.removeModule() }) },
                    )
                }
            }
        }
        item {
            var enableLmkd by remember { mutableStateOf(true) }
            var enableVm by remember { mutableStateOf(true) }
            val memStatus = state.memoryLimitStatus
            LaunchedEffect(memStatus.kind, memStatus.lmkd, memStatus.vm) {
                if (memStatus.kind == "installed") {
                    enableLmkd = memStatus.lmkd
                    enableVm = memStatus.vm
                }
            }
            val blockedByConf = memStatus.kind == "stonecoldconf"
            Card(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp)) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("메모리 제한 해제", style = MaterialTheme.typography.titleLarge)
                    Text("원하는 항목을 선택해 Magisk 모듈로 설치합니다. 설치 또는 삭제 후 재부팅해야 합니다.")
                    Text(when (memStatus.kind) {
                        "stonecoldconf" -> "StoneColdConf에서 적용 중 (우선 적용)"
                        "pending" -> "설치됨 · 재부팅 필요"
                        "remove" -> "삭제 예약 · 재부팅 필요"
                        "disabled" -> "모듈 비활성화됨"
                        "installed" -> {
                            val parts = buildList {
                                if (memStatus.lmkd) add("LMKD")
                                if (memStatus.vm) add("VM")
                            }.joinToString(" · ")
                            if (parts.isNotEmpty()) "적용됨 · $parts" else "설치됨"
                        }
                        else -> "설치되지 않음"
                    }, style = MaterialTheme.typography.bodySmall)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = enableLmkd, onCheckedChange = { enableLmkd = it }, enabled = enabled && !blockedByConf)
                        Column(Modifier.weight(1f)) {
                            Text("LMKD 완화 (system.prop)", style = MaterialTheme.typography.bodyLarge)
                            Text("메모리 부족 시 앱 강제 종료(lmkd) 임계치를 완화합니다.", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = enableVm, onCheckedChange = { enableVm = it }, enabled = enabled && !blockedByConf)
                        Column(Modifier.weight(1f)) {
                            Text("커널 VM 튜닝 (service.sh)", style = MaterialTheme.typography.bodyLarge)
                            Text("swappiness·watermark·vfs_cache_pressure를 조정합니다.", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    ModuleButtons(
                        installEnabled = enabled && !blockedByConf && (enableLmkd || enableVm) && memStatus.kind != "remove",
                        deleteEnabled = enabled && memStatus.kind in setOf("installed", "disabled", "pending"),
                        onInstall = {
                            val selectedText = buildList {
                                if (enableLmkd) add("LMKD 완화")
                                if (enableVm) add("커널 VM 튜닝")
                            }.joinToString(" · ")
                            confirm(Confirmation("메모리 제한 해제 모듈 설치", "$selectedText 설정으로 모듈을 설치하거나 재설치합니다. 재부팅 후 적용됩니다.") { model.installMemoryLimit(enableLmkd, enableVm) })
                        },
                        onDelete = { confirm(Confirmation("메모리 제한 해제 모듈 삭제", "메모리 제한 해제 모듈 삭제를 예약합니다. 재부팅 후 제거됩니다.") { model.removeMemoryLimit() }) },
                    )
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp)) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("재부팅 시 중지 상태 복구", style = MaterialTheme.typography.titleLarge)
                        Switch(
                            checked = state.restoreStoppedOnBoot,
                            enabled = enabled,
                            onCheckedChange = { model.setRestoreStoppedOnBoot(it) },
                        )
                    }
                    Text("재부팅 후 이전에 중지해 둔 프로필을 자동으로 다시 중지하고 런처를 한 번 재기동합니다.", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        if (state.adguardInstalled) item {
            Card(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp)) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("AdGuard 복제 프로필 우회", style = MaterialTheme.typography.titleLarge)
                    Text("사용자 1 이상에 속한 모든 앱의 IPv4 트래픽이 AdGuard와 그 뒤의 NAT OUTPUT 규칙을 건너뜁니다. AdGuard 외 다른 IPv4 NAT 규칙에도 영향을 줄 수 있습니다. IPv6는 변경하지 않습니다.", style = MaterialTheme.typography.bodyMedium)
                    Text(when (state.adguardBypass.kind) {
                        "pending" -> "설치됨 · 재부팅 필요"
                        "remove" -> "삭제 예약 · 재부팅 필요"
                        "disabled" -> "모듈 비활성화됨"
                        "installed" -> when {
                            state.adguardBypass.ruleError -> "iptables 상태를 확인할 수 없습니다."
                            state.adguardBypass.ruleActive -> "규칙 적용 중"
                            else -> "규칙 대기 중 · AdGuard 자동 프록시 및 모듈 재부팅 상태 확인"
                        }
                        else -> "설치되지 않음"
                    }, style = MaterialTheme.typography.bodySmall)
                    ModuleButtons(
                        installEnabled = enabled && state.adguardBypass.kind != "remove",
                        deleteEnabled = enabled && state.adguardBypass.kind in setOf("installed", "disabled", "pending"),
                        onInstall = { confirm(Confirmation("AdGuard 우회 모듈 설치", "사용자 1 이상에 속한 모든 앱의 IPv4 트래픽이 AdGuard와 그 뒤의 NAT OUTPUT 규칙을 건너뜁니다. 다른 NAT 기능도 영향을 받을 수 있습니다. 모듈을 설치하거나 재설치하며 재부팅 후 실행됩니다.") { model.installAdguardBypass() }) },
                        onDelete = { confirm(Confirmation("AdGuard 우회 모듈 삭제", "CloneManager가 추가한 우회 규칙을 정리하고 모듈 삭제를 예약합니다.") { model.removeAdguardBypass() }) },
                    )
                }
            }
        }
        item { Text("추가 설정", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) }
        item { Column(Modifier.padding(horizontal = 20.dp)) { LauncherRestartButton(state, model, confirm) } }
        item {
            Card(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp)) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                    Column(Modifier.weight(1f)) {
                        Text("순정 클론 앱 메뉴 숨기기", style = MaterialTheme.typography.titleMedium)
                        val hint = when {
                            !state.settingsHideSupported -> "현재 기기의 순정 설정은 클론 앱 메뉴 숨김을 지원하지 않습니다."
                            !state.settingsHookScoped -> "Xposed에서 com.android.settings 스코프를 활성화하세요."
                            else -> "설정 앱에서 순정 클론 앱 메뉴를 숨깁니다."
                        }
                        Text(hint, style = MaterialTheme.typography.bodySmall)
                    }
                    androidx.compose.material3.Switch(
                        checked = state.hideClonedAppsMenu,
                        onCheckedChange = model::setHideClonedAppsMenu,
                        enabled = enabled && state.settingsHideSupported && state.settingsHookScoped,
                    )
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("런처에서 모든 클론 표시", style = MaterialTheme.typography.titleMedium)
                        val hint = when {
                            state.detectedBadgeLauncher == null -> "현재 런처는 이 기능의 지원 대상이 아닙니다."
                            state.badgeLauncher == null -> "Xposed에서 현재 런처의 범위를 활성화하세요."
                            else -> "첫 번째 클론만 표시하는 런처에서 다른 클론도 표시합니다. 런처 호환성에 따라 동작하며 변경 후 다시 시작해야 합니다."
                        }
                        Text(hint, style = MaterialTheme.typography.bodySmall)
                    }
                    androidx.compose.material3.Switch(
                        checked = state.showAllLauncherClones,
                        onCheckedChange = model::setShowAllLauncherClones,
                        enabled = enabled && state.detectedBadgeLauncher != null && state.badgeLauncher != null,
                    )
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("런처에서 설정 앱 숨기기", style = MaterialTheme.typography.titleMedium)
                        val hint = if (state.badgeLauncher != null) {
                            "런처에서 클론 프로필의 설정(Settings) 앱을 숨깁니다."
                        } else {
                            "Xposed 모듈이 활성화되어 있어야 사용할 수 있습니다."
                        }
                        Text(hint, style = MaterialTheme.typography.bodySmall)
                    }
                    androidx.compose.material3.Switch(
                        checked = state.hideLauncherSettings,
                        onCheckedChange = model::setHideLauncherSettings,
                        enabled = enabled && state.badgeLauncher != null,
                    )
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("런처에서 PlayStore 숨기기", style = MaterialTheme.typography.titleMedium)
                        val hint = if (state.badgeLauncher != null) {
                            "런처에서 클론 프로필의 PlayStore 앱을 숨깁니다."
                        } else {
                            "Xposed 모듈이 활성화되어 있어야 사용할 수 있습니다."
                        }
                        Text(hint, style = MaterialTheme.typography.bodySmall)
                    }
                    androidx.compose.material3.Switch(
                        checked = state.hideLauncherPlayStore,
                        onCheckedChange = model::setHideLauncherPlayStore,
                        enabled = enabled && state.badgeLauncher != null,
                    )
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("런처에서 직장 앱 탭 합치기", style = MaterialTheme.typography.titleMedium)
                        val hint = if (state.badgeLauncher != null) {
                            "런처 앱 서랍의 개인/직장 탭을 하나로 합칩니다."
                        } else {
                            "Xposed 모듈이 활성화되어 있어야 사용할 수 있습니다."
                        }
                        Text(hint, style = MaterialTheme.typography.bodySmall)
                    }
                    androidx.compose.material3.Switch(
                        checked = state.mergeLauncherWorkTab,
                        onCheckedChange = model::setMergeLauncherWorkTab,
                        enabled = enabled && state.badgeLauncher != null,
                    )
                }
                }
            }
        }
    }
}

@Composable
private fun LauncherRestartButton(state: CloneManagerUiState, model: CloneManagerViewModel, confirm: (Confirmation) -> Unit) {
    val home = state.currentHome
    OutlinedButton(
        onClick = { confirm(Confirmation("런처 재기동", "현재 기본 런처($home)를 종료합니다. 홈 화면으로 돌아가면 다시 실행됩니다.") { model.refreshLauncher() }) },
        enabled = !state.loading && state.rootStatus == "사용 가능" && home != null,
    ) { Text("런처 재기동") }
}

@Composable
private fun LimitPicker(label: String, value: Int, minimum: Int, maximum: Int, enabled: Boolean, onChange: (Int) -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelMedium)
        IconButton(onClick = { onChange(value + 1) }, enabled = enabled && value < maximum) {
            Icon(Icons.Default.KeyboardArrowUp, contentDescription = "$label 증가")
        }
        Text(value.toString(), style = MaterialTheme.typography.titleLarge)
        IconButton(onClick = { onChange(value - 1) }, enabled = enabled && value > minimum) {
            Icon(Icons.Default.KeyboardArrowDown, contentDescription = "$label 감소")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ModuleButtons(installEnabled: Boolean, deleteEnabled: Boolean, onInstall: () -> Unit, onDelete: () -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = onInstall, enabled = installEnabled) { Text("모듈 설치 / 재설치") }
        OutlinedButton(onClick = onDelete, enabled = deleteEnabled) { Text("모듈 삭제") }
    }
}

@Composable
private fun AppIcon(packageName: String, apkPath: String?) {
    val context = LocalContext.current
    val icon by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, packageName, apkPath) {
        value = withContext(Dispatchers.IO) {
            try {
                val pm = context.packageManager
                val drawable = if (apkPath == null) pm.getApplicationIcon(packageName) else {
                    val info = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                        pm.getPackageArchiveInfo(apkPath, PackageManager.PackageInfoFlags.of(0))?.applicationInfo
                    } else {
                        @Suppress("DEPRECATION")
                        pm.getPackageArchiveInfo(apkPath, 0)?.applicationInfo
                    }
                    info?.sourceDir = apkPath
                    info?.publicSourceDir = apkPath
                    info?.loadIcon(pm) ?: return@withContext null
                }
                drawable.toBitmap(width = 144, height = 144).asImageBitmap()
            } catch (_: PackageManager.NameNotFoundException) { null }
        }
    }
    val image = icon
    if (image != null) Image(image, contentDescription = null, modifier = Modifier.size(48.dp))
    else Icon(Icons.Default.Apps, contentDescription = null, modifier = Modifier.size(48.dp))
}
