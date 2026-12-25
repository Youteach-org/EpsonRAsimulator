package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.runtime.*
import mx.youteachtk.epsonrasimulator.runtime.io.DigitalIoAddress
import mx.youteachtk.epsonrasimulator.runtime.task.*
import org.junit.Assert.*
import org.junit.Test

class EpsonRuntimeLoopTest {
    private fun setup(body: String): Pair<SharedRuntime,EpsonSourceProgramController> {
        val files=EpsonProjectFileStore();val owner=Any()
        check(files.acquire(owner));check(files.commit(owner,"main.prg",("Function main\n$body\nFend").toByteArray()));files.release(owner)
        val runtime=AppRuntimeFactory.createDefault().runtime
        return runtime to EpsonSourceProgramController(runtime,files)
    }
    @Test fun pretestReadsChangedSensorAndCanBePausedAndCancelled() {
        val (r,c)=setup("Do Until Sw(20)=On\nOut 9,1\nLoop\nOut 9,2")
        assertTrue(c.open());val peer=Any();assertTrue(c.start(peer,"main"))
        assertEquals(TaskStatus.RUNNING,r.state.taskState.tasks.values.single().status)
        assertTrue(c.controlAll(peer,EpsonTaskControl.PAUSE))
        r.dispatch(RuntimeCommand.SetDigitalInput(DigitalIoAddress(20),true))
        assertEquals(TaskStatus.PAUSED,r.state.taskState.tasks.values.single().status)
        assertTrue(c.controlAll(peer,EpsonTaskControl.RESUME))
        assertEquals(TaskStatus.FINISHED,r.state.taskState.tasks.values.single().status)
        assertTrue(r.state.ioState.outputs[DigitalIoAddress(73)]==true)
        val (r2,c2)=setup("Do\nLoop")
        assertTrue(c2.open());assertTrue(c2.start(peer,"main"));assertTrue(c2.controlAll(peer,EpsonTaskControl.ABORT))
        assertEquals(TaskStatus.ABORTED,r2.state.taskState.tasks.values.single().status)
    }
    @Test fun dynamicForCapturesBoundsAndLeavesIncrementedCounter() {
        val (r,c)=setup("Integer n,i,total\nn=In(20)\nFor i=1 To n\ntotal=total+i\nNext\nOut 9,total\nOut 10,i")
        r.dispatch(RuntimeCommand.SetDigitalInput(DigitalIoAddress(160),true))
        r.dispatch(RuntimeCommand.SetDigitalInput(DigitalIoAddress(161),true))
        assertTrue(c.open());assertTrue(c.start(Any(),"main"))
        val task=r.state.taskState.tasks.values.single()
        assertEquals(TaskStatus.FINISHED,task.status)
        assertEquals(6.0,task.numericValues["main:total"]!!,0.0)
        assertEquals(4.0,task.numericValues["main:i"]!!,0.0)
    }
    @Test fun posttestAndNestedExitChooseCorrectLoop() {
        val (r,c)=setup("Integer n\nDo\nn=n+1\nDo\nExit Do\nLoop\nIf n=3 Then\nExit Do\nEndIf\nLoop Until n=8\nOut 9,n")
        assertTrue(c.open());assertTrue(c.start(Any(),"main"))
        assertEquals(3.0,r.state.taskState.tasks.values.single().numericValues["main:n"]!!,0.0)
    }
    @Test fun descendingZeroTripRealAndZeroStepAreCheckedAtRuntime() {
        for((body,total) in listOf(
            "Integer i,n,total\nn=In(20)\nFor i=n To 1 Step -1\ntotal=total+i\nNext" to 6.0,
            "Integer i,n,total\nn=In(20)\nFor i=n To 1\ntotal=total+1\nNext" to 0.0,
            "Real i,total\nFor i=0.5 To 1.5 Step 0.5\ntotal=total+i\nNext" to 3.0)) {
            val (r,c)=setup(body)
            for(bit in listOf(160,161)) r.dispatch(RuntimeCommand.SetDigitalInput(DigitalIoAddress(bit),true))
            assertTrue(body,c.open());assertTrue(c.start(Any(),"main"))
            assertEquals(TaskStatus.FINISHED,r.state.taskState.tasks.values.single().status)
            assertEquals(total,r.state.taskState.tasks.values.single().numericValues["main:total"]!!,0.0)
        }
        val (r,c)=setup("Integer i,n\nn=In(20)\nFor i=1 To 3 Step n\nOut 9,1\nNext")
        assertTrue(c.open());assertTrue(c.start(Any(),"main"))
        assertEquals(TaskStatus.ABORTED,r.state.taskState.tasks.values.single().status)
        assertFalse(r.state.ioState.outputs[DigitalIoAddress(72)]==true)
    }
    @Test fun directSensorOperandsInAllForSlotsAndNestedExitFor() {
        for(header in listOf("For i=0 To In(0)","For i=Sw(1) To 2","For i=0 To 2 Step Sw(1)")) {
            val (r,c)=setup("Integer i,n\n$header\nn=n+1\nNext\nOut 9,n")
            r.dispatch(RuntimeCommand.SetDigitalInput(DigitalIoAddress(1),true))
            assertTrue(header,c.open());assertTrue(c.start(Any(),"main"))
            assertEquals(TaskStatus.FINISHED,r.state.taskState.tasks.values.single().status)
            assertEquals(if(header.contains("i=Sw")) 2.0 else 3.0,r.state.taskState.tasks.values.single().numericValues["main:n"]!!,0.0)
        }
        val (r,c)=setup("Integer i,j,n\nFor i=1 To 3\nFor j=1 To 4\nn=n+1\nExit For\nNext\nNext")
        assertTrue(c.open());assertTrue(c.start(Any(),"main"))
        assertEquals(3.0,r.state.taskState.tasks.values.single().numericValues["main:n"]!!,0.0)
    }
    @Test fun runtimeBlockTargetsRelocateInsideBothStaticConditionalArmsAndRepeatedCalls() {
        for(input in listOf(false,true)) {
            val files=EpsonProjectFileStore();val peer=Any();check(files.acquire(peer))
            val source="Function main\nIf Sw(20)=On Then\nOn 90\nCall helper\nElse\nOn 91\nCall helper\nEndIf\nCall helper\nOn 92\nFend\nFunction helper\nInteger n\nDo\nn=n+1\nLoop Until n=3\nOut 9,n\nFend"
            check(files.commit(peer,"main.prg",source.toByteArray()));files.release(peer)
            val r=AppRuntimeFactory.createDefault().runtime;val c=EpsonSourceProgramController(r,files)
            r.dispatch(RuntimeCommand.SetDigitalInput(DigitalIoAddress(20),input))
            assertTrue(c.open());assertTrue(c.start(peer,"main"))
            assertEquals(TaskStatus.FINISHED,r.state.taskState.tasks.values.single().status)
            assertTrue(r.state.ioState.outputs[DigitalIoAddress(92)]==true)
            assertEquals(3.0,r.state.taskState.tasks.values.single().numericValues["helper:n"]!!,0.0)
        }
    }
    @Test fun unsupportedDynamicMotionAndMalformedLoopsRejectWithoutEffects() {
        for(body in listOf("Do\nGo JA(0,0,0,0,0,0)\nLoop", "Do While Sw(0)=On\nLoop Until Sw(1)=On", "Exit Do", "Do\nNext", "Loop")) {
            val (r,c)=setup(body);val before=r.state
            assertFalse(body,c.open());assertEquals(before,r.state)
        }
    }
}
