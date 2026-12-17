package kr.stonecold.clonemanager.overlay

import android.content.Context
import android.os.Build
import java.io.File
import java.security.MessageDigest
import java.util.UUID
import kr.stonecold.clonemanager.root.RootCommand
import kr.stonecold.clonemanager.root.RootRunner
import kr.stonecold.clonemanager.root.SuRootRunner

const val OVERLAY_PACKAGE = "kr.stonecold.clonemanager.overlay"
private val AAPT_SHA256_BY_ABI = mapOf(
    "arm64-v8a" to "f65d35d16c3ba766f9ea29edb15c2cf1696801b891c74ad2ec7190cfcd563e49",
    "x86_64" to "5961a3ca59b794e4566e30d2718a8a2ac42a44531aea1af32ca1767d8f5b6c64",
)

data class Limits(val totalUsers: Int, val runningUsers: Int, val cloneProfiles: Int) {
    init {
        require(totalUsers in 2..100 && runningUsers in 1..totalUsers && cloneProfiles in 1 until totalUsers) { "사용자 제한이 올바르지 않습니다." }
    }
}

class RroBuilder(private val context: Context, private val root: RootRunner = SuRootRunner()) {
    suspend fun build(limits: Limits): File {
        val abi = Build.SUPPORTED_ABIS.firstOrNull { it in AAPT_SHA256_BY_ABI }
            ?: error("이 기기의 CPU는 아직 지원하지 않습니다.")
        val expectedSha256 = AAPT_SHA256_BY_ABI.getValue(abi)
        val dir = File(context.cacheDir, "rro-${UUID.randomUUID().toString().replace("-", "")}")
        check(dir.mkdirs()) { "작업 디렉터리를 만들 수 없습니다." }
        val xml = File(dir, "res/xml").apply { check(mkdirs()) }
        val values = File(dir, "res/values").apply { check(mkdirs()) }
        try {
            val aapt = File(dir, "aapt2")
            context.assets.open("toolchain/$abi/aapt2").use { input -> aapt.outputStream().use(input::copyTo) }
            check(aapt.inputStream().use { stream -> MessageDigest.getInstance("SHA-256").digest(stream.readBytes()).joinToString("") { "%02x".format(it) } } == expectedSha256) { "리소스 도구 무결성 검사에 실패했습니다." }
            val lookup = root.run(RootCommand.LookupUserTypes(dir, context.cacheDir))
            check(lookup.exitCode == 0 && !lookup.timedOut) { "사용자 유형 리소스를 확인할 수 없습니다." }
            val resourceId = parseUserTypesResourceId(lookup.output) ?: error("사용자 유형 리소스 ID를 확인할 수 없습니다.")
            val source = UserTypesReader.readSystemXml(resourceId)
            val patched = UserTypesXml.setCloneLimit(source, limits.cloneProfiles)
            File(xml, "config_user_types.xml").writeText(patched)
            File(values, "config.xml").writeText("""<resources><integer name="config_multiuserMaximumUsers">${limits.totalUsers}</integer><integer name="config_multiuserMaxRunningUsers">${limits.runningUsers}</integer></resources>""")
            File(dir, "AndroidManifest.xml").writeText("""<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="$OVERLAY_PACKAGE"><uses-sdk android:minSdkVersion="30"/><application android:hasCode="false" android:label="CloneManager 사용자 제한"/><overlay android:targetPackage="android" android:isStatic="true" android:priority="999"/></manifest>""")
            val result = root.run(RootCommand.CompileOverlay(dir, context.cacheDir))
            check(result.exitCode == 0 && !result.timedOut) { "RRO 생성 실패: ${result.error.ifBlank { result.output }}" }
            val unsigned = File(dir, "unsigned.apk")
            check(unsigned.isFile && unsigned.length() > 0) { "RRO 파일이 생성되지 않았습니다: ${result.output} ${result.error}" }
            val output = File(dir, "overlay.apk")
            RroSigner.sign(unsigned, output)
            val inspection = root.run(RootCommand.InspectOverlay(dir, context.cacheDir))
            check(inspection.exitCode == 0 && !inspection.timedOut && inspectOverlay(inspection.output, limits, source.contains("<change-user-type"))) {
                "RRO 내용 검증에 실패했습니다: ${inspection.error.ifBlank { inspection.output }}"
            }
            return output
        } catch (e: Exception) {
            dir.deleteRecursively()
            throw e
        }
    }
}
