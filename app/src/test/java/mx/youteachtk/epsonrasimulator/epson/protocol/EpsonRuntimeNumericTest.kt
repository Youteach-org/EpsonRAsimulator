package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.runtime.*
import mx.youteachtk.epsonrasimulator.runtime.io.DigitalIoAddress
import mx.youteachtk.epsonrasimulator.runtime.task.*
import mx.youteachtk.epsonrasimulator.runtime.io.IoState
import org.junit.Assert.*
import org.junit.Test

class EpsonRuntimeNumericTest {
    private fun setup(source: String): Pair<SharedRuntime,EpsonSourceProgramController> {
        val files=EpsonProjectFileStore();val writer=Any()
        check(files.acquire(writer));check(files.commit(writer,"main.prg",source.trimIndent().toByteArray()));files.release(writer)
        val runtime=AppRuntimeFactory.createDefault().runtime
        return runtime to EpsonSourceProgramController(runtime,files)
    }
    private fun SharedRuntime.input(n: Int,value: Boolean)=dispatch(RuntimeCommand.SetDigitalInput(DigitalIoAddress(n),value))
    private fun SharedRuntime.output(n: Int)=state.ioState.outputs[DigitalIoAddress(n)]==true

    @Test fun numericAndSensorGroupsUseWholeIdentifierTokens() {
        for(condition in listOf("(Sw(1)=On) And swCount=1", "(swCount=1) And Sw(1)=On", "(swCount+1)>brand", "swCount=brand", "swCount=floor", "Not (swCount<>1)")) {
            val (runtime,controller)=setup("Function main\nInteger swCount, brand, floor\nswCount=1\nbrand=1\nfloor=1\nIf $condition Then\nOn 73\nEndIf\nFend")
            runtime.input(1,true)
            assertTrue(condition,controller.open());assertTrue(controller.start(Any(),"main"))
            assertTrue(condition,runtime.output(73))
        }
    }

    @Test fun sensorChosenCounterIsReadAtRuntimeAcrossBoundedLoop() {
        val (runtime,controller)=setup("""
            Function main
              Integer count, i
              For i=1 To 2
                Wait Sw(i)=On
                If Sw(3)=On Then
                  count=count+1
                EndIf
              Next i
              If (count >= 1) And (count < 2) Then
                On 73
              ElseIf count = 2 Then
                On 74
              EndIf
            Fend
        """)
        assertTrue(controller.open());assertTrue(controller.start(Any(),"main"))
        runtime.input(3,true);runtime.input(1,true)
        runtime.input(3,false);runtime.input(2,true)
        assertTrue(runtime.output(73));assertFalse(runtime.output(74))
        assertEquals(TaskStatus.FINISHED,runtime.state.taskState.tasks.values.single().status)
    }

    @Test fun calleeLocalsResetAndDoNotOverwriteCaller() {
        val (runtime,controller)=setup("""
            Function main
              Integer n
              n=7
              Call child
              Call child
              If n=7 Then
                On 74
              EndIf
            Fend
            Function child
              Integer n
              n=n+1
              Call grandchild
              If n=1 Then
                On 73
              Else
                On 75
              EndIf
            Fend
            Function grandchild
              Integer n
              n=99
            Fend
        """)
        assertTrue(controller.open());assertTrue(controller.start(Any(),"main"))
        assertTrue(runtime.output(73));assertTrue(runtime.output(74));assertFalse(runtime.output(75))
    }

    @Test fun arithmeticFailureFromSensorValueAbortsBeforeFollowingOutput() {
        val (runtime,controller)=setup("""
            Function main
              Real n
              n=1
              If Sw(1)=On Then
                n=0
              EndIf
              n=1/n
              On 73
            Fend
        """)
        runtime.input(1,true)
        assertTrue(controller.open());assertTrue(controller.start(Any(),"main"))
        assertFalse(runtime.output(73))
        assertEquals(TaskStatus.ABORTED,runtime.state.taskState.tasks.values.single().status)
        assertNull(runtime.state.motionOwner)
    }

    @Test fun unknownNumericValuesCannotReachStaticOperands() {
        for(command in listOf("Wait n", "Speed n", "SpeedS n", "Tool n", "On n", "Off n", "Wait Sw(n)=On", "If Sw(n)=On Then\nOn 73\nEndIf", "Go JA(n,0,0,0,0,0)", "Go XY(n,0,0,0,0,0)", "TLSet 1, XY(n,0,0,0,0,0)", "Local 1, XY(n,0,0,0,0,0)", "For i=1 To n\nOn 73\nNext i")) {
            val (runtime,controller)=setup("Function main\nInteger n,i\nIf Sw(1)=On Then\nn=1\nElse\nn=2\nEndIf\n$command\nFend")
            val before=runtime.state
            assertFalse(command,controller.open());assertEquals(before,runtime.state)
        }
    }

    @Test fun localDeclarationsDoNotTurnConfigurationOnlyFunctionIntoEntryPoint() {
        val (_,controller)=setup("Function main\nInteger n\nTool 0\nFend")
        assertTrue(controller.open());assertFalse(controller.start(Any(),"main"))
        val (runtime,assignments)=setup("Function main\nInteger n\nn=2\nFend")
        assertTrue(assignments.open());assertTrue(assignments.start(Any(),"main"))
        assertEquals(2.0,runtime.state.taskState.tasks.values.single().numericValues["main:n"]!!,0.0)
    }

