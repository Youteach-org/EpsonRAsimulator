package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.runtime.*
import org.junit.Assert.*
import org.junit.Test

class EpsonPointSaveEventTest {
    @Test fun committedSaveNotifiesOnlyItsOwningConnectedPeerWithNativeFilename() {
        val files=EpsonProjectFileStore();val uploader=Any();check(files.acquire(uploader))
        check(files.commit(uploader,"main.prg","Function main\nP1=XY(1,2,3,0)\nSavePoints \"robot1.pts\"\nOut 9,62\nFend".toByteArray()));files.release(uploader)
        val runtime=AppRuntimeFactory.createDefault().runtime;val controller=EpsonSourceProgramController(runtime,files)
        val received=mutableListOf<EpsonFrame>();val otherReceived=mutableListOf<EpsonFrame>()
        val owner=EpsonProgramProtocol(123,controller,emit={received.addAll(it)})
        val other=EpsonProgramProtocol(123,controller,emit={otherReceived.addAll(it)})
        assertEquals(0x65L,owner.respond(EpsonFrame(1,0,0x15e,0,0,ByteArray(4)))!!.opcode)
        other.respond(EpsonFrame(2,0,0x16b,0,0,ByteArray(4)))
        assertEquals(0x65L,owner.respond(EpsonFrame(1,0,0x193,0,0,ByteArray(4)))!!.opcode)
        runtime.dispatch(RuntimeCommand.AdvanceSimulation(100))
        assertTrue(files.snapshot().containsKey("robot1.pts"))
        val saved=received.filter {it.opcode==0x2faL}
        assertEquals(1,saved.size);assertEquals(1L,saved.single().parameter)
        assertArrayEquals("robot1.pts\u0000".toByteArray(),saved.single().payload)
        assertTrue(otherReceived.none {it.opcode==0x2faL})
        owner.close();other.close()
    }
}
