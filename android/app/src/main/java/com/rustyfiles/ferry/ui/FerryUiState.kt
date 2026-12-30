package com.rustyfiles.ferry.ui

import android.net.Uri

enum class VisibilityMode {
    OFF,
    TRUSTED,
    EVERYONE,
}

enum class TransferDirection {
    SEND,
    RECEIVE,
}

enum class TransferState {
    ACTIVE,
    COMPLETED,
    FAILED,
    CANCELLED,
}

data class PeerUi(
    val id: String,
    val name: String,
    val os: String,
    val trusted: Boolean,
    val estimateBps: Long,
    val rttMs: Int,
    val measuring: Boolean = false,
    val speedSummary: String? = null,
    val directAddress: String? = null,
    val viaMdns: Boolean = true,
)

data class TrustedDeviceUi(
    val id: String,
    val name: String,
)

data class TransferUi(
    val id: Long,
    val direction: TransferDirection,
    val peerName: String,
    val title: String,
    val doneBytes: Long,
    val totalBytes: Long,
    val state: TransferState,
    val error: String? = null,
    val openUri: Uri? = null,
    val openMime: String? = null,
    val exportedCount: Int = 0,
    val savedLocation: String? = null,
    val timestampMs: Long = System.currentTimeMillis(),
) {
    val progress: Float
        get() = when {
            state == TransferState.COMPLETED -> 1f
            totalBytes <= 0L -> 0f
            else -> (doneBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
        }
}

data class OfferUi(
    val id: Long,
    val transferId: Long,
    val fromId: String,
    val fromName: String,
    val fromOs: String,
    val trusted: Boolean,
    val names: List<String>,
    val fileCount: Long,
    val totalBytes: Long,
)

data class PairingUi(
    val peerId: String,
    val peerName: String,
    val code: String,
)

data class FerryUiState(
    val running: Boolean = false,
    val deviceName: String = "Android",
    val autoAcceptTrusted: Boolean = true,
    val visibility: VisibilityMode = VisibilityMode.TRUSTED,
    val localAddress: String? = null,
    val lastManualAddress: String = "",
    val statusError: String? = null,
    val peers: List<PeerUi> = emptyList(),
    val trusted: List<TrustedDeviceUi> = emptyList(),
    val transfers: List<TransferUi> = emptyList(),
    val pendingOffer: OfferUi? = null,
    val pendingPairing: PairingUi? = null,
    val pendingShareUris: List<Uri> = emptyList(),
    val snackbarMessage: String? = null,
)
