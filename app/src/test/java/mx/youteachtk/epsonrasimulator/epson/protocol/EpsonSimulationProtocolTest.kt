package mx.youteachtk.epsonrasimulator.epson.protocol

import org.junit.Assert.*
import org.junit.Test

class EpsonSimulationProtocolTest {
    private fun request(op: Long, parameter: Long = 1) = EpsonFrame(7, 0, op, parameter, 0, ByteArray(4))

    @Test fun nativeUsbConnectRequestsGreetingAgainOnTheExistingTransport() {
        val protocol = EpsonSimulationProtocol(1234)
        val start = EpsonFrame(0, 0, 0x0f, 1, 0, ByteArray(4))
        repeat(3) {
            val hello = requireNotNull(protocol.respond(start))
            assertArrayEquals(EpsonFrameCodec.encode(protocol.greeting()), EpsonFrameCodec.encode(hello))
            // The native disconnect is one-way; a subsequent start needs a new greeting.
            assertNull(protocol.respond(start.copy(parameter=4, wireBody=byteArrayOf(1,0,0,0))))
        }
    }

    @Test fun nativeUsbStartAcceptsPeerHeaderMetadataWithoutEchoingItAsControllerIdentity() {
        val protocol = EpsonSimulationProtocol(1234)
        // RC+ used B=301 in the 2027-01-01 native USB trace; older sessions used 0.
        // B is an unsigned wire field, not the global-control channel selector.
        for (peerField in listOf(0, 1, 301, 65535)) {
            val hello = requireNotNull(protocol.respond(EpsonFrame(0, peerField, 0x0f, 1, 0, ByteArray(4))))
            assertEquals(0x0fL, hello.opcode)
            assertEquals(2L, hello.parameter)
            assertEquals(0, hello.fieldA)
            assertEquals(1234, hello.fieldB)
            assertEquals(0, hello.declaredLength)
            assertArrayEquals(byteArrayOf(0xdc.toByte(), 5, 0, 0), hello.wireBody)
        }
    }

    @Test fun nativeUsbEndRecognizesPeerHeaderMetadataWithoutSendingAReply() {
        val protocol = EpsonSimulationProtocol(1234)
        for (peerField in listOf(0, 1, 301, 65535)) {
            val end = EpsonFrame(0, peerField, 0x0f, 4, 0, byteArrayOf(1, 0, 0, 0))
            assertTrue(EpsonSimulationProtocol.isSessionDisconnect(end))
            assertNull(protocol.respond(end))
        }
    }

    @Test fun malformedSessionControlsCannotStartOrEndALogicalSession() {
        val protocol = EpsonSimulationProtocol(1234)
        for (control in listOf(
            EpsonFrame(0,0,0x0f,1,0,ByteArray(4)),
            EpsonFrame(0,0,0x0f,4,0,byteArrayOf(1,0,0,0))
        )) {
            for (bad in listOf(control.copy(fieldA=1), control.copy(fieldB=-1), control.copy(fieldB=65536),
                control.copy(parameter=3), control.copy(declaredLength=4),
                control.copy(wireBody=byteArrayOf()), control.copy(wireBody=byteArrayOf(2,0,0,0)))) {
                assertEquals(0x66L, requireNotNull(protocol.respond(bad)).opcode)
            }
        }
    }

    @Test fun controllerClockAdvancesFromAcceptedUtcFileTimeWithoutChangingHostTime() {
        var elapsed=100L
        val protocol=EpsonSimulationProtocol(123,clockMillis={ elapsed })
        val ticks=134108352000000000L
        val setting=java.nio.ByteBuffer.allocate(180).order(java.nio.ByteOrder.LITTLE_ENDIAN).putLong(ticks).array()
        val set=request(0x7f,0).copy(declaredLength=180,wireBody=setting)
        val ack=protocol.respond(set)!!
        assertEquals(0x65L,ack.opcode)
        assertArrayEquals(byteArrayOf(0x7f,0,0,0),ack.wireBody)
        setting.fill(0) // caller buffer cannot mutate accepted time
        elapsed+=1250
        val read=protocol.respond(request(0x80,0))!!
        assertEquals(0x81L,read.opcode)
        assertEquals(8,read.declaredLength)
        assertEquals(ticks+12500000,java.nio.ByteBuffer.wrap(read.payload).order(java.nio.ByteOrder.LITTLE_ENDIAN).long)
        for (bad in listOf(set.copy(parameter=1),set.copy(declaredLength=179),
                set.copy(wireBody=ByteArray(4)),set.copy(wireBody=ByteArray(180) { 0xff.toByte() })))
            assertEquals(0x66L,protocol.respond(bad)!!.opcode)
        assertEquals(ticks+12500000,java.nio.ByteBuffer.wrap(protocol.respond(request(0x80,0))!!.payload).order(java.nio.ByteOrder.LITTLE_ENDIAN).long)
    }

    @Test fun startupReportsIndependentArmWithoutDesktopServiceOrBackgroundAutostart() {
        val protocol = EpsonSimulationProtocol(123)
        for (op in listOf(0x11cL,0x108L,0x113L,0x10bL)) {
            val reply=protocol.respond(request(op,0))!!
            assertEquals(op+1,reply.opcode)
            assertEquals(0L,reply.parameter)
            assertEquals(7,reply.fieldA)
            assertEquals(123,reply.fieldB)
            assertEquals(0,reply.declaredLength)
            assertArrayEquals(ByteArray(4),reply.wireBody)
            for (bad in listOf(request(op,1),request(op,0).copy(declaredLength=4),
                    request(op,0).copy(wireBody=byteArrayOf()))) {
                assertEquals(0x66L,protocol.respond(bad)!!.opcode)
            }
        }
    }

