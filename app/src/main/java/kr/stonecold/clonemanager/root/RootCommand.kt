package kr.stonecold.clonemanager.root

import java.io.File

sealed interface RootCommand {
    data class RestartLauncher(val userId: Int, val packageName: String) : RootCommand
    data object Check : RootCommand
    data object ListUsers : RootCommand
    data object CurrentUser : RootCommand
    data class ActiveHome(val userId: Int) : RootCommand
    data class ActiveInputMethod(val userId: Int) : RootCommand
    data object UserDetails : RootCommand
    data object AdguardBypassStatus : RootCommand
    data object RemoveAdguardBypass : RootCommand
    data object MemoryLimitStatus : RootCommand
    data object RemoveMemoryLimit : RootCommand
    data object ModuleStatus : RootCommand
    data object RemoveModule : RootCommand
    data object OverlayList : RootCommand
    data class LookupUserTypes(val directory: File, val cacheRoot: File) : RootCommand
    data class InstallModule(val zipPath: File, val cacheRoot: File) : RootCommand
    data object MaxUsers : RootCommand
    data object MaxRunningUsers : RootCommand
    data class CreateClone(val parentId: Int, val name: String, val userType: String = "android.os.usertype.profile.CLONE") : RootCommand
    data class RenameUser(val userId: Int, val name: String, val apkPath: String? = null) : RootCommand
    data class RemoveUser(val userId: Int) : RootCommand
    data class StopUser(val userId: Int) : RootCommand
    data class LaunchPackage(val userId: Int, val packageName: String) : RootCommand
    data class RemovePackage(val userId: Int, val packageName: String) : RootCommand
    data class ClearPackageData(val userId: Int, val packageName: String) : RootCommand
    data class CompileOverlay(val directory: File, val cacheRoot: File) : RootCommand
    data class InspectOverlay(val directory: File, val cacheRoot: File) : RootCommand
    data class ListUserApps(val userId: Int) : RootCommand
    data class ListPackages(val userId: Int) : RootCommand
    data class ListSystemPackages(val userId: Int) : RootCommand
    data class SystemPackageDetails(val userId: Int) : RootCommand
    data class ProfileActivities(val userId: Int, val home: Boolean = false) : RootCommand
    data class ProfileKeyboards(val userId: Int) : RootCommand
    data class ListDisabledPackages(val userId: Int) : RootCommand
    data class SetPackageEnabled(val userId: Int, val packageName: String, val enabled: Boolean) : RootCommand
    data class DisableLenovoMemoBall(val userId: Int) : RootCommand
    data class StartUser(val userId: Int) : RootCommand
    data class InstallExisting(val userId: Int, val packageName: String) : RootCommand
}

