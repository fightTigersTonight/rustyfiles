package com.rustyfiles.ferry.core

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.util.Log
import com.rustyfiles.ferry.data.FerryPrefs
import com.rustyfiles.ferry.data.TransferHistoryStore
import com.rustyfiles.ferry.ui.FerryUiState
import com.rustyfiles.ferry.ui.OfferUi
import com.rustyfiles.ferry.ui.PairingUi
import com.rustyfiles.ferry.ui.PeerUi
import com.rustyfiles.ferry.ui.TransferDirection
import com.rustyfiles.ferry.ui.TransferState
import com.rustyfiles.ferry.ui.TransferUi
import com.rustyfiles.ferry.ui.TrustedDeviceUi
import com.rustyfiles.ferry.ui.VisibilityMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import uniffi.rf_android.Ferry
import uniffi.rf_android.FerryConfig
import uniffi.rf_android.FerryLink
import uniffi.rf_android.FerryListener
import uniffi.rf_android.FerryOffer
import uniffi.rf_android.FerryPeer
import uniffi.rf_android.FerryResult
import uniffi.rf_android.FerrySpeed
import uniffi.rf_android.FerryStatus
import uniffi.rf_android.FerryVisibility
import uniffi.rf_android.initAndroidLogging
import java.io.File
import java.util.concurrent.ConcurrentHashMap

object FerryRepository {
    private const val TAG = "FerryRepository"
    private const val EVERYONE_MINUTES = 10u

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow(FerryUiState())
    val state: StateFlow<FerryUiState> = _state.asStateFlow()

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var node: Ferry? = null

    @Volatile
    private var appInForeground: Boolean = true

    @Volatile
    private var pendingManualPairAddress: String? = null

    private var announceLoopJob: Job? = null

    private val stagedDirs = ConcurrentHashMap<Long, File>()
    private val rawPeers = ConcurrentHashMap<String, FerryPeer>()
    private val measuringPeers = ConcurrentHashMap.newKeySet<String>()
    private val speedSummaries = ConcurrentHashMap<String, String>()
    private val peerNames = ConcurrentHashMap<String, String>()

