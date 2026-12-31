package mx.youteachtk.epsonrasimulator.epson.protocol

import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.*
import org.junit.Test

class EpsonSavedPointMetadataTest {
    private class Repo:SavedPointRepository {
        val projects=mutableMapOf<String,Map<String,ByteArray>>()
        override fun load(project:String)=projects[project].orEmpty()
        override fun save(project:String,files:Map<String,ByteArray>) {projects[project]=files.mapValues {it.value.copyOf()}}
    }
    @Test fun savedPointMetadataUsesEnvelopeTimestampAndSurvivesRecreationForNativeSync() {
        val repo=Repo();val store=opened(repo)
        val savedMillis=1798693200123L
        val bytes=EpsonPointFileEnvelope.wrap(EpsonPointTable.encode(emptyMap()),savedMillis)
        store.savePoints("route.pts",bytes)
        val expected=(savedMillis+11644473600000L)*10000L
        for(current in listOf(store,opened(repo))) {
            val info=ByteBuffer.wrap(requireNotNull(current.fileInformation("route.pts"))).order(ByteOrder.LITTLE_ENDIAN)
            assertEquals(bytes.size,info.getInt(4))
            for(offset in listOf(16,24,32)) assertEquals(expected,info.getLong(offset))
            val session=EpsonFileTransferProtocol(1,current)
            session.respond(frame(0x97,2,ascii("C:\\opaque.pts")))
            val response=session.respond(frame(0x18,bytes=ascii("\\Mounted Volume\\Project\\route.pts")))!!
            assertEquals(0x19L,response.opcode)
            assertEquals(expected,ByteBuffer.wrap(response.payload).order(ByteOrder.LITTLE_ENDIAN).getLong(32))
            session.close()
        }
    }
    private fun opened(repo:Repo):EpsonProjectFileStore {
        val store=EpsonProjectFileStore(repo);val owner=Any();check(store.acquire(owner))
        check(store.commit(owner,"lab.sprj","sGUID=\"00000000-0000-0000-0000-000000000001\"\r\n".toByteArray()))
        store.release(owner);return store
    }
    private fun frame(op:Long,parameter:Long=0,bytes:ByteArray=byteArrayOf())=
        EpsonFrame(1,0,op,parameter,bytes.size,bytes.copyOf(maxOf(4,bytes.size)))
    private fun ascii(value:String)=(value+"\u0000").toByteArray(Charsets.US_ASCII)
}
