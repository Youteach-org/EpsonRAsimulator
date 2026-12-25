package mx.youteachtk.epsonrasimulator.runtime.task

import mx.youteachtk.epsonrasimulator.runtime.data.*
import mx.youteachtk.epsonrasimulator.runtime.io.*
import org.junit.Assert.*
import org.junit.Test

class TaskGlobalVariableTest {
    private fun initial()=TaskRuntimeState(globalVariables=SpelVariableStore(SpelVariableLifetime.GLOBAL).declare(SpelVariableDeclaration("g",SpelVariableType.INTEGER)))
    @Test fun twoTasksReadTheCurrentCanonicalStoreWithoutStaleCopies() {
        val writer=TaskProgram(TaskId("writer"),"writer",listOf(SimAction.WaitForInput(DigitalIoAddress(1)),SimAction.AssignGlobal("g",emptyList(),TaskNumericExpression.Number(7.0))))
        val reader=TaskProgram(TaskId("reader"),"reader",listOf(SimAction.WaitForInput(DigitalIoAddress(2)),SimAction.SetOutputByte(9,TaskNumericExpression.GlobalElement("g"))))
        var state=TaskRuntime.load(TaskRuntime.load(initial(),writer),reader)
        state=TaskRuntime.start(TaskRuntime.start(state,writer.id),reader.id)
        val waiting=TaskRuntime.evaluate(state,IoState(),0)
        val written=TaskRuntime.evaluate(waiting.taskState,IoRuntime.setInput(waiting.ioState,DigitalIoAddress(1),true),1)
        val read=TaskRuntime.evaluate(written.taskState,IoRuntime.setInput(written.ioState,DigitalIoAddress(2),true),2)
        assertEquals(7,IoRuntime.outputByte(read.ioState,9))
        assertEquals(0.0,waiting.taskState.globalVariables.read("g").toExactDouble(),0.0)
    }
    @Test fun invalidIndexedWriteAbortsWithoutPublishingGlobalOrOutputChanges() {
        val before=initial().copy(globalVariables=SpelVariableStore(SpelVariableLifetime.GLOBAL).declare(SpelVariableDeclaration("g",SpelVariableType.INTEGER,listOf(1))))
        val p=TaskProgram(TaskId("bad"),"bad",listOf(SimAction.AssignGlobal("g",listOf(TaskNumericExpression.Number(2.0)),TaskNumericExpression.Number(9.0)),SimAction.SetOutputByte(9,TaskNumericExpression.Number(52.0))))
        val result=TaskRuntime.evaluate(TaskRuntime.start(TaskRuntime.load(before,p),p.id),IoState(),0)
        assertEquals(TaskStatus.ABORTED,result.taskState.tasks.getValue(p.id).status)
        assertSame(before.globalVariables,result.taskState.globalVariables)
        assertEquals(0,IoRuntime.outputByte(result.ioState,9))
    }

    @Test fun loadedGlobalAddressesAndNestedReadsDoNotAliasCallerLists() {
        val target=mutableListOf<TaskNumericExpression>(TaskNumericExpression.Number(0.0))
        val read=mutableListOf<TaskNumericExpression>(TaskNumericExpression.Number(0.0))
        val nested=TaskNumericExpression.Binary('+',TaskNumericExpression.GlobalElement("a",read),TaskNumericExpression.Number(0.0))
        val p=TaskProgram(TaskId("snapshot"),"snapshot",listOf(SimAction.AssignGlobal("a",target,TaskNumericExpression.Number(7.0)),SimAction.SetOutputByte(9,nested)))
        val store=SpelVariableStore(SpelVariableLifetime.GLOBAL).declare(SpelVariableDeclaration("a",SpelVariableType.INTEGER,listOf(1)))
        val loaded=TaskRuntime.load(TaskRuntimeState(globalVariables=store),p)
        target[0]=TaskNumericExpression.Number(1.0);read[0]=TaskNumericExpression.Number(1.0)
        val result=TaskRuntime.evaluate(TaskRuntime.start(loaded,p.id),IoState(),0)
        assertEquals(7.0,result.taskState.globalVariables.read("a",listOf(0)).toExactDouble(),0.0)
        assertEquals(0.0,result.taskState.globalVariables.read("a",listOf(1)).toExactDouble(),0.0)
        assertEquals(7,IoRuntime.outputByte(result.ioState,9))
    }

    @Test fun loadingAnotherTaskCannotReplaceGlobalsOfAnActiveTask() {
        val runtime=mx.youteachtk.epsonrasimulator.runtime.AppRuntimeFactory.createDefault().runtime
        val first=TaskProgram(TaskId("active"),"active",listOf(SimAction.WaitForInput(DigitalIoAddress(5))))
        runtime.dispatch(mx.youteachtk.epsonrasimulator.runtime.RuntimeCommand.LoadTask(first))
        runtime.dispatch(mx.youteachtk.epsonrasimulator.runtime.RuntimeCommand.StartTask(first.id))
        val before=runtime.state
        val second=TaskProgram(TaskId("replacement"),"replacement",listOf(SimAction.Delay(1)))
        assertThrows(IllegalArgumentException::class.java) {runtime.dispatch(mx.youteachtk.epsonrasimulator.runtime.RuntimeCommand.LoadTask(second,initial().globalVariables,"project"))}
        assertEquals(before,runtime.state)
    }
}
