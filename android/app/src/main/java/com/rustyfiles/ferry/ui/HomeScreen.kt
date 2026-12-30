package com.rustyfiles.ferry.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.LaptopMac
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.WifiFind
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rustyfiles.ferry.core.FormatUtils
import com.rustyfiles.ferry.ui.theme.FerryUi

@Composable
fun HomeScreen(
    state: FerryUiState,
    onRefresh: () -> Unit,
    onToggleVisibility: () -> Unit,
    onCopyAddress: (String) -> Unit,
    onOpenManualConnect: () -> Unit,
    onOpenSettings: () -> Unit,
    onStartService: () -> Unit,
    onSendPhotos: (PeerUi) -> Unit,
    onSendFiles: (PeerUi) -> Unit,
    onPair: (PeerUi) -> Unit,
    onMeasureSpeed: (PeerUi) -> Unit,
    onEditPeer: (PeerUi) -> Unit,
    onCancelTransfer: (Long) -> Unit,
    onOpenTransfer: (TransferUi) -> Unit,
    onClearFinishedTransfers: () -> Unit,
) {
    val c = FerryUi.colors
    val pairedPeers = state.peers.filter { it.trusted }
    val discoveredPeers = state.peers.filter { !it.trusted }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        TopBar(
            deviceName = state.deviceName,
            running = state.running,
            onRefresh = onRefresh,
            onOpenManualConnect = onOpenManualConnect,
            onOpenSettings = onOpenSettings,
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "status_strip") {
                StatusStrip(
                    running = state.running,
                    visibility = state.visibility,
                    localAddress = state.localAddress,
                    onToggleVisibility = onToggleVisibility,
                    onCopyAddress = onCopyAddress,
                    onStartService = onStartService,
                )
            }

            if (state.statusError != null) {
                item(key = "status_error") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = c.dangerSoft,
                        border = BorderStroke(1.dp, c.danger.copy(alpha = 0.22f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ErrorOutline,
                                contentDescription = null,
                                tint = c.danger,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = state.statusError,
                                style = MaterialTheme.typography.bodySmall,
                                color = c.danger,
                            )
                        }
                    }
                }
            }

            if (state.transfers.isNotEmpty()) {
                item(key = "transfers_header") {
                    val hasFinished = state.transfers.any { it.state != TransferState.ACTIVE }
                    SectionHeader(
                        title = "传输",
                        actionLabel = if (hasFinished) "清除" else null,
                        onAction = onClearFinishedTransfers,
                    )
                }
                items(state.transfers, key = { "transfer-${it.id}" }) { transfer ->
                    TransferCard(
                        transfer = transfer,
                        onCancel = { onCancelTransfer(transfer.id) },
                        onOpen = { onOpenTransfer(transfer) },
                    )
                }
            }

            if (pairedPeers.isNotEmpty()) {
                item(key = "paired_header") {
                    SectionHeader(title = "已配对电脑")
                }
                items(pairedPeers, key = { "paired-${it.id}" }) { peer ->
                    PairedPeerCard(
                        peer = peer,
                        onSendPhotos = { onSendPhotos(peer) },
                        onSendFiles = { onSendFiles(peer) },
                        onMeasureSpeed = { onMeasureSpeed(peer) },
                        onEdit = { onEditPeer(peer) },
                    )
                }
            }

            if (discoveredPeers.isNotEmpty()) {
                item(key = "nearby_header") {
                    SectionHeader(title = "附近设备")
                }
                items(discoveredPeers, key = { "nearby-${it.id}" }) { peer ->
                    NearbyPeerCard(
                        peer = peer,
                        onPair = { onPair(peer) },
                        onSendFiles = { onSendFiles(peer) },
                    )
                }
            }

            if (state.peers.isEmpty()) {
                item(key = "empty") {
                    EmptyDevicesCard(
                        running = state.running,
                        onRefresh = onRefresh,
                        onOpenManualConnect = onOpenManualConnect,
                        onStartService = onStartService,
                    )
                }
            }
        }
    }
}

