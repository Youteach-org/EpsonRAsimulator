package mx.youteachtk.epsonrasimulator.epson.protocol

import org.junit.Assert.*
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class EpsonFileTransferProtocolTest {
    @Test fun projectIdentityReportsNoLoadedProjectWithoutDisturbingUpload() {
        val store=EpsonProjectFileStore()
        val session=EpsonFileTransferProtocol(123,store)
        fun checkNoProject() {
            val reply=session.respond(frame(0x161))
            assertNotNull(reply)
            assertEquals(0x66L,reply!!.opcode)
            assertEquals(1104L,reply.parameter)
        }
        checkNoProject()
        session.respond(frame(0x97,1,path("main.prg")))
        session.respond(frame(0x14,bytes=header("main.prg",1)))
        checkNoProject()
        assertEquals(4660L,session.respond(frame(0x161,1))!!.parameter)
        assertEquals(0x16L,session.respond(frame(0x15,0x10001,byteArrayOf(7)))!!.opcode)
        assertEquals(0x65L,session.respond(frame(0x17))!!.opcode)
        checkNoProject() // file transfer alone does not load/compile a project
        assertArrayEquals(byteArrayOf(7),store.snapshot().getValue("main.prg"))
        session.close()
        assertEquals(4660L,session.respond(frame(0x161))!!.parameter)
    }

    @Test fun storeCapacityAndFailedReplacementPreserveCommittedFiles() {
        val store=EpsonProjectFileStore(); val owner=Any(); check(store.acquire(owner))
        repeat(4) { assertTrue(store.commit(owner,"$it.prg",ByteArray(EpsonProjectFileStore.MAX_FILE_BYTES))) }
        assertFalse(store.commit(owner,"extra.prg",byteArrayOf(1)))
        assertFalse(store.commit(owner,"0.prg",ByteArray(EpsonProjectFileStore.MAX_FILE_BYTES+1)))
        assertEquals(EpsonProjectFileStore.MAX_FILE_BYTES,store.snapshot().getValue("0.prg").size)
        store.release(owner)
        val countStore=EpsonProjectFileStore(); check(countStore.acquire(owner))
        repeat(64) { assertTrue(countStore.commit(owner,"$it.prg",byteArrayOf(7))) }
        assertFalse(countStore.commit(owner,"extra.prg",byteArrayOf(9)))
        countStore.release(owner)
        val session=EpsonFileTransferProtocol(1,countStore)
        session.respond(frame(0x97,1,path("0.prg")))
        session.respond(frame(0x14,bytes=header("0.prg",10)))
        assertEquals(0x66L,session.respond(frame(0x17))!!.opcode)
        assertArrayEquals(byteArrayOf(7),countStore.snapshot().getValue("0.prg"))
    }
    private fun frame(op: Long, parameter: Long = 0, bytes: ByteArray = ByteArray(0)) =
        EpsonFrame(1,0,op,parameter,bytes.size,bytes.copyOf(maxOf(4,bytes.size)))
    private fun path(name: String) = "\\Mounted Volume\\Project\\$name\u0000".toByteArray()
    private fun header(name: String, size: Int) = ByteArray(300).also {
        ByteBuffer.wrap(it).order(ByteOrder.LITTLE_ENDIAN).putInt(0,32).putInt(4,size)
        path(name).copyInto(it,40)
    }
    @Test fun segmentedUploadIsAtomicAndPreservesSourceExactly() {
        val store = EpsonProjectFileStore()
        val session = EpsonFileTransferProtocol(123,store)
        val source = ByteArray(70174) { (it%127).toByte() }
        assertEquals(0x98L,session.respond(frame(0x97,1,path("main.prg")))!!.opcode)
        assertEquals(0x65L,session.respond(frame(0x14,bytes=header("main.prg",source.size)))!!.opcode)
        val chunk = frame(0x15,0x10000L+65520,source.copyOfRange(0,65520))
        assertEquals(chunk.parameter,session.respond(chunk)!!.parameter)
        assertTrue(store.snapshot().isEmpty())
        assertEquals(0x16L,session.respond(frame(0x15,0x20000L+4654,source.copyOfRange(65520,source.size)))!!.opcode)
        assertEquals(0x65L,session.respond(frame(0x17))!!.opcode)
        assertArrayEquals(source,store.snapshot().getValue("main.prg"))
        assertEquals(0x98L,session.respond(frame(0x97,5))!!.opcode)
    }
    @Test fun incompleteReorderedOversizedAndEscapingTransfersCannotPublish() {
        val store=EpsonProjectFileStore()
        for (name in listOf("../main.prg","..\\main.prg","C:main.prg")) {
            assertEquals(0x66L,EpsonFileTransferProtocol(1,store).respond(frame(0x97,1,path(name)))!!.opcode)
        }
        fun started(size: Int=4): EpsonFileTransferProtocol = EpsonFileTransferProtocol(1,store).also {
            it.respond(frame(0x97,1,path("main.prg")))
            it.respond(frame(0x14,bytes=header("main.prg",size)))
        }
        assertEquals(0x66L,started().respond(frame(0x17))!!.opcode)
        assertEquals(0x66L,started().respond(frame(0x15,0x20004,ByteArray(4)))!!.opcode)
        val oversized=EpsonFileTransferProtocol(1,store)
        oversized.respond(frame(0x97,1,path("main.prg")))
        assertEquals(0x66L,oversized.respond(frame(0x14,bytes=header("main.prg",Int.MAX_VALUE)))!!.opcode)
        started().close()
        assertTrue(store.snapshot().isEmpty())
        val first=started()
        val second=EpsonFileTransferProtocol(2,store)
        assertEquals(0x66L,second.respond(frame(0x97,1,path("other.prg")))!!.opcode)
        first.close()
        assertEquals(0x98L,second.respond(frame(0x97,1,path("other.prg")))!!.opcode)
        second.close()
    }
}