    private val listener = object : FerryListener {
        override fun peersChanged(peers: List<FerryPeer>) {
            rawPeers.clear()
            for (p in peers) {
                rawPeers[p.id] = p
                peerNames[p.id] = p.name
            }
            publishPeers()
            syncTrustedList()
        }

        override fun offer(offer: FerryOffer) {
            val ui = OfferUi(
                id = offer.id.toLong(),
                transferId = offer.transfer.toLong(),
                fromId = offer.fromId,
                fromName = offer.fromName,
                fromOs = offer.fromOs,
                trusted = offer.trusted,
                names = offer.names,
                fileCount = offer.fileCount.toLong(),
                totalBytes = offer.totalBytes.toLong(),
            )
            _state.update { it.copy(pendingOffer = ui) }
            val ctx = appContext
            if (ctx != null && !appInForeground) {
                val summary = "${offer.fileCount} 项 · ${FormatUtils.formatBytes(offer.totalBytes.toLong())}"
                NotificationHelper.notifyIncomingOffer(ctx, ui.id, ui.fromName, summary)
            }
        }

        override fun receiving(offer: FerryOffer) {
            val tid = offer.transfer.toLong()
            val title = offer.names.firstOrNull()?.let { first ->
                if (offer.names.size > 1) "$first 等 ${offer.fileCount} 项" else first
            } ?: "来自 ${offer.fromName}"
            upsertTransfer(
                TransferUi(
                    id = tid,
                    direction = TransferDirection.RECEIVE,
                    peerName = offer.fromName,
                    title = title,
                    doneBytes = 0L,
                    totalBytes = offer.totalBytes.toLong(),
                    state = TransferState.ACTIVE,
                )
            )
        }

        override fun progress(transfer: ULong, done: ULong, total: ULong) {
            val tid = transfer.toLong()
            val doneL = done.toLong()
            val totalL = total.toLong()
            _state.update { current ->
                current.copy(
                    transfers = current.transfers.map { t ->
                        if (t.id == tid) t.copy(doneBytes = doneL, totalBytes = totalL) else t
                    }
                )
            }
        }

        override fun finished(transfer: ULong, result: FerryResult) {
            val tid = transfer.toLong()
            FileBridge.cleanupStaged(stagedDirs.remove(tid))
            val ctx = appContext

            if (result.ok && result.paths.isNotEmpty() && ctx != null) {
                scope.launch {
                    val exported = FileBridge.exportReceivedPaths(ctx, result.paths)
                    val first = exported.firstOrNull()
                    val now = System.currentTimeMillis()
                    var snapshot: List<TransferUi> = emptyList()
                    _state.update { current ->
                        val found = current.transfers.any { it.id == tid }
                        val updated = if (found) {
                            current.transfers.map { t ->
                                if (t.id == tid) {
                                    t.copy(
                                        doneBytes = t.totalBytes.coerceAtLeast(t.doneBytes),
                                        state = TransferState.COMPLETED,
                                        openUri = first?.uri,
                                        openMime = first?.mimeType,
                                        exportedCount = exported.size,
                                        savedLocation = first?.locationLabel,
                                        timestampMs = now,
                                    )
                                } else t
                            }
                        } else {
                            val fallbackTitle = if (exported.size == 1) {
                                first?.name ?: "接收文件"
                            } else if (exported.isNotEmpty()) {
                                "${first?.name ?: "文件"} 等 ${exported.size} 项"
                            } else {
                                File(result.paths.first()).name
                            }
                            listOf(
                                TransferUi(
                                    id = tid,
                                    direction = TransferDirection.RECEIVE,
                                    peerName = "已配对电脑",
                                    title = fallbackTitle,
                                    doneBytes = 0L,
                                    totalBytes = 0L,
                                    state = TransferState.COMPLETED,
                                    openUri = first?.uri,
                                    openMime = first?.mimeType,
                                    exportedCount = exported.size,
                                    savedLocation = first?.locationLabel,
                                    timestampMs = now,
                                )
                            ) + current.transfers
                        }
                        snapshot = updated
                        current.copy(transfers = updated)
                    }
                    TransferHistoryStore.save(ctx, snapshot)
                    val title = if (exported.size == 1) {
                        "已接收：${first?.name ?: "文件"}"
                    } else {
                        "已接收 ${exported.size} 个文件"
                    }
                    val subtitle = first?.locationLabel?.let { "已保存到 $it" } ?: "已接收完成"
                    NotificationHelper.notifyReceivedComplete(
                        context = ctx,
                        transferId = tid,
                        title = title,
                        subtitle = subtitle,
                        openUri = first?.uri,
                        mimeType = first?.mimeType,
                    )
                }
            } else {
                val finalState = when {
                    result.ok -> TransferState.COMPLETED
                    result.cancelled -> TransferState.CANCELLED
                    else -> TransferState.FAILED
                }
                val errorText = if (finalState == TransferState.FAILED) FormatUtils.friendlyFailure(result.error) else null
                val now = System.currentTimeMillis()
                var snapshot: List<TransferUi> = emptyList()
                _state.update { current ->
                    val updated = current.transfers.map { t ->
                        if (t.id == tid) {
                            t.copy(
                                doneBytes = if (result.ok) t.totalBytes.coerceAtLeast(t.doneBytes) else t.doneBytes,
                                state = finalState,
                                error = errorText,
                                timestampMs = now,
                            )
                        } else t
                    }
                    snapshot = updated
                    current.copy(
                        transfers = updated,
                        snackbarMessage = errorText,
                    )
                }
                if (ctx != null) {
                    scope.launch { TransferHistoryStore.save(ctx, snapshot) }
                }
            }
        }

        override fun pairingCode(peer: String, code: String) {
            val peerName = rawPeers[peer]?.name ?: peerNames[peer] ?: peer.take(8)
            _state.update { it.copy(pendingPairing = PairingUi(peerId = peer, peerName = peerName, code = code)) }
            val ctx = appContext
            if (ctx != null && !appInForeground) {
                NotificationHelper.notifyPairingCode(ctx, peerName, code)
            }
        }

        override fun paired(peer: String, ok: Boolean) {
            appContext?.let { ctx ->
                NotificationHelper.cancelPairingNotification(ctx)
                val manualAddr = pendingManualPairAddress
                pendingManualPairAddress = null
                if (ok && !manualAddr.isNullOrBlank()) {
                    FerryPrefs(ctx).setPeerAddress(peer, manualAddr)
                }
            }
            _state.update { current ->
                current.copy(
                    pendingPairing = null,
                    snackbarMessage = if (ok) "配对成功" else "配对未完成",
                )
            }
            syncTrustedList()
            publishPeers()
            if (ok) {
                announceToSavedPeers()
            }
        }

        override fun visibilityChanged(visibility: FerryVisibility) {
            _state.update { it.copy(visibility = visibility.toUi()) }
        }

        override fun status(status: FerryStatus) {
            val err = when (status) {
                is FerryStatus.Ready -> null
                is FerryStatus.DiscoveryUnavailable -> "局域网发现不可用：${status.reason}（仍可使用地址直连）"
            }
            _state.update { it.copy(statusError = err) }
        }

        override fun speedMeasured(peer: String, result: FerrySpeed) {
            measuringPeers.remove(peer)
            speedSummaries[peer] = if (result.ok) {
                "↑ ${FormatUtils.formatSpeed(result.upBps.toLong())} · ↓ ${FormatUtils.formatSpeed(result.downBps.toLong())} · ${result.rttMs} ms"
            } else {
                "测速失败"
            }
            publishPeers()
        }
    }

