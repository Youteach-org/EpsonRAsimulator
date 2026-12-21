package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.runtime.*
import mx.youteachtk.epsonrasimulator.runtime.task.*
import mx.youteachtk.epsonrasimulator.runtime.io.DigitalIoAddress
import org.junit.Assert.*
import org.junit.Test

class EpsonSourceProgramControllerTest {
    @Test fun guiRemoteMainStartsActualSourceAndRejectsUnmappedProgramNumbers() {
        val store=EpsonProjectFileStore(); put(store,"Function main\nOn 73\nWait 0.1\nOff 73\nFend")
        val runtime=AppRuntimeFactory.createDefault().runtime
        val controller=EpsonSourceProgramController(runtime,store)
        val protocol=EpsonProgramProtocol(123,controller)
        fun request(op: Long, parameter: Long=0, length: Int=0) = EpsonFrame(1,0,op,parameter,length,ByteArray(4))
        assertTrue(controller.open())
        val reply=protocol.respond(request(0x193))
        assertNotNull(reply)
        assertEquals(0x65L,reply!!.opcode)
        assertArrayEquals(byteArrayOf(0x93.toByte(),1,0,0),reply.wireBody)
        runtime.dispatch(RuntimeCommand.AdvanceSimulation(1))
        assertEquals(true,runtime.state.ioState.outputs[DigitalIoAddress(73)])
        assertEquals(4660L,protocol.respond(request(0x193))!!.parameter) // cannot double-start
        runtime.dispatch(RuntimeCommand.AdvanceSimulation(200))
        assertEquals(false,runtime.state.ioState.outputs[DigitalIoAddress(73)])
        assertEquals(TaskStatus.FINISHED,runtime.state.taskState.tasks.values.single().status)
        assertEquals(4660L,protocol.respond(request(0x193,1))!!.parameter)
        assertEquals(4660L,protocol.respond(request(0x193,length=4))!!.parameter)
        protocol.close()
        assertEquals(4660L,protocol.respond(request(0x193))!!.parameter)
    }

    @Test(timeout=3000) fun repeatedCallsToEmptyFunctionsHaveABoundedExpansionBudget() {
        val source=(0..30).joinToString("\n") { index ->
            "Function f$index\n" + (if(index<30) "Call f${index+1}\nCall f${index+1}\n" else "") + "Fend"
        }
        val store=EpsonProjectFileStore(); put(store,source)
        val runtime=AppRuntimeFactory.createDefault().runtime
        assertFalse(EpsonSourceProgramController(runtime,store).open())
        assertTrue(runtime.state.taskState.tasks.isEmpty())
    }
    private fun put(store: EpsonProjectFileStore, source: String) {
        val owner=Any(); check(store.acquire(owner)); check(store.commit(owner,"main.prg",source.toByteArray())); store.release(owner)
    }
    @Test fun uploadedFunctionsExecuteRealIoAndDelayWithHaltResumeAndAbort() {
        val store=EpsonProjectFileStore()
        put(store,"Function main\nOn 73\nCall delay\nOff 73\nFend\nFunction delay\nWait 0.1\nFend")
        val runtime=AppRuntimeFactory.createDefault().runtime
        val controller=EpsonSourceProgramController(runtime,store)
        val owner=Any()
        assertTrue(controller.open())
        assertTrue(controller.start(owner,"main"))
        runtime.dispatch(RuntimeCommand.AdvanceSimulation(1))
        val id=runtime.state.taskState.order.single()
        assertEquals(TaskStatus.WAITING,runtime.state.taskState.tasks.getValue(id).status)
        assertEquals(true,runtime.state.ioState.outputs[DigitalIoAddress(73)])
        assertFalse(controller.control(Any(),1,EpsonTaskControl.ABORT))
        assertTrue(controller.control(owner,1,EpsonTaskControl.HALT))
        assertEquals(TaskStatus.HALTED,runtime.state.taskState.tasks.getValue(id).status)
        assertTrue(controller.control(owner,1,EpsonTaskControl.RESUME))
        runtime.dispatch(RuntimeCommand.AdvanceSimulation(200))
        assertEquals(TaskStatus.FINISHED,runtime.state.taskState.tasks.getValue(id).status)
        assertEquals(false,runtime.state.ioState.outputs[DigitalIoAddress(73)])
        assertTrue(controller.start(owner,"main"))
        assertTrue(controller.control(owner,1,EpsonTaskControl.ABORT))
        assertEquals(TaskStatus.ABORTED,runtime.state.taskState.tasks.getValue(id).status)
    }
    @Test fun unsupportedInvalidRecursiveOrIncompleteProgramsNeverRunPartially() {
        for (source in listOf("Function main\nOn 73\nUnknownCommand\nFend",
            "Function main\nWait NaN\nFend", "Function main\nCall main\nFend",
            "Function main\nWait 1", "Function main\nGo JA(999,0,0,0,0,0)\nFend")) {
            val store=EpsonProjectFileStore(); put(store,source)
            val runtime=AppRuntimeFactory.createDefault().runtime
            val controller=EpsonSourceProgramController(runtime,store)
            assertFalse(source,controller.open())
            assertFalse(controller.start(Any(),"main"))
            assertTrue(runtime.state.taskState.tasks.isEmpty())
            assertNotEquals(true,runtime.state.ioState.outputs[DigitalIoAddress(73)])
        }
    }
    @Test fun disconnectStopsOnlyOwnedTaskAndValidatesMotionBeforeStarting() {
        val store=EpsonProjectFileStore(); put(store,"Function main\nWait 10\nGo JA(1,0,0,0,0,0)\nFend")
        val runtime=AppRuntimeFactory.createDefault().runtime
        val controller=EpsonSourceProgramController(runtime,store); val owner=Any()
        assertTrue(controller.open()); assertTrue(controller.start(owner,"main"))
        controller.disconnect(Any())
        assertNotEquals(TaskStatus.ABORTED,runtime.state.taskState.tasks.values.single().status)
        controller.disconnect(owner)
        assertEquals(TaskStatus.ABORTED,runtime.state.taskState.tasks.values.single().status)
    }
}
