package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.runtime.*
import mx.youteachtk.epsonrasimulator.runtime.task.*
import mx.youteachtk.epsonrasimulator.runtime.io.DigitalIoAddress
import org.junit.Assert.*
import org.junit.Test

class EpsonSourceProgramControllerTest {
    @Test fun disconnectDuringMotionRetainsPoseFilesAndNeverReplaysOnReconnect() {
        val store = EpsonProjectFileStore()
        put(store, "Function main\nSpeed 25\nGo JA(10,0,0,0,0,0)\nOn 74\nFend")
        val files = store.snapshot()
        val runtime = AppRuntimeFactory.createDefault().runtime
        val controller = EpsonSourceProgramController(runtime, store)
        val first = EpsonProgramProtocol(123, controller)
        fun request(op: Long) = EpsonFrame(1, 0, op, 0, 0, ByteArray(4))
        assertEquals(0x65L, first.respond(request(0x15e))?.opcode)
        assertEquals(0x65L, first.respond(request(0x193))?.opcode)
        runtime.dispatch(RuntimeCommand.AdvanceSimulation(1000))
        val pose = runtime.state.jointState.values.toList()
        assertTrue(pose[0] > 0.0 && pose[0] < 10.0)
        first.close()
        assertEquals(TaskStatus.ABORTED, runtime.state.taskState.tasks.values.single().status)
        val next = EpsonProgramProtocol(123, controller)
        assertEquals(1L, next.respond(request(0x16b))?.parameter)
        runtime.dispatch(RuntimeCommand.AdvanceSimulation(20000))
        assertEquals(pose, runtime.state.jointState.values)
        assertNotEquals(true, runtime.state.ioState.outputs[DigitalIoAddress(74)])
        assertEquals(files.keys, store.snapshot().keys)
        files.forEach { (name, bytes) -> assertArrayEquals(bytes, store.snapshot()[name]) }
        next.close()
    }

    @Test fun reconnectedPeerCanCloseAndReopenAnIdleProjectWithoutLosingFiles() {
        val store=EpsonProjectFileStore(); put(store,"Function main\nWait 1\nFend")
        val runtime=AppRuntimeFactory.createDefault().runtime
        val controller=EpsonSourceProgramController(runtime,store)
        val first=EpsonProgramProtocol(123,controller)
        fun request(op:Long,parameter:Long=0)=EpsonFrame(1,0,op,parameter,0,ByteArray(4))
        assertEquals(0x65L,first.respond(request(0x15e))?.opcode)
        assertEquals(0x65L,first.respond(request(0x193))?.opcode)
        runtime.dispatch(RuntimeCommand.AdvanceSimulation(1200))
        first.close()
        val next=EpsonProgramProtocol(123,controller)
        assertEquals(1L,next.respond(request(0x16b))?.parameter)
        assertEquals(0x65L,next.respond(request(0x15f))?.opcode)
        assertEquals(0L,next.respond(request(0x16b))?.parameter)
        assertEquals(4660L,next.respond(request(0x193))?.parameter)
        assertEquals(0x65L,next.respond(request(0x15f))?.opcode)
        assertEquals(0x65L,next.respond(request(0x15e))?.opcode)
        assertEquals(0x65L,next.respond(request(0x193))?.opcode)
        next.close()
    }

    @Test fun closeProjectRejectsActiveTasksAndMalformedRequestsWithoutChangingState() {
        val store=EpsonProjectFileStore(); put(store,"Function main\nWait 5\nFend")
        val runtime=AppRuntimeFactory.createDefault().runtime
        val controller=EpsonSourceProgramController(runtime,store)
        val protocol=EpsonProgramProtocol(123,controller)
        fun request(op:Long,parameter:Long=0)=EpsonFrame(1,0,op,parameter,0,ByteArray(4))
        assertTrue(controller.open())
        assertEquals(4660L,protocol.respond(request(0x15f,1))?.parameter)
        assertTrue(controller.isOpen)
        assertEquals(0x65L,protocol.respond(request(0x193))?.opcode)
        runtime.dispatch(RuntimeCommand.AdvanceSimulation(1))
        assertEquals(4660L,protocol.respond(request(0x15f))?.parameter)
        assertTrue(controller.isOpen)
        assertEquals(TaskStatus.WAITING,runtime.state.taskState.tasks.values.single().status)
        protocol.close()
    }