@Composable
private fun TopBar(
    deviceName: String,
    running: Boolean,
    onRefresh: () -> Unit,
    onOpenManualConnect: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val c = FerryUi.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 16.dp, top = 14.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Ferry",
                    style = MaterialTheme.typography.headlineSmall,
                    color = c.textPrimary,
                )
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (running) c.success else c.textTertiary),
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = if (running) deviceName else "服务已暂停",
                style = MaterialTheme.typography.bodySmall,
                color = c.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CircleIconButton(icon = Icons.Outlined.Refresh, contentDescription = "刷新", onClick = onRefresh)
            CircleIconButton(icon = Icons.Outlined.Add, contentDescription = "手动连接", onClick = onOpenManualConnect)
            CircleIconButton(icon = Icons.Outlined.Settings, contentDescription = "设置", onClick = onOpenSettings)
        }
    }
}

@Composable
private fun CircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    val c = FerryUi.colors
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = c.surface,
        border = BorderStroke(1.dp, c.border),
        modifier = Modifier.size(38.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = c.textPrimary,
                modifier = Modifier.size(19.dp),
            )
        }
    }
}

@Composable
private fun StatusStrip(
    running: Boolean,
    visibility: VisibilityMode,
    localAddress: String?,
    onToggleVisibility: () -> Unit,
    onCopyAddress: (String) -> Unit,
    onStartService: () -> Unit,
) {
    val c = FerryUi.colors
    if (!running) {
        Surface(
            onClick = onStartService,
            shape = RoundedCornerShape(18.dp),
            color = c.accentSoft,
            border = BorderStroke(1.dp, c.accent.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "接收服务未启动",
                        style = MaterialTheme.typography.titleMedium,
                        color = c.accent,
                    )
                    Text(
                        text = "点击启动，保持前后台可随时互传",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary,
                    )
                }
                Text(
                    text = "启动",
                    style = MaterialTheme.typography.labelLarge,
                    color = c.accent,
                )
            }
        }
        return
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val isEveryone = visibility == VisibilityMode.EVERYONE
        Surface(
            onClick = onToggleVisibility,
            shape = RoundedCornerShape(999.dp),
            color = if (isEveryone) c.accentSoft else c.surface,
            border = BorderStroke(1.dp, if (isEveryone) c.accent.copy(alpha = 0.35f) else c.border),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Visibility,
                    contentDescription = null,
                    tint = if (isEveryone) c.accent else c.textSecondary,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = when (visibility) {
                        VisibilityMode.EVERYONE -> "所有人可见"
                        VisibilityMode.TRUSTED -> "仅已配对"
                        VisibilityMode.OFF -> "已隐藏"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isEveryone) c.accent else c.textPrimary,
                )
            }
        }

        if (!localAddress.isNullOrBlank()) {
            Surface(
                onClick = { onCopyAddress(localAddress) },
                shape = RoundedCornerShape(999.dp),
                color = c.surface,
                border = BorderStroke(1.dp, c.border),
                modifier = Modifier.weight(1f, fill = false),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = localAddress,
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                        color = c.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Icon(
                        imageVector = Icons.Outlined.ContentCopy,
                        contentDescription = "复制地址",
                        tint = c.textTertiary,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val c = FerryUi.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 4.dp, top = 8.dp, bottom = 0.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = c.textSecondary,
        )
        if (actionLabel != null && onAction != null) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelMedium,
                color = c.textTertiary,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
    }
}

