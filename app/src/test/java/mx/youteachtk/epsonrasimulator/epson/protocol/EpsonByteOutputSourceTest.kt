package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.runtime.*
import mx.youteachtk.epsonrasimulator.runtime.io.DigitalIoAddress
import mx.youteachtk.epsonrasimulator.runtime.task.TaskStatus
import org.junit.Assert.*
import org.junit.Test

class EpsonByteOutputSourceTest {
    private fun setup(body: String): Pair<SharedRuntime,EpsonSourceProgramController> {
        val files=EpsonProjectFileStore(); val owner=Any()
        check(files.acquire(owner));check(files.commit(owner,"main.prg",("Function main\n$body\nFend").toByteArray()));files.release(owner)
        val runtime=AppRuntimeFactory.createDefault().runtime
        return runtime to EpsonSourceProgramController(runtime,files)
    }
    @Test fun readsAndWritesLivePayloadWhileKeepingStoredValues() {
        val (runtime,controller)=setup("Integer saved,port\nport=20\nOut port,In(20)\nsaved=Out(port)\nOut port,Out(port)-1\nIf (saved=129) And (Out(port)=128) Then\nOn 73\nEndIf")
        for(bit in listOf(160,167)) runtime.dispatch(RuntimeCommand.SetDigitalInput(DigitalIoAddress(bit),true))
        for(bit in listOf(159,168)) runtime.dispatch(RuntimeCommand.SetDigitalOutput(DigitalIoAddress(bit),true))
        assertTrue(controller.open());assertTrue(controller.start(Any(),"main"))
        val outputs=runtime.state.ioState.outputs
        for(bit in 0..7) assertEquals(bit==7,outputs[DigitalIoAddress(160+bit)]==true)
        for(bit in listOf(73,159,168)) assertEquals(true,outputs[DigitalIoAddress(bit)])
        assertEquals(TaskStatus.FINISHED,runtime.state.taskState.tasks.values.single().status)
    }
    @Test fun invalidLivePayloadAbortsBeforeByteOrLaterOutputChanges() {
        val (runtime,controller)=setup("Out 20,In(20)+1\nOn 73")
        for(bit in 160..167) runtime.dispatch(RuntimeCommand.SetDigitalInput(DigitalIoAddress(bit),true))
        runtime.dispatch(RuntimeCommand.SetDigitalOutput(DigitalIoAddress(161),true))
        val before=runtime.state.ioState.outputs
        assertTrue(controller.open());assertTrue(controller.start(Any(),"main"))
        assertEquals(before,runtime.state.ioState.outputs)
        assertEquals(TaskStatus.ABORTED,runtime.state.taskState.tasks.values.single().status)
    }
    @Test fun invalidPortsAndUnsupportedModifiersRejectBeforeStart() {
        for(command in listOf("Out -1,0","Out 512,0","Out 0.5,0","Out Sw(0),0","Out 20,0,Forced","Out 20,0,1","n=Out(-1)","n=Out(512)","n=Out(In(0))","Wait Out(20)","Go JA(Out(20),0,0,0,0,0)")) {
            val (runtime,controller)=setup("Integer n\n$command")
            val before=runtime.state
            assertFalse(command,controller.open());assertEquals(before,runtime.state)
        }
    }
}