    fun setAppForeground(foreground: Boolean) {
        appInForeground = foreground
        if (foreground) {
            announceToSavedPeers()
        }
    }

    fun loadPrefs(context: Context) {
        val prefs = FerryPrefs(context)
        val history = if (_state.value.transfers.isEmpty()) TransferHistoryStore.load(context) else _state.value.transfers
        _state.update {
            it.copy(
                deviceName = prefs.deviceName,
                autoAcceptTrusted = prefs.autoAcceptTrusted,
                lastManualAddress = prefs.lastManualAddress,
                transfers = history,
            )
        }
    }

    fun start(context: Context) {
        appContext = context.applicationContext
        val prefs = FerryPrefs(context)
        if (node != null) {
            syncMeta()
            return
        }
        runCatching { initAndroidLogging() }
        val stateDir = File(context.filesDir, "ferry").apply { mkdirs() }
        val inboxDir = File(context.filesDir, "inbox").apply { mkdirs() }

        val config = FerryConfig(
            name = prefs.deviceName,
            os = "android",
            stateDir = stateDir.absolutePath,
            inbox = inboxDir.absolutePath,
            autoAcceptTrusted = prefs.autoAcceptTrusted,
            port = 0u,
            discovery = true,
            everyoneMinutes = EVERYONE_MINUTES,
            localOnly = false,
        )

        try {
            val started = Ferry.start(config, listener)
            node = started
            _state.update {
                it.copy(
                    running = true,
                    deviceName = prefs.deviceName,
                    autoAcceptTrusted = prefs.autoAcceptTrusted,
                    visibility = started.visibility().toUi(),
                    localAddress = resolveLocalAddress(context, started),
                    lastManualAddress = prefs.lastManualAddress,
                    statusError = null,
                )
            }
            syncTrustedList()
            publishPeers()
            startAnnounceLoop()
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to start Ferry", t)
            _state.update {
                it.copy(
                    running = false,
                    statusError = "启动 Ferry 失败：${t.message ?: t.javaClass.simpleName}",
                )
            }
        }
    }

    fun restart(context: Context) {
        stop()
        start(context)
    }

    fun stop() {
        announceLoopJob?.cancel()
        announceLoopJob = null
        val existing = node
        node = null
        rawPeers.clear()
        measuringPeers.clear()
        _state.update {
            it.copy(
                running = false,
                peers = emptyList(),
                localAddress = null,
                pendingOffer = null,
                pendingPairing = null,
            )
        }
        if (existing != null) {
            scope.launch {
                runCatching { existing.stop() }
            }
        }
    }

