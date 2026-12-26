package com.example.protocol

import com.example.model.DoorConfig
import com.example.model.MachineStatusFlags
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToInt

object WelderProtocol {
    const val TARGET_DEVICE_NAME = "DoorWelder"

    val NUS_SERVICE_UUID: UUID = UUID.fromString("6E400001-B5A3-F393-E0A9-E50E24DCCA9E")
    val NUS_RX_WRITE_UUID: UUID = UUID.fromString("6E400002-B5A3-F393-E0A9-E50E24DCCA9E")
    val NUS_TX_NOTIFY_UUID: UUID = UUID.fromString("6E400003-B5A3-F393-E0A9-E50E24DCCA9E")
    val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805F9B34FB")

    const val REQUESTED_MTU = 247
    const val DEFAULT_ATT_MTU = 23

    fun formatNumber(value: Double): String {
        val rounded = value.roundToInt()
        return if (abs(value - rounded) < 0.005) {
            rounded.toString()
        } else {
            String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
        }
    }

    fun home(): String = "HOME\n"

    fun jogX(mm: Double): String = "JOG,X,${formatNumber(mm)}\n"

    fun jogY(mm: Double): String = "JOG,Y,${formatNumber(mm)}\n"

    fun origin(): String = "ORIGIN\n"

    fun job(
        lengthMm: Double,
        widthMm: Double,
        stileMm: Double,
        railMm: Double,
        centreMm: Double,
    ): String = "JOB,${formatNumber(lengthMm)},${formatNumber(widthMm)}," +
        "${formatNumber(stileMm)},${formatNumber(railMm)},${formatNumber(centreMm)}\n"

    fun jobFromConfig(config: DoorConfig): String = job(
        lengthMm = config.heightMm,
        widthMm = config.widthMm,
        stileMm = config.effectiveStileMm,
        railMm = config.effectiveRailMm,
        centreMm = config.effectiveCentreMm,
    )

    fun dry(): String = "DRY\n"

    fun start(): String = "START\n"

    fun stop(): String = "STOP\n"

    fun speed(mmPerS: Double): String {
        val clamped = mmPerS.coerceIn(DoorConfig.MIN_SPEED_MM_S, DoorConfig.MAX_SPEED_MM_S)
        return "SPEED,${formatNumber(clamped)}\n"
    }

    fun stitch(weldMm: Double, gapMm: Double): String {
        if (weldMm <= 0.0 && gapMm <= 0.0) return "STITCH,0,0\n"
        return "STITCH,${formatNumber(weldMm.coerceAtLeast(0.0))},${formatNumber(gapMm.coerceAtLeast(0.0))}\n"
    }

    fun calX(stepsPerMm: Double): String = "CAL,X,${formatNumber(stepsPerMm)}\n"

    fun status(): String = "STATUS\n"

    /** Splits an ASCII payload safely to fit negotiated GATT MTU minus 3-byte ATT header. */
    fun chunkPayload(payload: ByteArray, negotiatedMtu: Int): List<ByteArray> {
        val maxChunk = (negotiatedMtu - 3).coerceAtLeast(20)
        if (payload.size <= maxChunk) return listOf(payload)
        val chunks = mutableListOf<ByteArray>()
        var offset = 0
        while (offset < payload.size) {
            val end = (offset + maxChunk).coerceAtMost(payload.size)
            chunks.add(payload.copyOfRange(offset, end))
            offset = end
        }
        return chunks
    }

    private val seamRegex = Regex("""^SEAM\s+(\d+)\s*/\s*(\d+)""", RegexOption.IGNORE_CASE)
    private val statusRegex = Regex("""H([01])\s*O([01])\s*J([01])\s*D([01])""", RegexOption.IGNORE_CASE)

    fun parseReply(rawLine: String): WelderReply {
        val line = rawLine.trim()
        if (line.isEmpty()) return WelderReply.Unknown("")

        if (line.equals("DONE", ignoreCase = true)) {
            return WelderReply.Done(line)
        }
        if (line.equals("STOPPED", ignoreCase = true)) {
            return WelderReply.Stopped(line)
        }

        val seamMatch = seamRegex.find(line)
        if (seamMatch != null) {
            val current = seamMatch.groupValues[1].toIntOrNull() ?: 0
            val total = seamMatch.groupValues[2].toIntOrNull() ?: 0
            return WelderReply.Seam(line, current, total)
        }

        val statusMatch = statusRegex.find(line)
        if (statusMatch != null) {
            val flags = MachineStatusFlags(
                homed = statusMatch.groupValues[1] == "1",
                originSet = statusMatch.groupValues[2] == "1",
                jobLoaded = statusMatch.groupValues[3] == "1",
                dryRunDone = statusMatch.groupValues[4] == "1",
            )
            return WelderReply.Status(line, flags)
        }

        if (line.startsWith("OK", ignoreCase = true)) {
            val detail = line.removePrefix("OK").removePrefix("ok").trim().trimStart(':', ',', ' ')
            return WelderReply.Ok(line, detail)
        }

        if (line.startsWith("ERR:", ignoreCase = true) || line.startsWith("ERR ", ignoreCase = true)) {
            val code = line.substring(4).trim()
            return WelderReply.Error(line, code, translateErrorToPlainEnglish(code))
        }

        return WelderReply.Unknown(line)
    }

