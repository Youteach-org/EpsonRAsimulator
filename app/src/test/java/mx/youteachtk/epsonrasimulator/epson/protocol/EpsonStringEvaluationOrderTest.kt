package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.runtime.AppRuntimeFactory
import mx.youteachtk.epsonrasimulator.runtime.RuntimeCommand
import mx.youteachtk.epsonrasimulator.runtime.SharedRuntime
import mx.youteachtk.epsonrasimulator.runtime.io.IoRuntime
import mx.youteachtk.epsonrasimulator.runtime.task.TaskStatus
import org.junit.Assert.*
import org.junit.Test

class EpsonStringEvaluationOrderTest {
    private fun run(source:String):SharedRuntime {
        val files=EpsonProjectFileStore();val owner=Any()
        check(files.acquire(owner));check(files.commit(owner,"main.prg",source.trimIndent().toByteArray()));files.release(owner)
        val runtime=AppRuntimeFactory.createDefault().runtime
        val controller=EpsonSourceProgramController(runtime,files)
        assertTrue(controller.lastOpenError,controller.open());assertTrue(controller.start(owner,"main"))
        repeat(100) {runtime.dispatch(RuntimeCommand.AdvanceSimulation(100))}
        val task=runtime.state.taskState.tasks.values.single()
        assertEquals(task.failureMessage,TaskStatus.FINISHED,task.status)
        return runtime
    }

    @Test fun concatenationCapturesEarlierPointLabelBeforeLaterSelectorMutatesIt() {
        val runtime=run("""
            Function main
              String result$
              PLabel 1,"Before"
              PLabel 2,"Tail"
              result$=PLabel$(P1)+PLabel$(P(changeLabel()))
              If result$="BeforeTail" Then
                Out 9,1
              EndIf
              Out 10,Out(20)
            Fend
            Function changeLabel As Integer
              PLabel 1,"After"
              Out 20,Out(20)+1
              changeLabel=2
            Fend
        """)
        assertEquals(1,IoRuntime.outputByte(runtime.state.ioState,9))
        assertEquals(1,IoRuntime.outputByte(runtime.state.ioState,10))
        assertEquals("After",runtime.state.taskState.tasks.values.single().motionEnvironment.points.getValue(1).label)
    }

    @Test fun nestedPointNumberAndPointLabelEvaluateSelectorExactlyOnce() {
        val runtime=run("""
            Function main
              PLabel 7,"Selected"
              Out 9,PNumber(PLabel$(P(selectPoint())))
              Out 10,Out(20)
            Fend
            Function selectPoint As Integer
              Out 20,Out(20)+1
              selectPoint=7
            Fend
        """)
        assertEquals(7,IoRuntime.outputByte(runtime.state.ioState,9))
        assertEquals(1,IoRuntime.outputByte(runtime.state.ioState,10))
    }

    @Test fun comparisonCapturesLeftStringBeforeRightSelectorMutatesPointLabel() {
        val runtime=run("""
            Function main
              PLabel 1,"Before"
              If PLabel$(P1)=PLabel$(P(changeLabel())) Then
                Out 9,99
              EndIf
              Out 10,Out(20)
            Fend
            Function changeLabel As Integer
              PLabel 1,"After"
              Out 20,Out(20)+1
              changeLabel=1
            Fend
        """)
        assertEquals(0,IoRuntime.outputByte(runtime.state.ioState,9))
        assertEquals(1,IoRuntime.outputByte(runtime.state.ioState,10))
    }

    @Test fun quotedApostrophesEscapedQuotesAndBooleanPunctuationRemainLiteral() {
        val runtime=run("""
            Function main
              String text$
              text$="It's ""A, (B)"" And Or = <>" ' real source comment
              If text$="It's ""A, (B)"" And Or = <>" Then
                Out 9,7
              EndIf
            Fend
        """)
        assertEquals(7,IoRuntime.outputByte(runtime.state.ioState,9))
        assertEquals(listOf("\"a, (b)\"","PLabel\$(P(1+2))"),
            EpsonStringExpression.splitArguments("\"a, (b)\",PLabel\$(P(1+2))"))
    }
}