    @Test fun softwareOptionsReportAnEmptyListAndNeverEnableExtensions() {
        val protocol = EpsonSimulationProtocol(123)
        val reply = protocol.respond(request(0x8f,0))!!
        assertEquals(0x90L,reply.opcode)
        assertEquals(0L,reply.parameter)
        assertEquals(0,reply.declaredLength)
        assertEquals(7,reply.fieldA)
        assertEquals(123,reply.fieldB)
        assertArrayEquals(ByteArray(4),reply.wireBody)
        for (query in listOf(request(0x8f,1),request(0x8f,0).copy(declaredLength=1),
                request(0x8f,0).copy(wireBody=byteArrayOf()),request(0x8e,0))) {
            assertEquals(0x66L,protocol.respond(query)!!.opcode)
        }
    }

    @Test fun localSimulatorReportsNoConfiguredPasswordForObservedStartupSlotsOnly() {
        val protocol = EpsonSimulationProtocol(123)
        for (slot in listOf(0L, 2L)) {
            val reply = protocol.respond(request(0x83, slot))!!
            assertEquals(0x84L, reply.opcode)
            assertEquals(0L, reply.parameter)
            assertEquals(7, reply.fieldA)
            assertEquals(123, reply.fieldB)
            assertEquals(1, reply.declaredLength)
            assertArrayEquals(byteArrayOf(0), reply.payload)
            assertArrayEquals(ByteArray(4), reply.wireBody)
        }
        for (query in listOf(request(0x83,1), request(0x83,3),
                request(0x83,0).copy(declaredLength=1), request(0x83,0).copy(wireBody=byteArrayOf()),
                request(0x82,0))) {
            assertEquals(0x66L, protocol.respond(query)!!.opcode)
        }
    }

    @Test fun defaultVersionsCanBeConsumedByTheRcPlusStartupChecks() {
        val protocol = EpsonSimulationProtocol(123)
        fun text(selector: Long): String {
            val reply = protocol.respond(request(0x70, selector))!!
            assertEquals(0x71L, reply.opcode)
            assertEquals(0L, reply.parameter)
            assertEquals(0.toByte(), reply.payload.last())
            return reply.payload.dropLast(1).toByteArray().toString(Charsets.US_ASCII)
        }
        assertEquals("7.0.0.0", text(1)) // conservative wire feature level, not vendor firmware
        assertEquals("7.5.3", text(2)) // exact installed GUI used for interoperability
        assertEquals(0x66L, protocol.respond(request(0x70, 3))!!.opcode) // no compiled parser claim
        assertEquals(0x66L, protocol.respond(request(0x70, 2).copy(wireBody=byteArrayOf()))!!.opcode)
    }

    @Test fun versionIsGeneratedFromProviderNotCapturedPacket() {
        var version = "RA SIMULATION 0.1"
        val protocol = EpsonSimulationProtocol(4321) { version }
        val response = protocol.respond(request(0x70))!!
        assertEquals(0x71L, response.opcode)
        assertEquals(7, response.fieldA)
        assertEquals(4321, response.fieldB)
        assertEquals("RA SIMULATION 0.1\u0000", response.payload.toString(Charsets.US_ASCII))
        version = "RA SIMULATION test-2"
        assertEquals("RA SIMULATION test-2\u0000", protocol.respond(request(0x70))!!.payload.toString(Charsets.US_ASCII))
    }

    @Test fun unimplementedBootstrapMotionAndPoseReturnExplicitFailure() {
        val protocol = EpsonSimulationProtocol(12)
        for (op in listOf(0xa8L, 0x228L, 0x2c8L, 0xdeadL)) {
            val response = protocol.respond(request(op))!!
            assertEquals(0x66L, response.opcode)
            assertEquals(4660L, response.parameter)
            assertEquals(0, response.declaredLength)
            assertArrayEquals(ByteArray(4), response.wireBody)
        }
    }

    @Test fun unknownVersionSelectorAndUnexpectedBodyAreRejected() {
        val protocol = EpsonSimulationProtocol(12)
        assertEquals(0x66L, protocol.respond(request(0x70, 999))!!.opcode)
        val malformed = request(0x70).copy(declaredLength = 1)
        assertEquals(0x66L, protocol.respond(malformed)!!.opcode)
    }

    @Test fun observedControlFramesDoNotGenerateFakeCommandSuccess() {
        val protocol = EpsonSimulationProtocol(1234)
        val probe = protocol.respond(request(0x10, 1).copy(fieldA = 0))!!
        assertEquals(0x10L, probe.opcode)
        assertEquals(2L, probe.parameter)
        assertNull(protocol.respond(request(0x10, 4).copy(fieldA = 0)))
        assertEquals(0x66L, protocol.respond(request(0x10, 99))!!.opcode)
        val greeting = protocol.greeting()
        assertEquals(0x0fL, greeting.opcode)
        assertEquals(1234, greeting.fieldB)
        assertArrayEquals(byteArrayOf(0xdc.toByte(), 5, 0, 0), greeting.wireBody)
    }

    @Test fun rejectsInvalidIdentityInsteadOfSendingBrokenString() {
        val protocol = EpsonSimulationProtocol(1) { "bad\u0000version" }
        try { protocol.respond(request(0x70)); fail("invalid version") }
        catch (_: IllegalArgumentException) { }
    }
}
