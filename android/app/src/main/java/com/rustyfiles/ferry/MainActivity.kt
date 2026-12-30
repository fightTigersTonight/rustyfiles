package com.rustyfiles.ferry

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.rustyfiles.ferry.core.FerryRepository
import com.rustyfiles.ferry.data.FerryPrefs
import com.rustyfiles.ferry.service.FerryService
import com.rustyfiles.ferry.ui.EditPeerSheet
import com.rustyfiles.ferry.ui.HomeScreen
import com.rustyfiles.ferry.ui.IncomingOfferSheet
import com.rustyfiles.ferry.ui.ManualConnectSheet
import com.rustyfiles.ferry.ui.PairingSheet
import com.rustyfiles.ferry.ui.PeerUi
import com.rustyfiles.ferry.ui.SettingsSheet
import com.rustyfiles.ferry.ui.ShareTargetSheet
import com.rustyfiles.ferry.ui.theme.FerryTheme
import com.rustyfiles.ferry.ui.theme.FerryUi

class MainActivity : ComponentActivity() {
    private sealed class SendTarget {
        data class Peer(val peer: PeerUi) : SendTarget()
        data class Address(val address: String) : SendTarget()
    }

    private var activeTarget: SendTarget? = null

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Service runs either way; notification is optional */ }

    private val pickMediaLauncher = registerForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(maxItems = 50)
    ) { uris ->
        handlePickedUris(uris)
    }

    private val pickFilesLauncher = registerForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        handlePickedUris(uris)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        FerryRepository.loadPrefs(this)
        requestNotificationPermissionIfNeeded()
        FerryService.start(this)
        handleIncomingShareIntent(intent)

        setContent {
            FerryTheme {
                val state by FerryRepository.state.collectAsState()
                val snackbarHostState = remember { SnackbarHostState() }
                var showManualSheet by remember { mutableStateOf(false) }
                var showSettingsSheet by remember { mutableStateOf(false) }
                var editingPeer by remember { mutableStateOf<PeerUi?>(null) }

                LaunchedEffect(state.snackbarMessage) {
                    val msg = state.snackbarMessage ?: return@LaunchedEffect
                    snackbarHostState.showSnackbar(msg)
                    FerryRepository.clearMessage()
                }

                Scaffold(
                    containerColor = FerryUi.colors.background,
                    snackbarHost = {
                        SnackbarHost(hostState = snackbarHostState) { data ->
                            Snackbar(
                                snackbarData = data,
                                containerColor = FerryUi.colors.textPrimary,
                                contentColor = FerryUi.colors.background,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            )
                        }
                    },
                ) { _ ->
                    Box(modifier = Modifier.fillMaxSize()) {
                        HomeScreen(
                            state = state,
                            onRefresh = { FerryRepository.refresh() },
                            onToggleVisibility = { FerryRepository.toggleVisibility() },
                            onCopyAddress = { copyAddress(it) },
                            onOpenManualConnect = { showManualSheet = true },
                            onOpenSettings = { showSettingsSheet = true },
                            onStartService = { FerryService.start(this@MainActivity) },
                            onSendPhotos = { peer -> openPhotoPicker(SendTarget.Peer(peer)) },
                            onSendFiles = { peer -> openFilePicker(SendTarget.Peer(peer)) },
                            onPair = { peer -> FerryRepository.pair(peer.id) },
                            onMeasureSpeed = { peer -> FerryRepository.measureSpeed(peer) },
                            onEditPeer = { peer -> editingPeer = peer },
                            onCancelTransfer = { tid -> FerryRepository.cancelTransfer(tid) },
                            onOpenTransfer = { transfer -> FerryRepository.openTransferFile(this@MainActivity, transfer) },
                            onClearFinishedTransfers = { FerryRepository.clearFinishedTransfers() },
                        )
                    }

                    state.pendingPairing?.let { pairing ->
                        PairingSheet(
                            pairing = pairing,
                            onConfirm = { ok -> FerryRepository.confirmPairing(ok) },
                        )
                    }

                    state.pendingOffer?.let { offer ->
                        IncomingOfferSheet(
                            offer = offer,
                            onDecision = { accept -> FerryRepository.decideOffer(offer.id, accept) },
                        )
                    }

                    if (showManualSheet) {
                        ManualConnectSheet(
                            initialAddress = state.lastManualAddress,
                            onDismiss = { showManualSheet = false },
                            onPairAddress = { address ->
                                showManualSheet = false
                                FerryRepository.pairWithAddress(this@MainActivity, address)
                            },
                            onSendAddress = { address ->
                                showManualSheet = false
                                openFilePicker(SendTarget.Address(address))
                            },
                        )
                    }

                    if (state.pendingShareUris.isNotEmpty()) {
                        ShareTargetSheet(
                            itemCount = state.pendingShareUris.size,
                            peers = state.peers,
                            onSendToPeer = { peer: PeerUi ->
                                val uris = state.pendingShareUris
                                FerryRepository.clearPendingShareUris()
                                FerryRepository.sendUrisToPeer(this@MainActivity, peer, uris)
                            },
                            onDismiss = { FerryRepository.clearPendingShareUris() },
                        )
                    }

                    editingPeer?.let { peer ->
                        EditPeerSheet(
                            peer = peer,
                            onDismiss = { editingPeer = null },
                            onSave = { alias, address ->
                                editingPeer = null
                                FerryRepository.updatePeerMeta(this@MainActivity, peer.id, alias, address)
                            },
                        )
                    }

                    if (showSettingsSheet) {
                        SettingsSheet(
                            state = state,
                            onDismiss = { showSettingsSheet = false },
                            onSaveName = { name ->
                                FerryPrefs(this@MainActivity).deviceName = name
                                FerryRepository.loadPrefs(this@MainActivity)
                                FerryService.restart(this@MainActivity)
                                showSettingsSheet = false
                                FerryRepository.showMessage("已更新设备名称")
                            },
                            onToggleAutoAccept = { enabled ->
                                FerryPrefs(this@MainActivity).autoAcceptTrusted = enabled
                                FerryRepository.loadPrefs(this@MainActivity)
                                FerryService.restart(this@MainActivity)
                            },
                            onForgetTrusted = { peerId ->
                                FerryRepository.forgetTrusted(peerId)
                            },
                            onStopAndExit = {
                                showSettingsSheet = false
                                FerryService.stop(this@MainActivity)
                                finishAndRemoveTask()
                            },
                        )
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        FerryRepository.setAppForeground(true)
    }

    override fun onStop() {
        FerryRepository.setAppForeground(false)
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingShareIntent(intent)
    }

    private fun openPhotoPicker(target: SendTarget) {
        activeTarget = target
        pickMediaLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
        )
    }

    private fun openFilePicker(target: SendTarget) {
        activeTarget = target
        pickFilesLauncher.launch(arrayOf("*/*"))
    }

    private fun handlePickedUris(uris: List<Uri>) {
        val target = activeTarget
        activeTarget = null
        if (target == null || uris.isEmpty()) return
        when (target) {
            is SendTarget.Peer -> FerryRepository.sendUrisToPeer(this, target.peer, uris)
            is SendTarget.Address -> FerryRepository.sendUrisToAddress(this, target.address, uris)
        }
    }

    private fun handleIncomingShareIntent(intent: Intent?) {
        if (intent == null) return
        val uris = when (intent.action) {
            Intent.ACTION_SEND -> {
                val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
                listOfNotNull(uri)
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val list = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM)
                }
                list.orEmpty()
            }
            else -> emptyList()
        }
        if (uris.isNotEmpty()) {
            FerryRepository.setPendingShareUris(uris)
        }
    }

    private fun copyAddress(address: String) {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("Ferry Address", address))
        FerryRepository.showMessage("已复制：$address")
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}
