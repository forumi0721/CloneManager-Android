package kr.stonecold.clonemanager.profiles

import android.content.Context
import android.util.AtomicFile
import java.io.File
import org.json.JSONObject

/** No-backup storage: user IDs and serials belong only to this installation/device. */
class OwnedProfileStore(context: Context) : IdentityStore {
    private val file = AtomicFile(File(context.noBackupFilesDir, "managed_profiles.json"))
    private val lock = Any()

    private fun read(): JSONObject = if (file.baseFile.exists()) {
        JSONObject(file.openRead().bufferedReader(Charsets.UTF_8).use { it.readText() })
    } else JSONObject()

    override fun find(id: Int): ProfileIdentity? = synchronized(lock) {
        val item = read().optJSONObject(id.toString()) ?: return@synchronized null
        val serial = item.optLong("serial", -1)
        val parent = item.optInt("parent", -1)
        val type = item.optString("type")
        if (serial < 0 || parent < 0) null else ProfileIdentity(id, serial, parent, type)
    }

    override fun put(identity: ProfileIdentity) = synchronized(lock) {
        require(canManage(identity, identity))
        val data = read()
        data.put(identity.id.toString(), JSONObject().put("serial", identity.serial).put("parent", identity.parentId).put("type", identity.type))
        write(data)
    }

    override fun remove(id: Int) = synchronized(lock) {
        val data = read()
        data.remove(id.toString())
        write(data)
    }

    private fun write(data: JSONObject) {
        val stream = file.startWrite()
        try {
            stream.write(data.toString().toByteArray(Charsets.UTF_8))
            file.finishWrite(stream)
        } catch (e: Exception) {
            file.failWrite(stream)
            throw e
        }
    }
}
