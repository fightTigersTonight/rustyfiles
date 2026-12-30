package com.rustyfiles.ferry.data

import android.content.Context
import android.net.Uri
import com.rustyfiles.ferry.ui.TransferDirection
import com.rustyfiles.ferry.ui.TransferState
import com.rustyfiles.ferry.ui.TransferUi
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

object TransferHistoryStore {
    private const val FILE_NAME = "transfer_history.json"
    private const val MAX_ITEMS = 50

    fun load(context: Context): List<TransferUi> {
        val file = File(context.applicationContext.filesDir, FILE_NAME)
        if (!file.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(file.readText(Charsets.UTF_8))
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val direction = runCatching {
                        TransferDirection.valueOf(obj.getString("direction"))
                    }.getOrNull() ?: continue
                    val state = runCatching {
                        TransferState.valueOf(obj.getString("state"))
                    }.getOrNull() ?: continue
                    add(
                        TransferUi(
                            id = obj.getLong("id"),
                            direction = direction,
                            peerName = obj.optString("peerName", ""),
                            title = obj.optString("title", ""),
                            doneBytes = obj.optLong("doneBytes", 0L),
                            totalBytes = obj.optLong("totalBytes", 0L),
                            state = state,
                            error = obj.optString("error").takeIf { it.isNotEmpty() },
                            openUri = obj.optString("openUri").takeIf { it.isNotEmpty() }?.let(Uri::parse),
                            openMime = obj.optString("openMime").takeIf { it.isNotEmpty() },
                            savedLocation = obj.optString("savedLocation").takeIf { it.isNotEmpty() },
                            exportedCount = obj.optInt("exportedCount", 0),
                            timestampMs = obj.optLong("timestampMs", 0L),
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun save(context: Context, items: List<TransferUi>) {
        val file = File(context.applicationContext.filesDir, FILE_NAME)
        runCatching {
            val finished = items
                .filter { it.state != TransferState.ACTIVE }
                .take(MAX_ITEMS)
            val arr = JSONArray()
            for (item in finished) {
                val obj = JSONObject().apply {
                    put("id", item.id)
                    put("direction", item.direction.name)
                    put("peerName", item.peerName)
                    put("title", item.title)
                    put("doneBytes", item.doneBytes)
                    put("totalBytes", item.totalBytes)
                    put("state", item.state.name)
                    put("error", item.error ?: "")
                    put("openUri", item.openUri?.toString() ?: "")
                    put("openMime", item.openMime ?: "")
                    put("savedLocation", item.savedLocation ?: "")
                    put("exportedCount", item.exportedCount)
                    put("timestampMs", item.timestampMs)
                }
                arr.put(obj)
            }
            val tmp = File(file.parentFile, "$FILE_NAME.tmp")
            tmp.writeText(arr.toString(), Charsets.UTF_8)
            tmp.renameTo(file)
        }
    }
}
