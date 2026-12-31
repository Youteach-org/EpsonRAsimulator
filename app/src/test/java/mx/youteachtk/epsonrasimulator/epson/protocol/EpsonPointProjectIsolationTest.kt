package mx.youteachtk.epsonrasimulator.epson.protocol

import org.junit.Assert.*
import org.junit.Test

class EpsonPointProjectIsolationTest {
    private class Repo:SavedPointRepository {
        val projects=mutableMapOf<String,Map<String,ByteArray>>()
        override fun load(project:String)=projects[project].orEmpty()
        override fun save(project:String,files:Map<String,ByteArray>) {projects[project]=files.mapValues {it.value.copyOf()}}
    }
    @Test fun sameFilenameDifferentGuidSeparatesDurablePointsAndDoesNotImportLegacyFiles() {
        val repo=Repo();val store=EpsonProjectFileStore(repo)
        put(store,"lab.sprj",byteArrayOf());store.savePoints("legacy.pts",points())
        put(store,"lab.sprj",project(1));assertFalse(store.snapshot().containsKey("legacy.pts"))
        store.savePoints("first.pts",points())
        put(store,"lab.sprj",project(2));assertFalse(store.snapshot().containsKey("first.pts"))
        store.savePoints("second.pts",points())
        val restored=EpsonProjectFileStore(repo);put(restored,"lab.sprj",project(1))
        assertTrue(restored.snapshot().containsKey("first.pts"));assertFalse(restored.snapshot().containsKey("second.pts"))
        assertFalse(restored.snapshot().containsKey("legacy.pts"))
        val legacy=EpsonProjectFileStore(repo);put(legacy,"lab.sprj",byteArrayOf())
        assertTrue(legacy.snapshot().containsKey("legacy.pts"));assertFalse(legacy.snapshot().containsKey("first.pts"))
    }
    @Test fun downloadRejectsChangedProjectIncludingSameNameWithDifferentGuid() {
        for(nextName in listOf("lab.sprj","other.sprj")) {
            val store=EpsonProjectFileStore();put(store,"lab.sprj",project(1));put(store,"route.pts",byteArrayOf(1,2))
            val session=EpsonFileTransferProtocol(1,store)
            assertEquals(0x98L,session.respond(frame(0x97,2,ascii("C:\\opaque.pts")))!!.opcode)
            assertEquals(0x19L,session.respond(frame(0x18,bytes=path("route.pts")))!!.opcode)
            assertEquals(0x1bL,session.respond(frame(0x1a,0x10001))!!.opcode)
            put(store,nextName,project(2))
            assertEquals(4660L,session.respond(frame(0x1a,0x20001))!!.parameter)
            session.close()
        }
    }
    @Test fun savedPointPlusNameCanBeQueriedAndDownloadedByNativeTransfer() {
        val store=EpsonProjectFileStore();put(store,"lab.sprj",project(1));store.savePoints("route+v2.pts",points())
        val session=EpsonFileTransferProtocol(1,store)
        assertEquals(0x8dL,session.respond(frame(0x8c,bytes=path("route+v2.pts")))!!.opcode)
        assertEquals(0x98L,session.respond(frame(0x97,2,ascii("C:\\opaque.pts")))!!.opcode)
        assertEquals(0x19L,session.respond(frame(0x18,bytes=path("route+v2.pts")))!!.opcode)
        session.close()
    }
    @Test fun changingAnEstablishedProjectIdentityDropsEveryPreviousUploadedSourceAndPointFile() {
        val store=EpsonProjectFileStore()
        put(store,"main.prg","Function main\nWait 1\nFend".toByteArray());put(store,"robot1.pts",points())
        put(store,"lab.sprj",project(1))
        assertTrue(store.snapshot().containsKey("main.prg"))
        put(store,"lab.sprj",project(2))
        assertEquals(setOf("lab.sprj"),store.snapshot().keys)
        assertNull(store.fileInformation("main.prg"));assertNull(store.fileInformation("robot1.pts"))
    }
    @Test fun switchingAwayAndBackInvalidatesAnExistingDownload() {
        val store=EpsonProjectFileStore();put(store,"lab.sprj",project(1));put(store,"robot1.pts",points())
        val session=EpsonFileTransferProtocol(123,store)
        assertEquals(0x98L,session.respond(frame(0x97,2,ascii("C:\\lab\\out.pts")))!!.opcode)
        assertEquals(0x19L,session.respond(frame(0x18,bytes=path("robot1.pts")))!!.opcode)
        put(store,"lab.sprj",project(2));put(store,"lab.sprj",project(1))
        assertEquals(0x66L,session.respond(frame(0x1a,0x10001))!!.opcode)
    }
    private fun points()="sVersion=\"2.0.0\"\r\nnNumberOfPoints=0\r\n".toByteArray()
    private fun project(id:Int)="sGUID=\"00000000-0000-0000-0000-${id.toString().padStart(12,'0')}\"\r\n".toByteArray()
    private fun put(store:EpsonProjectFileStore,name:String,bytes:ByteArray) {
        val owner=Any();check(store.acquire(owner));check(store.commit(owner,name,bytes));store.release(owner)
    }
    private fun frame(op:Long,parameter:Long=0,bytes:ByteArray=byteArrayOf())=
        EpsonFrame(1,0,op,parameter,bytes.size,bytes.copyOf(maxOf(4,bytes.size)))
    private fun ascii(value:String)=(value+"\u0000").toByteArray(Charsets.US_ASCII)
    private fun path(name:String)=ascii("\\Mounted Volume\\Project\\$name")
}
