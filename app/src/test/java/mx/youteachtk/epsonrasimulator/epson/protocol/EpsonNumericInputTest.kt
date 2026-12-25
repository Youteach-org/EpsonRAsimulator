package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.runtime.*
import mx.youteachtk.epsonrasimulator.runtime.io.DigitalIoAddress
import mx.youteachtk.epsonrasimulator.runtime.task.TaskStatus
import org.junit.Assert.*
import org.junit.Test

class EpsonNumericInputTest {
    private fun setup(body: String): Pair<SharedRuntime,EpsonSourceProgramController> {
        val files=EpsonProjectFileStore();val owner=Any()
        check(files.acquire(owner));check(files.commit(owner,"main.prg",("Function main\n$body\nFend").toByteArray()));files.release(owner)
        val runtime=AppRuntimeFactory.createDefault().runtime
        return runtime to EpsonSourceProgramController(runtime,files)
    }
    private fun SharedRuntime.input(n: Int,value: Boolean)=dispatch(RuntimeCommand.SetDigitalInput(DigitalIoAddress(n),value))
    private fun SharedRuntime.output(n: Int)=state.ioState.outputs[DigitalIoAddress(n)]==true

    @Test fun numericReadsAreFreshWhileAssignedValuesAreSnapshots() {
        val (runtime,controller)=setup("""
            Integer saved, swCount, brand
            Wait Sw(1)=On
            saved=In(2)
            swCount=Sw(16)
            brand=swCount
            Wait Sw(2)=On
            If (saved=129) And (In(2)=2) And (Sw(16)=0) And (swCount=brand) Then
              On 73
            EndIf
            If Sw(17)=On Then
              On 74
            EndIf
        """.trimIndent())
        assertTrue(controller.open());assertTrue(controller.start(Any(),"main"))
        runtime.input(16,true);runtime.input(23,true);runtime.input(1,true)
        runtime.input(16,false);runtime.input(23,false);runtime.input(17,true);runtime.input(2,true)
        assertTrue(runtime.output(73));assertTrue(runtime.output(74))
        assertEquals(TaskStatus.FINISHED,runtime.state.taskState.tasks.values.single().status)
    }

    @Test fun bytePortUsesLowAddressAsLeastSignificantBitAndAcceptsStaticAddressExpressions() {
        for(bit in 0..7) {
            val (runtime,controller)=setup("""
                Integer n, value
                n=510
                value=In(n+1)+Sw(4095)*256
                If value=${(1 shl bit)+(if(bit==7)256 else 0)} Then
                  On 73
                EndIf
            """.trimIndent())
            runtime.input(4088+bit,true)
            assertTrue(controller.open());assertTrue(controller.start(Any(),"main"))
            assertTrue("bit $bit",runtime.output(73))
        }
    }
    @Test fun staticAddressUsesOldAssignmentTargetAndCurrentUnrolledIndex() {
        val (runtime,controller)=setup("""
            Integer n,i,total
            n=2
            n=Sw(n)
            For i=0 To 1
              total=total+In(i)
            Next i
            If (n=1) And (total=7) And (Sw(0)+2*Sw(9)=3) Then
              On 73
            EndIf
        """.trimIndent())
        runtime.input(2,true);runtime.input(0,true);runtime.input(9,true)
        // Bit2 contributes4 to In(0), so the expected total includes it.
        val expectedTotal=7.0
        assertTrue(controller.open());assertTrue(controller.start(Any(),"main"))
        val values=runtime.state.taskState.tasks.values.single().numericValues
        assertEquals(1.0,values["main:n"]!!,0.0);assertEquals(expectedTotal,values["main:total"]!!,0.0);assertTrue(runtime.output(73))
    }

    @Test fun directNumericSwArithmeticAndBooleanSwRemainDistinct() {
        for(condition in listOf("Sw(0)=1", "Sw(0)+2*Sw(1)=3", "(Sw(0)=On) And In(0)=3", "In(0)=3 And (Sw(1)=On)", "(Sw(0)+Sw(1))>=2")) {
            val (runtime,controller)=setup("If $condition Then\nOn 73\nEndIf")
            runtime.input(0,true);runtime.input(1,true)
            assertTrue(condition,controller.open());assertTrue(controller.start(Any(),"main"));assertTrue(condition,runtime.output(73))
        }
    }

