package com.example

import com.example.model.DimensionUnit
import com.example.model.DoorConfig
import com.example.model.FoldCombination
import com.example.model.FoldType
import com.example.protocol.AsciiLineBuffer
import com.example.protocol.WelderProtocol
import com.example.protocol.WelderReply
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WelderProtocolTest {

    @Test
    fun commandBuildersEndWithNewlineAndFormatCorrectly() {
        assertEquals("HOME\n", WelderProtocol.home())
        assertEquals("JOG,X,10\n", WelderProtocol.jogX(10.0))
        assertEquals("JOG,Y,-100\n", WelderProtocol.jogY(-100.0))
        assertEquals("ORIGIN\n", WelderProtocol.origin())
        assertEquals("JOB,2032,711,67,67,0\n", WelderProtocol.job(2032.0, 711.0, 67.0, 67.0, 0.0))
        assertEquals("JOB,2286,762,50,67,150\n", WelderProtocol.job(2286.0, 762.0, 50.0, 67.0, 150.0))
        assertEquals("DRY\n", WelderProtocol.dry())
        assertEquals("START\n", WelderProtocol.start())
        assertEquals("STOP\n", WelderProtocol.stop())
        assertEquals("SPEED,12\n", WelderProtocol.speed(12.0))
        assertEquals("SPEED,20\n", WelderProtocol.speed(99.0))
        assertEquals("SPEED,2\n", WelderProtocol.speed(0.5))
        assertEquals("STITCH,0,0\n", WelderProtocol.stitch(0.0, 0.0))
        assertEquals("STITCH,25,50\n", WelderProtocol.stitch(25.0, 50.0))
        assertEquals("CAL,X,80.5\n", WelderProtocol.calX(80.5))
        assertEquals("STATUS\n", WelderProtocol.status())
    }

    @Test
    fun chunkPayloadSplitsAccordingToMtu() {
        val longPayload = "JOB,2286,762,67.5,67.5,150\n".toByteArray(Charsets.US_ASCII)
        val chunks = WelderProtocol.chunkPayload(longPayload, negotiatedMtu = 23) // max 20 bytes/chunk
        assertEquals(2, chunks.size)
        assertEquals(20, chunks[0].size)
        assertEquals(longPayload.size - 20, chunks[1].size)
        val recombined = (chunks[0] + chunks[1]).toString(Charsets.US_ASCII)
        assertEquals(longPayload.toString(Charsets.US_ASCII), recombined)
    }

    @Test
    fun lineBufferReassemblesFragmentedNotifications() {
        val buffer = AsciiLineBuffer()
        assertTrue(buffer.append("SEAM 2/".toByteArray(Charsets.US_ASCII)).isEmpty())
        val lines = buffer.append("6\r\nDONE\n".toByteArray(Charsets.US_ASCII))
        assertEquals(listOf("SEAM 2/6", "DONE"), lines)
    }

    @Test
    fun replyParserHandlesAllExpectedReplies() {
        val ok = WelderProtocol.parseReply("OK READY") as WelderReply.Ok
        assertEquals("READY", ok.detail)

        val seam = WelderProtocol.parseReply("SEAM 3/6") as WelderReply.Seam
        assertEquals(3, seam.current)
        assertEquals(6, seam.total)

        assertTrue(WelderProtocol.parseReply("DONE") is WelderReply.Done)
        assertTrue(WelderProtocol.parseReply("STOPPED") is WelderReply.Stopped)

        val status = WelderProtocol.parseReply("H1 O1 J1 D0") as WelderReply.Status
        assertTrue(status.flags.homed)
        assertTrue(status.flags.originSet)
        assertTrue(status.flags.jobLoaded)
        assertTrue(!status.flags.dryRunDone)

        val err = WelderProtocol.parseReply("ERR:NOT_HOMED") as WelderReply.Error
        assertTrue(err.plainEnglish.contains("hom", ignoreCase = true))
    }

    @Test
    fun doorValidationAndFoldDefaultsAreEnforced() {
        val valid = DoorConfig()
        assertNull(valid.validationError)
        assertEquals(4, valid.totalSeams)

        val withCentre = valid.copy(centreEnabled = true)
        assertEquals(6, withCentre.totalSeams)
        assertEquals(150.0, withCentre.effectiveCentreMm, 0.001)

        val tooTall = valid.copy(heightMm = 2287.0)
        assertNotNull(tooTall.validationError)

        val tooWide = valid.copy(widthMm = 763.0)
        assertNotNull(tooWide.validationError)

        val zz = valid.applyCombination(FoldCombination.ZZ)
        assertEquals(FoldType.Z, zz.leftStile.frontFold)
        assertEquals(50.0, zz.leftStile.widthMm, 0.001)
        assertEquals(FoldType.Z, zz.topRail.frontFold)
        assertEquals(50.0, zz.topRail.widthMm, 0.001)

        val tz = valid.applyCombination(FoldCombination.TZ)
        assertEquals(FoldType.T, tz.leftStile.frontFold)
        assertEquals(67.0, tz.leftStile.widthMm, 0.001)
        assertEquals(FoldType.Z, tz.topRail.frontFold)
        assertEquals(50.0, tz.topRail.widthMm, 0.001)
    }

    @Test
    fun unitConversionsAlwaysRoundTripToMm() {
        assertEquals(2286.0, DimensionUnit.INCH.toMm(90.0), 0.1)
        assertEquals(762.0, DimensionUnit.FT.toMm(2.5), 0.1)
    }
}
