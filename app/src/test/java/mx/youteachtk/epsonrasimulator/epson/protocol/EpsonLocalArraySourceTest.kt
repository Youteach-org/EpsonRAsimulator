package mx.youteachtk.epsonrasimulator.epson.protocol
import mx.youteachtk.epsonrasimulator.runtime.*
import mx.youteachtk.epsonrasimulator.runtime.io.IoRuntime
import mx.youteachtk.epsonrasimulator.runtime.task.TaskStatus
import org.junit.Assert.*
import org.junit.Test
class EpsonLocalArraySourceTest {
 private fun setup(source:String):Pair<SharedRuntime,EpsonSourceProgramController> {
  val files=EpsonProjectFileStore();val peer=Any();check(files.acquire(peer));check(files.commit(peer,"main.prg",source.trimIndent().toByteArray()));files.release(peer)
  val r=AppRuntimeFactory.createDefault().runtime;return r to EpsonSourceProgramController(r,files)
 }
 @Test fun localArraysResetShapeAndValuesEachInvocationAndShadowGlobals() {
  val (r,c)=setup("""
   Global Integer a(1), total
   Function main
    a(0)=99
    Call helper(3)
    Call helper(4)
    If total=7 And a(0)=99 Then
     Out 9,52
    EndIf
   Fend
   Function helper(n As Integer)
    Integer a(1)
    If a(0)<>0 Or UBound(a)<>1 Then
     Out 9,8
     Exit Function
    EndIf
    Redim a(n)
    a(n)=n
    total=total+a(n)
   Fend
  """)
  assertTrue(c.open());assertTrue(c.start(Any(),"main"));assertEquals(TaskStatus.FINISHED,r.state.taskState.tasks.values.single().status);assertEquals(52,IoRuntime.outputByte(r.state.ioState,9))
 }
 @Test fun nestedLocalAllocationFailsBeforeFollowingOutput() {
  val (r,c)=setup("Function main\nInteger a(1499)\na(0)=7\nCall helper()\nOut 9,52\nFend\nFunction helper()\nInteger b(500)\nb(0)=3\nFend")
  assertTrue(c.open());assertTrue(c.start(Any(),"main"));assertEquals(TaskStatus.ABORTED,r.state.taskState.tasks.values.single().status);assertEquals(0,IoRuntime.outputByte(r.state.ioState,9))
 }
 @Test fun reservedIntrinsicNamesCannotAliasArraysOrFunctions() {
  for(name in listOf("In","Out","Sw","UBound")) {
   for(source in listOf("Function main\nInteger $name(0)\n$name(0)=7\nOut 9,$name(0)\nFend", "Global Integer $name(0)\nFunction main\nOut 9,1\nFend", "Function $name As Integer\n$name=1\nFend")) {
    val (r,c)=setup(source);val before=r.state;assertFalse(source,c.open());assertEquals(before,r.state)
   }
  }
 }

 @Test fun runtimeBoundsAndDimensionQueriesPreserveCoordinateIntersectionThenClear() {
  val (r,c)=setup("""
   Function main
    Integer a(1,1), n
    a(1,1)=7
    n=2
    Redim Preserve a(n,3)
    If a(1,1)=7 And a(2,3)=0 And UBound(a)=2 And UBound(a,2)=3 Then
     Redim a(1,1)
     If a(1,1)=0 Then
      Out 9,52
     EndIf
    EndIf
   Fend
  """)
  assertTrue(c.open());assertTrue(c.start(Any(),"main"));assertEquals(TaskStatus.FINISHED,r.state.taskState.tasks.values.single().status);assertEquals(52,IoRuntime.outputByte(r.state.ioState,9))
 }

}
