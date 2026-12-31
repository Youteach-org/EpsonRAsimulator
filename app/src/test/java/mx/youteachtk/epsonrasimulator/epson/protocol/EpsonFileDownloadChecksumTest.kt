package mx.youteachtk.epsonrasimulator.epson.protocol

import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.*
import org.junit.Test

class EpsonFileDownloadChecksumTest {
    @Test fun nativeExportChecksumUsesActualWholeBytesIncludingOddFinalByte() {
        val store=EpsonProjectFileStore();val owner=Any();check(store.acquire(owner))
        val metadata=ByteArray(40).also {ByteBuffer.wrap(it).order(ByteOrder.LITTLE_ENDIAN).putShort(8,0x7fff.toShort())}
        check(store.commit(owner,"route.pts",byteArrayOf(0x01,0x23,0x45),metadata));store.release(owner)
        val session=EpsonFileTransferProtocol(1,store)
        session.respond(frame(0x97,2,"C:\\opaque.pts\u0000".toByteArray()))
        val response=session.respond(frame(0x18,bytes="\\Mounted Volume\\Project\\route.pts\u0000".toByteArray()))!!
        assertEquals(0x2344,ByteBuffer.wrap(response.payload).order(ByteOrder.LITTLE_ENDIAN).getShort(8).toInt() and 0xffff)
        assertEquals(0x7fff,ByteBuffer.wrap(store.fileInformation("route.pts")!!).order(ByteOrder.LITTLE_ENDIAN).getShort(8).toInt() and 0xffff)
        session.close()
    }
    private fun frame(op:Long,parameter:Long=0,bytes:ByteArray=byteArrayOf())=
        EpsonFrame(1,0,op,parameter,bytes.size,bytes.copyOf(maxOf(4,bytes.size)))
}
