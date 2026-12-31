package mx.youteachtk.epsonrasimulator.epson.protocol

import org.junit.Assert.*
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class EpsonPointFileCommitTest {
    @Test fun rejectedEditorUpdateKeepsPreviousFileAndDoesNotPublishToControllerCache() {
        val store=EpsonProjectFileStore();val owner=Any();store.acquire(owner)
        store.commit(owner,"route.pts",byteArrayOf(1,2));store.release(owner)
        val notifications=mutableListOf<String>()
        val session=EpsonFileTransferProtocol(1,store,beforePointCommit={name,bytes->
            assertEquals("route.pts",name);assertArrayEquals(byteArrayOf(3,4),bytes);false
        },pointCommitted={name,_->notifications.add(name)})
        stage(session,"route.pts",byteArrayOf(3,4))
        assertEquals(4660L,session.respond(frame(0x17))!!.parameter)
        assertArrayEquals(byteArrayOf(1,2),store.snapshot().getValue("route.pts"))
        assertTrue(notifications.isEmpty())
        assertTrue(store.acquire(owner));store.release(owner)
    }
    @Test fun controllerCacheNotificationOccursOnlyAfterAtomicFilePublication() {
        val store=EpsonProjectFileStore();val events=mutableListOf<String>()
        val session=EpsonFileTransferProtocol(1,store,beforePointCommit={name,bytes->
            events.add("before");assertFalse(store.snapshot().containsKey(name));bytes[0]=99;true
        },pointCommitted={name,bytes->
            events.add("after");assertArrayEquals(byteArrayOf(3,4),bytes)
            assertArrayEquals(bytes,store.snapshot().getValue(name));bytes[0]=88
        })
        stage(session,"route.pts",byteArrayOf(3,4));assertTrue(events.isEmpty())
        assertEquals(0x65L,session.respond(frame(0x17))!!.opcode)
        assertEquals(listOf("before","after"),events)
        assertArrayEquals(byteArrayOf(3,4),store.snapshot().getValue("route.pts"));session.close()
    }
    private fun stage(session:EpsonFileTransferProtocol,name:String,bytes:ByteArray) {
        val path=("\\Mounted Volume\\Project\\$name\u0000").toByteArray()
        val header=ByteArray(300)
        ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN).putInt(0,32).putInt(4,bytes.size)
        path.copyInto(header,40)
        assertEquals(0x98L,session.respond(frame(0x97,1,path))!!.opcode)
        assertEquals(0x65L,session.respond(frame(0x14,bytes=header))!!.opcode)
        assertEquals(0x16L,session.respond(frame(0x15,(1L shl 16)+bytes.size,bytes))!!.opcode)
    }
    private fun frame(op:Long,parameter:Long=0,bytes:ByteArray=byteArrayOf())=
        EpsonFrame(1,0,op,parameter,bytes.size,bytes.copyOf(maxOf(4,bytes.size)))
}