internal fun RootCommand.toShell(): String = when (this) {
    is RootCommand.RestartLauncher -> "am force-stop --user ${validUser(userId)} ${validPackage(packageName)}"
    RootCommand.Check -> "id -u"
    RootCommand.ListUsers -> "cmd user list -v"
    RootCommand.CurrentUser -> "am get-current-user"
    is RootCommand.ActiveHome -> "cmd package resolve-activity --brief --user ${validUser(userId)} -a android.intent.action.MAIN -c android.intent.category.HOME"
    is RootCommand.ActiveInputMethod -> "settings --user ${validUser(userId)} get secure default_input_method"
    RootCommand.UserDetails -> "dumpsys user"
    RootCommand.AdguardBypassStatus -> """if [ -f /data/adb/modules/clonemanager-adguard-bypass/remove ]; then echo remove; elif [ -f /data/adb/modules_update/clonemanager-adguard-bypass/module.prop ]; then echo pending; elif [ -f /data/adb/modules/clonemanager-adguard-bypass/disable ]; then echo disabled; elif [ -f /data/adb/modules/clonemanager-adguard-bypass/module.prop ]; then echo installed; else echo absent; fi
if ! rules=${'$'}(iptables -w -t nat -S OUTPUT 2>/dev/null); then echo error; exit 0; fi
first=${'$'}(printf '%s\n' "${'$'}rules" | grep '^-A OUTPUT ' | head -n 1)
if ! printf '%s\n' "${'$'}rules" | grep -qE '^-A OUTPUT( .*)? -j ADGUARD_OUTPUT( |${'$'})'; then echo inactive
else case "${'$'}first" in *"! --uid-owner 0-99999"*"clonemanager-adguard-bypass"*"-j RETURN"*) echo active;; *) echo inactive;; esac; fi"""
    RootCommand.RemoveAdguardBypass -> """set -e
id=clonemanager-adguard-bypass
dir=/data/adb/modules/clonemanager-adguard-bypass
pending=/data/adb/modules_update/clonemanager-adguard-bypass
removed_pending=false
if [ -e "${'$'}pending" ]; then
  [ ! -L "${'$'}pending" ] && [ -f "${'$'}pending/module.prop" ] && grep -Fxq 'id=clonemanager-adguard-bypass' "${'$'}pending/module.prop" || { echo 'Invalid pending module'; exit 1; }
  rm -rf "${'$'}pending"
  removed_pending=true
fi
if [ -f "${'$'}dir/module.prop" ]; then
  [ ! -L "${'$'}dir" ] && grep -Fxq 'id=clonemanager-adguard-bypass' "${'$'}dir/module.prop" || { echo 'Invalid installed module'; exit 1; }
  touch "${'$'}dir/disable"
  if [ -f "${'$'}dir/service.sh" ]; then sh "${'$'}dir/service.sh" --cleanup; fi
  if [ -x /data/adb/ksud ]; then /data/adb/ksud module uninstall "${'$'}id"
  elif command -v magisk >/dev/null 2>&1; then touch "${'$'}dir/remove"
  else echo 'Unsupported root manager'; exit 1; fi
elif [ "${'$'}removed_pending" != true ]; then echo 'Module not found'; exit 1; fi"""
    RootCommand.MemoryLimitStatus -> "if [ -f /data/adb/modules/stonecold-conf/module.prop ] && [ ! -f /data/adb/modules/stonecold-conf/disable ] && [ ! -f /data/adb/modules/stonecold-conf/remove ] && grep -Eq '^(lmkd_relax_choice|vm_tune_choice)=Y$' /data/adb/modules/stonecold-conf/config.prop 2>/dev/null; then echo stonecoldconf; elif [ -f /data/adb/modules/clonemanager-memory/remove ]; then echo remove; elif [ -f /data/adb/modules_update/clonemanager-memory/module.prop ]; then echo pending; elif [ -f /data/adb/modules/clonemanager-memory/disable ]; then echo disabled; elif [ -f /data/adb/modules/clonemanager-memory/module.prop ]; then echo installed; cat /data/adb/modules/clonemanager-memory/clonemanager.properties 2>/dev/null || true; else echo absent; fi"
    RootCommand.RemoveMemoryLimit -> """set -e
id=clonemanager-memory
dir=/data/adb/modules/clonemanager-memory
pending=/data/adb/modules_update/clonemanager-memory
removed_pending=false
if [ -e "${'$'}pending" ]; then
  [ ! -L "${'$'}pending" ] && [ -f "${'$'}pending/module.prop" ] && grep -Fxq 'id=clonemanager-memory' "${'$'}pending/module.prop" || { echo 'Invalid pending module'; exit 1; }
  rm -rf "${'$'}pending"
  removed_pending=true
fi
if [ -f "${'$'}dir/module.prop" ]; then
  [ ! -L "${'$'}dir" ] && grep -Fxq 'id=clonemanager-memory' "${'$'}dir/module.prop" || { echo 'Invalid installed module'; exit 1; }
  if [ -x /data/adb/ksud ]; then /data/adb/ksud module uninstall "${'$'}id"
  elif command -v magisk >/dev/null 2>&1; then touch "${'$'}dir/remove"
  else echo 'Unsupported root manager'; exit 1; fi
elif [ "${'$'}removed_pending" != true ]; then echo 'Module not found'; exit 1; fi"""
    RootCommand.ModuleStatus -> "if [ -f /data/adb/modules/clonemanager-rro/remove ]; then echo remove; elif [ -f /data/adb/modules_update/clonemanager-rro/module.prop ]; then echo pending; elif [ -f /data/adb/modules/clonemanager-rro/disable ]; then echo disabled; elif [ -f /data/adb/modules/clonemanager-rro/module.prop ]; then echo installed; cat /data/adb/modules/clonemanager-rro/clonemanager.properties 2>/dev/null || true; else echo absent; fi"
    RootCommand.RemoveModule -> """set -e
id=clonemanager-rro
dir=/data/adb/modules/clonemanager-rro
pending=/data/adb/modules_update/clonemanager-rro
removed_pending=false
if [ -e "${'$'}pending" ]; then
  [ ! -L "${'$'}pending" ] && [ -f "${'$'}pending/module.prop" ] && grep -Fxq 'id=clonemanager-rro' "${'$'}pending/module.prop" || { echo 'Invalid pending module'; exit 1; }
  rm -rf "${'$'}pending"
  removed_pending=true
fi
if [ -f "${'$'}dir/module.prop" ]; then
  [ ! -L "${'$'}dir" ] && grep -Fxq 'id=clonemanager-rro' "${'$'}dir/module.prop" || { echo 'Invalid installed module'; exit 1; }
  if [ -x /data/adb/ksud ]; then /data/adb/ksud module uninstall "${'$'}id"
  elif command -v magisk >/dev/null 2>&1; then touch "${'$'}dir/remove"
  else echo 'Unsupported root manager'; exit 1; fi
elif [ "${'$'}removed_pending" != true ]; then echo 'Module not found'; exit 1; fi"""
    RootCommand.OverlayList -> "cmd overlay list android"
    is RootCommand.LookupUserTypes -> lookupUserTypes(directory, cacheRoot)
    is RootCommand.InstallModule -> installModule(zipPath, cacheRoot)
    RootCommand.MaxUsers -> "pm get-max-users"
    RootCommand.MaxRunningUsers -> "pm get-max-running-users"
    is RootCommand.CreateClone -> "pm create-user --profileOf ${validUser(parentId)} --user-type ${validUserType(userType)} '${validName(name)}'"
    is RootCommand.RenameUser -> renameUser(userId, name, apkPath)
    is RootCommand.RemoveUser -> "pm remove-user --wait ${validProfile(userId)}"
    is RootCommand.StopUser -> "am stop-user -w -f ${validProfile(userId)}"
    is RootCommand.LaunchPackage -> "am start -W --user ${validProfile(userId)} -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -p ${validPackage(packageName)}"
    is RootCommand.RemovePackage -> "pm uninstall --user ${validProfile(userId)} ${validPackage(packageName)}"
    is RootCommand.ClearPackageData -> "pm clear --user ${validProfile(userId)} ${validPackage(packageName)}"
    is RootCommand.CompileOverlay -> compileOverlay(directory, cacheRoot)
    is RootCommand.InspectOverlay -> inspectOverlay(directory, cacheRoot)
    is RootCommand.ListUserApps -> "pm list packages -3 --user ${validUser(userId)}"
    is RootCommand.ListPackages -> "pm list packages --user ${validUser(userId)}"
    is RootCommand.ListSystemPackages -> "pm list packages -s --user ${validProfile(userId)}"
    is RootCommand.SystemPackageDetails -> "pm list packages -f -U -s --user ${validProfile(userId)}"
    is RootCommand.ProfileActivities -> "cmd package query-activities --components --query-flags 786944 --user ${validProfile(userId)} -a android.intent.action.MAIN -c ${if (home) "android.intent.category.HOME" else "android.intent.category.LAUNCHER"}"
    is RootCommand.ProfileKeyboards -> "cmd package query-services --components --query-flags 786944 --user ${validProfile(userId)} -a android.view.InputMethod"
    is RootCommand.ListDisabledPackages -> "pm list packages -d --user ${validProfile(userId)}"
    is RootCommand.SetPackageEnabled -> "pm ${if (enabled) "enable" else "disable-user"} --user ${validProfile(userId)} ${validPackage(packageName)}"
    is RootCommand.DisableLenovoMemoBall -> "settings --user ${validProfile(userId)} put secure pen_set_show_button 0 && [ \"$(settings --user ${validProfile(userId)} get secure pen_set_show_button)\" = 0 ]"
    is RootCommand.StartUser -> "am start-user -w ${validProfile(userId)}"
    is RootCommand.InstallExisting -> "pm install-existing --user ${validProfile(userId)} ${validPackage(packageName)}"
}

