package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ble.NordicUartBleManager
import com.example.data.DoorDesignEntity
import com.example.data.DoorDesignRepository
import com.example.data.DoorWelderDatabase
import com.example.data.MachinePreferencesRepository
import com.example.model.AppDestination
import com.example.model.BleConnectionState
import com.example.model.ConsoleLogEntry
import com.example.model.DimensionUnit
import com.example.model.DoorConfig
import com.example.model.FoldCombination
import com.example.model.FoldType
import com.example.model.LogDirection
import com.example.model.MachineStatusFlags
import com.example.model.RunPhase
import com.example.model.ScannedBleDevice
import com.example.model.SectionConfig
import com.example.protocol.WelderProtocol
import com.example.protocol.WelderReply
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

data class WelderUiState(
    val currentDestination: AppDestination = AppDestination.CONNECT,
    val connectionState: BleConnectionState = BleConnectionState.DISCONNECTED,
    val isScanning: Boolean = false,
    val filterTargetOnly: Boolean = true,
    val discoveredDevices: List<ScannedBleDevice> = emptyList(),
    val connectedDeviceName: String? = null,
    val connectedAddress: String? = null,
    val negotiatedMtu: Int = WelderProtocol.DEFAULT_ATT_MTU,
    val bluetoothEnabled: Boolean = true,
    val bluetoothAvailable: Boolean = true,
    val permissionsGranted: Boolean = false,
    val isBusy: Boolean = false,
    val activeCommandLabel: String? = null,
    val runPhase: RunPhase = RunPhase.IDLE,
    val machineFlags: MachineStatusFlags = MachineStatusFlags(),
    val currentSeam: Int = 0,
    val totalSeams: Int = 4,
    val completedSeams: Set<Int> = emptySet(),
    val lastReplyText: String? = null,
    val errorMessage: String? = null,
    val infoBanner: String? = null,
    val jogStepMm: Int = 10,
    val calXStepsPerMm: Double = 80.0,
    val unit: DimensionUnit = DimensionUnit.MM,
    val doorConfig: DoorConfig = DoorConfig(),
    val lastSentJobSignature: String? = null,
    val dryRunVerifiedForSignature: String? = null,
    val savedDesigns: List<DoorDesignEntity> = emptyList(),
    val consoleLog: List<ConsoleLogEntry> = emptyList(),
) {
    val isConnectedReady: Boolean get() = connectionState == BleConnectionState.READY
    val motionEnabled: Boolean get() = isConnectedReady && !isBusy
    val jobMatchesCurrentConfig: Boolean
        get() = lastSentJobSignature == doorConfig.jobSignature() && machineFlags.jobLoaded
    val isDryRunVerified: Boolean
        get() = dryRunVerifiedForSignature == doorConfig.jobSignature() && machineFlags.dryRunDone
    val canStartWeld: Boolean
        get() = isConnectedReady && !isBusy && isDryRunVerified && doorConfig.validationError == null
    val canDryRun: Boolean
        get() = isConnectedReady && !isBusy && doorConfig.validationError == null &&
            (machineFlags.jobLoaded || lastSentJobSignature == null)
}

class WelderViewModel(application: Application) : AndroidViewModel(application) {

    private val bleManager = NordicUartBleManager(application.applicationContext)
    private val designRepository = DoorDesignRepository(
        DoorWelderDatabase.getInstance(application.applicationContext).doorDesignDao(),
    )
    private val prefsRepository = MachinePreferencesRepository(application.applicationContext)

    private val _state = MutableStateFlow(
        WelderUiState(
            bluetoothAvailable = bleManager.isBluetoothAvailable(),
            bluetoothEnabled = bleManager.isBluetoothEnabled(),
        ),
    )