    fun refresh() {
        val n = node ?: return
        val ctx = appContext
        scope.launch {
            n.refresh()
            val addr = if (ctx != null) resolveLocalAddress(ctx, n) else n.localAddress()
            _state.update { it.copy(localAddress = addr) }
            announceToSavedPeers()
        }
    }

    /**
     * Checks in with every paired computer that has a saved LAN address so cross-subnet PCs
     * immediately list this phone in their right-click "Send with Ferry" menu without mDNS.
     */
    private fun announceToSavedPeers() {
        val n = node ?: return
        val ctx = appContext ?: return
        scope.launch {
            val prefs = FerryPrefs(ctx)
            val trusted = runCatching { n.trusted() }.getOrDefault(emptyList())
            for (d in trusted) {
                val addr = prefs.getPeerAddress(d.id)?.takeIf { it.isNotBlank() } ?: continue
                runCatching { n.announceToAddress(addr) }
            }
        }
    }

    private fun startAnnounceLoop() {
        announceLoopJob?.cancel()
        announceLoopJob = scope.launch {
            while (node != null) {
                announceToSavedPeers()
                delay(30_000L)
            }
        }
    }

    fun setLink(kind: FerryLink, mbps: Int) {
        node?.setLink(kind, mbps.coerceAtLeast(0).toUInt())
    }

    fun toggleVisibility() {
        val n = node ?: return
        val next = if (_state.value.visibility == VisibilityMode.EVERYONE) {
            FerryVisibility.TRUSTED
        } else {
            FerryVisibility.EVERYONE
        }
        n.setVisibility(next)
        _state.update {
            it.copy(
                visibility = next.toUi(),
                snackbarMessage = if (next == FerryVisibility.EVERYONE) {
                    "已对所有人可见（10 分钟后自动恢复）"
                } else {
                    "已切换为仅对已配对电脑可见"
                },
            )
        }
    }

    fun pair(peerId: String) {
        val n = node ?: return
        scope.launch {
            try {
                n.pair(peerId)
            } catch (t: Throwable) {
                showMessage("发起配对失败：${t.message}")
            }
        }
    }

    fun pairWithAddress(context: Context, address: String) {
        val n = node ?: run {
            showMessage("服务未启动")
            return
        }
        val clean = address.trim()
        FerryPrefs(context).lastManualAddress = clean
        pendingManualPairAddress = clean
        _state.update { it.copy(lastManualAddress = clean) }
        scope.launch {
            try {
                n.pairWithAddress(clean, "")
                showMessage("正在连接 $clean …")
            } catch (t: Throwable) {
                pendingManualPairAddress = null
                showMessage("地址无效或连接失败：${t.message}")
            }
        }
    }

    fun confirmPairing(ok: Boolean) {
        val pending = _state.value.pendingPairing ?: return
        node?.confirmPairing(pending.peerId, ok)
        appContext?.let { NotificationHelper.cancelPairingNotification(it) }
        _state.update { it.copy(pendingPairing = null) }
    }

    fun decideOffer(offerId: Long, accept: Boolean) {
        val n = node ?: return
        val ctx = appContext
        val offer = _state.value.pendingOffer?.takeIf { it.id == offerId }
        if (accept && ctx != null) {
            val inbox = File(ctx.filesDir, "inbox").apply { mkdirs() }
            if (offer != null) {
                val title = offer.names.firstOrNull()?.let { first ->
                    if (offer.names.size > 1) "$first 等 ${offer.fileCount} 项" else first
                } ?: "来自 ${offer.fromName}"
                upsertTransfer(
                    TransferUi(
                        id = offer.transferId,
                        direction = TransferDirection.RECEIVE,
                        peerName = offer.fromName,
                        title = title,
                        doneBytes = 0L,
                        totalBytes = offer.totalBytes,
                        state = TransferState.ACTIVE,
                    )
                )
            }
            n.accept(offerId.toULong(), inbox.absolutePath)
        } else {
            n.reject(offerId.toULong())
        }
        ctx?.let { NotificationHelper.cancelOfferNotification(it, offerId) }
        _state.update { it.copy(pendingOffer = if (it.pendingOffer?.id == offerId) null else it.pendingOffer) }
    }