private fun validUser(userId: Int): Int {
    require(userId >= 0) { "Invalid user ID" }
    return userId
}

private fun validPackage(packageName: String): String {
    require(packageName.matches(Regex("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+"))) { "Invalid package name" }
    return packageName
}

private fun validProfile(userId: Int): Int {
    require(userId > 0) { "Invalid profile ID" }
    return userId
}

private fun validName(name: String): String {
    require(name.length <= 40 && (name.isEmpty() || name.matches(Regex("[\\p{L}\\p{N} _.-]+")))) { "Invalid profile name" }
    return name
}

private fun compileOverlay(path: File, cacheRoot: File): String {
    val directory = validWorkspace(path, cacheRoot)
    return """set -eu
work=${'$'}(mktemp -d /data/local/tmp/clonemanager.XXXXXXXX)
trap 'rm -rf "${'$'}work"' EXIT
cp '$directory/aapt2' "${'$'}work/aapt2"
chmod 755 "${'$'}work/aapt2"
cp -R '$directory/res' "${'$'}work/res"
cp '$directory/AndroidManifest.xml' "${'$'}work/AndroidManifest.xml"
"${'$'}work/aapt2" compile --dir "${'$'}work/res" -o "${'$'}work/compiled.zip"
"${'$'}work/aapt2" link -o "${'$'}work/unsigned.apk" -I /system/framework/framework-res.apk --manifest "${'$'}work/AndroidManifest.xml" --auto-add-overlay "${'$'}work/compiled.zip"
cp "${'$'}work/unsigned.apk" '$directory/unsigned.apk'
chmod 644 '$directory/unsigned.apk'
"""
}