    val uiState: StateFlow<WelderUiState> = combine(
        _state,
        designRepository.savedDesigns,
        prefsRepository.preferences,
    ) { local, designs, prefs ->
        local.copy(
            savedDesigns = designs,
            unit = prefs.unit,
            filterTargetOnly = prefs.filterTargetOnly,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = _state.value,
    )

    private val logSeq = AtomicLong(1L)
    private val timeFormatter = SimpleDateFormat("HH:mm:ss", Locale.US)
    private var pendingCommandKind: PendingCommand? = null
    private var watchdogJob: Job? = null

    private enum class PendingCommand(val timeoutMs: Long) {
        HOME(120_000L),
        JOG(45_000L),
        ORIGIN(15_000L),
        JOB(20_000L),
        DRY(240_000L),
        WELD(600_000L),
        SPEED(15_000L),
        STITCH(15_000L),
        CAL(15_000L),
        STATUS(10_000L),
    }

    init {
        viewModelScope.launch {
            prefsRepository.preferences.collect { prefs ->
                _state.update { current ->
                    if (current.calXStepsPerMm == 80.0 && prefs.calXStepsPerMm != 80.0) {
                        current.copy(calXStepsPerMm = prefs.calXStepsPerMm)
                    } else {
                        current
                    }
                }
            }
        }

        viewModelScope.launch {
            bleManager.connectionState.collect { connState ->
                _state.update { current ->
                    val disconnected = connState == BleConnectionState.DISCONNECTED ||
                        connState == BleConnectionState.ERROR
                    current.copy(
                        connectionState = connState,
                        isBusy = if (disconnected) false else current.isBusy,
                        activeCommandLabel = if (disconnected) null else current.activeCommandLabel,
                        runPhase = if (disconnected) RunPhase.IDLE else current.runPhase,
                        machineFlags = if (disconnected) MachineStatusFlags() else current.machineFlags,
                        dryRunVerifiedForSignature = if (disconnected) null else current.dryRunVerifiedForSignature,
                    )
                }
                if (connState == BleConnectionState.READY) {
                    appendLog(LogDirection.SYS, "Connected & Nordic UART ready (MTU ${bleManager.negotiatedMtu.value})")
                }
            }
        }

        viewModelScope.launch {
            bleManager.isScanning.collect { scanning ->
                _state.update { it.copy(isScanning = scanning) }
            }
        }

        viewModelScope.launch {
            bleManager.devices.collect { devices ->
                _state.update { it.copy(discoveredDevices = devices) }
            }
        }

        viewModelScope.launch {
            bleManager.connectedDeviceName.collect { name ->
                _state.update { it.copy(connectedDeviceName = name) }
            }
        }

        viewModelScope.launch {
            bleManager.connectedAddress.collect { addr ->
                _state.update { it.copy(connectedAddress = addr) }
            }
        }

        viewModelScope.launch {
            bleManager.negotiatedMtu.collect { mtu ->
                _state.update { it.copy(negotiatedMtu = mtu) }
            }
        }

        viewModelScope.launch {
            bleManager.incomingLines.collect { line ->
                handleIncomingLine(line)
            }
        }

        viewModelScope.launch {
            bleManager.errorEvents.collect { err ->
                appendLog(LogDirection.ERR, err)
                cancelWatchdog()
                pendingCommandKind = null
                _state.update {
                    it.copy(
                        errorMessage = err,
                        isBusy = false,
                        activeCommandLabel = null,
                    )
                }
            }
        }
    }

    fun navigateTo(destination: AppDestination) {
        _state.update { it.copy(currentDestination = destination) }
    }

    fun refreshBluetoothEnvironment(permissionsGranted: Boolean) {
        _state.update {
            it.copy(
                bluetoothAvailable = bleManager.isBluetoothAvailable(),
                bluetoothEnabled = bleManager.isBluetoothEnabled(),
                permissionsGranted = permissionsGranted,
            )
        }
    }

    fun setFilterTargetOnly(targetOnly: Boolean) {
        viewModelScope.launch { prefsRepository.setFilterTargetOnly(targetOnly) }
    }

    fun startScan() {
        val current = _state.value
        if (!current.bluetoothAvailable) {
            _state.update { it.copy(errorMessage = "This device does not support Bluetooth Low Energy.") }
            return
        }
        val enabled = bleManager.isBluetoothEnabled()
        _state.update { it.copy(bluetoothEnabled = enabled, errorMessage = null) }
        if (!enabled) {
            _state.update { it.copy(errorMessage = "Bluetooth is turned off. Enable Bluetooth to scan for DoorWelder.") }
            return
        }
        val targetOnly = uiState.value.filterTargetOnly
        appendLog(LogDirection.SYS, if (targetOnly) "Scanning for DoorWelder..." else "Scanning for all BLE devices...")
        bleManager.startScan(targetOnly = targetOnly)
    }

    fun stopScan() {
        bleManager.stopScan()
        appendLog(LogDirection.SYS, "Scan stopped")
    }

    fun connectToDevice(device: ScannedBleDevice) {
        _state.update { it.copy(errorMessage = null, infoBanner = "Connecting to ${device.name}...") }
        appendLog(LogDirection.SYS, "Connecting to ${device.name} (${device.address})")
        bleManager.connect(device.address)
    }

    fun disconnect() {
        cancelWatchdog()
        pendingCommandKind = null
        bleManager.disconnect()
        appendLog(LogDirection.SYS, "Disconnected")
        _state.update {
            it.copy(
                isBusy = false,
                activeCommandLabel = null,
                runPhase = RunPhase.IDLE,
                currentSeam = 0,
                completedSeams = emptySet(),
                infoBanner = "Disconnected from welder.",
            )
        }
    }

    fun clearError() {
        _state.update { it.copy(errorMessage = null) }
    }

    fun clearInfo() {
        _state.update { it.copy(infoBanner = null) }
    }

    fun clearConsole() {
        _state.update { it.copy(consoleLog = emptyList()) }
    }

    fun setJogStep(stepMm: Int) {
        _state.update { it.copy(jogStepMm = stepMm) }
    }

    fun setUnit(unit: DimensionUnit) {
        viewModelScope.launch { prefsRepository.setUnit(unit) }
    }

    fun updateDoorHeightMm(heightMm: Double) {
        updateDoorConfig(resetDryRun = true) { it.copy(heightMm = heightMm) }
    }

    fun updateDoorWidthMm(widthMm: Double) {
        updateDoorConfig(resetDryRun = true) { it.copy(widthMm = widthMm) }
    }

    fun selectFoldCombination(combo: FoldCombination) {
        updateDoorConfig(resetDryRun = true) { it.applyCombination(combo) }
    }

    fun updateSection(sectionId: String, frontFold: FoldType, reverseFold: FoldType, widthMm: Double) {
        updateDoorConfig(resetDryRun = true) { cfg ->
            val updater: (SectionConfig) -> SectionConfig = { s ->
                s.copy(frontFold = frontFold, reverseFold = reverseFold, widthMm = widthMm)
            }
            when (sectionId) {
                "left_stile" -> cfg.copy(combination = FoldCombination.CUSTOM, leftStile = updater(cfg.leftStile))
                "right_stile" -> cfg.copy(combination = FoldCombination.CUSTOM, rightStile = updater(cfg.rightStile))
                "top_rail" -> cfg.copy(combination = FoldCombination.CUSTOM, topRail = updater(cfg.topRail))
                "bottom_rail" -> cfg.copy(combination = FoldCombination.CUSTOM, bottomRail = updater(cfg.bottomRail))
                "centre" -> cfg.copy(centreSection = updater(cfg.centreSection))
                else -> cfg
            }
        }
    }

    fun applyStileWidthAndFoldToBoth(frontFold: FoldType, reverseFold: FoldType, widthMm: Double) {
        updateDoorConfig(resetDryRun = true) { cfg ->
            cfg.copy(
                leftStile = cfg.leftStile.copy(frontFold = frontFold, reverseFold = reverseFold, widthMm = widthMm),
                rightStile = cfg.rightStile.copy(frontFold = frontFold, reverseFold = reverseFold, widthMm = widthMm),
            )
        }
    }

    fun applyRailWidthAndFoldToBoth(frontFold: FoldType, reverseFold: FoldType, widthMm: Double) {
        updateDoorConfig(resetDryRun = true) { cfg ->
            cfg.copy(
                topRail = cfg.topRail.copy(frontFold = frontFold, reverseFold = reverseFold, widthMm = widthMm),
                bottomRail = cfg.bottomRail.copy(frontFold = frontFold, reverseFold = reverseFold, widthMm = widthMm),
            )
        }
    }

    fun setCentreEnabled(enabled: Boolean) {
        updateDoorConfig(resetDryRun = true) { cfg ->
            cfg.copy(centreEnabled = enabled)
        }
    }

    fun setCentreWidthMm(widthMm: Double) {
        updateDoorConfig(resetDryRun = true) { cfg ->
            cfg.copy(centreSection = cfg.centreSection.copy(widthMm = widthMm))
        }
    }

    fun setWeldSpeed(speedMmPerS: Double) {
        val clamped = speedMmPerS.coerceIn(DoorConfig.MIN_SPEED_MM_S, DoorConfig.MAX_SPEED_MM_S)
        updateDoorConfig(resetDryRun = false) { it.copy(weldSpeedMmPerS = clamped) }
    }

    fun setStitch(weldMm: Double, gapMm: Double) {
        updateDoorConfig(resetDryRun = false) {
            it.copy(
                stitchWeldMm = weldMm.coerceAtLeast(0.0),
                stitchGapMm = gapMm.coerceAtLeast(0.0),
            )
        }
    }

    fun setCalXStepsPerMm(steps: Double) {
        _state.update { it.copy(calXStepsPerMm = steps) }
    }

    private fun updateDoorConfig(resetDryRun: Boolean, transform: (DoorConfig) -> DoorConfig) {
        _state.update { current ->
            val updated = transform(current.doorConfig)
            val changedJob = updated.jobSignature() != current.doorConfig.jobSignature()
            current.copy(
                doorConfig = updated,
                totalSeams = updated.totalSeams,
                dryRunVerifiedForSignature = if (resetDryRun && changedJob) null else current.dryRunVerifiedForSignature,
                currentSeam = if (resetDryRun && changedJob) 0 else current.currentSeam,
                completedSeams = if (resetDryRun && changedJob) emptySet() else current.completedSeams,
            )
        }
    }

    fun saveCurrentDesign(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) {
            _state.update { it.copy(errorMessage = "Enter a design name before saving.") }
            return
        }
        val config = _state.value.doorConfig
        viewModelScope.launch {
            designRepository.saveDesign(trimmed, config)
            _state.update { it.copy(infoBanner = "Saved design \"$trimmed\".") }
        }
    }

