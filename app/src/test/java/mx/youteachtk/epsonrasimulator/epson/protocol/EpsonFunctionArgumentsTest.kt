package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.runtime.*
import mx.youteachtk.epsonrasimulator.runtime.io.*
import mx.youteachtk.epsonrasimulator.runtime.task.*
import org.junit.Assert.*
import org.junit.Test

class EpsonFunctionArgumentsTest {
    @Test fun pureLoopPredicateKeepsOneInputSnapshotAcrossSingleSteps() {
        val source="Function main\nDo While (Sw(0)=On) And (Sw(1)=On)\nOn 73\nExit Do\nLoop\nFend"
        val actions=EpsonStructuredSource.expand(mapOf("main.prg" to source.toByteArray())).runtimeFunctions.getValue("main")
        val id=TaskId("snapshot")
        var tasks=TaskRuntime.load(TaskRuntimeState(),TaskProgram(id,"snapshot",actions))
        tasks=TaskRuntime.pause(TaskRuntime.start(tasks,id),id)
        var io=IoState()
        repeat(20) {step ->
            if(tasks.tasks.getValue(id).status!=TaskStatus.FINISHED) {
                io=io.copy(inputs=mapOf(DigitalIoAddress(step%2) to true))
                val result=TaskRuntime.step(tasks,id,io,0)
                tasks=result.taskState;io=result.ioState
            }
        }
        assertEquals(TaskStatus.FINISHED,tasks.tasks.getValue(id).status)
        assertFalse(IoRuntime.output(io,DigitalIoAddress(73)))
    }
    @Test(timeout=5000) fun emptyFunctionFanoutHasIndependentCompilationBudget() {
        val source=buildString {
            append("Function main\nCall f0()\nFend\n")
            for(i in 0..24) {
                append("Function f$i\n")
                if(i<24) append("Call f${i+1}()\nCall f${i+1}()\n")
                append("Fend\n")
            }
        }
        val (r,c)=setup(source);val before=r.state
        assertFalse(c.open());assertEquals(before,r.state)
    }
    @Test fun hardwareFixtureCompletesWithCapturedInputAndCompletionByte() {
        val source=java.io.File("../tools/protocol/examples/UsbFunctionCalls.prg").readText()
        val (r,c)=setup(source)
        r.dispatch(RuntimeCommand.SetDigitalInput(DigitalIoAddress(64),true))
        assertTrue(c.open());assertTrue(c.start(Any(),"main"))
        repeat(30) {r.dispatch(RuntimeCommand.AdvanceSimulation(100))}
        assertEquals(TaskStatus.FINISHED,r.state.taskState.tasks.values.single().status)
        assertEquals(52,IoRuntime.outputByte(r.state.ioState,9))
        assertEquals(9.0,r.state.taskState.tasks.values.single().numericValues["main:total"]!!,0.0)
    }
    private fun setup(source: String): Pair<SharedRuntime,EpsonSourceProgramController> {
        val files=EpsonProjectFileStore();val owner=Any()
        check(files.acquire(owner));check(files.commit(owner,"main.prg",source.trimIndent().toByteArray()));files.release(owner)
        val runtime=AppRuntimeFactory.createDefault().runtime
        return runtime to EpsonSourceProgramController(runtime,files)
    }
    @Test fun byValueArgumentsReadAtInvocationAndCallsInLoopsResetLocals() {
        val (r,c)=setup("""
            Function main
              Integer n,i
              n=In(20)
              For i=1 To 3
                n=increment(n)
              Next
              Out 9,n
            Fend
            Function increment(ByVal n As Integer) As Integer
              Integer local
              local=local+1
              increment=n+local
              n=100
            Fend
        """)
        r.dispatch(RuntimeCommand.SetDigitalInput(DigitalIoAddress(160),true))
        assertTrue(c.open());assertFalse(c.start(Any(),"increment"));assertTrue(c.start(Any(),"main"))
        assertEquals(TaskStatus.FINISHED,r.state.taskState.tasks.values.single().status)
        assertEquals(4,IoRuntime.outputByte(r.state.ioState,9))
        assertEquals(4.0,r.state.taskState.tasks.values.single().numericValues["main:n"]!!,0.0)
    }
    @Test fun returnInsideBranchesAndNestedCallsPreserveCallerAndEvaluationOrder() {
        val (r,c)=setup("""
            Function main
              Integer n,result
              n=77
              result=choose(-1)+add(bump(),bump())
              Out 10,result
              Out 11,n
            Fend
            Function choose(n As Integer) As Integer
              If n<0 Then
                choose=5
                Exit Function
              EndIf
              choose=99
            Fend
            Function add(a As Integer,b As Integer) As Integer
              add=a+b
            Fend
            Function bump() As Integer
              Out 9,Out(9)+1
              bump=Out(9)
            Fend
        """)
        assertTrue(c.open());assertTrue(c.start(Any(),"main"))
        assertEquals(8,IoRuntime.outputByte(r.state.ioState,10))
        assertEquals(77,IoRuntime.outputByte(r.state.ioState,11))
        assertEquals(2,IoRuntime.outputByte(r.state.ioState,9))
    }
    @Test fun statementCallCanWaitAndResumeWithBoundArguments() {
        val (r,c)=setup("""
            Function main
              Integer n
              n=In(20)
              Call emit(n)
              Out 10,1
            Fend
            Function emit(value As Integer)
              Wait Sw(1)=On
              Out 9,value
            Fend
        """)
        r.dispatch(RuntimeCommand.SetDigitalInput(DigitalIoAddress(160),true))
        assertTrue(c.open());assertTrue(c.start(Any(),"main"))
        assertEquals(TaskStatus.WAITING,r.state.taskState.tasks.values.single().status)
        r.dispatch(RuntimeCommand.SetDigitalInput(DigitalIoAddress(160),false))
        r.dispatch(RuntimeCommand.SetDigitalInput(DigitalIoAddress(1),true))
        assertEquals(TaskStatus.FINISHED,r.state.taskState.tasks.values.single().status)
        assertEquals(1,IoRuntime.outputByte(r.state.ioState,9))
    }
    @Test fun recursionByRefWrongArityUnknownCallsAndVoidValuesReject() {
        val helper="\nFunction helper(x As Integer) As Integer\nhelper=x\nFend"
        for(source in listOf(
            "Function main\nInteger n\nn=missing(1)\nFend",
            "Function main\nCall helper()\nFend$helper",
            "Function main\nCall helper(1,2)\nFend$helper",
            "Function main\nCall helper(1)\nFend\nFunction helper(ByRef n As Integer)\nFend",
            "Function main\nCall helper(1)\nFend\nFunction helper(n As Integer)\nCall helper(n)\nFend",
            "Function main\nInteger n\nn=helper(1)\nFend\nFunction helper(n As Integer)\nFend")) {
            val (r,c)=setup(source);val before=r.state
            assertFalse(source,c.open());assertEquals(before,r.state)
        }
    }
    @Test fun nestedOutputCallsAndEagerConditionsCaptureOperandsInOrder() {
        val (r,c)=setup("""
            Function main
              Out 10,add(1,2)
              If (Out(9)=0) Or (bump()=99) Then
                Out 11,1
              EndIf
              Out 12,Out(9)+bump()
            Fend
            Function add(a As Integer,b As Integer) As Integer
              add=a+b
            Fend
            Function bump() As Integer
              Out 9,Out(9)+1
              bump=Out(9)
            Fend
        """)
        assertTrue(c.open());assertTrue(c.start(Any(),"main"))
        assertEquals(3,IoRuntime.outputByte(r.state.ioState,10))
        assertEquals(1,IoRuntime.outputByte(r.state.ioState,11))
        assertEquals(3,IoRuntime.outputByte(r.state.ioState,12))
        assertEquals(2,IoRuntime.outputByte(r.state.ioState,9))
    }
    @Test fun argumentCaptureDoesNotRoundInvalidIntegerIntoRange() {
        val (r,c)=setup("Function main\nCall emit(32767.0001)\nFend\nFunction emit(n As Integer)\nOut 9,1\nFend")
        assertTrue(c.open());assertTrue(c.start(Any(),"main"))
        assertEquals(TaskStatus.ABORTED,r.state.taskState.tasks.values.single().status)
        assertEquals(0,IoRuntime.outputByte(r.state.ioState,9))
    }
}
