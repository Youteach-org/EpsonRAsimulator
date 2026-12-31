package mx.youteachtk.epsonrasimulator.epson.protocol

import org.junit.Assert.*
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class EpsonFileTransferProtocolTest {
    @Test fun editorSaveAllPrepareKeepsExclusiveOwnershipUntilRelease() {
        val store=EpsonProjectFileStore();val owner=Any();check(store.acquire(owner))
        check(store.commit(owner,"robot1.pts",byteArrayOf(1)));store.release(owner)
        val first=EpsonFileTransferProtocol(1,store)
        val second=EpsonFileTransferProtocol(2,store)
        try {
            assertEquals(0x98L,first.respond(frame(0x97,0x10001,path("robot1.pts")))!!.opcode)
            assertEquals(0x65L,first.respond(frame(0x14,bytes=header("robot1.pts",1)))!!.opcode)
            for(mode in listOf(1L,0x10001L))
                assertEquals(4660L,second.respond(frame(0x97,mode,path("robot1.pts")))!!.parameter)
            assertEquals(4660L,second.respond(frame(0x14,bytes=header("robot1.pts",1)))!!.parameter)
            assertArrayEquals(byteArrayOf(1),store.snapshot().getValue("robot1.pts"))
            assertEquals(0x16L,first.respond(frame(0x15,0x10001,byteArrayOf(7)))!!.opcode)
            assertEquals(0x65L,first.respond(frame(0x17))!!.opcode)
            assertArrayEquals(byteArrayOf(7),store.snapshot().getValue("robot1.pts"))
            assertEquals(4660L,second.respond(frame(0x97,0x10001,path("robot1.pts")))!!.parameter)
            assertEquals(0x98L,first.respond(frame(0x97,5))!!.opcode)
            assertEquals(0x98L,second.respond(frame(0x97,0x10001,path("robot1.pts")))!!.opcode)
        } finally {first.close();second.close()}
    }

    @Test fun unknownPrepareFlagsAndUnsafeEditorPathsAreRejected() {
        val store=EpsonProjectFileStore()
        val session=EpsonFileTransferProtocol(1,store)
        try {
            for(mode in listOf(0L,3L,4L,0x10000L,0x10002L,0x10005L,0x20001L,0xffff0001L)) {
                assertEquals(4660L,session.respond(frame(0x97,mode,path("robot1.pts")))!!.parameter)
            }
            for(name in listOf("../robot1.pts","..\\robot1.pts","C:robot1.pts","folder/robot1.pts")) {
                assertEquals(4660L,session.respond(frame(0x97,0x10001,path(name)))!!.parameter)
            }
            val validPath=path("robot1.pts")
            for(bytes in listOf(validPath.dropLast(1).toByteArray(),validPath+byteArrayOf(0)))
                assertEquals(4660L,session.respond(frame(0x97,0x10001,bytes))!!.parameter)
            assertTrue(store.snapshot().isEmpty())
            assertEquals(0x98L,session.respond(frame(0x97,0x10001,validPath))!!.opcode)
        } finally {session.close()}
        assertEquals(4660L,session.respond(frame(0x97,0x10001,path("robot1.pts")))!!.parameter)
    }

    @Test fun nativeProjectEnumerationListsCommittedFilesAcrossReconnect() {
        val store=EpsonProjectFileStore();val owner=Any();check(store.acquire(owner))
        for(name in listOf("lab.sprj","main.prg","main.obj","lab.obj","robot1.pts","plus+name.pts"))
            check(store.commit(owner,name,byteArrayOf(1),persistPoints=false))
        store.release(owner)
        val session=EpsonFileTransferProtocol(123,store)
        session.respond(frame(0x97,1,path("staged.prg")))
        session.respond(frame(0x14,bytes=header("staged.prg",1)))
        val query=frame(0x236,1,enumQuery("*.*"))
        val reply=session.respond(query)
        assertNotNull("RC+ project synchronization needs SpelEnumFiles before object comparison",reply)
        assertEquals(0x237L,reply!!.opcode);assertEquals(6L,reply.parameter)
        assertEquals(123,reply.fieldB)
        assertArrayEquals("lab.obj\u0000lab.sprj\u0000main.obj\u0000main.prg\u0000plus+name.pts\u0000robot1.pts\u0000".toByteArray(),reply.payload)
        session.close()
        val reconnected=EpsonFileTransferProtocol(124,store)
        val points=reconnected.respond(frame(0x236,1,enumQuery("*.PTS")))!!
        assertEquals(2L,points.parameter)
        assertArrayEquals("plus+name.pts\u0000robot1.pts\u0000".toByteArray(),points.payload)
        val absent=reconnected.respond(frame(0x236,1,enumQuery("missing*.*")))!!
        assertEquals(0x237L,absent.opcode);assertEquals(0L,absent.parameter)
        assertEquals(0,absent.declaredLength);assertArrayEquals(ByteArray(4),absent.wireBody)
    }

    @Test fun enumerationIncludesRuntimeSavesAndDropsOldProjectFiles() {
        val store=EpsonProjectFileStore();val owner=Any();check(store.acquire(owner))
        check(store.commit(owner,"a.sprj",byteArrayOf(1)))
        check(store.commit(owner,"old.prg",byteArrayOf(2)));store.release(owner)
        store.savePoints("saved.pts",EpsonPointTable.encode(emptyMap()))
        val session=EpsonFileTransferProtocol(1,store)
        assertArrayEquals("saved.pts\u0000".toByteArray(),session.respond(frame(0x236,1,enumQuery("*.pts")))!!.payload)
        check(store.acquire(owner));check(store.commit(owner,"b.sprj",byteArrayOf(3)));store.release(owner)
        val switched=session.respond(frame(0x236,1,enumQuery("*.*")))!!
        assertEquals(1L,switched.parameter);assertArrayEquals("b.sprj\u0000".toByteArray(),switched.payload)
    }

    @Test fun enumerationRejectsMalformedOrEscapingQueriesWithoutInterruptingUpload() {
        val store=EpsonProjectFileStore();val session=EpsonFileTransferProtocol(1,store)
        session.respond(frame(0x97,1,path("main.prg")))
        session.respond(frame(0x14,bytes=header("main.prg",1)))
        val valid=frame(0x236,1,enumQuery("*.*"))
        val invalid=listOf(valid.copy(parameter=0),valid.copy(declaredLength=valid.declaredLength-1),
            frame(0x236,1,"C:\\private\u0000*.*\u0000".toByteArray()),
            frame(0x236,1,enumQuery("../*")),frame(0x236,1,enumQuery("..\\*")),
            frame(0x236,1,enumQuery("")),frame(0x236,1,enumQuery("*".repeat(129))),
            frame(0x236,1,enumQuery("*.*")+byteArrayOf(0)),
            frame(0x236,1,enumQuery("*.*").dropLast(1).toByteArray()))
        for(query in invalid) {
            val rejected=session.respond(query)
            assertNotNull(rejected);assertEquals(0x66L,rejected!!.opcode);assertEquals(4660L,rejected.parameter)
            assertEquals(0x236,ByteBuffer.wrap(rejected.wireBody).order(ByteOrder.LITTLE_ENDIAN).int)
        }
        assertEquals(0x16L,session.respond(frame(0x15,0x10001,byteArrayOf(7)))!!.opcode)
        assertEquals(0x65L,session.respond(frame(0x17))!!.opcode)
        assertArrayEquals(byteArrayOf(7),store.snapshot().getValue("main.prg"))
        session.close()
        assertEquals(4660L,session.respond(valid)!!.parameter)
    }

    private fun enumQuery(filter:String)="\\Mounted Volume\\Project\\\u0000$filter\u0000".toByteArray(Charsets.US_ASCII)

    @Test fun fileInformationSurvivesReleaseAndReconnectWithUploadedMetadata() {
        val store=EpsonProjectFileStore()
        val session=EpsonFileTransferProtocol(123,store)
        val metadata=header("Main.prg",3)
        val fields=ByteBuffer.wrap(metadata).order(ByteOrder.LITTLE_ENDIAN)
        fields.putShort(8,0x1234.toShort())
        for (offset in listOf(16,24,32)) fields.putLong(offset,133000000000000000L+offset)
        metadata[12]=99 // reserved bytes are not returned to the client
        session.respond(frame(0x97,1,path("Main.prg")))
        session.respond(frame(0x14,bytes=metadata))
        session.respond(frame(0x15,0x10003,byteArrayOf(1,2,3)))
        session.respond(frame(0x17))
        session.respond(frame(0x97,5))
        session.close()
        val reply=EpsonFileTransferProtocol(124,store).respond(frame(0x8c,bytes=path("MAIN.PRG")))
        assertNotNull(reply)
        assertEquals(0x8dL,reply!!.opcode)
        assertEquals(82,reply.declaredLength)
        val result=ByteBuffer.wrap(reply.payload).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(32,result.getInt(0)); assertEquals(3,result.getInt(4))
        assertEquals(0x1234.toShort(),result.getShort(8))
        for (offset in listOf(16,24,32)) assertEquals(fields.getLong(offset),result.getLong(offset))
        assertTrue(reply.payload.copyOfRange(10,16).all { it==0.toByte() })
        assertTrue(reply.payload.copyOfRange(40,82).all { it==0.toByte() })
    }

    @Test fun metadataReadsNeverPublishStagedFilesOrInterruptTransfer() {
        val session=EpsonFileTransferProtocol(1,EpsonProjectFileStore())
        session.respond(frame(0x97,1,path("main.prg")))
        session.respond(frame(0x14,bytes=header("main.prg",1)))
        val missing=session.respond(frame(0x8c,bytes=path("main.prg")))
        assertNotNull(missing)
        assertEquals(1103L,missing!!.parameter)
        assertEquals(4660L,session.respond(frame(0x8c,1,path("main.prg")))!!.parameter)
        assertEquals(4660L,session.respond(frame(0x8c,bytes=path("../escape")))!!.parameter)
        assertEquals(0x16L,session.respond(frame(0x15,0x10001,byteArrayOf(7)))!!.opcode)
        assertEquals(0x65L,session.respond(frame(0x17))!!.opcode)
        assertEquals(0x8dL,session.respond(frame(0x8c,bytes=path("main.prg")))!!.opcode)
        session.close()
        assertEquals(4660L,session.respond(frame(0x8c,bytes=path("main.prg")))!!.parameter)
    }

    @Test fun projectIdentityReportsNoLoadedProjectWithoutDisturbingUpload() {
        val store=EpsonProjectFileStore()
        val session=EpsonFileTransferProtocol(123,store)
        val editor=EpsonPointEditorProtocol(123)
        fun checkNoProject() {
            assertNull(session.respond(frame(0x161)))
            val reply=editor.respond(frame(0x161))
            assertNotNull(reply)
            assertEquals(0x66L,reply!!.opcode)
            assertEquals(1104L,reply.parameter)
        }
        checkNoProject()
        session.respond(frame(0x97,1,path("main.prg")))
        session.respond(frame(0x14,bytes=header("main.prg",1)))
        checkNoProject()
        assertEquals(4660L,editor.respond(frame(0x161,1))!!.parameter)
        assertEquals(0x16L,session.respond(frame(0x15,0x10001,byteArrayOf(7)))!!.opcode)
        assertEquals(0x65L,session.respond(frame(0x17))!!.opcode)
        checkNoProject() // file transfer alone does not load/compile a project
        assertArrayEquals(byteArrayOf(7),store.snapshot().getValue("main.prg"))
        session.close()
        editor.close()
        assertEquals(4660L,editor.respond(frame(0x161))!!.parameter)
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