    fun loadDesign(entity: DoorDesignEntity) {
        val loaded = entity.toDoorConfig()
        _state.update {
            it.copy(
                doorConfig = loaded,
                totalSeams = loaded.totalSeams,
                dryRunVerifiedForSignature = null,
                currentSeam = 0,
                completedSeams = emptySet(),
                infoBanner = "Loaded \"${entity.name}\". Send job to welder before running.",
            )
        }
    }

    fun deleteDesign(id: Long) {
        viewModelScope.launch {
            designRepository.deleteDesign(id)
            _state.update { it.copy(infoBanner = "Deleted saved design.") }
        }
    }

    // ---------------- Machine Commands ----------------

    fun sendHome() {
        dispatchCommand(WelderProtocol.home(), PendingCommand.HOME, RunPhase.HOMING, "Homing axes...")
    }

    fun sendJog(axis: Char, deltaMm: Double) {
        val cmd = if (axis.uppercaseChar() == 'X') {
            WelderProtocol.jogX(deltaMm)
        } else {
            WelderProtocol.jogY(deltaMm)
        }
        val sign = if (deltaMm >= 0) "+" else ""
        dispatchCommand(cmd, PendingCommand.JOG, RunPhase.JOGGING, "Jogging ${axis.uppercaseChar()} $sign${WelderProtocol.formatNumber(deltaMm)} mm")
    }

