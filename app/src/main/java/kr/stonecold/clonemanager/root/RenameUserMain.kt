package kr.stonecold.clonemanager.root

import android.annotation.SuppressLint

object RenameUserMain {
    @SuppressLint("PrivateApi")
    @JvmStatic
    fun main(args: Array<String>) {
        if (args.size < 2) kotlin.system.exitProcess(1)
        val userId = args[0].toIntOrNull() ?: kotlin.system.exitProcess(1)
        val name = args[1]
        runCatching {
            val serviceManager = Class.forName("android.os.ServiceManager")
            val binder = serviceManager.getMethod("getService", String::class.java).invoke(null, "user")
                ?: error("user service not found")
            val stub = Class.forName("android.os.IUserManager\$Stub")
            val manager = stub.getMethod("asInterface", Class.forName("android.os.IBinder")).invoke(null, binder)
                ?: error("IUserManager unavailable")
            manager.javaClass.getMethod("setUserName", Int::class.javaPrimitiveType, String::class.java)
                .invoke(manager, userId, name)
            println("IMMEDIATE")
        }.onFailure {
            kotlin.system.exitProcess(1)
        }
    }
}