    @Test fun taskNotificationsFollowRealRuntimeTransitionsWithoutTickFlooding() {
        val store=EpsonProjectFileStore(); put(store,"Function main\nWait 1\nOn 74\nFend")
        val runtime=AppRuntimeFactory.createDefault().runtime
        val controller=EpsonSourceProgramController(runtime,store)
        val events=mutableListOf<EpsonFrame>()
        val protocol=EpsonProgramProtocol(123,controller) { events.addAll(it) }
        fun send(op: Long) = protocol.respond(EpsonFrame(1,0,op,0,0,ByteArray(4)))
        assertTrue(controller.open()); send(0x193)
        assertEquals(listOf(0x2efL,0x2eeL),events.map { it.opcode })
        assertEquals(65537L,events[0].parameter)
        assertEquals(212,events[0].declaredLength)
        assertEquals("main",events[0].payload.takeWhile { it != 0.toByte() }.toByteArray().toString(Charsets.US_ASCII))
        runtime.dispatch(RuntimeCommand.AdvanceSimulation(1))
        assertEquals(2,events.size)
        send(0x194); send(0x196)
        assertEquals(listOf(2,3,2),events.filter { it.opcode==0x2eeL }.map { it.wireBody[0].toInt() })
        runtime.dispatch(RuntimeCommand.AdvanceSimulation(1200))
        assertEquals(65539L,events[events.lastIndex-1].parameter)
        assertEquals(1,events.last().wireBody[0].toInt())
        protocol.close(); val count=events.size
        runtime.dispatch(RuntimeCommand.AdvanceSimulation(1000)); assertEquals(count,events.size)
    }

    @Test fun guiPauseContinueStopAndSpeedControlTheOwnedTask() {
        val store=EpsonProjectFileStore(); put(store,"Function main\nWait 2\nGo JA(10,0,0,0,0,0)\nOn 74\nFend")
        val runtime=AppRuntimeFactory.createDefault().runtime
        val controller=EpsonSourceProgramController(runtime,store)
        val protocol=EpsonProgramProtocol(123,controller)
        fun request(op: Long, parameter: Long=0) = EpsonFrame(1,0,op,parameter,0,ByteArray(4))
        assertTrue(controller.open())
        assertEquals(100L,protocol.respond(request(0x19d))?.parameter)
        assertEquals(0x65L,protocol.respond(request(0x19c,50))?.opcode)
        assertEquals(50L,protocol.respond(request(0x19d))?.parameter)
        assertEquals(0x65L,protocol.respond(request(0x193))?.opcode)
        val task=runtime.state.taskState.tasks.values.single()
        assertEquals(2000L,(task.program.actions[0] as SimAction.Delay).durationMillis)
        assertEquals(4000L,(task.program.actions[1] as SimAction.MoveJoints).durationMillis)
        runtime.dispatch(RuntimeCommand.AdvanceSimulation(2100))
        assertEquals(0x65L,protocol.respond(request(0x194))?.opcode)
        assertEquals(TaskStatus.PAUSED,runtime.state.taskState.tasks.values.single().status)
        assertEquals(0x65L,protocol.respond(request(0x196))?.opcode)
        assertEquals(0x65L,protocol.respond(request(0x195,1))?.opcode)
        runtime.dispatch(RuntimeCommand.AdvanceSimulation(20000))
        assertEquals(TaskStatus.ABORTED,runtime.state.taskState.tasks.values.single().status)
        assertNotEquals(true,runtime.state.ioState.outputs[DigitalIoAddress(74)])
        assertEquals(4660L,protocol.respond(request(0x19c,0))?.parameter)
        assertEquals(4660L,protocol.respond(request(0x19c,101))?.parameter)
    }

    @Test fun sourceSpeedAndInputWaitComposeAcrossSubroutineCalls() {
        val store=EpsonProjectFileStore(); put(store,"""
            Function main
              Call configure
              Call transfer
              Speed 50
              Go JA(-10,0,0,0,0,0)
            Fend
            Function configure
              Speed 25
            Fend
            Function transfer
              Wait Sw(7) = On
              Go JA(10,0,0,0,0,0)
              Wait 0.5
            Fend
        """.trimIndent())
        val runtime=AppRuntimeFactory.createDefault().runtime
        val controller=EpsonSourceProgramController(runtime,store)
        assertTrue(controller.open()); assertTrue(controller.start(Any(),"main"))
        val actions=runtime.state.taskState.tasks.values.single().program.actions
        assertEquals(SimAction.WaitForInput(DigitalIoAddress(7),true),actions[0])
        assertEquals(8000L,(actions[1] as SimAction.MoveJoints).durationMillis)
        assertEquals(500L,(actions[2] as SimAction.Delay).durationMillis)
        assertEquals(4000L,(actions[3] as SimAction.MoveJoints).durationMillis)
        runtime.dispatch(RuntimeCommand.AdvanceSimulation(10000))
        assertEquals(0,runtime.state.taskState.tasks.values.single().actionIndex)
        runtime.dispatch(RuntimeCommand.SetDigitalInput(DigitalIoAddress(7),true))
        runtime.dispatch(RuntimeCommand.AdvanceSimulation(1))
        assertTrue(runtime.state.taskState.tasks.values.single().actionIndex > 0)
    }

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