    fun sendOrigin() {
        dispatchCommand(WelderProtocol.origin(), PendingCommand.ORIGIN, RunPhase.SETTING_ORIGIN, "Saving origin...")
    }

    fun sendJob() {
        val cfg = _state.value.doorConfig
        val validation = cfg.validationError
        if (validation != null) {
            _state.update { it.copy(errorMessage = validation) }
            return
        }
        _state.update {
            it.copy(
                lastSentJobSignature = cfg.jobSignature(),
                dryRunVerifiedForSignature = null,
                totalSeams = cfg.totalSeams,
                currentSeam = 0,
                completedSeams = emptySet(),
            )
        }
        dispatchCommand(WelderProtocol.jobFromConfig(cfg), PendingCommand.JOB, RunPhase.SENDING_JOB, "Sending door job...")
    }

    fun sendDryRun() {
        val cfg = _state.value.doorConfig
        if (cfg.validationError != null) {
            _state.update { it.copy(errorMessage = cfg.validationError) }
            return
        }
        _state.update {
            it.copy(
                currentSeam = 0,
                totalSeams = cfg.totalSeams,
                completedSeams = emptySet(),
                dryRunVerifiedForSignature = null,
            )
        }
        dispatchCommand(WelderProtocol.dry(), PendingCommand.DRY, RunPhase.DRY_RUNNING, "Dry run in progress...")
    }

