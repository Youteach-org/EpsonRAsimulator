package mx.youteachtk.epsonrasimulator.epson.protocol

import org.junit.Assert.*
import org.junit.Test

class EpsonControllerIdentityProtocolTest {
    private fun request(op: Long) = EpsonFrame(3,0,op,0,0,ByteArray(4))

    @Test fun macAddressUsesSimulatorIdentityAndVerifiedWordLayout() {
        val protocol = EpsonSimulationProtocol(19)
        val mac = protocol.respond(request(0xab))!!
        assertEquals(0xacL,mac.opcode)
        assertEquals(3,mac.fieldA)
        assertEquals(19,mac.fieldB)
        assertEquals(0x02000000L,mac.parameter)
        assertEquals(0,mac.declaredLength)
        assertArrayEquals(byteArrayOf(0,0,1,0),mac.wireBody)
    }

    @Test fun configuredVirtualMacIsReadFromIdentityProvider() {
        val protocol = EpsonSimulationProtocol(19, identity = {
            EpsonSimulationIdentity(macAddress="02-12-34-56-78-9A")
        })
        val response = protocol.respond(request(0xab))!!
        assertEquals(0x02123456L,response.parameter)
        assertArrayEquals(byteArrayOf(0,0,0x9a.toByte(),0x78),response.wireBody)
    }

    @Test fun controllerKindIsVirtualWithoutClaimingHardwareModel() {
        val response = EpsonSimulationProtocol(19).respond(request(0xb1))!!
        assertEquals(0xb2L,response.opcode)
        assertEquals(8,response.declaredLength)
        assertArrayEquals(byteArrayOf(0,0,0,0,6,0,0,0),response.wireBody)
    }

    @Test fun epsonHandCapabilityIsDisabledAndDisconnectHasNoReply() {
        val protocol = EpsonSimulationProtocol(19)
        val response = protocol.respond(request(0xbf))!!
        assertEquals(0xc0L,response.opcode)
        assertEquals(0L,response.parameter)
        // The native USB global disconnect uses channel zero, not the identity
        // queries' channel three. A channel-scoped packet must not end a session.
        val disconnect = EpsonFrame(0,0,0xf,4,0,byteArrayOf(1,0,0,0))
        assertNull(protocol.respond(disconnect))
        assertEquals(0x66L,protocol.respond(disconnect.copy(fieldA=3))!!.opcode)
    }

    @Test fun malformedIdentityQueriesStayRejected() {
        val protocol = EpsonSimulationProtocol(19)
        for (op in listOf(0xabL,0xb1L)) {
            assertEquals(0x66L,protocol.respond(request(op).copy(parameter=1))!!.opcode)
            assertEquals(0x66L,protocol.respond(request(op).copy(declaredLength=1))!!.opcode)
        }
    }
}
