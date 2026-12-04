package com.example.connectivity

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothServerSocket
import android.bluetooth.BluetoothSocket
import android.bluetooth.le.AdvertiseCallback
import android.bluetooth.le.AdvertiseData
import android.bluetooth.le.AdvertiseSettings
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.ParcelUuid
import android.util.Log
import com.example.domain.model.DiscoveryConnectionState
import com.example.domain.model.NearbyPeer
import com.example.domain.model.TransportType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID

class BluetoothMeshTransport(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onLog: (String) -> Unit,
    private val onStateChanged: (available: Boolean, enabled: Boolean) -> Unit,
    private val onPeerDiscovered: (NearbyPeer) -> Unit,
    private val onSocketConnected: (
        deviceAddress: String,
        deviceName: String,
        transport: TransportType,
        input: InputStream,
        output: OutputStream,
        closeAction: () -> Unit
    ) -> Unit
) {
    private val bluetoothManager: BluetoothManager? =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val adapter: BluetoothAdapter? get() = bluetoothManager?.adapter

    private var serverSocket: BluetoothServerSocket? = null
    private var acceptJob: Job? = null
    private var receiverRegistered = false
    private var isBleScanning = false
    private var isAdvertising = false

    private val stateAndDiscoveryReceiver = object : BroadcastReceiver() {
        @SuppressLint("MissingPermission")
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                BluetoothAdapter.ACTION_STATE_CHANGED -> {
                    val state = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
                    val enabled = state == BluetoothAdapter.STATE_ON
                    onStateChanged(adapter != null, enabled)
                    if (enabled) {
                        startRfcommServer()
                    } else {
                        stopRfcommServer()
                    }
                }
                BluetoothDevice.ACTION_FOUND -> {
                    val device: BluetoothDevice? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                    }
                    val rssi = intent.getShortExtra(BluetoothDevice.EXTRA_RSSI, Short.MIN_VALUE)
                        .takeIf { it != Short.MIN_VALUE }?.toInt()
                    if (device != null && PermissionHelper.hasBluetoothConnectPermission(context)) {
                        val name = runCatching { device.name }.getOrNull()?.takeIf { it.isNotBlank() }
                            ?: "Bluetooth Device"
                        onPeerDiscovered(
                            NearbyPeer(
                                deviceAddress = device.address,
                                offChatId = null,
                                displayName = name,
                                transport = TransportType.BLUETOOTH_RFCOMM,
                                signalStrengthDbm = rssi,
                                connectionState = DiscoveryConnectionState.AVAILABLE
                            )
                        )
                    }
                }
            }
        }
    }

    private val bleScanCallback = object : ScanCallback() {
        @SuppressLint("MissingPermission")
        override fun onScanResult(callbackType: Int, result: ScanResult?) {
            val device = result?.device ?: return
            val name = runCatching {
                result.scanRecord?.deviceName ?: if (PermissionHelper.hasBluetoothConnectPermission(context)) device.name else null
            }.getOrNull()?.takeIf { it.isNotBlank() } ?: "OffChat BLE Node"

            onPeerDiscovered(
                NearbyPeer(
                    deviceAddress = device.address,
                    offChatId = null,
                    displayName = name,
                    transport = TransportType.BLUETOOTH_LE,
                    signalStrengthDbm = result.rssi,
                    connectionState = DiscoveryConnectionState.AVAILABLE
                )
            )
        }

        override fun onScanFailed(errorCode: Int) {
            onLog("BLE scan error code: $errorCode")
        }
    }

    private val bleAdvertiseCallback = object : AdvertiseCallback() {
        override fun onStartSuccess(settingsInEffect: AdvertiseSettings?) {
            isAdvertising = true
            onLog("BLE OffChat beacon active")
        }

        override fun onStartFailure(errorCode: Int) {
            isAdvertising = false
            onLog("BLE beacon unavailable (code $errorCode)")
        }
    }

    fun register() {
        onStateChanged(adapter != null, adapter?.isEnabled == true)
        if (!receiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
                addAction(BluetoothDevice.ACTION_FOUND)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(stateAndDiscoveryReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                context.registerReceiver(stateAndDiscoveryReceiver, filter)
            }
            receiverRegistered = true
        }
        startRfcommServer()
    }

    fun unregister() {
        stopDiscovery()
        stopBleAdvertising()
        stopRfcommServer()
        if (receiverRegistered) {
            runCatching { context.unregisterReceiver(stateAndDiscoveryReceiver) }
            receiverRegistered = false
        }
    }

    @SuppressLint("MissingPermission")
    fun startRfcommServer() {
        val btAdapter = adapter ?: return
        if (!btAdapter.isEnabled || !PermissionHelper.hasBluetoothConnectPermission(context)) return
        if (acceptJob?.isActive == true) return

        acceptJob = scope.launch(Dispatchers.IO) {
            try {
                serverSocket = btAdapter.listenUsingRfcommWithServiceRecord(SERVICE_NAME, OFFCHAT_SERVICE_UUID)
                onLog("Bluetooth RFCOMM listener started")
                while (isActive) {
                    val socket = serverSocket?.accept() ?: break
                    val remote = socket.remoteDevice
                    val name = runCatching { remote.name }.getOrNull() ?: "Bluetooth Peer"
                    onLog("Incoming Bluetooth link from $name")
                    onSocketConnected(
                        remote.address,
                        name,
                        TransportType.BLUETOOTH_RFCOMM,
                        socket.inputStream,
                        socket.outputStream
                    ) {
                        runCatching { socket.close() }
                    }
                }
            } catch (e: Exception) {
                if (isActive) {
                    Log.d(TAG, "RFCOMM accept stopped: ${e.message}")
                }
            }
        }
    }

    fun stopRfcommServer() {
        acceptJob?.cancel()
        acceptJob = null
        runCatching { serverSocket?.close() }
        serverSocket = null
    }

    @SuppressLint("MissingPermission")
    fun startDiscovery() {
        val btAdapter = adapter
        if (btAdapter == null || !btAdapter.isEnabled) {
            onLog("Bluetooth is disabled on this device")
            return
        }
        if (!PermissionHelper.hasBluetoothScanPermission(context)) {
            onLog("Bluetooth scan permission not granted")
            return
        }

        // Seed bonded devices that may be reachable
        if (PermissionHelper.hasBluetoothConnectPermission(context)) {
            runCatching { btAdapter.bondedDevices }.getOrNull()?.forEach { device ->
                val name = runCatching { device.name }.getOrNull() ?: device.address
                onPeerDiscovered(
                    NearbyPeer(
                        deviceAddress = device.address,
                        offChatId = null,
                        displayName = name,
                        transport = TransportType.BLUETOOTH_RFCOMM,
                        signalStrengthDbm = null,
                        connectionState = DiscoveryConnectionState.AVAILABLE
                    )
                )
            }
        }

        // Classic Bluetooth discovery
        runCatching {
            if (btAdapter.isDiscovering) btAdapter.cancelDiscovery()
            btAdapter.startDiscovery()
            onLog("Bluetooth Classic discovery started")
        }.onFailure {
            onLog("Bluetooth discovery failed: ${it.message}")
        }

        // BLE OffChat UUID scan
        val scanner = btAdapter.bluetoothLeScanner
        if (scanner != null && !isBleScanning) {
            val filter = ScanFilter.Builder()
                .setServiceUuid(ParcelUuid(OFFCHAT_SERVICE_UUID))
                .build()
            val settings = ScanSettings.Builder()
                .setScanMode(ScanSettings.SCAN_MODE_BALANCED)
                .build()
            runCatching {
                scanner.startScan(listOf(filter), settings, bleScanCallback)
                isBleScanning = true
            }
        }

        startBleAdvertising()
    }

    @SuppressLint("MissingPermission")
    fun stopDiscovery() {
        val btAdapter = adapter ?: return
        if (PermissionHelper.hasBluetoothScanPermission(context)) {
            runCatching {
                if (btAdapter.isDiscovering) btAdapter.cancelDiscovery()
            }
            if (isBleScanning) {
                runCatching { btAdapter.bluetoothLeScanner?.stopScan(bleScanCallback) }
                isBleScanning = false
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun startBleAdvertising() {
        val btAdapter = adapter ?: return
        if (!btAdapter.isEnabled || !PermissionHelper.hasBluetoothAdvertisePermission(context)) return
        if (isAdvertising) return
        val advertiser = btAdapter.bluetoothLeAdvertiser ?: return
        val settings = AdvertiseSettings.Builder()
            .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_BALANCED)
            .setConnectable(true)
            .setTimeout(0)
            .build()
        val data = AdvertiseData.Builder()
            .setIncludeDeviceName(true)
            .addServiceUuid(ParcelUuid(OFFCHAT_SERVICE_UUID))
            .build()
        runCatching {
            advertiser.startAdvertising(settings, data, bleAdvertiseCallback)
        }
    }

    @SuppressLint("MissingPermission")
    fun stopBleAdvertising() {
        if (!isAdvertising) return
        if (PermissionHelper.hasBluetoothAdvertisePermission(context)) {
            runCatching { adapter?.bluetoothLeAdvertiser?.stopAdvertising(bleAdvertiseCallback) }
        }
        isAdvertising = false
    }

    @SuppressLint("MissingPermission")
    fun connectToDevice(deviceAddress: String, displayName: String) {
        val btAdapter = adapter
        if (btAdapter == null || !btAdapter.isEnabled) {
            onLog("Cannot connect: Bluetooth is off")
            return
        }
        if (!PermissionHelper.hasBluetoothConnectPermission(context)) {
            onLog("Bluetooth connect permission required")
            return
        }

        scope.launch(Dispatchers.IO) {
            var socket: BluetoothSocket? = null
            try {
                if (PermissionHelper.hasBluetoothScanPermission(context) && btAdapter.isDiscovering) {
                    btAdapter.cancelDiscovery()
                }
                val device = btAdapter.getRemoteDevice(deviceAddress)
                socket = device.createRfcommSocketToServiceRecord(OFFCHAT_SERVICE_UUID)
                onLog("Connecting Bluetooth RFCOMM to $displayName...")
                socket.connect()
                onLog("Bluetooth RFCOMM socket established with $displayName")
                onSocketConnected(
                    deviceAddress,
                    displayName,
                    TransportType.BLUETOOTH_RFCOMM,
                    socket.inputStream,
                    socket.outputStream
                ) {
                    runCatching { socket.close() }
                }
            } catch (e: Exception) {
                runCatching { socket?.close() }
                onLog("Bluetooth connection to $displayName failed: ${e.message ?: "Peer unreachable"}")
            }
        }
    }

    companion object {
        private const val TAG = "BluetoothMeshTransport"
        private const val SERVICE_NAME = "OffChatMesh"
        val OFFCHAT_SERVICE_UUID: UUID = UUID.fromString("e8f1c3a0-7b2d-4c9e-9a11-0ff0c4a70001")
    }
}