    fun sendStartWeld() {
        val s = _state.value
        if (!s.canStartWeld) {
            _state.update { it.copy(errorMessage = "Complete a successful Dry Run for this door before starting a weld.") }
            return
        }
        _state.update {
            it.copy(
                currentSeam = 0,
                totalSeams = s.doorConfig.totalSeams,
                completedSeams = emptySet(),
            )
        }
        dispatchCommand(WelderProtocol.start(), PendingCommand.WELD, RunPhase.WELDING, "Welding in progress...")
    }

    fun sendSpeed() {
        val speed = _state.value.doorConfig.weldSpeedMmPerS
        dispatchCommand(
            WelderProtocol.speed(speed),
            PendingCommand.SPEED,
            RunPhase.CONFIGURING,
            "Setting speed to ${WelderProtocol.formatNumber(speed)} mm/s",
        )
    }

    fun sendStitch() {
        val cfg = _state.value.doorConfig
        val msg = if (cfg.isContinuousWeld) {
            "Setting continuous weld (0,0)"
        } else {
            "Setting stitch ${WelderProtocol.formatNumber(cfg.stitchWeldMm)} / ${WelderProtocol.formatNumber(cfg.stitchGapMm)} mm"
        }
        dispatchCommand(
            WelderProtocol.stitch(cfg.stitchWeldMm, cfg.stitchGapMm),
            PendingCommand.STITCH,
            RunPhase.CONFIGURING,
            msg,
        )
    }

    fun sendCalibrationX(stepsPerMm: Double) {
        if (stepsPerMm <= 0.0 || stepsPerMm > 10_000.0) {
            _state.update { it.copy(errorMessage = "Enter a valid X calibration between 0.1 and 10000 steps/mm.") }
            return
        }
        viewModelScope.launch { prefsRepository.setCalXStepsPerMm(stepsPerMm) }
        _state.update { it.copy(calXStepsPerMm = stepsPerMm) }
        dispatchCommand(
            WelderProtocol.calX(stepsPerMm),
            PendingCommand.CAL,
            RunPhase.CONFIGURING,
            "Sending X calibration...",
        )
    }

    fun sendStatus() {
        dispatchCommand(WelderProtocol.status(), PendingCommand.STATUS, _state.value.runPhase, "Checking status...")
    }

    fun sendEmergencyStop() {
        cancelWatchdog()
        pendingCommandKind = null
        appendLog(LogDirection.TX, "STOP")
        _state.update {
            it.copy(
                errorMessage = null,
                infoBanner = if (it.isConnectedReady) "STOP sent to machine." else "Not connected — machine cannot receive STOP over Bluetooth.",
                activeCommandLabel = if (it.isConnectedReady) "Stopping..." else null,
                runPhase = if (it.isConnectedReady) RunPhase.STOPPED else it.runPhase,
                dryRunVerifiedForSignature = null,
                isBusy = false,
            )
        }
        if (bleManager.connectionState.value == BleConnectionState.READY) {
            viewModelScope.launch {
                val ok = bleManager.sendEmergencyStop()
                if (!ok) {
                    appendLog(LogDirection.ERR, "STOP command could not be confirmed by Bluetooth stack.")
                }
            }
        }
    }

