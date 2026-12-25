package mx.youteachtk.epsonrasimulator.epson.protocol
import mx.youteachtk.epsonrasimulator.runtime.*
import mx.youteachtk.epsonrasimulator.runtime.io.*
import mx.youteachtk.epsonrasimulator.runtime.task.TaskStatus
import org.junit.Assert.*
import org.junit.Test

class EpsonGlobalArraySourceTest {
    private fun setup(vararg sources:Pair<String,String>):Pair<SharedRuntime,EpsonSourceProgramController> {
        val files=EpsonProjectFileStore();val owner=Any();check(files.acquire(owner))
        for((name,source) in sources) check(files.commit(owner,name,source.trimIndent().toByteArray()))
        files.release(owner);val runtime=AppRuntimeFactory.createDefault().runtime
        return runtime to EpsonSourceProgramController(runtime,files)
    }
    private fun SharedRuntime.byte9()=IoRuntime.outputByte(state.ioState,9)
    @Test fun runtimeForWritesAndReadsInclusiveGlobalArrayCells() {
        val (runtime,controller)=setup("main.prg" to """
            Global Integer counts(2)
            Function main
              Integer i, last
              last=In(10)
              For i=0 To last
                counts(i)=i+1
              Next
              If counts(0)=1 And counts(1)=2 And counts(2)=3 Then
                Out 9,52
              Else
                Out 9,8
              EndIf
            Fend
        """)
        runtime.dispatch(RuntimeCommand.SetDigitalInput(DigitalIoAddress(81),true))
        assertTrue(controller.open());assertTrue(controller.start(Any(),"main"))
        assertEquals(TaskStatus.FINISHED,runtime.state.taskState.tasks.values.single().status);assertEquals(52,runtime.byte9())
    }
    @Test fun twoCallsAcrossFilesShareTheSameGlobalScalarsAndArrays() {
        val (runtime,controller)=setup("main.prg" to """
            Function main
              Call addVisit(1)
              Call addVisit(2)
              If total=2 And counts(1)=1 And counts(2)=1 Then
                Out 9,52
              Else
                Out 9,8
              EndIf
            Fend
        ""","worker.prg" to """
            Global Integer counts(2), total
            Function addVisit(ByVal slot As Integer)
              counts(slot)=counts(slot)+1
              total=total+1
            Fend
        """)
        assertTrue(controller.open());assertTrue(controller.start(Any(),"main"));assertEquals(52,runtime.byte9())
    }
    @Test fun realAndThreeDimensionalArraysKeepCellsDistinct() {
        val (runtime,controller)=setup("main.prg" to """
            Global Real weights(1,1)
            Global Integer cubes(1,1,1)
            Function main
              weights(0,0)=1.25
              weights(1,1)=2.5
              cubes(1,1,1)=7
              If weights(0,0)=1.25 And weights(1,1)=2.5 And cubes(1,1,1)=7 And cubes(1,1,0)=0 Then
                Out 9,52
              EndIf
            Fend
        """)
        assertTrue(controller.open());assertTrue(controller.start(Any(),"main"));assertEquals(52,runtime.byte9())
    }
    @Test fun verifiedNativeRunEntryResetsOrdinaryGlobalsOnEachStart() {
        val (runtime,controller)=setup("main.prg" to "Global Integer runCount\nFunction main\nrunCount=runCount+1\nOut 9,runCount\nFend")
        val protocol=EpsonProgramProtocol(1,controller)
        fun request(opcode:Long)=requireNotNull(protocol.respond(EpsonFrame(0,1,opcode,0,0,ByteArray(4))))
        try {
            assertEquals(0x65L,request(0x15e).opcode)
            assertEquals(0x65L,request(0x193).opcode);assertEquals(1,runtime.byte9())
            assertEquals(0x65L,request(0x193).opcode);assertEquals(1,runtime.byte9())
        } finally {protocol.close()}
    }
    @Test fun invalidLiveIndexOrPayloadAbortsBeforeOutputChanges() {
        for(assignment in listOf("counts(In(10))=9","counts(1)=In(10)+32765")) {
            val (runtime,controller)=setup("main.prg" to "Global Integer counts(2)\nFunction main\ncounts(0)=7\n$assignment\nOut 9,52\nFend")
            runtime.dispatch(RuntimeCommand.SetDigitalInput(DigitalIoAddress(80),true));runtime.dispatch(RuntimeCommand.SetDigitalInput(DigitalIoAddress(81),true))
            val before=runtime.state.ioState.outputs
            assertTrue(controller.open());assertTrue(controller.start(Any(),"main"))
            assertEquals(TaskStatus.ABORTED,runtime.state.taskState.tasks.values.single().status);assertEquals(before,runtime.state.ioState.outputs)
        }
    }
    @Test fun unsupportedOrOversizedDeclarationsFailBeforeRuntimeMutation() {
        for(declaration in listOf("Global Integer a(-1)","Global Integer a(100000)","Global Integer a(1,1,1,1)","Global Integer a(1), A(2)","Global String text$")) {
            val (runtime,controller)=setup("main.prg" to "$declaration\nFunction main\nOut 9,52\nFend")
            val before=runtime.state;assertFalse(declaration,controller.open());assertEquals(before,runtime.state)
        }
    }

