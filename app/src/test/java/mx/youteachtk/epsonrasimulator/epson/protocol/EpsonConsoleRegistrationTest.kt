package mx.youteachtk.epsonrasimulator.epson.protocol

import org.junit.Assert.*
import org.junit.Test

class EpsonConsoleRegistrationTest {
    private fun request(parameter: Long = 1, mask: Int = 0x8000) = EpsonFrame(
        7, 0, 0xa8, parameter, 0, ByteArray(4) { (mask ushr (8 * it)).toByte() })

    @Test fun usbGuiAuxiliaryChannelRegistersAndReleasesIndependently() {
        val session=EpsonConsoleRegistration(123)
        session.exchange(request(0x30001,8).copy(fieldA=1))
        val auxiliary=request(1,0x100).copy(fieldA=3)
        assertEquals(0x65L,session.exchange(auxiliary)!!.single().opcode)
        assertEquals(0x100,session.registration(3)?.consoleFlags)
        assertEquals(8,session.registration(1)?.consoleFlags)
        assertTrue(session.exchange(auxiliary.copy(parameter=0))!!.isEmpty())
        assertNull(session.registration(3))
        assertNotNull(session.registration(1))
    }

    @Test fun registrationAndClientVersionAreOwnedByThisConnection() {
        val session = EpsonConsoleRegistration(123)
        val ack = session.exchange(request())!!.single()
        assertEquals(0x65L, ack.opcode)
        assertEquals(7, ack.fieldA)
        assertEquals(123, ack.fieldB)
        assertArrayEquals(byteArrayOf(0xa8.toByte(),0,0,0), ack.wireBody)
        assertTrue(session.registered)
        val version = EpsonFrame(7,0,0xb3,70503,0,ByteArray(4))
        assertEquals(0x65L, session.exchange(version)!!.single().opcode)
        assertEquals(70503L, session.registration(7)?.clientVersion)
        assertFalse(EpsonConsoleRegistration(123).registered)
        assertEquals(0x66L, EpsonConsoleRegistration(123).exchange(version)!!.single().opcode)
    }

    @Test fun updateAndReleaseAreOneWayAndReleaseClearsClientState() {
        val session = EpsonConsoleRegistration(123)
        session.exchange(request())
        session.exchange(EpsonFrame(7,0,0xb3,70503,0,ByteArray(4)))
        assertTrue(session.exchange(request(2,0x309))!!.isEmpty())
        assertEquals(0x309,session.registration(7)?.consoleFlags)
        assertTrue(session.exchange(request(0))!!.isEmpty())
        assertFalse(session.registered)
        assertNull(session.registration(7)?.clientVersion)
        assertNull(session.registration(7))
    }

    @Test fun rejectsUnsupportedProfilesAndMalformedFramesWithoutChangingState() {
        val session = EpsonConsoleRegistration(123)
        for (frame in listOf(request(4),request(0x40001),request(mask=0x40000000),
                request().copy(declaredLength=1),request().copy(wireBody=ByteArray(5)),request(2))) {
            assertEquals(0x66L,session.exchange(frame)!!.single().opcode)
            assertFalse(session.registered)
        }
        assertNull(session.exchange(EpsonFrame(1,0,0x73,0,0,ByteArray(4))))
    }

    @Test fun guiAndWorkerChannelsKeepSeparateRegistrationAndVersion() {
        val session = EpsonConsoleRegistration(123)
        session.exchange(request(0x10001,8).copy(fieldA=1))
        session.exchange(request(1,1).copy(fieldA=2))
        session.exchange(EpsonFrame(1,0,0xb3,70503,0,ByteArray(4)))
        assertEquals(70503L,session.registration(1)?.clientVersion)
        assertNull(session.registration(2)?.clientVersion)
        session.exchange(request(0,8).copy(fieldA=1))
        assertNull(session.registration(1))
        assertNotNull(session.registration(2))
    }

    @Test fun registrationStorageIsBoundedAndMalformedVersionCannotOverwriteIt() {
        val session = EpsonConsoleRegistration(123)
        for (channel in 1..16) assertEquals(0x65L,
            session.exchange(request().copy(fieldA=channel))!!.single().opcode)
        assertEquals(0x66L,session.exchange(request().copy(fieldA=17))!!.single().opcode)
        val version = EpsonFrame(1,0,0xb3,70503,0,ByteArray(4))
        session.exchange(version)
        assertEquals(0x66L,session.exchange(version.copy(parameter=0))!!.single().opcode)
        assertEquals(0x66L,session.exchange(version.copy(wireBody=byteArrayOf(1,0,0,0)))!!.single().opcode)
        assertEquals(70503L,session.registration(1)?.clientVersion)
    }

    @Test fun unsupportedProfileCannotReplaceAnExistingRegistration() {
        val session = EpsonConsoleRegistration(123)
        session.exchange(request(0x10001,8))
        session.exchange(EpsonFrame(7,0,0xb3,70503,0,ByteArray(4)))
        val before = session.registration(7)
        assertEquals(0x66L,session.exchange(request(0x20001,8))!!.single().opcode)
        assertEquals(before,session.registration(7))
    }

    @Test fun idlePcWaitStatusIsReportedOnlyToRegisteredConsole() {
        val session = EpsonConsoleRegistration(123)
        val query = EpsonFrame(7,0,0xad,0,0,ByteArray(4))
        assertEquals(0x66L,session.exchange(query)!!.single().opcode)
        session.exchange(request(0x10001,8))
        val reply = session.exchange(query)!!.single()
        assertEquals(0xaeL,reply.opcode)
        assertEquals(0L,reply.parameter)
        assertArrayEquals(ByteArray(4),reply.wireBody)
        assertEquals(0x66L,session.exchange(query.copy(parameter=1))!!.single().opcode)
    }

    @Test fun observedGuiRegistrationStoresStartModeWithoutClaimingConfiguration() {
        val session = EpsonConsoleRegistration(123)
        assertEquals(0x65L, session.exchange(request(0x30001,8))!!.single().opcode)
        assertEquals(3,session.registration(7)?.startMode)
        assertEquals(8,session.registration(7)?.consoleFlags)
        session.close()
        assertFalse(session.registered)
        assertEquals(0x66L,session.exchange(request())!!.single().opcode)
    }
}