    fun translateErrorToPlainEnglish(code: String): String {
        val normalized = code.uppercase(Locale.US)
        return when {
            "NOT_HOMED" in normalized || "NO_HOME" in normalized || "UNHOMED" in normalized ->
                "The machine has not been homed yet. Go to Setup and tap HOME first."
            "NO_ORIGIN" in normalized || "ORIGIN" in normalized && "NOT" in normalized ->
                "Origin point is not saved yet. Jog to the corner start point and tap SAVE ORIGIN."
            "NO_JOB" in normalized || "JOB" in normalized && "NOT" in normalized ->
                "No door job is loaded on the welder. Go to Door and send a job first."
            "NO_DRY" in normalized || "DRY" in normalized ->
                "Run a successful Dry Run before starting a live weld."
            "LIMIT" in normalized || "BOUNDS" in normalized || "OUT_OF_RANGE" in normalized ->
                "That move would exceed the machine travel limits. Check door size and origin position."
            "ESTOP" in normalized || "EMERGENCY" in normalized ->
                "Emergency stop is engaged on the machine. Clear the stop switch before moving."
            "BUSY" in normalized ->
                "The machine is currently moving. Wait until it finishes or press STOP."
            "SPEED" in normalized ->
                "Invalid weld speed. Choose a speed between 2 and 20 mm/s."
            "STITCH" in normalized ->
                "Invalid stitch setting. Enter 0,0 for continuous weld or positive weld and gap values."
            "OVERHEAT" in normalized || "TEMP" in normalized ->
                "Welder reported high temperature. Let the machine cool before continuing."
            "MOTOR" in normalized || "DRIVER" in normalized || "STEPPER" in normalized || "ALARM" in normalized ->
                "Motor driver alarm detected. Inspect the axes and re-home the machine."
            "TIMEOUT" in normalized ->
                "The machine timed out waiting for completion. Check power and press Refresh Status."
            "BAD_CMD" in normalized || "UNKNOWN" in normalized ->
                "The welder did not recognize that command. Verify firmware version compatibility."
            "PARAM" in normalized || "ARG" in normalized || "SYNTAX" in normalized || "RANGE" in normalized ->
                "One of the command values was rejected by the machine. Check your dimensions and settings."
            else -> if (code.isBlank()) {
                "The welding machine reported an error. Check machine status before retrying."
            } else {
                "Machine reported: ${code.replace('_', ' ').lowercase(Locale.US).replaceFirstChar { it.titlecase(Locale.US) }}."
            }
        }
    }
}

sealed interface WelderReply {
    val raw: String

    data class Ok(override val raw: String, val detail: String) : WelderReply
    data class Seam(override val raw: String, val current: Int, val total: Int) : WelderReply
    data class Done(override val raw: String) : WelderReply
    data class Stopped(override val raw: String) : WelderReply
    data class Error(override val raw: String, val code: String, val plainEnglish: String) : WelderReply
    data class Status(override val raw: String, val flags: MachineStatusFlags) : WelderReply
    data class Unknown(override val raw: String) : WelderReply
}

/** Reassembles fragmented BLE notification packets into complete newline-delimited ASCII lines. */
class AsciiLineBuffer {
    private val buffer = StringBuilder()

    fun append(bytes: ByteArray): List<String> {
        val text = bytes.toString(Charsets.US_ASCII)
        buffer.append(text)
        val lines = mutableListOf<String>()
        while (true) {
            val nlIndex = buffer.indexOf('\n')
            if (nlIndex == -1) break
            val line = buffer.substring(0, nlIndex).trimEnd('\r').trim()
            buffer.delete(0, nlIndex + 1)
            if (line.isNotEmpty()) lines.add(line)
        }
        return lines
    }

    fun clear() {
        buffer.clear()
    }
}
