package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.runtime.*
import mx.youteachtk.epsonrasimulator.runtime.io.DigitalIoAddress
import mx.youteachtk.epsonrasimulator.runtime.task.TaskStatus
import mx.youteachtk.epsonrasimulator.runtime.task.DigitalInputCondition
import mx.youteachtk.epsonrasimulator.runtime.task.SimAction
import org.junit.Assert.*
import org.junit.Test

class EpsonBooleanConditionTest {
    private fun setup(body: String): Pair<SharedRuntime,EpsonSourceProgramController> {
        val files=EpsonProjectFileStore();val writer=Any()
        check(files.acquire(writer));check(files.commit(writer,"main.prg",("Function main\n$body\nFend").toByteArray()));files.release(writer)
        val runtime=AppRuntimeFactory.createDefault().runtime
        return runtime to EpsonSourceProgramController(runtime,files)
    }
    private fun SharedRuntime.input(n: Int,value: Boolean)=dispatch(RuntimeCommand.SetDigitalInput(DigitalIoAddress(n),value))
    private fun SharedRuntime.output(n: Int)=state.ioState.outputs[DigitalIoAddress(n)]==true

    @Test fun groupedBooleanOperatorsReadInputsWhenReachedAndMatchTruthTable() {
        for(a in listOf(false,true)) for(b in listOf(false,true)) for(c in listOf(false,true)) {
            val (runtime,controller)=setup("""
                Wait Sw(1) = On
                If (Sw(2) = On And Not (Sw(3) = On)) Or Sw(4) = On Then
                  On 73
                Else
                  On 74
                EndIf
            """.trimIndent())
            runtime.input(2,!a);runtime.input(3,!b);runtime.input(4,!c)
            assertTrue(controller.open());assertTrue(controller.start(Any(),"main"))
            runtime.input(2,a);runtime.input(3,b);runtime.input(4,c);runtime.input(1,true)
            val expected=(a && !b) || c
            assertEquals(expected,runtime.output(73));assertEquals(!expected,runtime.output(74))
            assertEquals(TaskStatus.FINISHED,runtime.state.taskState.tasks.values.single().status)
        }
    }

    @Test fun elseIfChoosesOnlyFirstTrueArmAndResolvesNumericAddresses() {
        for(mask in 0..7) {
            val (runtime,controller)=setup("""
                Integer n
                n = 2
                Wait Sw(1) = On
                If Sw(n) = On Then
                  On 73
                ElseIf Sw(n + 1) = On Then
                  On 74
                ElseIf Not (Sw((n + 1) * 2) = Off) Then
                  On 75
                Else
                  On 76
                EndIf
            """.trimIndent())
            assertTrue(controller.open());assertTrue(controller.start(Any(),"main"))
            runtime.input(2,mask and 1 != 0);runtime.input(3,mask and 2 != 0);runtime.input(6,mask and 4 != 0)
            runtime.input(1,true)
            val selected=when {mask and 1 != 0->73;mask and 2 != 0->74;mask and 4 != 0->75;else->76}
            for(output in 73..76) assertEquals(output==selected,runtime.output(output))
        }
    }

    @Test fun nestedElseIfRetainsLoopCallContextAndSingleInputCompatibility() {
        val files=EpsonProjectFileStore();val writer=Any()
        val source="""
            Function main
              Integer i
              For i=1 To 2
                Wait Sw(i)=On
                If Sw(4)=On Then
                  Call decide
                ElseIf Not (Sw(5)=On) Then
                  On 75
                EndIf
              Next i
            Fend
            Function decide
              If Sw(6)=On And Sw(7)=On Then
                On 73
              ElseIf Sw(8)=On Then
                If Not (Sw(9)=On) Then
                  On 74
                ElseIf Sw(10)=On Then
                  On 76
                EndIf
              EndIf
            Fend
        """.trimIndent()
        check(files.acquire(writer));check(files.commit(writer,"main.prg",source.toByteArray()));files.release(writer)
        val runtime=AppRuntimeFactory.createDefault().runtime
        val controller=EpsonSourceProgramController(runtime,files)
        assertTrue(controller.open());assertTrue(controller.start(Any(),"main"))
        runtime.input(4,true);runtime.input(8,true);runtime.input(1,true)
        assertTrue(runtime.output(74));assertFalse(runtime.output(75))
        runtime.input(4,false);runtime.input(2,true)
        assertTrue(runtime.output(75));assertFalse(runtime.output(73));assertFalse(runtime.output(76))
        assertTrue(runtime.state.taskState.tasks.values.single().program.actions.any {it is SimAction.BranchInput})
        assertTrue(runtime.state.taskState.tasks.values.single().program.actions.any {it is SimAction.BranchCondition})
    }

