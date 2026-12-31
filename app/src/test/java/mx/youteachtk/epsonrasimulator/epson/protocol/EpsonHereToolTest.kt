package mx.youteachtk.epsonrasimulator.epson.protocol
import mx.youteachtk.epsonrasimulator.runtime.*
import mx.youteachtk.epsonrasimulator.runtime.task.*
import mx.youteachtk.epsonrasimulator.kinematics.*
import org.junit.Assert.*
import org.junit.Test
class EpsonHereToolTest {
 private fun runtime(body:String):SharedRuntime {
  val f=EpsonProjectFileStore();val o=Any();check(f.acquire(o));check(f.commit(o,"main.prg",("Function main\n"+body+"\nFend").toByteArray()));f.release(o)
  val r=AppRuntimeFactory.createDefault(mountSchoolGripper=true).runtime;val c=EpsonSourceProgramController(r,f)
  assertTrue(c.lastOpenError,c.open());assertTrue(c.start(o,"main"));return r
 }
 @Test fun hereCapturesExecutionTimeTcpAndConfiguration() {
  val r=runtime("TLSet 1,XY(10,20,-70,0,0,30)\nTool 1\nGo JA(20,-20,35,20,25,-15)\nP1=Here\nGo JA(25,-15,30,10,20,-10)\nP2=Here\nGo P1")
  repeat(400){r.dispatch(RuntimeCommand.AdvanceSimulation(100))}
  val t=r.state.taskState.tasks.values.single();assertEquals(t.failureMessage,TaskStatus.FINISHED,t.status)
  val p=t.motionEnvironment.points;assertNotEquals(p.getValue(1).pose,p.getValue(2).pose)
  val expected=SimulationFrames.cadToSimulationTransform*C4Kinematics.forward(listOf(20.0,-20.0,35.0,20.0,25.0,-15.0)).baseToTcp*t.motionEnvironment.tool
  assertTrue(expected.approximatelyEquals(SimulationPoseTransforms.fromPose(p.getValue(1).pose),0.005))
  assertEquals(2,p.getValue(1).configuration.wrist)
 }
 @Test fun translationUsesPointToolAxesWithoutChangingSource() {
  val r=runtime("P1=XY(100,200,300,90,0,0)\nP2=P1+TLX(10)\nP3=P1+TLY(5)\nP4=P1+TLZ(3)")
  val t=r.state.taskState.tasks.values.single();assertEquals(TaskStatus.FINISHED,t.status)
  val p=t.motionEnvironment.points
  assertEquals(100.0,p.getValue(2).pose.x,1e-6);assertEquals(210.0,p.getValue(2).pose.y,1e-6)
  assertEquals(95.0,p.getValue(3).pose.x,1e-6);assertEquals(303.0,p.getValue(4).pose.z,1e-6)
  assertEquals(200.0,p.getValue(1).pose.y,0.0)
 }
 @Test fun nativeSequentialToolRotationAndLocalMetadata() {
  val r=runtime("P1=XY(10,20,30,40,50,60)/1/R/A/F\nP2=P1+TLU(10)+TLV(20)\nP3=P1+TLW(30)")
  val p=r.state.taskState.tasks.values.single().motionEnvironment.points
  assertEquals(73.439,p.getValue(2).pose.rz,0.001);assertEquals(46.719,p.getValue(2).pose.ry,0.001);assertEquals(83.547,p.getValue(2).pose.rx,0.001)
  assertEquals(90.0,p.getValue(3).pose.rx,0.001);assertEquals(1,p.getValue(2).local);assertEquals(2,p.getValue(2).configuration.wrist)
 }
 @Test fun toolInspectionCompletesWithGuardedMotionAndReturnsToCapturedPoint() {
  val file=sequenceOf(java.io.File("../tools/protocol/examples/UsbToolFrameInspection.prg"),java.io.File("tools/protocol/examples/UsbToolFrameInspection.prg")).first {it.isFile}
  val r=runtime(file.readText().substringAfter("Function main").substringBeforeLast("Fend"))
  repeat(900){r.dispatch(RuntimeCommand.AdvanceSimulation(100));assertNull(r.state.collisionStop)}
  val t=r.state.taskState.tasks.values.single();assertEquals(t.failureMessage,TaskStatus.FINISHED,t.status)
  assertEquals(56,mx.youteachtk.epsonrasimulator.runtime.io.IoRuntime.outputByte(r.state.ioState,9))
  val tcp=SimulationFrames.cadToSimulationTransform*C4Kinematics.forward(r.state.jointState.values).baseToTcp*t.motionEnvironment.tool
  assertTrue(tcp.approximatelyEquals(SimulationPoseTransforms.fromPose(t.motionEnvironment.points.getValue(0).pose),0.02))
 }
 @Test fun hereAssignmentAloneUsesCoordinatorWithoutMoving() {
  val r=runtime("P0=Here")
  assertEquals(TaskStatus.FINISHED,r.state.taskState.tasks.values.single().status)
  assertEquals(List(6){0.0},r.state.jointState.values)
  assertEquals(mx.youteachtk.epsonrasimulator.runtime.task.TaskPointConfiguration.NATIVE_XY,r.state.taskState.tasks.values.single().motionEnvironment.points.getValue(0).configuration)
 }
 @Test fun finalHereSingleStepFinishesAndReleasesRobot() {
  val r=AppRuntimeFactory.createDefault().runtime;val id=TaskId("here-step")
  val expression=TaskPointExpression(TaskPointExpression.Base.Here)
  val action=SimAction.ExecuteMotion(TaskMotionCommand(TaskMotionOperation.DEFINE_POINT,listOf(TaskNumericExpression.Number(0.0)),pointExpression=expression))
  r.dispatch(RuntimeCommand.LoadTask(TaskProgram(id,"capture",listOf(action))))
  r.dispatch(RuntimeCommand.SetTaskBreakpoint(id,0,true))
  r.dispatch(RuntimeCommand.StartTask(id))
  assertEquals(TaskStatus.HALTED,r.state.taskState.tasks.getValue(id).status)
  r.dispatch(RuntimeCommand.StepTask(id))
  assertEquals(TaskStatus.FINISHED,r.state.taskState.tasks.getValue(id).status)
  assertNull(r.state.motionOwner)
 }
}