    fun sendUrisToPeer(context: Context, peer: PeerUi, uris: List<Uri>) {
        if (uris.isEmpty()) return
        val n = node ?: run {
            showMessage("服务未启动")
            return
        }
        val directAddr = peer.directAddress?.takeIf { it.isNotBlank() }
        if (!peer.viaMdns && directAddr == null) {
            showMessage("请先设置该电脑的局域网地址")
            return
        }
        scope.launch {
            val staged = try {
                FileBridge.stageOutgoingUris(context, uris)
            } catch (t: Throwable) {
                showMessage("读取所选文件失败：${t.message}")
                return@launch
            }
            if (staged.paths.isEmpty()) {
                FileBridge.cleanupStaged(staged.batchDir)
                showMessage("未能读取任何有效文件")
                return@launch
            }
            try {
                val tid = if (peer.viaMdns) {
                    n.send(peer.id, staged.paths).toLong()
                } else {
                    n.sendToAddress(directAddr!!, staged.paths).toLong()
                }
                stagedDirs[tid] = staged.batchDir
                val title = if (staged.displayNames.size == 1) {
                    staged.displayNames.first()
                } else {
                    "${staged.displayNames.first()} 等 ${staged.displayNames.size} 项"
                }
                upsertTransfer(
                    TransferUi(
                        id = tid,
                        direction = TransferDirection.SEND,
                        peerName = peer.name,
                        title = title,
                        doneBytes = 0L,
                        totalBytes = staged.totalBytes,
                        state = TransferState.ACTIVE,
                    )
                )
            } catch (t: Throwable) {
                FileBridge.cleanupStaged(staged.batchDir)
                showMessage("发送失败：${t.message}")
            }
        }
    }

    fun sendUrisToAddress(context: Context, address: String, uris: List<Uri>) {
        if (uris.isEmpty()) return
        val n = node ?: run {
            showMessage("服务未启动")
            return
        }
        val clean = address.trim()
        FerryPrefs(context).lastManualAddress = clean
        _state.update { it.copy(lastManualAddress = clean) }
        scope.launch {
            val staged = try {
                FileBridge.stageOutgoingUris(context, uris)
            } catch (t: Throwable) {
                showMessage("读取所选文件失败：${t.message}")
                return@launch
            }
            if (staged.paths.isEmpty()) {
                FileBridge.cleanupStaged(staged.batchDir)
                showMessage("未能读取任何有效文件")
                return@launch
            }
            try {
                val tid = n.sendToAddress(clean, staged.paths).toLong()
                stagedDirs[tid] = staged.batchDir
                val title = if (staged.displayNames.size == 1) {
                    staged.displayNames.first()
                } else {
                    "${staged.displayNames.first()} 等 ${staged.displayNames.size} 项"
                }
                upsertTransfer(
                    TransferUi(
                        id = tid,
                        direction = TransferDirection.SEND,
                        peerName = clean,
                        title = title,
                        doneBytes = 0L,
                        totalBytes = staged.totalBytes,
                        state = TransferState.ACTIVE,
                    )
                )
            } catch (t: Throwable) {
                FileBridge.cleanupStaged(staged.batchDir)
                showMessage("发送失败：${t.message}")
            }
        }
    }

    fun measureSpeed(peer: PeerUi) {
        val n = node ?: return
        val directAddr = peer.directAddress?.takeIf { it.isNotBlank() }
        if (!peer.viaMdns && directAddr == null) {
            showMessage("请先设置该电脑的局域网地址")
            return
        }
        if (!measuringPeers.add(peer.id)) return
        speedSummaries.remove(peer.id)
        publishPeers()
        scope.launch {
            try {
                if (peer.viaMdns) {
                    n.measureSpeed(peer.id)
                } else {
                    n.measureSpeedAddress(directAddr!!, peer.id)
                }
            } catch (t: Throwable) {
                measuringPeers.remove(peer.id)
                speedSummaries[peer.id] = "测速失败"
                publishPeers()
            }
        }
    }