    private fun dispatchCommand(
        command: String,
        kind: PendingCommand,
        phase: RunPhase,
        label: String,
    ) {
        val current = _state.value
        if (!current.isConnectedReady) {
            _state.update { it.copy(errorMessage = "Connect to DoorWelder before sending commands.") }
            return
        }
        if (current.isBusy && kind != PendingCommand.STATUS) {
            _state.update { it.copy(errorMessage = "Machine is busy. Wait for the current operation or press STOP.") }
            return
        }

        val cleanDisplay = command.trim()
        pendingCommandKind = kind
        _state.update {
            it.copy(
                isBusy = true,
                activeCommandLabel = label,
                runPhase = phase,
                errorMessage = null,
            )
        }
        appendLog(LogDirection.TX, cleanDisplay)
        startWatchdog(kind)

        viewModelScope.launch {
            val sent = bleManager.sendCommand(command)
            if (!sent) {
                cancelWatchdog()
                pendingCommandKind = null
                _state.update {
                    it.copy(
                        isBusy = false,
                        activeCommandLabel = null,
                        runPhase = RunPhase.ERROR,
                    )
                }
            }
        }
    }

    private fun handleIncomingLine(raw: String) {
        appendLog(LogDirection.RX, raw)
        val reply = WelderProtocol.parseReply(raw)
        val activeKind = pendingCommandKind

        when (reply) {
            is WelderReply.Seam -> {
                val finished = if (reply.current > 1) (1 until reply.current).toSet() else emptySet()
                _state.update {
                    it.copy(
                        currentSeam = reply.current,
                        totalSeams = if (reply.total > 0) reply.total else it.totalSeams,
                        completedSeams = it.completedSeams + finished,
                        lastReplyText = raw,
                        activeCommandLabel = "Seam ${reply.current} / ${if (reply.total > 0) reply.total else it.totalSeams}",
                    )
                }
            }

            is WelderReply.Status -> {
                cancelWatchdog()
                if (activeKind == PendingCommand.STATUS) pendingCommandKind = null
                _state.update { current ->
                    val verifiedSig = if (reply.flags.dryRunDone) {
                        current.lastSentJobSignature ?: current.doorConfig.jobSignature()
                    } else {
                        null
                    }
                    current.copy(
                        machineFlags = reply.flags,
                        lastReplyText = raw,
                        isBusy = if (activeKind == PendingCommand.STATUS) false else current.isBusy,
                        activeCommandLabel = if (activeKind == PendingCommand.STATUS) null else current.activeCommandLabel,
                        dryRunVerifiedForSignature = verifiedSig,
                    )
                }
            }

            is WelderReply.Ok -> {
                cancelWatchdog()
                pendingCommandKind = null
                _state.update { current ->
                    val flags = when (activeKind) {
                        PendingCommand.HOME -> current.machineFlags.copy(homed = true)
                        PendingCommand.ORIGIN -> current.machineFlags.copy(originSet = true)
                        PendingCommand.JOB -> current.machineFlags.copy(jobLoaded = true, dryRunDone = false)
                        else -> current.machineFlags
                    }
                    current.copy(
                        isBusy = false,
                        activeCommandLabel = null,
                        runPhase = RunPhase.IDLE,
                        machineFlags = flags,
                        lastReplyText = raw,
                        infoBanner = when (activeKind) {
                            PendingCommand.HOME -> "Machine homed successfully."
                            PendingCommand.ORIGIN -> "Origin saved."
                            PendingCommand.JOB -> "Door job loaded on welder. Ready for Dry Run."
                            PendingCommand.SPEED -> "Weld speed updated."
                            PendingCommand.STITCH -> "Stitch setting updated."
                            PendingCommand.CAL -> "X-axis calibration updated."
                            else -> if (reply.detail.isNotBlank()) reply.detail else "Command acknowledged."
                        },
                    )
                }
            }

            is WelderReply.Done -> {
                cancelWatchdog()
                pendingCommandKind = null
                _state.update { current ->
                    val total = current.totalSeams.coerceAtLeast(current.doorConfig.totalSeams)
                    val allDone = (1..total).toSet()
                    when (activeKind) {
                        PendingCommand.DRY -> current.copy(
                            isBusy = false,
                            activeCommandLabel = null,
                            runPhase = RunPhase.COMPLETED,
                            machineFlags = current.machineFlags.copy(dryRunDone = true, jobLoaded = true),
                            dryRunVerifiedForSignature = current.doorConfig.jobSignature(),
                            currentSeam = total,
                            completedSeams = allDone,
                            lastReplyText = raw,
                            infoBanner = "Dry Run succeeded. START WELD is now unlocked.",
                        )
                        PendingCommand.WELD -> current.copy(
                            isBusy = false,
                            activeCommandLabel = null,
                            runPhase = RunPhase.COMPLETED,
                            currentSeam = total,
                            completedSeams = allDone,
                            lastReplyText = raw,
                            infoBanner = "Weld cycle complete ($total/$total seams).",
                        )
                        PendingCommand.HOME -> current.copy(
                            isBusy = false,
                            activeCommandLabel = null,
                            runPhase = RunPhase.IDLE,
                            machineFlags = current.machineFlags.copy(homed = true),
                            lastReplyText = raw,
                            infoBanner = "Homing complete.",
                        )
                        else -> current.copy(
                            isBusy = false,
                            activeCommandLabel = null,
                            runPhase = RunPhase.COMPLETED,
                            lastReplyText = raw,
                            infoBanner = "Operation complete.",
                        )
                    }
                }
            }

            is WelderReply.Stopped -> {
                cancelWatchdog()
                pendingCommandKind = null
                _state.update { current ->
                    current.copy(
                        isBusy = false,
                        activeCommandLabel = null,
                        runPhase = RunPhase.STOPPED,
                        machineFlags = current.machineFlags.copy(dryRunDone = false),
                        dryRunVerifiedForSignature = null,
                        lastReplyText = raw,
                        infoBanner = "Machine stopped. Re-run Dry Run before welding again.",
                    )
                }
            }

            is WelderReply.Error -> {
                cancelWatchdog()
                pendingCommandKind = null
                _state.update { current ->
                    current.copy(
                        isBusy = false,
                        activeCommandLabel = null,
                        runPhase = RunPhase.ERROR,
                        lastReplyText = raw,
                        errorMessage = reply.plainEnglish,
                    )
                }
            }

            is WelderReply.Unknown -> {
                _state.update { it.copy(lastReplyText = raw) }
            }
        }
    }