    @Test fun zeroAndFullBytesAreUnsignedAndUnconfiguredBitsAreOff() {
        for(port in listOf(0,511)) for(full in listOf(false,true)) {
            val expected=if(full)255 else 0
            val (runtime,controller)=setup("Integer n\nn=In($port)\nIf n=$expected Then\nOn 73\nEndIf")
            if(full) for(bit in 0..7) runtime.input(port*8+bit,true)
            assertTrue(controller.open());assertTrue(controller.start(Any(),"main"));assertTrue(runtime.output(73))
        }
    }

    @Test fun invalidAndLiveAddressesRejectBeforeAnyEffectsIncludingHiddenOperands() {
        val addresses=listOf("Sw(-1)","Sw(4096)","Sw(1.5)","In(-1)","In(512)","In(0.5)","Sw(In(0))","In(Sw(1))","Sw(1/0)","In()","Sw(unknown)","Sw(n)","In(n)","Out(0)")
        for(read in addresses) for(command in listOf("n=$read", "If (Sw(0)=Off) Or ($read=0) Then\nOn 73\nEndIf")) {
            val (runtime,controller)=setup("Integer n\nIf Sw(1)=On Then\nn=1\nElse\nn=2\nEndIf\n$command")
            val before=runtime.state
            assertFalse(command,controller.open());assertEquals(before,runtime.state)
        }
    }

    @Test fun liveInputCannotEnterMotionConfigurationDelayAddressesOrLoopBounds() {
        val commands=listOf("Go JA(Sw(1),0,0,0,0,0)","Go XY(In(0),0,0,0,0,0)","Speed Sw(1)","SpeedS In(0)","Tool Sw(1)","TLSet 1, XY(In(0),0,0,0,0,0)","Local 1, XY(Sw(1),0,0,0,0,0)","P1=XY(In(0),0,0,0,0,0)","Wait Sw(1)+1", "On In(0)","Off Sw(1)","Wait Sw(In(0))=On","For i=0 To In(0)\nOn 73\nNext i","For i=Sw(1) To 2\nOn 73\nNext i","For i=0 To 2 Step Sw(1)\nOn 73\nNext i","n=In(0)\nGo JA(n,0,0,0,0,0)")
        for(command in commands) {
            val (runtime,controller)=setup("Integer n,i\n$command")
            val before=runtime.state
            assertFalse(command,controller.open());assertEquals(before,runtime.state)
        }
    }

    @Test fun runtimeLeavesValidateBoundsAndEveryOperandUsesProvidedSnapshot() {
        val reads=listOf(mx.youteachtk.epsonrasimulator.runtime.task.TaskNumericExpression.InputBit(-1),mx.youteachtk.epsonrasimulator.runtime.task.TaskNumericExpression.InputBit(4096),mx.youteachtk.epsonrasimulator.runtime.task.TaskNumericExpression.InputByte(-1),mx.youteachtk.epsonrasimulator.runtime.task.TaskNumericExpression.InputByte(512))
        for(read in reads) {
            try {read.validate();fail("invalid input leaf accepted")} catch(expected: IllegalArgumentException) { }
        }
        val expression=EpsonNumericExpression.parse("In(2)+Sw(16)+Sw(23)",emptySet()).runtime("main")
        val first=mx.youteachtk.epsonrasimulator.runtime.io.IoState(inputs=mapOf(DigitalIoAddress(16) to true,DigitalIoAddress(23) to true))
        val second=first.copy(inputs=mapOf(DigitalIoAddress(17) to true))
        assertEquals(131.0,expression.value(emptyMap(),first),0.0)
        assertEquals(2.0,expression.value(emptyMap(),second),0.0)
        assertEquals(131.0,expression.value(emptyMap(),first),0.0)
    }
}