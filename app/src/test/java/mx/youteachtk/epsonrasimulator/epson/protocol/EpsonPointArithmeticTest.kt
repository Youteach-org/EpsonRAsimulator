package mx.youteachtk.epsonrasimulator.epson.protocol
import mx.youteachtk.epsonrasimulator.runtime.*
import mx.youteachtk.epsonrasimulator.runtime.task.TaskStatus
import org.junit.Assert.*
import org.junit.Test
class EpsonPointArithmeticTest {
 private fun run(body:String):Pair<SharedRuntime,EpsonSourceProgramController> {
  val files=EpsonProjectFileStore();val owner=Any();check(files.acquire(owner));check(files.commit(owner,"main.prg",("Function main\n"+body+"\nFend").toByteArray()));files.release(owner)
  val r=AppRuntimeFactory.createDefault(mountSchoolGripper=true).runtime;val c=EpsonSourceProgramController(r,files)
  assertTrue(c.lastOpenError,c.open());assertTrue(c.start(owner,"main"));return r to c
 }
 @Test fun copyArithmeticAndOffsetsPreserveBasePointAndLocal() {
  val (r,_)=run("Integer i\ni=2\nP1=XY(10,20,30,40,50,60)/1\nP(i)=P1+XY(1,2,3,4,5,6)-Z(8):X(99)\nP3=P2-P1")
  val task=r.state.taskState.tasks.values.single();assertEquals(TaskStatus.FINISHED,task.status)
  val p=task.motionEnvironment.points
  assertEquals(10.0,p.getValue(1).pose.x,0.0)
  assertEquals(109.0,p.getValue(2).pose.x,0.0);assertEquals(25.0,p.getValue(2).pose.z,0.0)
  assertEquals(1,p.getValue(2).local);assertEquals(99.0,p.getValue(3).pose.x,0.0)
 }
 @Test fun missingSourcePointAbortsWithoutWritingDestination() {
  val (r,_)=run("P2=P99+Z(10)");val t=r.state.taskState.tasks.values.single()
  assertEquals(TaskStatus.ABORTED,t.status);assertTrue(t.motionEnvironment.points.isEmpty())
 }
 @Test fun staircaseTraversesCalculatedPointsAndReturns() {
  val source=sequenceOf(java.io.File("../tools/protocol/examples/UsbPointStaircase.prg"),java.io.File("tools/protocol/examples/UsbPointStaircase.prg")).first {it.isFile}.readText()
  val (r,_)=run(source.substringAfter("Function main").substringBeforeLast("Fend"))
  repeat(900) {r.dispatch(RuntimeCommand.AdvanceSimulation(100));assertNull(r.state.collisionStop)}
  val task=r.state.taskState.tasks.values.single();assertEquals(task.failureMessage,TaskStatus.FINISHED,task.status)
  assertEquals(55,mx.youteachtk.epsonrasimulator.runtime.io.IoRuntime.outputByte(r.state.ioState,9))
  listOf(20.0,-20.0,35.0,20.0,25.0,-15.0).forEachIndexed {i,v->assertEquals(v,r.state.jointState[i],0.1)}
 }
 @Test fun explicitFlagsAreStoredAndCopyOverridesOnlyRequestedField() {
  val (r,_)=run("P1=XY(10,20,30,0,0,0)/R/A/NF\nP2=P1/F+Z(5)")
  val points=r.state.taskState.tasks.values.single().motionEnvironment.points
  assertEquals(1,points.getValue(1).configuration.wrist)
  assertEquals(2,points.getValue(2).configuration.wrist)
  assertEquals(1,points.getValue(2).configuration.hand)
  assertEquals(1,points.getValue(2).configuration.elbow)
 }
 @Test fun nativeSubtractionAndRightMetadataPrecedence() {
  val (r,_)=run("P1=XY(10,20,30,40,50,60)/1/R/A/F\nP2=P1-XY(1,2,3,4,5,6)/2/L/B/NF-Z(8):X(99)")
  val p=r.state.taskState.tasks.values.single().motionEnvironment.points.getValue(2)
  assertEquals(-89.0,p.pose.x,0.0);assertEquals(35.0,p.pose.z,0.0)
  assertEquals(1,p.local);assertEquals(1,p.configuration.hand);assertEquals(1,p.configuration.elbow);assertEquals(2,p.configuration.wrist)
 }
}
