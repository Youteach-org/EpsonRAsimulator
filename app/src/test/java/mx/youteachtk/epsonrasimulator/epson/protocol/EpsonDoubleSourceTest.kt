package mx.youteachtk.epsonrasimulator.epson.protocol
import mx.youteachtk.epsonrasimulator.runtime.*
import mx.youteachtk.epsonrasimulator.runtime.io.*
import mx.youteachtk.epsonrasimulator.runtime.task.TaskStatus
import mx.youteachtk.epsonrasimulator.runtime.data.SpelVariableType
import mx.youteachtk.epsonrasimulator.runtime.data.toExactDouble
import org.junit.Assert.*
import org.junit.Test
class EpsonDoubleSourceTest {
 private fun setup(source:String):Pair<SharedRuntime,EpsonSourceProgramController> {
  val files=EpsonProjectFileStore();val peer=Any();check(files.acquire(peer));check(files.commit(peer,"main.prg",source.trimIndent().toByteArray()));files.release(peer)
  val r=AppRuntimeFactory.createDefault().runtime;return r to EpsonSourceProgramController(r,files)
 }
 @Test fun staticDoubleLocalsRetainPrecisionThatRealRoundsAway() {
  val (r,c)=setup("Function main\nDouble exact\nReal rounded\nexact=100000001\nrounded=100000001\nIf exact-rounded=1 Then\nOut 9,52\nElse\nOut 9,8\nEndIf\nFend")
  assertTrue(c.open());assertTrue(c.start(Any(),"main"));assertEquals(TaskStatus.FINISHED,r.state.taskState.tasks.values.single().status);assertEquals(52,IoRuntime.outputByte(r.state.ioState,9))
 }
 @Test fun globalsPreservedArraysParametersAndReturnsRemainDoublePrecision() {
  val (r,c)=setup("""
   Global Double shared(1)
   Global Preserve Double retained
   Function main
    Double localValues(1)
    localValues(0)=identity(100000001)
    localValues(1)=identity(1e100)
    shared(0)=localValues(0)
    shared(1)=localValues(1)
    retained=shared(0)
    If retained-100000000=1 And shared(1)=1e100 Then
     Out 9,52
    EndIf
   Fend
   Function identity(ByVal value As Double) As Double
    Double temporary(0)
    temporary(0)=value
    identity=temporary(0)
   Fend
  """)
  assertTrue(c.open());assertTrue(c.start(Any(),"main",resetGlobals=true));assertEquals(TaskStatus.FINISHED,r.state.taskState.tasks.values.single().status);assertEquals(52,IoRuntime.outputByte(r.state.ioState,9))
  assertEquals(SpelVariableType.DOUBLE,r.state.taskState.globalVariables.declaration("shared").type)
  assertEquals(1e100,r.state.taskState.globalVariables.read("shared",listOf(1)).toExactDouble(),0.0)
  assertEquals(SpelVariableType.DOUBLE,r.state.taskState.preservedVariables.declaration("retained").type)
 }
 @Test fun nonFiniteDoubleArithmeticAbortsBeforeFollowingOutput() {
  val (r,c)=setup("Function main\nDouble value\nvalue=In(20)\nvalue=value*1e308\nOut 9,52\nFend")
  r.dispatch(RuntimeCommand.SetDigitalInput(DigitalIoAddress(161),true))
  assertTrue(c.open());assertTrue(c.start(Any(),"main"));assertEquals(TaskStatus.ABORTED,r.state.taskState.tasks.values.single().status);assertEquals(0,IoRuntime.outputByte(r.state.ioState,9))
 }
}