    fun updatePeerMeta(context: Context, peerId: String, alias: String, address: String) {
        val prefs = FerryPrefs(context)
        prefs.setPeerAlias(peerId, alias)
        prefs.setPeerAddress(peerId, address)
        if (address.isNotBlank()) {
            prefs.lastManualAddress = address
            _state.update { it.copy(lastManualAddress = address.trim()) }
        }
        syncTrustedList()
        publishPeers()
        announceToSavedPeers()
        showMessage("已保存")
    }

    fun forgetTrusted(peerId: String) {
        val n = node ?: return
        scope.launch {
            runCatching { n.forget(peerId) }
                .onSuccess {
                    appContext?.let { FerryPrefs(it).removePeerMeta(peerId) }
                    syncTrustedList()
                    publishPeers()
                    showMessage("已取消配对")
                }
                .onFailure { showMessage("移除失败：${it.message}") }
        }
    }

    fun cancelTransfer(transferId: Long) {
        node?.cancel(transferId.toULong())
    }

    fun clearFinishedTransfers() {
        _state.update { current ->
            current.copy(transfers = current.transfers.filter { it.state == TransferState.ACTIVE })
        }
        appContext?.let { ctx ->
            scope.launch { TransferHistoryStore.save(ctx, emptyList()) }
        }
    }

    fun setPendingShareUris(uris: List<Uri>) {
        _state.update { it.copy(pendingShareUris = uris) }
    }

    fun clearPendingShareUris() {
        _state.update { it.copy(pendingShareUris = emptyList()) }
    }

    fun showMessage(message: String) {
        _state.update { it.copy(snackbarMessage = message) }
    }

    fun clearMessage() {
        _state.update { it.copy(snackbarMessage = null) }
    }

