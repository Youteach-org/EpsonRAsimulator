package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.runtime.*
import mx.youteachtk.epsonrasimulator.runtime.task.*
import org.junit.Assert.*
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class EpsonTaskStatusProtocolTest {
    private fun query(selector: Long=1) = EpsonFrame(2,0,0x23c,selector,0,ByteArray(4))
    private fun intAt(frame: EpsonFrame, offset: Int) = ByteBuffer.wrap(frame.payload).order(ByteOrder.LITTLE_ENDIAN).getInt(offset)

    @Test fun emptyRuntimeHas59UnusedSlotsAndNoActiveTasks() {
        val protocol=EpsonTaskStatusProtocol(123) { TaskRuntimeState() }
        val all=protocol.respond(query())!!
        assertEquals(0x23dL,all.opcode)
        assertEquals(59L,all.parameter)
        assertEquals(5133,all.declaredLength)
        assertEquals((1..32).toList()+(65..80).toList()+(257..267).toList(),List(59){intAt(all,it*87+69)})
        repeat(59){assertEquals(0,all.payload[it*87+73].toInt());assertEquals(0,all.payload[it*87].toInt())}
        val active=protocol.respond(query(2))!!
        assertEquals(0L,active.parameter)
        assertEquals(0,active.declaredLength)
        assertArrayEquals(ByteArray(4),active.wireBody)
    }

    @Test fun readsActualRuntimeWaitPauseAndCompletionWithoutMutatingIt() {
        val runtime=AppRuntimeFactory.createDefault().runtime
        val id=TaskId("wire-task")
        runtime.dispatch(RuntimeCommand.LoadTask(TaskProgram(id,"Delay task",listOf(SimAction.Delay(100)))))
        val protocol=EpsonTaskStatusProtocol(123) { runtime.state.taskState }
        runtime.dispatch(RuntimeCommand.StartClock)
        runtime.dispatch(RuntimeCommand.StartTask(id))
        runtime.dispatch(RuntimeCommand.AdvanceSimulation(10))
        val before=runtime.state
        val waiting=protocol.respond(query(2))!!
        assertEquals(1L,waiting.parameter)
        assertEquals(10,waiting.payload[73].toInt())
        assertEquals(1,intAt(waiting,69))
        assertEquals(before,runtime.state)
        runtime.dispatch(RuntimeCommand.PauseTask(id))
        assertEquals(6,protocol.respond(query(2))!!.payload[73].toInt())
        runtime.dispatch(RuntimeCommand.ResumeTask(id))
        runtime.dispatch(RuntimeCommand.AdvanceSimulation(100))
        assertEquals(TaskStatus.FINISHED,runtime.state.taskState.tasks.getValue(id).status)
        assertEquals(0L,protocol.respond(query(2))!!.parameter)
        assertEquals(3,protocol.respond(query())!!.payload[73].toInt())
    }

    @Test fun allTableCarriesKnownRunHaltAndAbortCodesWithBoundedNames() {
        val id=TaskId("mapping")
        val program=TaskProgram(id,"X".repeat(100)+"\u0000",listOf(SimAction.Delay(1)))
        for ((state,wire) in listOf(TaskStatus.RUNNING to 1,TaskStatus.HALTED to 5,TaskStatus.ABORTED to 2)) {
            val current=TaskRuntimeState(listOf(id),mapOf(id to SimTaskState(program,state)))
            val protocol=EpsonTaskStatusProtocol(123) { current }
            val all=protocol.respond(query())!!
            assertEquals(wire,all.payload[73].toInt())
            assertEquals(0,all.payload[64].toInt())
            assertEquals(0,intAt(all,65))
            assertEquals(if(state==TaskStatus.ABORTED) 0L else 1L,protocol.respond(query(2))!!.parameter)
        }
    }

    @Test fun invalidRequestsUnavailableRuntimeAndOverflowRejectInsteadOfHidingTasks() {
        val protocol=EpsonTaskStatusProtocol(123) { TaskRuntimeState() }
        for(frame in listOf(query(0),query(3),query().copy(declaredLength=1),query().copy(wireBody=byteArrayOf())))
            assertEquals(0x66L,protocol.respond(frame)!!.opcode)
        assertNull(protocol.respond(query().copy(opcode=0xdead)))
        assertEquals(0x66L,EpsonTaskStatusProtocol(1){null}.respond(query())!!.opcode)
        val tasks=(1..33).map { SimTaskState(TaskProgram(TaskId("task-$it"),"Task $it",listOf(SimAction.Delay(1)))) }
        val large=TaskRuntimeState(tasks.map { it.program.id },tasks.associateBy { it.program.id })
        assertEquals(0x66L,EpsonTaskStatusProtocol(1){large}.respond(query())!!.opcode)
    }
}
