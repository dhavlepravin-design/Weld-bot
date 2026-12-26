package com.example.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.Build
import android.os.ParcelUuid
import com.example.model.BleConnectionState
import com.example.model.ScannedBleDevice
import com.example.protocol.AsciiLineBuffer
import com.example.protocol.WelderProtocol
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap

@SuppressLint("MissingPermission")
class NordicUartBleManager(
    private val context: Context,
) {
    private val bluetoothManager: BluetoothManager? =
        context.getSystemService(BluetoothManager::class.java)
    private val bluetoothAdapter: BluetoothAdapter?
        get() = bluetoothManager?.adapter

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val writeMutex = Mutex()
    private val lineBuffer = AsciiLineBuffer()
    private val discoveredMap = ConcurrentHashMap<String, ScannedBleDevice>()

    private var scanner: BluetoothLeScanner? = null
    private var gatt: BluetoothGatt? = null
    private var rxWriteCharacteristic: BluetoothGattCharacteristic? = null
    private var txNotifyCharacteristic: BluetoothGattCharacteristic? = null
    private var pendingWriteDeferred: CompletableDeferred<Int>? = null
    private var pendingDescriptorDeferred: CompletableDeferred<Int>? = null

    private val _connectionState = MutableStateFlow(BleConnectionState.DISCONNECTED)
    val connectionState: StateFlow<BleConnectionState> = _connectionState.asStateFlow()

    private val _devices = MutableStateFlow<List<ScannedBleDevice>>(emptyList())
    val devices: StateFlow<List<ScannedBleDevice>> = _devices.asStateFlow()

    private val _connectedDeviceName = MutableStateFlow<String?>(null)
    val connectedDeviceName: StateFlow<String?> = _connectedDeviceName.asStateFlow()

    private val _connectedAddress = MutableStateFlow<String?>(null)
    val connectedAddress: StateFlow<String?> = _connectedAddress.asStateFlow()

    private val _negotiatedMtu = MutableStateFlow(WelderProtocol.DEFAULT_ATT_MTU)
    val negotiatedMtu: StateFlow<Int> = _negotiatedMtu.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _incomingLines = MutableSharedFlow<String>(extraBufferCapacity = 64)
    val incomingLines: SharedFlow<String> = _incomingLines.asSharedFlow()

    private val _errorEvents = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val errorEvents: SharedFlow<String> = _errorEvents.asSharedFlow()

    private var filterTargetOnly = true

    fun isBluetoothAvailable(): Boolean = bluetoothAdapter != null

    fun isBluetoothEnabled(): Boolean = bluetoothAdapter?.isEnabled == true

    fun startScan(targetOnly: Boolean) {
        val adapter = bluetoothAdapter
        if (adapter == null) {
            _errorEvents.tryEmit("This device does not support Bluetooth Low Energy.")
            return
        }
        if (!adapter.isEnabled) {
            _errorEvents.tryEmit("Bluetooth is turned off. Turn on Bluetooth and try scanning again.")
            return
        }

        stopScan()
        filterTargetOnly = targetOnly
        discoveredMap.clear()
        _devices.value = emptyList()

        val leScanner = adapter.bluetoothLeScanner
        if (leScanner == null) {
            _errorEvents.tryEmit("Bluetooth scanner is unavailable. Toggle Bluetooth off and back on.")
            return
        }
        scanner = leScanner

        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        runCatching {
            leScanner.startScan(null, settings, scanCallback)
            _isScanning.value = true
            if (_connectionState.value == BleConnectionState.DISCONNECTED ||
                _connectionState.value == BleConnectionState.ERROR
            ) {
                _connectionState.value = BleConnectionState.SCANNING
            }
            scope.launch {
                delay(SCAN_TIMEOUT_MS)
                if (_isScanning.value) {
                    stopScan()
                }
            }
        }.onFailure { err ->
            _isScanning.value = false
            _errorEvents.tryEmit("Could not start Bluetooth scan: ${err.localizedMessage ?: "permission denied"}")
        }
    }

    fun stopScan() {
        val leScanner = scanner
        if (_isScanning.value && leScanner != null) {
            runCatching { leScanner.stopScan(scanCallback) }
        }
        _isScanning.value = false
        if (_connectionState.value == BleConnectionState.SCANNING) {
            _connectionState.value = BleConnectionState.DISCONNECTED
        }
    }

    fun connect(address: String) {
        val adapter = bluetoothAdapter ?: run {
            _errorEvents.tryEmit("Bluetooth is not available on this device.")
            return
        }
        if (!adapter.isEnabled) {
            _errorEvents.tryEmit("Turn on Bluetooth before connecting to DoorWelder.")
            return
        }

        stopScan()
        closeGattOnly()
        lineBuffer.clear()

        val device: BluetoothDevice = runCatching { adapter.getRemoteDevice(address) }.getOrElse {
            _connectionState.value = BleConnectionState.ERROR
            _errorEvents.tryEmit("Could not find Bluetooth device address.")
            return
        }

        _connectedAddress.value = address
        _connectedDeviceName.value = discoveredMap[address]?.name ?: device.name ?: "BLE Device"
        _negotiatedMtu.value = WelderProtocol.DEFAULT_ATT_MTU
        _connectionState.value = BleConnectionState.CONNECTING

        gatt = runCatching {
            device.connectGatt(context, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
        }.getOrElse { err ->
            _connectionState.value = BleConnectionState.ERROR
            _errorEvents.tryEmit("Failed to start connection: ${err.localizedMessage ?: "unknown error"}")
            null
        }
    }

    fun disconnect() {
        stopScan()
        val currentGatt = gatt
        if (currentGatt != null) {
            runCatching { currentGatt.disconnect() }
        }
        closeGattOnly()
        _connectionState.value = BleConnectionState.DISCONNECTED
        _connectedDeviceName.value = null
        _connectedAddress.value = null
        _negotiatedMtu.value = WelderProtocol.DEFAULT_ATT_MTU
        lineBuffer.clear()
    }

    /** Writes a complete ASCII command (chunked cleanly for negotiated MTU). */
    suspend fun sendCommand(command: String): Boolean = writeMutex.withLock {
        val activeGatt = gatt
        val writeChar = rxWriteCharacteristic
        if (activeGatt == null || writeChar == null || _connectionState.value != BleConnectionState.READY) {
            _errorEvents.tryEmit("Not connected to DoorWelder.")
            return@withLock false
        }

        val normalized = if (command.endsWith('\n')) command else "$command\n"
        val payload = normalized.toByteArray(Charsets.US_ASCII)
        val chunks = WelderProtocol.chunkPayload(payload, _negotiatedMtu.value)

        for (chunk in chunks) {
            val status = writeSingleChunk(activeGatt, writeChar, chunk)
            if (status != BluetoothGatt.GATT_SUCCESS) {
                _errorEvents.tryEmit("Failed to send command over Bluetooth (status $status).")
                return@withLock false
            }
        }
        true
    }

    /** Highest-priority stop path: bypasses queued lock wait briefly and attempts immediate STOP write. */
    suspend fun sendEmergencyStop(): Boolean {
        val activeGatt = gatt
        val writeChar = rxWriteCharacteristic
        if (activeGatt == null || writeChar == null) {
            return false
        }
        // Cancel any stuck write deferral so STOP gets the radio immediately.
        pendingWriteDeferred?.complete(BluetoothGatt.GATT_FAILURE)
        val payload = WelderProtocol.stop().toByteArray(Charsets.US_ASCII)
        val status = writeSingleChunk(activeGatt, writeChar, payload)
        return status == BluetoothGatt.GATT_SUCCESS
    }

    private suspend fun writeSingleChunk(
        activeGatt: BluetoothGatt,
        characteristic: BluetoothGattCharacteristic,
        chunk: ByteArray,
    ): Int {
        val deferred = CompletableDeferred<Int>()
        pendingWriteDeferred = deferred

        val writeType = if (
            (characteristic.properties and BluetoothGattCharacteristic.PROPERTY_WRITE) != 0
        ) {
            BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
        } else {
            BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
        }

        val initiated = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            activeGatt.writeCharacteristic(characteristic, chunk, writeType) == BluetoothGatt.GATT_SUCCESS
        } else {
            @Suppress("DEPRECATION")
            characteristic.writeType = writeType
            @Suppress("DEPRECATION")
            characteristic.value = chunk
            @Suppress("DEPRECATION")
            activeGatt.writeCharacteristic(characteristic)
        }

        if (!initiated) {
            pendingWriteDeferred = null
            return BluetoothGatt.GATT_FAILURE
        }

        val result = withTimeoutOrNull(WRITE_TIMEOUT_MS) { deferred.await() }
        pendingWriteDeferred = null
        return result ?: BluetoothGatt.GATT_FAILURE
    }

    private suspend fun enableNotifications(
        activeGatt: BluetoothGatt,
        notifyChar: BluetoothGattCharacteristic,
    ): Boolean {
        val localOk = activeGatt.setCharacteristicNotification(notifyChar, true)
        if (!localOk) return false

        val cccd = notifyChar.getDescriptor(WelderProtocol.CCCD_UUID) ?: return true
        val deferred = CompletableDeferred<Int>()
        pendingDescriptorDeferred = deferred

        val initiated = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            activeGatt.writeDescriptor(cccd, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE) ==
                BluetoothGatt.GATT_SUCCESS
        } else {
            @Suppress("DEPRECATION")
            cccd.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
            @Suppress("DEPRECATION")
            activeGatt.writeDescriptor(cccd)
        }

        if (!initiated) {
            pendingDescriptorDeferred = null
            return false
        }

        val status = withTimeoutOrNull(WRITE_TIMEOUT_MS) { deferred.await() }
        pendingDescriptorDeferred = null
        return status == BluetoothGatt.GATT_SUCCESS
    }

    private fun closeGattOnly() {
        pendingWriteDeferred?.cancel()
        pendingDescriptorDeferred?.cancel()
        pendingWriteDeferred = null
        pendingDescriptorDeferred = null
        rxWriteCharacteristic = null
        txNotifyCharacteristic = null
        val old = gatt
        gatt = null
        if (old != null) {
            runCatching { old.close() }
        }
    }

    fun release() {
        disconnect()
        scope.cancel()
    }

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val device = result.device ?: return
            val address = device.address ?: return
            val advertisedName = result.scanRecord?.deviceName ?: device.name ?: "Unnamed Device"
            val hasNus = result.scanRecord?.serviceUuids?.contains(ParcelUuid(WelderProtocol.NUS_SERVICE_UUID)) == true
            val isTarget = advertisedName.contains(WelderProtocol.TARGET_DEVICE_NAME, ignoreCase = true) || hasNus

            if (filterTargetOnly && !isTarget) return

            discoveredMap[address] = ScannedBleDevice(
                address = address,
                name = advertisedName,
                rssi = result.rssi,
                isTargetDevice = isTarget,
                hasNusService = hasNus,
            )

            _devices.value = discoveredMap.values.sortedWith(
                compareByDescending<ScannedBleDevice> { it.isTargetDevice }
                    .thenByDescending { it.hasNusService }
                    .thenByDescending { it.rssi },
            )
        }

        override fun onScanFailed(errorCode: Int) {
            _isScanning.value = false
            _connectionState.value = BleConnectionState.ERROR
            _errorEvents.tryEmit("Bluetooth scan failed (code $errorCode). Ensure Bluetooth is enabled.")
        }
    }

    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS && newState == BluetoothProfile.STATE_DISCONNECTED) {
                closeGattOnly()
                _connectionState.value = BleConnectionState.DISCONNECTED
                _connectedDeviceName.value = null
                _connectedAddress.value = null
                _errorEvents.tryEmit("Disconnected from DoorWelder (BLE status $status).")
                return
            }

            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> {
                    _connectionState.value = BleConnectionState.NEGOTIATING_MTU
                    val requested = runCatching { gatt.requestMtu(WelderProtocol.REQUESTED_MTU) }.getOrDefault(false)
                    if (!requested) {
                        _connectionState.value = BleConnectionState.DISCOVERING
                        runCatching { gatt.discoverServices() }
                    }
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    closeGattOnly()
                    _connectionState.value = BleConnectionState.DISCONNECTED
                    _connectedDeviceName.value = null
                    _connectedAddress.value = null
                }
            }
        }

        override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) {
            if (status == BluetoothGatt.GATT_SUCCESS && mtu >= WelderProtocol.DEFAULT_ATT_MTU) {
                _negotiatedMtu.value = mtu
            } else {
                _negotiatedMtu.value = WelderProtocol.DEFAULT_ATT_MTU
            }
            _connectionState.value = BleConnectionState.DISCOVERING
            runCatching { gatt.discoverServices() }
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                _connectionState.value = BleConnectionState.ERROR
                _errorEvents.tryEmit("Could not discover machine services (status $status).")
                return
            }

            val nusService = gatt.getService(WelderProtocol.NUS_SERVICE_UUID)
            if (nusService == null) {
                _connectionState.value = BleConnectionState.ERROR
                _errorEvents.tryEmit(
                    "Connected device does not have the Nordic UART welding service (6E400001). Check that you picked DoorWelder.",
                )
                return
            }

            val writeChar = nusService.getCharacteristic(WelderProtocol.NUS_RX_WRITE_UUID)
            val notifyChar = nusService.getCharacteristic(WelderProtocol.NUS_TX_NOTIFY_UUID)
            if (writeChar == null || notifyChar == null) {
                _connectionState.value = BleConnectionState.ERROR
                _errorEvents.tryEmit("DoorWelder UART characteristics (6E400002 / 6E400003) are missing.")
                return
            }

            rxWriteCharacteristic = writeChar
            txNotifyCharacteristic = notifyChar

            scope.launch {
                val enabled = enableNotifications(gatt, notifyChar)
                if (!enabled) {
                    _connectionState.value = BleConnectionState.ERROR
                    _errorEvents.tryEmit("Failed to subscribe to replies from DoorWelder.")
                    return@launch
                }
                _connectionState.value = BleConnectionState.READY
                delay(150)
                sendCommand(WelderProtocol.status())
            }
        }

        override fun onCharacteristicWrite(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int,
        ) {
            pendingWriteDeferred?.complete(status)
        }

        override fun onDescriptorWrite(
            gatt: BluetoothGatt,
            descriptor: BluetoothGattDescriptor,
            status: Int,
        ) {
            pendingDescriptorDeferred?.complete(status)
        }

        @Deprecated("Deprecated in Java for API 33+")
        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
        ) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU &&
                characteristic.uuid == WelderProtocol.NUS_TX_NOTIFY_UUID
            ) {
                @Suppress("DEPRECATION")
                val value = characteristic.value ?: return
                handleIncomingBytes(value)
            }
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
        ) {
            if (characteristic.uuid == WelderProtocol.NUS_TX_NOTIFY_UUID) {
                handleIncomingBytes(value)
            }
        }

        private fun handleIncomingBytes(bytes: ByteArray) {
            val completeLines = lineBuffer.append(bytes)
            for (line in completeLines) {
                _incomingLines.tryEmit(line)
            }
        }
    }

    companion object {
        private const val SCAN_TIMEOUT_MS = 12_000L
        private const val WRITE_TIMEOUT_MS = 4_000L
    }
}
