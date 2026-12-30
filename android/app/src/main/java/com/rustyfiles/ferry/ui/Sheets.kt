package com.rustyfiles.ferry.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rustyfiles.ferry.core.FormatUtils
import com.rustyfiles.ferry.ui.theme.FerryUi

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PairingSheet(
    pairing: PairingUi,
    onConfirm: (Boolean) -> Unit,
) {
    val c = FerryUi.colors
    ModalBottomSheet(
        onDismissRequest = { onConfirm(false) },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = c.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, bottom = 30.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "确认配对码",
                style = MaterialTheme.typography.titleMedium,
                color = c.textPrimary,
            )
            Text(
                text = "请核对「${pairing.peerName}」上是否显示相同的 6 位数字",
                style = MaterialTheme.typography.bodySmall,
                color = c.textSecondary,
            )
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = c.surfaceMuted,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(vertical = 22.dp),
                ) {
                    Text(
                        text = FormatUtils.formatPairingCode(pairing.code),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 34.sp,
                            letterSpacing = 4.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = c.textPrimary,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = { onConfirm(false) },
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, c.border),
                    contentPadding = PaddingValues(vertical = 12.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text("取消", color = c.textPrimary, style = MaterialTheme.typography.labelLarge)
                }
                Button(
                    onClick = { onConfirm(true) },
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
                    contentPadding = PaddingValues(vertical = 12.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text("一致，配对", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IncomingOfferSheet(
    offer: OfferUi,
    onDecision: (Boolean) -> Unit,
) {
    val c = FerryUi.colors
    ModalBottomSheet(
        onDismissRequest = { onDecision(false) },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = c.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, bottom = 30.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "来自 ${offer.fromName} 的文件",
                style = MaterialTheme.typography.titleMedium,
                color = c.textPrimary,
            )
            Text(
                text = "${offer.fileCount} 项 · ${FormatUtils.formatBytes(offer.totalBytes)}" +
                    if (!offer.trusted) " · 未配对设备" else "",
                style = MaterialTheme.typography.bodySmall,
                color = c.textSecondary,
            )
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = c.surfaceMuted,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    val previewNames = offer.names.take(4)
                    previewNames.forEach { name ->
                        Text(
                            text = name,
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (offer.names.size > 4) {
                        Text(
                            text = "等共 ${offer.names.size} 项",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textSecondary,
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = { onDecision(false) },
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, c.border),
                    contentPadding = PaddingValues(vertical = 12.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text("拒绝", color = c.textPrimary, style = MaterialTheme.typography.labelLarge)
                }
                Button(
                    onClick = { onDecision(true) },
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
                    contentPadding = PaddingValues(vertical = 12.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text("接收", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManualConnectSheet(
    initialAddress: String,
    onDismiss: () -> Unit,
    onPairAddress: (String) -> Unit,
    onSendAddress: (String) -> Unit,
) {
    val c = FerryUi.colors
    var address by remember(initialAddress) { mutableStateOf(initialAddress) }
    val valid = address.trim().contains(':')

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = c.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, bottom = 30.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.Link, contentDescription = null, tint = c.accent, modifier = Modifier.size(20.dp))
                Text("通过地址直连", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
            }
            Text(
                text = "当路由器拦截局域网广播时，输入电脑端 Ferry 设置页显示的地址（IP:端口）",
                style = MaterialTheme.typography.bodySmall,
                color = c.textSecondary,
            )
            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                placeholder = { Text("例如 192.168.1.20:55771") },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = c.accent,
                    unfocusedBorderColor = c.border,
                    focusedContainerColor = c.surfaceMuted.copy(alpha = 0.4f),
                    unfocusedContainerColor = c.surfaceMuted.copy(alpha = 0.4f),
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = { onSendAddress(address.trim()) },
                    enabled = valid,
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, c.border),
                    contentPadding = PaddingValues(vertical = 12.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text("直接发文件", color = if (valid) c.textPrimary else c.textTertiary, style = MaterialTheme.typography.labelLarge)
                }
                Button(
                    onClick = { onPairAddress(address.trim()) },
                    enabled = valid,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
                    contentPadding = PaddingValues(vertical = 12.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text("配对电脑", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareTargetSheet(
    itemCount: Int,
    peers: List<PeerUi>,
    onSendToPeer: (PeerUi) -> Unit,
    onDismiss: () -> Unit,
) {
    val c = FerryUi.colors
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = c.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, bottom = 30.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.FolderOpen, contentDescription = null, tint = c.accent, modifier = Modifier.size(20.dp))
                Text(
                    text = "发送 $itemCount 项到电脑",
                    style = MaterialTheme.typography.titleMedium,
                    color = c.textPrimary,
                )
            }
            if (peers.isEmpty()) {
                Text(
                    text = "当前暂未发现电脑，请保持电脑端 Ferry 已开启后重试。",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary,
                    modifier = Modifier.padding(vertical = 10.dp),
                )
            } else {
                peers.forEach { peer ->
                    Surface(
                        onClick = { onSendToPeer(peer) },
                        shape = RoundedCornerShape(16.dp),
                        color = c.surfaceMuted.copy(alpha = 0.7f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.Outlined.Computer, contentDescription = null, tint = c.accent, modifier = Modifier.size(20.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(peer.name, style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp), color = c.textPrimary)
                                val sub = if (peer.viaMdns) {
                                    FormatUtils.osDisplayName(peer.os)
                                } else {
                                    peer.directAddress?.let { "直连 · $it" } ?: "未设置地址"
                                }
                                Text(sub, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                            }
                            if (peer.trusted) {
                                Icon(Icons.Outlined.VerifiedUser, contentDescription = null, tint = c.success, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    state: FerryUiState,
    onDismiss: () -> Unit,
    onSaveName: (String) -> Unit,
    onToggleAutoAccept: (Boolean) -> Unit,
    onForgetTrusted: (String) -> Unit,
    onStopAndExit: () -> Unit,
) {
    val c = FerryUi.colors
    var nameInput by remember(state.deviceName) { mutableStateOf(state.deviceName) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = c.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, bottom = 30.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("设置", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("本机名称", style = MaterialTheme.typography.titleSmall, color = c.textSecondary)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = c.accent,
                            unfocusedBorderColor = c.border,
                        ),
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = { onSaveName(nameInput.trim()) },
                        enabled = nameInput.trim().isNotEmpty() && nameInput.trim() != state.deviceName,
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
                    ) {
                        Text("保存")
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = c.surfaceMuted.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text("已配对电脑自动接收", style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp), color = c.textPrimary)
                        Text(
                            "图片保存至相册/Ferry，文件保存至下载/Ferry",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textSecondary,
                        )
                    }
                    Switch(
                        checked = state.autoAcceptTrusted,
                        onCheckedChange = onToggleAutoAccept,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = c.onAccent,
                            checkedTrackColor = c.accent,
                        ),
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = c.surfaceMuted.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "接收文件保存位置",
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                        color = c.textPrimary,
                    )
                    Text(
                        text = "图片 → 相册 / Pictures/Ferry",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = c.textSecondary,
                    )
                    Text(
                        text = "视频 → 视频 / Movies/Ferry",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = c.textSecondary,
                    )
                    Text(
                        text = "其他文件 → 下载 / Download/Ferry",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = c.textSecondary,
                    )
                }
            }

            if (state.trusted.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("已配对设备", style = MaterialTheme.typography.titleSmall, color = c.textSecondary)
                    state.trusted.forEach { device ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(c.surfaceMuted.copy(alpha = 0.45f))
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Outlined.VerifiedUser, contentDescription = null, tint = c.success, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = device.name,
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.textPrimary,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            OutlinedButton(
                                onClick = { onForgetTrusted(device.id) },
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(1.dp, c.border),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            ) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("移除", style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = c.border)

            OutlinedButton(
                onClick = onStopAndExit,
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, c.danger.copy(alpha = 0.35f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = c.dangerSoft,
                    contentColor = c.danger,
                ),
                contentPadding = PaddingValues(vertical = 12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Outlined.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("停止服务并退出", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditPeerSheet(
    peer: PeerUi,
    onDismiss: () -> Unit,
    onSave: (alias: String, address: String) -> Unit,
) {
    val c = FerryUi.colors
    var aliasInput by remember(peer.id) { mutableStateOf(peer.name) }
    var addressInput by remember(peer.id) { mutableStateOf(peer.directAddress.orEmpty()) }
    val validAddr = addressInput.trim().isEmpty() || addressInput.trim().contains(':')

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = c.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, bottom = 30.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("编辑电脑信息", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("备注名", style = MaterialTheme.typography.titleSmall, color = c.textSecondary)
                OutlinedTextField(
                    value = aliasInput,
                    onValueChange = { aliasInput = it },
                    placeholder = { Text("例如 办公电脑") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = c.accent,
                        unfocusedBorderColor = c.border,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("直连地址（IP:端口）", style = MaterialTheme.typography.titleSmall, color = c.textSecondary)
                OutlinedTextField(
                    value = addressInput,
                    onValueChange = { addressInput = it },
                    placeholder = { Text("例如 192.168.84.69:62035") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = c.accent,
                        unfocusedBorderColor = c.border,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, c.border),
                    contentPadding = PaddingValues(vertical = 12.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text("取消", color = c.textPrimary, style = MaterialTheme.typography.labelLarge)
                }
                Button(
                    onClick = { onSave(aliasInput.trim(), addressInput.trim()) },
                    enabled = validAddr,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
                    contentPadding = PaddingValues(vertical = 12.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text("保存", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
