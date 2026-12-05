package kr.stonecold.clonemanager.badge

import android.util.Log
import io.github.libxposed.service.XposedService
import io.github.libxposed.service.XposedServiceHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

object XposedStatus {
    private val mutableScope = MutableStateFlow<Set<String>?>(null)
    val scope = mutableScope.asStateFlow()
    @Volatile private var service: XposedService? = null
    fun refresh() {
        mutableScope.value = try { service?.scope?.toSet() } catch (e: Exception) {
            Log.w("CloneManager", "Xposed 범위를 읽지 못했습니다", e)
            null
        }
    }
    fun initialize() {
        XposedServiceHelper.registerListener(object : XposedServiceHelper.OnServiceListener {
            override fun onServiceBind(service: XposedService) {
                this@XposedStatus.service = service
                refresh()
            }
            override fun onServiceDied(service: XposedService) { this@XposedStatus.service = null; mutableScope.value = null }
        })
    }
}