private fun installModule(path: File, cacheRoot: File): String {
    require(path.name == "module.zip") { "Invalid module path" }
    val zipPath = "${validWorkspace(path.parentFile ?: error("Missing parent"), cacheRoot)}/module.zip"
    return "if [ -x /data/adb/ksud ]; then /data/adb/ksud module install '$zipPath'; elif command -v magisk >/dev/null 2>&1; then magisk --install-module '$zipPath'; else echo 'Unsupported root manager'; exit 1; fi"
}

private fun inspectOverlay(path: File, cacheRoot: File): String {
    val directory = validWorkspace(path, cacheRoot)
    return """set -eu
work=${'$'}(mktemp -d /data/local/tmp/clonemanager.XXXXXXXX)
trap 'rm -rf "${'$'}work"' EXIT
cp '$directory/aapt2' "${'$'}work/aapt2"
chmod 755 "${'$'}work/aapt2"
"${'$'}work/aapt2" dump resources '$directory/overlay.apk'
"${'$'}work/aapt2" dump xmltree --file AndroidManifest.xml '$directory/overlay.apk'
"${'$'}work/aapt2" dump xmltree --file res/xml/config_user_types.xml '$directory/overlay.apk'
"""
}

private fun renameUser(userId: Int, name: String, apkPath: String?): String {
    val id = validProfile(userId)
    val safeName = validName(name)
    val escapedXml = safeName.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&apos;")
    val appProcessAttempt = if (!apkPath.isNullOrBlank()) {
        val safeApk = apkPath.replace("'", "'\"'\"'")
        "if CLASSPATH='$safeApk' app_process /system/bin kr.stonecold.clonemanager.root.RenameUserMain $id '$safeName' 2>/dev/null; then exit 0; fi\n"
    } else ""
    return """${appProcessAttempt}xml=/data/system/users/$id.xml
[ -f "${'$'}xml" ] || { echo 'User XML not found'; exit 1; }
sed -i -E "s|<name>.*</name>|<name>$escapedXml</name>|" "${'$'}xml" && echo "REBOOT_REQUIRED"
"""
}

private fun validUserType(value: String): String {
    require(value == "android.os.usertype.profile.CLONE" || value == "android.os.usertype.profile.MANAGED") { "Invalid user type" }
    return value
}

private fun validWorkspace(path: File, cacheRoot: File): String {
    val root = cacheRoot.canonicalFile
    val directory = path.canonicalFile
    require(directory.parentFile == root && directory.name.matches(Regex("(?:rro|adguard|memory)-[0-9a-f]{32}"))) { "Invalid RRO directory" }
    require(!directory.path.contains("'")) { "Invalid cache path" }
    return directory.path
}

private fun lookupUserTypes(path: File, cacheRoot: File): String {
    val directory = validWorkspace(path, cacheRoot)
    return """set -eu
work=${'$'}(mktemp -d /data/local/tmp/clonemanager.XXXXXXXX)
trap 'rm -rf "${'$'}work"' EXIT
cp '$directory/aapt2' "${'$'}work/aapt2"
chmod 755 "${'$'}work/aapt2"
"${'$'}work/aapt2" dump resources /system/framework/framework-res.apk | grep ' xml/config_user_types${'$'}'
"""
}
