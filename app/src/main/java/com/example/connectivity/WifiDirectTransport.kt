package com.example.connectivity

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.wifi.WpsInfo
import android.net.wifi.p2p.WifiP2pConfig
import android.net.wifi.p2p.WifiP2pDevice
import android.net.wifi.p2p.WifiP2pInfo
import android.net.wifi.p2p.WifiP2pManager
import android.os.Build
import com.example.domain.model.DiscoveryConnectionState
import com.example.domain.model.NearbyPeer
import com.example.domain.model.TransportType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket

class WifiDirectTransport(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onLog: (String) -> Unit,
    private val onStateChanged: (enabled: Boolean) -> Unit,
    private val onPeersUpdated: (List<NearbyPeer>) -> Unit,
    private val onSocketConnected: (
        deviceAddress: String,
        deviceName: String,
        transport: TransportType,
        input: InputStream,
        output: OutputStream,
        closeAction: () -> Unit
    ) -> Unit
) {
    private val manager: WifiP2pManager? =
        context.getSystemService(Context.WIFI_P2P_SERVICE) as? WifiP2pManager
    private var channel: WifiP2pManager.Channel? = null
    private var receiverRegistered = false
    private var serverSocket: ServerSocket? = null
    private var serverJob: Job? = null
    private var activeClientSocketAddress: String? = null

    private val receiver = object : BroadcastReceiver() {
        @SuppressLint("MissingPermission")
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION -> {
                    val state = intent.getIntExtra(
                        WifiP2pManager.EXTRA_WIFI_STATE,
                        WifiP2pManager.WIFI_P2P_STATE_DISABLED
                    )
                    onStateChanged(state == WifiP2pManager.WIFI_P2P_STATE_ENABLED)
                }

                WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION -> {
                    if (PermissionHelper.hasWifiDirectPermission(context)) {
                        val ch = channel ?: return
                        manager?.requestPeers(ch) { peerList ->
                            val mapped = peerList.deviceList.map { device ->
                                NearbyPeer(
                                    deviceAddress = device.deviceAddress,
                                    offChatId = null,
                                    displayName = device.deviceName.ifBlank { "Wi-Fi Direct Peer" },
                                    transport = TransportType.WIFI_DIRECT,
                                    signalStrengthDbm = null,
                                    connectionState = when (device.status) {
                                        WifiP2pDevice.CONNECTED -> DiscoveryConnectionState.CONNECTED
                                        WifiP2pDevice.INVITED -> DiscoveryConnectionState.CONNECTING
                                        WifiP2pDevice.FAILED -> DiscoveryConnectionState.FAILED
                                        else -> DiscoveryConnectionState.AVAILABLE
                                    },
                                    isGroupOwner = device.isGroupOwner
                                )
                            }
                            onPeersUpdated(mapped)
                        }
                    }
                }

                WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION -> {
                    val ch = channel ?: return
                    manager?.requestConnectionInfo(ch) { info: WifiP2pInfo? ->
                        if (info != null && info.groupFormed) {
                            handleGroupFormed(info)
                        } else {
                            stopTcpServer()
                            activeClientSocketAddress = null
                        }
                    }
                }
            }
        }
    }

    fun register() {
        if (manager == null) {
            onStateChanged(false)
            return
        }
        if (channel == null) {
            channel = manager.initialize(context, context.mainLooper, null)
        }
        if (!receiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION)
                addAction(WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION)
                addAction(WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION)
                addAction(WifiP2pManager.WIFI_P2P_THIS_DEVICE_CHANGED_ACTION)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                context.registerReceiver(receiver, filter)
            }
            receiverRegistered = true
        }
    }

    fun unregister() {
        stopDiscovery()
        stopTcpServer()
        if (receiverRegistered) {
            runCatching { context.unregisterReceiver(receiver) }
            receiverRegistered = false
        }
    }

    @SuppressLint("MissingPermission")
    fun startDiscovery() {
        val mgr = manager
        val ch = channel
        if (mgr == null || ch == null) {
            onLog("Wi-Fi Direct hardware unavailable")
            return
        }
        if (!PermissionHelper.hasWifiDirectPermission(context)) {
            onLog("Nearby Wi-Fi permission not granted")
            return
        }
        mgr.discoverPeers(ch, object : WifiP2pManager.ActionListener {
            override fun onSuccess() {
                onLog("Wi-Fi Direct peer discovery started")
            }

            override fun onFailure(reason: Int) {
                onLog("Wi-Fi Direct discovery failed (reason $reason)")
            }
        })
    }

    fun stopDiscovery() {
        val mgr = manager ?: return
        val ch = channel ?: return
        runCatching {
            mgr.stopPeerDiscovery(ch, null)
        }
    }

    @SuppressLint("MissingPermission")
    fun connectToPeer(deviceAddress: String, displayName: String) {
        val mgr = manager
        val ch = channel
        if (mgr == null || ch == null) {
            onLog("Wi-Fi Direct unavailable")
            return
        }
        if (!PermissionHelper.hasWifiDirectPermission(context)) {
            onLog("Nearby Wi-Fi permission required")
            return
        }
        val config = WifiP2pConfig().apply {
            this.deviceAddress = deviceAddress
            wps.setup = WpsInfo.PBC
        }
        mgr.connect(ch, config, object : WifiP2pManager.ActionListener {
            override fun onSuccess() {
                onLog("Wi-Fi Direct invitation sent to $displayName")
            }

            override fun onFailure(reason: Int) {
                onLog("Wi-Fi Direct connect failed (reason $reason)")
            }
        })
    }

    fun disconnectAll() {
        val mgr = manager ?: return
        val ch = channel ?: return
        stopTcpServer()
        activeClientSocketAddress = null
        runCatching {
            mgr.removeGroup(ch, null)
        }
    }

    private fun handleGroupFormed(info: WifiP2pInfo) {
        val ownerAddress = info.groupOwnerAddress?.hostAddress ?: return
        if (info.isGroupOwner) {
            startTcpServer()
        } else {
            connectTcpClient(ownerAddress)
        }
    }

    private fun startTcpServer() {
        if (serverJob?.isActive == true) return
        serverJob = scope.launch(Dispatchers.IO) {
            try {
                serverSocket = ServerSocket(WIFI_DIRECT_PORT)
                onLog("Wi-Fi Direct TCP socket server listening on $WIFI_DIRECT_PORT")
                while (isActive) {
                    val client = serverSocket?.accept() ?: break
                    val remoteIp = client.inetAddress.hostAddress ?: "wifi-p2p-peer"
                    onLog("Wi-Fi Direct client connected from $remoteIp")
                    onSocketConnected(
                        remoteIp,
                        "Wi-Fi Direct Peer",
                        TransportType.WIFI_DIRECT,
                        client.getInputStream(),
                        client.getOutputStream()
                    ) {
                        runCatching { client.close() }
                    }
                }
            } catch (e: Exception) {
                if (isActive) {
                    onLog("Wi-Fi Direct server closed: ${e.message}")
                }
            }
        }
    }

    private fun connectTcpClient(ownerIp: String) {
        if (activeClientSocketAddress == ownerIp) return
        activeClientSocketAddress = ownerIp
        scope.launch(Dispatchers.IO) {
            var attempt = 0
            while (attempt < 5 && isActive) {
                attempt++
                val socket = Socket()
                try {
                    socket.connect(InetSocketAddress(ownerIp, WIFI_DIRECT_PORT), 4000)
                    onLog("Wi-Fi Direct TCP connected to group owner $ownerIp")
                    onSocketConnected(
                        ownerIp,
                        "Wi-Fi Direct Host",
                        TransportType.WIFI_DIRECT,
                        socket.getInputStream(),
                        socket.getOutputStream()
                    ) {
                        activeClientSocketAddress = null
                        runCatching { socket.close() }
                    }
                    return@launch
                } catch (_: Exception) {
                    runCatching { socket.close() }
                    delay(800)
                }
            }
            activeClientSocketAddress = null
            onLog("Could not reach Wi-Fi Direct group owner TCP socket")
        }
    }

    private fun stopTcpServer() {
        serverJob?.cancel()
        serverJob = null
        runCatching { serverSocket?.close() }
        serverSocket = null
    }

    companion object {
        const val WIFI_DIRECT_PORT = 47789
    }
}
