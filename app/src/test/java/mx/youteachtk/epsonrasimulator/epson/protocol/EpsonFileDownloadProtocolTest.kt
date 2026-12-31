package mx.youteachtk.epsonrasimulator.epson.protocol

import org.junit.Assert.*
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class EpsonFileDownloadProtocolTest {
    @Test fun nativeDownloadReturnsExactCommittedBytesInSequencedChunks() {
        val bytes=ByteArray(70001) {(32+it%95).toByte()}
        val store=EpsonProjectFileStore();put(store,"route.pts",bytes)
        val session=EpsonFileTransferProtocol(123,store)
        assertEquals(0x98L,session.respond(frame(0x97,2,ascii("C:\\Users\\Fixture\\route.pts")))!!.opcode)
        val metadata=session.respond(frame(0x18,bytes=path("ROUTE.PTS")))!!
        assertEquals(0x19L,metadata.opcode);assertEquals(300,metadata.declaredLength)
        assertEquals(bytes.size,ByteBuffer.wrap(metadata.payload).order(ByteOrder.LITTLE_ENDIAN).getInt(4))
        assertEquals(112,ByteBuffer.wrap(metadata.payload).order(ByteOrder.LITTLE_ENDIAN).getShort(8).toInt() and 0xffff)
        assertTrue(metadata.payload.copyOfRange(10,16).all {it==0.toByte()})
        assertTrue(metadata.payload.copyOfRange(40,300).all {it==0.toByte()})
        val first=session.respond(frame(0x1a,0x1ffef))!!
        assertEquals(0x1bL,first.opcode);assertEquals(0x1ffefL,first.parameter)
        assertArrayEquals(bytes.copyOfRange(0,65519),first.payload)
        val second=session.respond(frame(0x1a,0x21182))!!
        assertArrayEquals(bytes.copyOfRange(65519,70001),second.payload)
        assertEquals(0x65L,session.respond(frame(0x1c,1))!!.opcode)
        assertEquals(0x98L,session.respond(frame(0x97,5))!!.opcode)
        assertArrayEquals(bytes,store.snapshot().getValue("route.pts"))
    }
    @Test fun downloadSnapshotsContentAndMetadataWithoutBlockingAnIndependentWriter() {
        val store=EpsonProjectFileStore();put(store,"route.pts",byteArrayOf(1,2,3))
        val session=EpsonFileTransferProtocol(123,store);begin(session,"route.pts")
        put(store,"route.pts",byteArrayOf(4,5))
        assertArrayEquals(byteArrayOf(1,2,3),session.respond(frame(0x1a,0x10003))!!.payload)
        assertEquals(0x65L,session.respond(frame(0x1c,1))!!.opcode);session.respond(frame(0x97,5))
        val next=begin(session,"route.pts")
        assertEquals(2,ByteBuffer.wrap(next.payload).order(ByteOrder.LITTLE_ENDIAN).getInt(4))
        assertArrayEquals(byteArrayOf(4,5),session.respond(frame(0x1a,0x10002))!!.payload);session.close()
    }
    @Test fun missingAndEscapingPathsDoNotExposeFilesOrKeepTheSessionBusy() {
        val store=EpsonProjectFileStore();put(store,"route.pts",byteArrayOf(1))
        val session=EpsonFileTransferProtocol(123,store)
        session.respond(frame(0x97,2,ascii("C:\\opaque\\target.pts")))
        val missing=session.respond(frame(0x18,bytes=path("missing.pts")))!!
        assertEquals(0x66L,missing.opcode);assertEquals(1103L,missing.parameter)
        assertEquals(0x98L,session.respond(frame(0x97,5))!!.opcode)
        session.respond(frame(0x97,2,ascii("C:\\opaque\\target.pts")))
        assertEquals(4660L,session.respond(frame(0x18,bytes=path("..\\route.pts")))!!.parameter)
        assertEquals(0x19L,begin(session,"route.pts").opcode);session.close()
    }
    @Test fun malformedOrOutOfOrderReadCannotAdvanceOrPublishAnything() {
        val store=EpsonProjectFileStore();put(store,"route.pts",byteArrayOf(1,2,3))
        fun fresh()=EpsonFileTransferProtocol(123,store).also {begin(it,"route.pts")}
        for(request in listOf(frame(0x1a,0x20003),frame(0x1a,0x10000),frame(0x1a,0x10004),
            frame(0x1a,0x10003,byteArrayOf(1)),frame(0x1c,1),frame(0x1c,0))) {
            val session=fresh();assertEquals(4660L,session.respond(request)!!.parameter)
            assertEquals(4660L,session.respond(frame(0x1a,0x10003))!!.parameter);session.close()
        }
        assertArrayEquals(byteArrayOf(1,2,3),store.snapshot().getValue("route.pts"))
    }
    @Test fun emptyFileNeedsNoChunkAndCloseDiscardsOnlyTheReadSession() {
        val store=EpsonProjectFileStore();put(store,"empty.pts",byteArrayOf())
        val session=EpsonFileTransferProtocol(123,store);val metadata=begin(session,"empty.pts")
        assertEquals(0,ByteBuffer.wrap(metadata.payload).order(ByteOrder.LITTLE_ENDIAN).getInt(4))
        assertEquals(0x65L,session.respond(frame(0x1c,1))!!.opcode);session.close()
        assertEquals(4660L,session.respond(frame(0x18,bytes=path("empty.pts")))!!.parameter)
        assertArrayEquals(byteArrayOf(),store.snapshot().getValue("empty.pts"))
    }
    @Test fun downloadCannotReplaceOrInterleaveAnActiveUpload() {
        val store=EpsonProjectFileStore();val session=EpsonFileTransferProtocol(123,store)
        session.respond(frame(0x97,1,path("route.pts")))
        assertEquals(4660L,session.respond(frame(0x97,2,ascii("C:\\opaque\\target.pts")))!!.parameter)
        assertTrue(store.snapshot().isEmpty())
        assertEquals(0x98L,session.respond(frame(0x97,2,ascii("C:\\opaque\\target.pts")))!!.opcode)
        assertEquals(4660L,session.respond(frame(0x97,1,path("route.pts")))!!.parameter);session.close()
    }
    private fun begin(session:EpsonFileTransferProtocol,name:String):EpsonFrame {
        assertEquals(0x98L,session.respond(frame(0x97,2,ascii("C:\\opaque\\target.pts")))!!.opcode)
        return requireNotNull(session.respond(frame(0x18,bytes=path(name))))
    }
    private fun put(store:EpsonProjectFileStore,name:String,bytes:ByteArray) {
        val owner=Any();check(store.acquire(owner));check(store.commit(owner,name,bytes));store.release(owner)
    }
    private fun frame(op:Long,parameter:Long=0,bytes:ByteArray=byteArrayOf())=
        EpsonFrame(1,0,op,parameter,bytes.size,bytes.copyOf(maxOf(4,bytes.size)))
    private fun ascii(value:String)=(value+"\u0000").toByteArray(Charsets.US_ASCII)
    private fun path(name:String)=ascii("\\Mounted Volume\\Project\\$name")
}