    @Test fun canonicalRenderingPreservesGroupingAndUsesOneSnapshot() {
        val sources=listOf("(Sw(1)=On And Sw(2)=Off) Or Not (Sw(3)=On)",
            "Not ((Sw(1)=On) Or (Sw(2)=Off And Sw(3)=On))")
        for(source in sources) {
            val condition=EpsonInputCondition.parse(source,emptySet()).resolve(emptyMap())
            val roundTrip=EpsonInputCondition.parse(EpsonInputCondition.render(condition),emptySet()).resolve(emptyMap())
            assertEquals(condition,roundTrip)
            for(mask in 0..7) {
                val snapshot=mx.youteachtk.epsonrasimulator.runtime.io.IoState(inputs=(1..3).associate {DigitalIoAddress(it) to (mask and (1 shl (it-1)) != 0)})
                assertEquals(condition.matches(snapshot),roundTrip.matches(snapshot))
            }
        }
        // The supplied snapshot remains authoritative even when another state is created.
        val a=DigitalInputCondition.Input(DigitalIoAddress(1),true)
        val condition=DigitalInputCondition.And(a,DigitalInputCondition.Not(a))
        assertFalse(condition.matches(mx.youteachtk.epsonrasimulator.runtime.io.IoState(inputs=mapOf(DigitalIoAddress(1) to true))))
        assertFalse(condition.matches(mx.youteachtk.epsonrasimulator.runtime.io.IoState()))
    }

    @Test(timeout=3000) fun invalidBooleanSourceAndUnreachableArmsRejectBeforeEffects() {
        val tooDeep="(".repeat(17)+"Sw(1)=On"+")".repeat(17)
        val longChain=List(17) {"Sw(1)=On"}.joinToString(" And ")
        fun balanced(depth:Int):String=if(depth==0) "Sw(1)=On" else "(${balanced(depth-1)} And ${balanced(depth-1)})"
        for(condition in listOf("Not ()","Not Sw(1)=On","Not (Sw(1)=On", "Sw(1)=On And",
            "Sw(1)=On And Or Sw(2)=On", "Sw(1)=On Xor Sw(2)=On", "Sw(1)=On extra",
            "Sw(1)=On And Sw(2)=On Or Sw(3)=On", "Sw(1)=On Or Sw(2)=Off And Sw(3)=On",
            "Sw(1)=On Or Sw(4096)=On", "Sw(1)=On Or Sw(-1)=Off", "Sw(1)=On Or Sw(0.5)=On",
            "Sw(1)=On Or Sw(missing)=On", "Sw(1)=On Or Sw(1/0)=On", "Sw(1)=On Or Sw()=On",
            tooDeep,longChain,balanced(6),"Sw("+" ".repeat(1024)+"1)=On")) {
            val (runtime,controller)=setup("On 73\nIf $condition Then\nOn 74\nEndIf")
            assertFalse(condition,controller.open());assertFalse(runtime.output(73));assertTrue(runtime.state.taskState.tasks.isEmpty())
        }
        for(body in listOf("ElseIf Sw(1)=On Then\nEndIf",
            "If Sw(1)=On Then\nElse\nElseIf Sw(2)=On Then\nEndIf",
            "If Sw(1)=On Then\nElseIf Sw(2)=On\nEndIf",
            "If Sw(1)=On Then\nElseIf Sw(2)=On Then\nUnsupported\nEndIf",
            "Integer i\nFor i=2 To 1\nIf Sw(1)=On Then\nElseIf Not () Then\nEndIf\nNext i")) {
            val (runtime,controller)=setup(body)
            assertFalse(body,controller.open());assertTrue(runtime.state.taskState.tasks.isEmpty())
        }
    }

    @Test fun runtimeRejectsOversizeTypedTreesWithoutRecursiveOverflow() {
        var condition:DigitalInputCondition=DigitalInputCondition.Input(DigitalIoAddress(1),true)
        repeat(10000) {condition=DigitalInputCondition.Not(condition)}
        try {SimAction.BranchCondition(condition,0);fail("Deep runtime tree accepted")}
        catch(_:IllegalArgumentException) { }
    }

    @Test fun unselectedElseIfMotionStillPrevalidatesBeforeAnyOutput() {
        val (runtime,controller)=setup("""
            On 73
            If Sw(1)=On Or Sw(2)=On Then
              On 74
            ElseIf Not (Sw(3)=Off) Then
              Go XY(1500,1500,1500,0,0,0)
            EndIf
        """.trimIndent())
        runtime.input(1,true)
        assertTrue(controller.open());assertFalse(controller.start(Any(),"main"))
        assertFalse(runtime.output(73));assertTrue(runtime.state.taskState.tasks.isEmpty())
    }
}
