package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.domain.EpsonRobotCatalog
import org.junit.Assert.*
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class EpsonRobotConfigurationProtocolTest {
    @Test fun accessManipulatorIsTheSingleActiveRobot() {
        val protocol=EpsonRobotConfigurationProtocol(123) { EpsonRobotConfigurationSnapshot(EpsonRobotCatalog.C4_A601S) }
        val reply=protocol.respond(query(0).copy(opcode=0x259))
        assertNotNull(reply)
        assertEquals(0x25aL,reply!!.opcode)
        assertEquals(1L,reply.parameter)
        assertEquals(0,reply.declaredLength)
        assertEquals(0x66L,protocol.respond(query(1).copy(opcode=0x259))!!.opcode)
        assertEquals(0x66L,EpsonRobotConfigurationProtocol(123) { null }
            .respond(query(0).copy(opcode=0x259))!!.opcode)
    }

    @Test fun remoteAssignmentsAreEmptyForPcControlledSimulation() {
        val protocol = EpsonRobotConfigurationProtocol(123) { EpsonRobotConfigurationSnapshot(EpsonRobotCatalog.C4_A601S) }
        for (selector in listOf(2L,5L)) {
            val request=query(selector shl 16).copy(opcode=0xd2)
            val reply=protocol.respond(request)
            assertNotNull(reply)
            assertEquals(0xd3L,reply!!.opcode)
            assertEquals(0L,reply.parameter) // number of assigned remote signals
            assertEquals(0,reply.declaredLength)
            assertArrayEquals(ByteArray(4),reply.wireBody)
        }
        for (request in listOf(query(0),query(2),query(3L shl 16),query((2L shl 16)+1),
                query(2L shl 16).copy(declaredLength=4))) {
            assertEquals(0x66L,protocol.respond(request.copy(opcode=0xd2))!!.opcode)
        }
        assertEquals(0x66L,EpsonRobotConfigurationProtocol(123) { null }
            .respond(query(2L shl 16).copy(opcode=0xd2))!!.opcode)
    }

    @Test fun jointAndAdditionalAxisInventoryMatchesTheSixAxisModel() {
        val protocol = EpsonRobotConfigurationProtocol(123) { EpsonRobotConfigurationSnapshot(EpsonRobotCatalog.C4_A601S) }
        val joints=protocol.respond(query(1).copy(opcode=0xdf))
        assertNotNull(joints)
        assertEquals(0xe0L,joints!!.opcode)
        assertEquals(8,joints.declaredLength)
        assertArrayEquals(byteArrayOf(63,0,0,0,0,0,0,0),joints.payload)
        for (axis in 1..2) {
            val reply=protocol.respond(query(1).copy(opcode=0xd5,wireBody=byteArrayOf(axis.toByte(),0,0,0)))!!
            assertEquals(0xd6L,reply.opcode)
            assertEquals(260,reply.declaredLength)
            assertArrayEquals(ByteArray(260),reply.payload) // empty model + no joint type
        }
        assertEquals(0x66L,protocol.respond(query(2).copy(opcode=0xdf))!!.opcode)
        assertEquals(0x66L,protocol.respond(query(1).copy(opcode=0xd5))!!.opcode)
    }

    @Test fun gripperFunctionInventoryHasFifteenUndefinedSlotsForTheOneRobot() {
        val protocol = EpsonRobotConfigurationProtocol(123) { EpsonRobotConfigurationSnapshot(EpsonRobotCatalog.C4_A601S) }
        val reply=protocol.respond(query(0).copy(opcode=0x279))
        assertNotNull(reply)
        assertEquals(0x27aL,reply!!.opcode)
        assertEquals(360L,reply.parameter)
        assertEquals(360,reply.declaredLength)
        assertArrayEquals(ByteArray(15*6*4),reply.payload)
        assertEquals(0x66L,protocol.respond(query(1).copy(opcode=0x279))!!.opcode)
    }

    @Test fun conveyorEncodersReportNoPhysicalBoardOrChannel() {
        val protocol = EpsonRobotConfigurationProtocol(123) { EpsonRobotConfigurationSnapshot(EpsonRobotCatalog.C4_A601S) }
        for (slot in 1L..16L) {
            val reply = protocol.respond(query(slot).copy(opcode=0x33f))
            assertNotNull(reply)
            assertEquals(0x340L,reply!!.opcode)
            assertEquals(0L,reply.parameter) // no PG board
            assertEquals(0,reply.declaredLength)
            assertArrayEquals(ByteArray(4),reply.wireBody) // no channel
        }
        for (slot in listOf(0L,17L))
            assertEquals(0x66L,protocol.respond(query(slot).copy(opcode=0x33f))!!.opcode)
        assertEquals(0x66L,protocol.respond(query(1).copy(opcode=0x33f,declaredLength=1))!!.opcode)
    }

    @Test fun pcSerialSlotsAreDisabledAndHaveCompleteSettingsRecords() {
        val protocol = EpsonRobotConfigurationProtocol(123) { EpsonRobotConfigurationSnapshot(EpsonRobotCatalog.C4_A601S) }
        for (slot in 1001L..1008L) {
            val reply = protocol.respond(query(slot).copy(opcode=0x371))
            assertNotNull(reply)
            assertEquals(0x372L,reply!!.opcode)
            assertEquals(2,reply.fieldA)
            assertEquals(123,reply.fieldB)
            assertEquals(0L,reply.parameter)
            assertEquals(48,reply.declaredLength)
            val body=ByteBuffer.wrap(reply.payload).order(ByteOrder.LITTLE_ENDIAN)
            assertEquals(9600,body.getInt(0))
            assertEquals(8,body.get(4).toInt())
            assertEquals(0,body.get(11).toInt()) // disabled: no host serial port opened
            assertEquals(1000,body.getInt(12))
            assertArrayEquals(ByteArray(32),reply.payload.copyOfRange(16,48))
        }
        for (bad in listOf(query(1000),query(1009),query(1001).copy(declaredLength=1),
                query(1001).copy(wireBody=byteArrayOf()))) {
            assertEquals(0x66L,protocol.respond(bad.copy(opcode=0x371))!!.opcode)
        }
        assertNull(protocol.respond(query(1001).copy(opcode=0x370))) // setting writes unsupported
    }

    @Test fun hardwareAndControlDescribeThePcOnlyVirtualController() {
        val protocol = EpsonRobotConfigurationProtocol(123) { EpsonRobotConfigurationSnapshot(EpsonRobotCatalog.C4_A601S) }
        val hardware = protocol.respond(query(0).copy(opcode=0x88))
        assertNotNull("Hardware inventory must be supported", hardware)
        assertEquals(0x89L, hardware!!.opcode)
        assertEquals(1L, hardware.parameter) // One virtual StandardIO bank; no physical expansion boards.
        assertEquals(4, hardware.declaredLength)
        assertArrayEquals(ByteArray(4), hardware.wireBody)
        val console = protocol.respond(query(0).copy(opcode=0xe8))!!
        assertEquals(0xe9L, console.opcode)
        assertEquals(16L, console.parameter) // native SpelGetConsoleDev decodes this as PC=0
        assertEquals(0, console.declaredLength)
        assertArrayEquals(ByteArray(4), console.wireBody)
        for (op in listOf(0x88L, 0xe8L)) {
            assertEquals(0x66L, protocol.respond(query(1).copy(opcode=op))!!.opcode)
            assertEquals(0x66L, protocol.respond(query(0).copy(opcode=op,declaredLength=1))!!.opcode)
            assertEquals(0x66L, EpsonRobotConfigurationProtocol(123) { null }.respond(query(0).copy(opcode=op))!!.opcode)
        }
    }

    @Test fun driveInventoryDescribesOnlyTheSixSimulatedAxes() {
        val protocol = EpsonRobotConfigurationProtocol(123) { EpsonRobotConfigurationSnapshot(EpsonRobotCatalog.C4_A601S) }
        for (slot in 1L..4L) {
            val response = protocol.respond(query(slot).copy(opcode=0x103))
            assertNotNull("Drive inventory query must be supported",response)
            assertEquals(0x104L,response!!.opcode)
            assertEquals(if(slot == 1L) 1L else 0L,response.parameter)
            assertEquals(0,response.declaredLength)
            assertEquals(if(slot == 1L) 63 else 0,ByteBuffer.wrap(response.wireBody).order(ByteOrder.LITTLE_ENDIAN).int)
        }
        assertEquals(0x66L,protocol.respond(query(5).copy(opcode=0x103))!!.opcode)
        assertEquals(0x66L,protocol.respond(query(1).copy(opcode=0x103,declaredLength=1))!!.opcode)
    }

    private fun query(robot: Long = 1) = EpsonFrame(2,0,0xcb,robot,0,ByteArray(4))
    @Test fun modelResponseComesFromCurrentSnapshotWithZeroedPadding() {
        var snapshot = EpsonRobotConfigurationSnapshot(EpsonRobotCatalog.C4_A601S,"Robot A","SIM-A")
        val protocol = EpsonRobotConfigurationProtocol(123) { snapshot }
        val response = protocol.respond(query())!!
        assertEquals(0xccL,response.opcode)
        assertEquals(1L,response.parameter)
        assertEquals(376,response.declaredLength)
        fun text(at: Int, size: Int) = response.payload.copyOfRange(at,at+size).takeWhile { it != 0.toByte() }.toByteArray().toString(Charsets.US_ASCII)
        assertEquals("C4-A601S",text(0,256))
        assertEquals("Robot A",text(256,40))
        assertEquals("SIM-A",text(296,40))
        assertArrayEquals(ByteArray(4),response.payload.copyOfRange(292,296))
        assertArrayEquals(ByteArray(4),response.payload.copyOfRange(332,336))
        val body = ByteBuffer.wrap(response.payload).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(5,body.getInt(336))
        assertEquals(listOf(65537,65538,65539,65540,65541,65542,0,0,0),List(9) { body.getInt(340+4*it) })
        snapshot = snapshot.copy(name="Robot B")
        assertTrue(protocol.respond(query())!!.payload.copyOfRange(256,296).toString(Charsets.US_ASCII).startsWith("Robot B"))
    }
    @Test fun controllerPreferencesDescribeLocalSimulationAndVirtualIo() {
        val protocol = EpsonRobotConfigurationProtocol(123) { EpsonRobotConfigurationSnapshot(EpsonRobotCatalog.C4_A601S) }
        val response = protocol.respond(query(0).copy(opcode=0xcf))!!
        assertEquals(0xd0L,response.opcode)
        assertEquals(22L,response.parameter)
        assertEquals(88,response.declaredLength)
        val bytes = ByteBuffer.wrap(response.payload).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(1,bytes.getInt(2*4)) // dry run
        assertEquals(1,bytes.getInt(6*4)) // virtual I/O
        assertEquals(1,bytes.getInt(11*4)) // teach without physical motors
        assertEquals(0,bytes.getInt(21*4)) // Epson XYLim preference is not implemented
        assertNull(protocol.respond(query(0).copy(opcode=0xce))) // settings writes not implemented
    }

    @Test fun wrongRobotMalformedQueryAndUnavailableRuntimeFailExplicitly() {
        val protocol = EpsonRobotConfigurationProtocol(123) { null }
        assertEquals(0x66L,protocol.respond(query())!!.opcode)
        val available = EpsonRobotConfigurationProtocol(123) { EpsonRobotConfigurationSnapshot(EpsonRobotCatalog.C4_A601S) }
        assertEquals(0x66L,available.respond(query(2))!!.opcode)
        assertEquals(0x66L,available.respond(query().copy(declaredLength=1))!!.opcode)
        assertNull(available.respond(query().copy(opcode=0xdead)))
    }
}
