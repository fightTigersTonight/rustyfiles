package com.rustyfiles.ferry.core

import java.util.Locale

object FormatUtils {
    fun formatBytes(bytes: Long): String {
        if (bytes < 0L) return "0 B"
        if (bytes < 1024L) return "$bytes B"
        val units = arrayOf("KB", "MB", "GB", "TB")
        var value = bytes.toDouble()
        var unitIndex = -1
        while (value >= 1024.0 && unitIndex < units.lastIndex) {
            value /= 1024.0
            unitIndex++
        }
        return if (value >= 100.0) {
            String.format(Locale.US, "%.0f %s", value, units[unitIndex])
        } else {
            String.format(Locale.US, "%.1f %s", value, units[unitIndex])
        }
    }

    fun formatSpeed(bps: Long): String {
        return "${formatBytes(bps)}/s"
    }

    fun formatPairingCode(code: String): String {
        return if (code.length == 6) {
            "${code.substring(0, 3)} ${code.substring(3, 6)}"
        } else {
            code
        }
    }

    fun osDisplayName(os: String): String = when (os.lowercase(Locale.US)) {
        "windows" -> "Windows"
        "macos" -> "macOS"
        "linux" -> "Linux"
        "android" -> "Android"
        "ios" -> "iOS"
        else -> os.ifBlank { "未知设备" }
    }

    fun friendlyFailure(error: String?): String {
        val raw = error?.trim().orEmpty()
        if (raw.isEmpty()) return "传输失败"
        return when {
            raw.contains("only takes files from its trusted devices", ignoreCase = true) ->
                "对方仅接收已配对设备的文件，请先配对"
            raw.contains("declined", ignoreCase = true) ->
                "对方已拒绝接收"
            raw.contains("busy with other offers", ignoreCase = true) ->
                "对方正在处理其他接收请求，请稍后再试"
            raw.contains("busy with another speed test", ignoreCase = true) ->
                "对方正在测速中，请稍后再试"
            raw.contains("arrived damaged", ignoreCase = true) ->
                "文件校验失败，请重试"
            raw.contains("did not answer", ignoreCase = true) ->
                "连接超时，请确认对方在线且在同一 Wi-Fi"
            raw.contains("cancelled", ignoreCase = true) ->
                "已取消"
            else -> raw
        }
    }
}
