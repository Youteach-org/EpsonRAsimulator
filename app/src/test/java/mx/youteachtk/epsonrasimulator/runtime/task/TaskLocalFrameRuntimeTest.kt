package mx.youteachtk.epsonrasimulator.runtime.task

import mx.youteachtk.epsonrasimulator.runtime.data.*
import mx.youteachtk.epsonrasimulator.runtime.io.*
import org.junit.Assert.*
import org.junit.Test

class TaskLocalFrameRuntimeTest {
    private fun array(size:Int)=SpelVariableDeclaration("a",SpelVariableType.INTEGER,listOf(size-1))
    private fun run(actions:List<SimAction>):TaskEvaluationResult {
        val p=TaskProgram(TaskId("local"),"local",actions)
        return TaskRuntime.evaluate(TaskRuntime.start(TaskRuntime.load(TaskRuntimeState(),p),p.id),IoState(),0)
    }
    @Test fun nestedFrameAggregateBudgetAbortsAndReleasesEveryFrame() {
        val result=run(listOf(SimAction.EnterLocalFrame("outer",listOf(array(1500)),1),SimAction.EnterLocalFrame("inner",listOf(array(500)),0),SimAction.SetOutputByte(9,TaskNumericExpression.Number(52.0))))
        val task=result.taskState.tasks.values.single()
        assertEquals(TaskStatus.ABORTED,task.status);assertTrue(task.localFrames.isEmpty());assertEquals(0,IoRuntime.outputByte(result.ioState,9))
    }
    @Test fun repeatedFrameEntryStartsFreshWhileCallerArrayRemainsIsolated() {
        val outer=TaskArrayReference("a","outer");val inner=TaskArrayReference("a","inner")
        val index=listOf<TaskNumericExpression>(TaskNumericExpression.Number(0.0))
        val result=run(listOf(
            SimAction.EnterLocalFrame("outer",listOf(array(1)),0),SimAction.AssignArray(outer,index,TaskNumericExpression.Number(7.0)),
            SimAction.EnterLocalFrame("inner",listOf(array(1)),0),SimAction.AssignArray(inner,index,TaskNumericExpression.Number(9.0)),SimAction.LeaveLocalFrame("inner"),
            SimAction.EnterLocalFrame("inner",listOf(array(1)),0),SimAction.SetOutputByte(10,TaskNumericExpression.StoredElement(inner,index)),
            SimAction.SetOutputByte(9,TaskNumericExpression.StoredElement(outer,index)),SimAction.LeaveLocalFrame("inner"),SimAction.LeaveLocalFrame("outer")))
        assertEquals(TaskStatus.FINISHED,result.taskState.tasks.values.single().status);assertEquals(7,IoRuntime.outputByte(result.ioState,9));assertEquals(0,IoRuntime.outputByte(result.ioState,10))
        assertTrue(result.taskState.tasks.values.single().localFrames.isEmpty())
    }
    @Test fun stopReleasesWaitingLocalFrames() {
        val result=run(listOf(SimAction.EnterLocalFrame("outer",listOf(array(1)),0),SimAction.WaitForInput(DigitalIoAddress(5))))
        val task=result.taskState.tasks.values.single();assertEquals(1,task.localFrames.size)
        assertTrue(TaskRuntime.stop(result.taskState,task.program.id).tasks.getValue(task.program.id).localFrames.isEmpty())
    }
}