    fun openTransferFile(context: Context, transfer: TransferUi) {
        val uri = transfer.openUri ?: return
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, transfer.openMime ?: "*/*")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
            .onFailure { showMessage("未找到可打开此文件的应用") }
    }

    private fun upsertTransfer(item: TransferUi) {
        _state.update { current ->
            val rest = current.transfers.filterNot { it.id == item.id }
            current.copy(transfers = listOf(item) + rest)
        }
    }

    private fun syncMeta() {
        val n = node ?: return
        val ctx = appContext
        _state.update {
            it.copy(
                running = true,
                visibility = n.visibility().toUi(),
                localAddress = if (ctx != null) resolveLocalAddress(ctx, n) else n.localAddress(),
            )
        }
        syncTrustedList()
        publishPeers()
    }

    /**
     * Resolves the phone's real Wi-Fi/Ethernet LAN IPv4 so VPN/TUN interfaces (e.g. Clash `tun0`
     * `172.19.0.1`) do not shadow the address other devices on the LAN need to reach.
     */
    private fun resolveLocalAddress(context: Context, ferry: Ferry): String? {
        val port = ferry.port().toInt()
        if (port <= 0) return null
        val ip = findLanIpv4(context)
        return if (ip != null) "$ip:$port" else ferry.localAddress()
    }

    private fun findLanIpv4(context: Context): String? {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        if (cm != null) {
            val active = cm.activeNetwork
            val activeCaps = active?.let { cm.getNetworkCapabilities(it) }
            if (active != null && activeCaps != null &&
                !activeCaps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) &&
                (activeCaps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                    activeCaps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))
            ) {
                cm.getLinkProperties(active)?.linkAddresses
                    ?.mapNotNull { it.address as? java.net.Inet4Address }
                    ?.firstOrNull { !it.isLoopbackAddress && !it.isLinkLocalAddress }
                    ?.hostAddress
                    ?.let { return it }
            }
            @Suppress("DEPRECATION")
            for (net in cm.allNetworks) {
                val caps = cm.getNetworkCapabilities(net) ?: continue
                if (caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) continue
                if (!caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) &&
                    !caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
                ) continue
                cm.getLinkProperties(net)?.linkAddresses
                    ?.mapNotNull { it.address as? java.net.Inet4Address }
                    ?.firstOrNull { !it.isLoopbackAddress && !it.isLinkLocalAddress }
                    ?.hostAddress
                    ?.let { return it }
            }
        }
        return runCatching {
            java.net.NetworkInterface.getNetworkInterfaces()?.toList()
                .orEmpty()
                .filter { it.isUp && !it.isLoopback && !it.isPointToPoint && !it.name.startsWith("tun") && !it.name.startsWith("ppp") }
                .sortedByDescending { it.name.startsWith("wlan") || it.name.startsWith("eth") }
                .flatMap { it.inetAddresses.toList() }
                .filterIsInstance<java.net.Inet4Address>()
                .firstOrNull { !it.isLoopbackAddress && !it.isLinkLocalAddress && it.isSiteLocalAddress }
                ?.hostAddress
        }.getOrNull()
    }

    private fun syncTrustedList() {
        val prefs = appContext?.let { FerryPrefs(it) }
        val rawTrusted = node?.trusted().orEmpty()
        // Migrate an already-paired single device created before per-peer addresses were saved.
        if (prefs != null && rawTrusted.size == 1) {
            val only = rawTrusted.first()
            if (prefs.getPeerAddress(only.id) == null && prefs.lastManualAddress.isNotBlank()) {
                prefs.setPeerAddress(only.id, prefs.lastManualAddress)
            }
        }
        val list = rawTrusted.map { d ->
            val alias = prefs?.getPeerAlias(d.id)
            val fallbackName = if (d.name.isBlank() || d.name == d.id) "电脑 · ${d.id.take(4)}" else d.name
            TrustedDeviceUi(id = d.id, name = alias ?: fallbackName)
        }
        _state.update { it.copy(trusted = list) }
    }

    private fun publishPeers() {
        val prefs = appContext?.let { FerryPrefs(it) }
        val mdnsPeers = rawPeers.values.map { p ->
            PeerUi(
                id = p.id,
                name = prefs?.getPeerAlias(p.id) ?: p.name,
                os = p.os,
                trusted = p.trusted,
                estimateBps = p.estimateBps.toLong(),
                rttMs = p.rttMs.toInt(),
                measuring = measuringPeers.contains(p.id),
                speedSummary = speedSummaries[p.id],
                directAddress = prefs?.getPeerAddress(p.id),
                viaMdns = true,
            )
        }
        val seenIds = mdnsPeers.mapTo(mutableSetOf()) { it.id }
        val rawTrusted = node?.trusted().orEmpty()
        val offlineTrusted = rawTrusted
            .filterNot { seenIds.contains(it.id) }
            .map { d ->
                val alias = prefs?.getPeerAlias(d.id)
                val fallbackName = if (d.name.isBlank() || d.name == d.id) "电脑 · ${d.id.take(4)}" else d.name
                PeerUi(
                    id = d.id,
                    name = alias ?: fallbackName,
                    os = "",
                    trusted = true,
                    estimateBps = d.estimateBps.toLong(),
                    rttMs = 0,
                    measuring = measuringPeers.contains(d.id),
                    speedSummary = speedSummaries[d.id],
                    directAddress = prefs?.getPeerAddress(d.id),
                    viaMdns = false,
                )
            }
        val merged = (mdnsPeers + offlineTrusted)
            .sortedWith(compareByDescending<PeerUi> { it.trusted }.thenByDescending { it.viaMdns }.thenBy { it.name.lowercase() })
        _state.update { it.copy(peers = merged) }
    }

    private fun FerryVisibility.toUi(): VisibilityMode = when (this) {
        FerryVisibility.OFF -> VisibilityMode.OFF
        FerryVisibility.TRUSTED -> VisibilityMode.TRUSTED
        FerryVisibility.EVERYONE -> VisibilityMode.EVERYONE
    }
}
