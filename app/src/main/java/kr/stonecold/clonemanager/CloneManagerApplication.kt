package kr.stonecold.clonemanager

import android.app.Application
import kr.stonecold.clonemanager.badge.XposedStatus

class CloneManagerApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        XposedStatus.initialize()
    }
}
