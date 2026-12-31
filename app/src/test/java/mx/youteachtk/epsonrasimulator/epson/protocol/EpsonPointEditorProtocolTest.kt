package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.domain.CartesianPose
import org.junit.Assert.*
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class EpsonPointEditorProtocolTest {
    @Test fun projectIdentityUsesTheNativeTwoTerminatedStringsAndOnlyTheLiveOpenIdentity() {
        var identity:Pair<String,String>?=null
        val session=EpsonPointEditorProtocol(123,projectIdentity={identity})
        assertEquals(1104L,reply(session,frame(0x161)).parameter)
        identity="EditorLab" to "00000000-0000-0000-0000-000000000001"
        val response=reply(session,frame(0x161))
        assertEquals(0x162L,response.opcode)
        assertArrayEquals(ascii("EditorLab\u000000000000-0000-0000-0000-000000000001"),response.payload)
        assertEquals(4660L,reply(session,frame(0x161,1)).parameter)
        identity=null;assertEquals(1104L,reply(session,frame(0x161)).parameter)
    }
    @Test fun poseQueriesReadTheLatestRawCoordinatesWithNativeOrderAndErrors() {
        var point=EpsonPointData(CartesianPose(101.25,202.5,303.75,36.75,25.25,14.5))
        val session=EpsonPointEditorProtocol(123,readPoint={if(it==901)point else null})
        val response=reply(session,queryPoint(1,901))
        assertEquals(0x26bL,response.opcode)
        assertEquals("101.250000,202.500000,303.750000,14.500000,25.250000,36.750000,0.000000,0.000000,0.000000\u0000",response.payload.toString(Charsets.US_ASCII))
        point=point.copy(pose=CartesianPose(19.125,0.0,0.0))
        assertTrue(reply(session,queryPoint(1,901)).payload.toString(Charsets.US_ASCII).startsWith("19.125000,0.000000"))
        assertEquals(7007L,reply(session,queryPoint(1,903)).parameter)
        assertEquals(7006L,reply(session,queryPoint(1,1000)).parameter)
        assertEquals(7006L,reply(session,queryPoint(1,-1)).parameter)
        assertEquals(7024L,reply(session,queryPoint(2,901)).parameter)
        assertEquals(4660L,reply(session,frame(0x26a,1,byteArrayOf(1))).parameter)
    }
    @Test fun currentPointFileIsLiveAndUnusedRobotReturnsEmptyName() {
        var name:String?="robot1.pts"
        val session=EpsonPointEditorProtocol(123,currentPointFile={name})
        assertArrayEquals(ascii("robot1.pts"),reply(session,frame(0x271,1)).payload)
        name="route.pts";assertArrayEquals(ascii("route.pts"),reply(session,frame(0x271,1)).payload)
        assertArrayEquals(ascii(""),reply(session,frame(0x271,2)).payload)
        name=null;assertArrayEquals(ascii(""),reply(session,frame(0x271,1)).payload)
    }
    @Test fun dirtyFileNotificationIsBoundedSessionStateAndNeverAPointWrite() {
        var reads=0
        val session=EpsonPointEditorProtocol(123,readPoint={reads++;null})
        val names=ascii("robot1.pts\u0000Route.pts")
        assertEquals(0x65L,reply(session,frame(0x304,names.size.toLong(),names)).opcode)
        assertEquals(setOf("robot1.pts","route.pts"),session.editedFiles);assertEquals(0,reads)
        assertEquals(4660L,reply(session,frame(0x304,1,names)).parameter)
        assertEquals(setOf("robot1.pts","route.pts"),session.editedFiles)
        val escaping=ascii("../route.pts")
        assertEquals(4660L,reply(session,frame(0x304,escaping.size.toLong(),escaping)).parameter)
        assertEquals(0x65L,reply(session,frame(0x304)).opcode);assertTrue(session.editedFiles.isEmpty())
        session.close();assertEquals(4660L,reply(session,frame(0x304)).parameter)
    }
    private fun reply(session:EpsonPointEditorProtocol,request:EpsonFrame):EpsonFrame {
        val response=session.respond(request);assertNotNull(response);return requireNotNull(response)
    }
    private fun queryPoint(robot:Long,index:Int)=EpsonFrame(1,0,0x26a,robot,0,ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(index).array())
    private fun frame(op:Long,parameter:Long=0,bytes:ByteArray=byteArrayOf())=
        EpsonFrame(1,0,op,parameter,bytes.size,bytes.copyOf(maxOf(4,bytes.size)))
    private fun ascii(value:String)=(value+"\u0000").toByteArray(Charsets.US_ASCII)
}