@Composable
private fun PairedPeerCard(
    peer: PeerUi,
    onSendPhotos: () -> Unit,
    onSendFiles: () -> Unit,
    onMeasureSpeed: () -> Unit,
    onEdit: () -> Unit,
) {
    val c = FerryUi.colors
    val canConnect = peer.viaMdns || !peer.directAddress.isNullOrBlank()
    val speedLine = when {
        peer.measuring -> "正在测试双向传输速度…"
        !peer.speedSummary.isNullOrBlank() -> peer.speedSummary
        peer.estimateBps > 0L -> "~${FormatUtils.formatSpeed(peer.estimateBps)}"
        peer.rttMs > 0 -> "${peer.rttMs} ms"
        else -> null
    }
    val hasMetaStrip = !peer.directAddress.isNullOrBlank() || speedLine != null

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = c.surface,
        border = BorderStroke(1.dp, c.border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(c.accentSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = osIcon(peer.os),
                        contentDescription = null,
                        tint = c.accent,
                        modifier = Modifier.size(21.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = peer.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = c.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Icon(
                            imageVector = Icons.Outlined.VerifiedUser,
                            contentDescription = "已配对",
                            tint = c.success,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    val primaryTag = when {
                        peer.viaMdns -> FormatUtils.osDisplayName(peer.os)
                        !peer.directAddress.isNullOrBlank() -> "直连"
                        else -> "未设置地址"
                    }
                    Text(
                        text = primaryTag,
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary,
                        maxLines = 1,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        onClick = onEdit,
                        shape = CircleShape,
                        color = c.surfaceMuted,
                        modifier = Modifier.size(34.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = "编辑",
                                tint = c.textSecondary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                    Surface(
                        onClick = onMeasureSpeed,
                        enabled = !peer.measuring && canConnect,
                        shape = CircleShape,
                        color = c.surfaceMuted,
                        modifier = Modifier.size(34.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (peer.measuring) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(15.dp),
                                    strokeWidth = 2.dp,
                                    color = c.textSecondary,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.Speed,
                                    contentDescription = "测速",
                                    tint = if (canConnect) c.textSecondary else c.textTertiary,
                                    modifier = Modifier.size(17.dp),
                                )
                            }
                        }
                    }
                }
            }

            if (hasMetaStrip) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = c.surfaceMuted.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (!peer.directAddress.isNullOrBlank()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "地址",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = c.textTertiary,
                                )
                                Text(
                                    text = peer.directAddress,
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                    color = c.textSecondary,
                                )
                            }
                        }
                        if (speedLine != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "速度",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = c.textTertiary,
                                )
                                Text(
                                    text = speedLine,
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                    color = c.textPrimary,
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onSendPhotos,
                    enabled = canConnect,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = c.accent,
                        contentColor = c.onAccent,
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Image,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = "发图片", style = MaterialTheme.typography.labelLarge)
                }
                OutlinedButton(
                    onClick = onSendFiles,
                    enabled = canConnect,
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, c.border),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = c.surfaceMuted.copy(alpha = 0.55f),
                        contentColor = c.textPrimary,
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Description,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = "发文件", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun NearbyPeerCard(
    peer: PeerUi,
    onPair: () -> Unit,
    onSendFiles: () -> Unit,
) {
    val c = FerryUi.colors
    Surface(
        onClick = onSendFiles,
        shape = RoundedCornerShape(18.dp),
        color = c.surface,
        border = BorderStroke(1.dp, c.border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(c.surfaceMuted),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = osIcon(peer.os),
                    contentDescription = null,
                    tint = c.textSecondary,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = peer.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = c.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${FormatUtils.osDisplayName(peer.os)} · 未配对",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary,
                )
            }
            Surface(
                onClick = onPair,
                shape = RoundedCornerShape(999.dp),
                color = c.accentSoft,
            ) {
                Text(
                    text = "配对",
                    style = MaterialTheme.typography.labelLarge,
                    color = c.accent,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun TransferCard(
    transfer: TransferUi,
    onCancel: () -> Unit,
    onOpen: () -> Unit,
) {
    val c = FerryUi.colors
    val clickableOpen = transfer.state == TransferState.COMPLETED && transfer.openUri != null

    Surface(
        onClick = { if (clickableOpen) onOpen() },
        enabled = clickableOpen,
        shape = RoundedCornerShape(18.dp),
        color = c.surface,
        border = BorderStroke(1.dp, c.border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val (icon, tint, bg) = when (transfer.state) {
                    TransferState.COMPLETED -> Triple(Icons.Outlined.CheckCircle, c.success, c.successSoft)
                    TransferState.FAILED -> Triple(Icons.Outlined.ErrorOutline, c.danger, c.dangerSoft)
                    TransferState.CANCELLED -> Triple(Icons.Outlined.Close, c.textSecondary, c.surfaceMuted)
                    TransferState.ACTIVE -> Triple(
                        if (transfer.direction == TransferDirection.SEND) Icons.Outlined.Upload else Icons.Outlined.Download,
                        c.accent,
                        c.accentSoft,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(bg),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = transfer.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                        color = c.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val timePrefix = if (transfer.timestampMs > 0L) {
                        val fmt = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
                        "${fmt.format(java.util.Date(transfer.timestampMs))} · "
                    } else ""
                    val meta = when (transfer.state) {
                        TransferState.ACTIVE -> {
                            val pct = (transfer.progress * 100).toInt()
                            if (transfer.totalBytes > 0L) {
                                "${FormatUtils.formatBytes(transfer.doneBytes)} / ${FormatUtils.formatBytes(transfer.totalBytes)} · $pct%"
                            } else {
                                "正在准备…"
                            }
                        }
                        TransferState.COMPLETED -> {
                            if (transfer.direction == TransferDirection.RECEIVE) {
                                val loc = transfer.savedLocation ?: "相册/下载"
                                if (clickableOpen) "${timePrefix}已保存至 $loc · 点击打开" else "${timePrefix}已保存至 $loc"
                            } else {
                                val sizePart = if (transfer.totalBytes > 0L) " · ${FormatUtils.formatBytes(transfer.totalBytes)}" else ""
                                "${timePrefix}已发往 ${transfer.peerName}$sizePart"
                            }
                        }
                        TransferState.CANCELLED -> "${timePrefix}已取消"
                        TransferState.FAILED -> transfer.error ?: "传输失败"
                    }
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (transfer.state == TransferState.FAILED) c.danger else c.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (transfer.state == TransferState.ACTIVE) {
                    Surface(
                        onClick = onCancel,
                        shape = CircleShape,
                        color = c.surfaceMuted,
                        modifier = Modifier.size(28.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "取消",
                                tint = c.textSecondary,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = transfer.state == TransferState.ACTIVE,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                LinearProgressIndicator(
                    progress = { transfer.progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = c.accent,
                    trackColor = c.surfaceMuted,
                    strokeCap = StrokeCap.Round,
                )
            }
        }
    }
}

@Composable
private fun EmptyDevicesCard(
    running: Boolean,
    onRefresh: () -> Unit,
    onOpenManualConnect: () -> Unit,
    onStartService: () -> Unit,
) {
    val c = FerryUi.colors
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = c.surface,
        border = BorderStroke(1.dp, c.border),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 18.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 40.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(c.surfaceMuted),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.WifiFind,
                    contentDescription = null,
                    tint = c.textSecondary,
                    modifier = Modifier.size(28.dp),
                )
            }
            Text(
                text = if (running) "正在寻找同一 Wi-Fi 的电脑" else "等待启动 Ferry",
                style = MaterialTheme.typography.titleMedium,
                color = c.textPrimary,
            )
            Text(
                text = "请在电脑端 rustyfiles 设置中开启 Ferry\n未配对时需开启「对所有人可见」",
                style = MaterialTheme.typography.bodySmall,
                color = c.textSecondary,
                lineHeight = 19.sp,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            if (running) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onRefresh,
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = c.accent,
                            contentColor = c.onAccent,
                        ),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("重新发现", style = MaterialTheme.typography.labelLarge)
                    }
                    OutlinedButton(
                        onClick = onOpenManualConnect,
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, c.border),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                    ) {
                        Icon(Icons.Outlined.Link, contentDescription = null, tint = c.textPrimary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("输入地址", style = MaterialTheme.typography.labelLarge, color = c.textPrimary)
                    }
                }
            } else {
                Button(
                    onClick = onStartService,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
                ) {
                    Text("启动服务", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

private fun osIcon(os: String): ImageVector = when (os.lowercase()) {
    "macos" -> Icons.Outlined.LaptopMac
    else -> Icons.Outlined.Computer
}
