package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.runtime.*
import mx.youteachtk.epsonrasimulator.runtime.io.DigitalIoAddress
import mx.youteachtk.epsonrasimulator.runtime.task.TaskStatus
import org.junit.Assert.*
import org.junit.Test

class EpsonNumericFailureProtocolTest {
    @Test fun arithmeticAbortIsReportedAsAbortedAndNeverAsSuccessfulCompletion() {
        for(delayed in listOf(false,true)) {
            val source="""
                Function main
                  Real divisor
                  divisor = 1
                  If Sw(1) = On Then
                    divisor = 0
                  EndIf
                  ${if(delayed) "Wait 0.1" else ""}
                  divisor = 1 / divisor
                  On 73
                  Go JA(10,0,0,0,0,0)
                Fend
            """.trimIndent()
            val store=EpsonProjectFileStore();val writer=Any()
            check(store.acquire(writer));check(store.commit(writer,"main.prg",source.toByteArray()));store.release(writer)
            val runtime=AppRuntimeFactory.createDefault().runtime
            runtime.dispatch(RuntimeCommand.SetDigitalInput(DigitalIoAddress(1),true))
            val before=runtime.state.jointState
            val controller=EpsonSourceProgramController(runtime,store)
            val events=mutableListOf<EpsonFrame>()
            val protocol=EpsonProgramProtocol(123,controller) {events.addAll(it)}
            fun request(op: Long,parameter: Long=0)=EpsonFrame(1,0,op,parameter,0,ByteArray(4))
            assertEquals(0x65L,protocol.respond(request(0x15e))?.opcode)
            // ACK acknowledges the accepted start; terminal events carry its outcome.
            assertEquals(0x65L,protocol.respond(request(0x193))?.opcode)
            if(delayed) {
                assertEquals(TaskStatus.WAITING,runtime.state.taskState.tasks.values.single().status)
                runtime.dispatch(RuntimeCommand.AdvanceSimulation(200))
            }
            val task=runtime.state.taskState.tasks.values.single()
            assertEquals(TaskStatus.ABORTED,task.status)
            assertTrue(task.failureMessage?.contains("Division by zero")==true)
            assertNull(runtime.state.motionOwner)
            assertEquals(before,runtime.state.jointState)
            assertFalse(runtime.state.ioState.outputs[DigitalIoAddress(73)]==true)
            val terminal=events.filter {it.opcode==0x2efL && (it.parameter and 0xffffL) in listOf(2L,3L)}
            assertEquals(listOf(2L),terminal.map {it.parameter and 0xffffL})
            val status=EpsonTaskStatusProtocol(123) {runtime.state.taskState}.respond(request(0x23c,1))!!
            assertEquals(2,status.wireBody[73].toInt())
            // Resume cannot revive an aborted task or execute its following effects.
            assertEquals(0x66L,protocol.respond(request(0x196))?.opcode)
            val count=events.size
            runtime.dispatch(RuntimeCommand.AdvanceSimulation(1000))
            assertEquals(count,events.size)
            assertEquals(before,runtime.state.jointState)
            assertEquals(TaskStatus.ABORTED,runtime.state.taskState.tasks.values.single().status)
            protocol.close()
        }
    }
}