    @Test fun invalidDeclarationsLoopMutationAndInternalDirectiveHaveNoEffects() {
        for(body in listOf("Integer "+(1..129).joinToString(",") {"n$it"}, "Integer i\nFor i=1 To 2\nIf Sw(1)=On Then\ni=2\nEndIf\nNext i", "Integer n\n@Action 0", "Integer n\nIf n === 1 Then\nOn 73\nEndIf")) {
            val (runtime,controller)=setup("Function main\n$body\nFend")
            val before=runtime.state
            assertFalse(body,controller.open());assertEquals(before,runtime.state)
        }
    }

    @Test fun runtimeIntegerAndRealFailuresAbortAtAssignmentAndPreservePose() {
        for((type,expression) in listOf("Integer" to "n*32768", "Integer" to "n/2", "Integer" to "n*(-32769)", "Real" to "n*1e39")) {
            val (runtime,controller)=setup("Function main\n$type n\nn=0\nIf Sw(1)=On Then\nn=1\nEndIf\nn=$expression\nOn 73\nGo JA(1,0,0,0,0,0)\nFend")
            runtime.input(1,true);val joints=runtime.state.jointState
            assertTrue(expression,controller.open());assertTrue(expression,controller.start(Any(),"main"))
            val task=runtime.state.taskState.tasks.values.single()
            assertEquals(expression,TaskStatus.ABORTED,task.status);assertNotNull(task.failureMessage)
            assertFalse(runtime.output(73));assertEquals(joints,runtime.state.jointState);assertNull(runtime.state.motionOwner)
        }
    }

    @Test fun arithmeticFailureDuringSingleStepIsTerminalForAssignmentAndComparison() {
        val zero=TaskNumericExpression.Number(0.0)
        val division=TaskNumericExpression.Binary('/',TaskNumericExpression.Number(1.0),zero)
        for(action in listOf<SimAction>(SimAction.AssignNumeric("main:n",TaskNumericType.REAL,division),SimAction.BranchCondition(DigitalInputCondition.Comparison(division,NumericComparison.EQUAL,zero),0))) {
            val id=TaskId("numeric-step")
            val program=TaskProgram(id,"numeric",listOf(action,SimAction.SetOutput(DigitalIoAddress(73),true)))
            var state=TaskRuntime.load(TaskRuntimeState(),program)
            state=TaskRuntime.start(state,id);state=TaskRuntime.halt(state,id)
            val result=TaskRuntime.step(state,id,IoState(),0)
            assertEquals(TaskStatus.ABORTED,result.taskState.tasks.getValue(id).status)
            assertNotNull(result.taskState.tasks.getValue(id).failureMessage)
            assertEquals(0,result.taskState.tasks.getValue(id).actionIndex)
            assertTrue(result.ioState.outputs.isEmpty())
            assertEquals(result,TaskRuntime.evaluate(result.taskState,result.ioState,100))
        }
    }

    @Test fun numericComparisonKeepsBothMotionArmsPrevalidated() {
        val (runtime,controller)=setup("Function main\nInteger n\nIf Sw(1)=On Then\nn=1\nEndIf\nIf n=0 Then\nOn 73\nElse\nGo XY(2000,2000,2000,0,0,0)\nEndIf\nFend")
        val before=runtime.state
        assertTrue(controller.open());assertFalse(controller.start(Any(),"main"));assertEquals(before,runtime.state)
    }

    @Test fun numericResourceBoundsRejectOversizeRuntimeTree() {
        var tree: TaskNumericExpression=TaskNumericExpression.Number(0.0)
        repeat(10000) {tree=TaskNumericExpression.Binary('+',tree,TaskNumericExpression.Number(1.0))}
        try {SimAction.AssignNumeric("n",TaskNumericType.REAL,tree);fail("oversize accepted")} catch(expected: IllegalArgumentException) { }
    }

    @Test fun booleanNumericOperandsAreEagerEvenWhenLeftDeterminesResult() {
        for(condition in listOf("(Sw(2)=On) And (1/n>0)", "(Sw(1)=On) Or (1/n>0)")) {
            val (runtime,controller)=setup("Function main\nReal n\nn=1\nIf Sw(1)=On Then\nn=0\nEndIf\nIf $condition Then\nOn 73\nEndIf\nOn 74\nFend")
            runtime.input(1,true)
            assertTrue(condition,controller.open());assertTrue(controller.start(Any(),"main"))
            assertEquals(TaskStatus.ABORTED,runtime.state.taskState.tasks.values.single().status)
            assertFalse(runtime.output(73));assertFalse(runtime.output(74))
        }
    }

    @Test fun signedIntegerAndRealValuesCanDriveNumericComparisons() {
        val (runtime,controller)=setup("Function main\nInteger n\nReal r\nn=1\nIf Sw(1)=On Then\nn=-2\nEndIf\nr=n/4\nIf (n<=-1) And (r<>0) Then\nOn 73\nEndIf\nFend")
        runtime.input(1,true)
        assertTrue(controller.open());assertTrue(controller.start(Any(),"main"))
        assertTrue(runtime.output(73))
        val values=runtime.state.taskState.tasks.values.single().numericValues
        assertEquals(-2.0,values["main:n"]!!,0.0);assertEquals(-0.5,values["main:r"]!!,0.0)
    }
}