    private fun startWatchdog(kind: PendingCommand) {
        cancelWatchdog()
        watchdogJob = viewModelScope.launch {
            delay(kind.timeoutMs)
            if (pendingCommandKind == kind) {
                pendingCommandKind = null
                val msg = "No reply from DoorWelder before timeout. Check machine power and tap Refresh Status."
                appendLog(LogDirection.ERR, msg)
                _state.update {
                    it.copy(
                        isBusy = false,
                        activeCommandLabel = null,
                        runPhase = RunPhase.ERROR,
                        errorMessage = msg,
                    )
                }
            }
        }
    }

    private fun cancelWatchdog() {
        watchdogJob?.cancel()
        watchdogJob = null
    }

    private fun appendLog(direction: LogDirection, message: String) {
        val entry = ConsoleLogEntry(
            id = logSeq.getAndIncrement(),
            timestampLabel = timeFormatter.format(Date()),
            direction = direction,
            message = message,
        )
        _state.update { current ->
            val updated = (current.consoleLog + entry).takeLast(MAX_LOG_ENTRIES)
            current.copy(consoleLog = updated)
        }
    }

    override fun onCleared() {
        super.onCleared()
        cancelWatchdog()
        bleManager.release()
    }

    companion object {
        private const val MAX_LOG_ENTRIES = 120
    }
}
