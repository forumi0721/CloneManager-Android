package kr.stonecold.clonemanager.profiles

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kr.stonecold.clonemanager.root.RootCommand
import kr.stonecold.clonemanager.root.SuRootRunner

class BootRestoreReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val store = BootRestoreStore(context)
        if (!store.isEnabled()) return
        val stoppedIds = store.stoppedIds()
        if (stoppedIds.isEmpty()) return

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                delay(3000)
                val root = SuRootRunner()
                val repository = ProfileRepository(root, OwnedProfileStore(appContext))
                for (id in stoppedIds) {
                    try {
                        repository.stop(id)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                    }
                }
                try {
                    val owner = repository.currentUser()
                    val home = repository.activeHome(owner)
                    if (home != null) {
                        root.run(RootCommand.RestartLauncher(owner, home))
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