    @Test fun taskStartAndProjectReopenRetainGlobalsButRunResetsThem() {
        val (runtime,controller)=setup("main.prg" to "Global Integer count\nFunction main\ncount=count+1\nOut 9,count\nFend")
        val protocol=EpsonProgramProtocol(1,controller)
        fun request(op:Long,payload:ByteArray=ByteArray(4),length:Int=0)=requireNotNull(protocol.respond(EpsonFrame(0,1,op,0,length,payload)))
        try {
            assertEquals(0x65L,request(0x15e).opcode)
            assertEquals(0x65L,request(0x193).opcode);assertEquals(1,runtime.byte9())
            assertEquals(0x65L,request(0x1c2,"main\u0000".toByteArray(),5).opcode);assertEquals(2,runtime.byte9())
            assertEquals(0x65L,request(0x15f).opcode);assertEquals(0x65L,request(0x15e).opcode)
            assertEquals(0x65L,request(0x1c2,"main\u0000".toByteArray(),5).opcode);assertEquals(3,runtime.byte9())
            assertEquals(0x65L,request(0x193).opcode);assertEquals(1,runtime.byte9())
        } finally {protocol.close()}
    }
    @Test fun indexedAssignmentCapturesIndexBeforeRhsCallMutatesIt() {
        val (runtime,controller)=setup("main.prg" to """
            Global Integer values(1), index
            Function main
              index=0
              values(index)=changeIndex()
              If values(0)=9 And values(1)=0 And index=1 Then
                Out 9,52
              EndIf
            Fend
            Function changeIndex As Integer
              index=1
              changeIndex=9
            Fend
        """)
        assertTrue(controller.open());assertTrue(controller.start(Any(),"main"));assertEquals(52,runtime.byte9())
    }
    @Test fun motionCapturesEarlierGlobalOperandBeforeLaterCallMutatesIt() {
        val (runtime,controller)=setup("main.prg" to """
            Global Real axis(1)
            Function main
              axis(0)=20
              Go JA(axis(0),changeAxis(),35,20,25,-15)
              Out 9,52
            Fend
            Function changeAxis As Real
              axis(0)=40
              changeAxis=-20
            Fend
        """)
        assertTrue(controller.open());assertTrue(controller.start(Any(),"main"))
        repeat(50) {runtime.dispatch(RuntimeCommand.AdvanceSimulation(100))}
        assertEquals(52,runtime.byte9());assertEquals(20.0,runtime.state.jointState.values[0],0.0)
    }

    @Test fun globalsInsideFunctionsAndExcessSourceLinesAreRejected() {
        for(separator in listOf(" ","\t")) {
            val (runtime,controller)=setup("main.prg" to "Function${separator}main\nGlobal Integer hidden\nhidden=1\nOut 9,hidden\nFend")
            val before=runtime.state;assertFalse(controller.open());assertEquals(before,runtime.state)
        }
        val source=(0 until 4096).joinToString("\n") {"Global Integer g$it"}+"\nFunction main\nOut 9,52\nFend"
        val (runtime,controller)=setup("main.prg" to source)
        val before=runtime.state;assertFalse(controller.open());assertEquals(before,runtime.state)
    }

    @Test fun failedArrayWriteDoesNotRollBackEarlierRhsFunctionEffects() {
        val (runtime,controller)=setup("main.prg" to """
            Global Integer values(1)
            Function main
              values(99)=effect()
              Out 9,52
            Fend
            Function effect As Integer
              Out 9,2
              effect=7
            Fend
        """)
        assertTrue(controller.open());assertTrue(controller.start(Any(),"main"))
        assertEquals(TaskStatus.ABORTED,runtime.state.taskState.tasks.values.single().status)
        assertEquals(2,runtime.byte9())
        assertEquals(mx.youteachtk.epsonrasimulator.runtime.data.SpelValue.Whole(java.math.BigInteger.ZERO),runtime.state.taskState.globalVariables.read("values",listOf(0)))
    }
}

