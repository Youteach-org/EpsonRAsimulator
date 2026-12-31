package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.runtime.*
import mx.youteachtk.epsonrasimulator.runtime.io.*
import mx.youteachtk.epsonrasimulator.runtime.task.*
import mx.youteachtk.epsonrasimulator.domain.JointState
import mx.youteachtk.epsonrasimulator.kinematics.C4PointCapture
import org.junit.Assert.*
import org.junit.Test

class EpsonRuntimeMotionTest {
    private fun setup(source:String):Pair<SharedRuntime,EpsonSourceProgramController> {
        val files=EpsonProjectFileStore();val peer=Any()
        check(files.acquire(peer));check(files.commit(peer,"main.prg",source.trimIndent().toByteArray()));files.release(peer)
        val r=AppRuntimeFactory.createDefault().runtime
        return r to EpsonSourceProgramController(r,files)
    }
    @Test fun calledJointTargetsAreEvaluatedOnEachLoopIteration() {
        val (r,c)=setup("""
            Function main
              Integer i,n
              n=In(20)
              For i=1 To 3
                Call moveTo(n+i*10)
              Next
              Out 9,52
            Fend
            Function moveTo(value As Integer)
              Go JA(value,0,0,0,0,0)
            Fend
        """)
        r.dispatch(RuntimeCommand.SetDigitalInput(DigitalIoAddress(160),true))
        assertTrue(c.open());assertTrue(c.start(Any(),"main"))
        repeat(80) {r.dispatch(RuntimeCommand.AdvanceSimulation(100))}
        assertEquals(TaskStatus.FINISHED,r.state.taskState.tasks.values.single().status)
        assertEquals(31.0,r.state.jointState.values[0],1e-6)
        assertEquals(52,IoRuntime.outputByte(r.state.ioState,9))
    }
    @Test fun pausedMotionKeepsItsCapturedTargetAndAbortReleasesOwnership() {
        val (r,c)=setup("Function main\nInteger n\nDo\nn=In(20)\nGo JA(n*20,0,0,0,0,0)\nExit Do\nLoop\nFend")
        r.dispatch(RuntimeCommand.SetDigitalInput(DigitalIoAddress(160),true))
        val peer=Any();assertTrue(c.open());assertTrue(c.start(peer,"main"))
        r.dispatch(RuntimeCommand.AdvanceSimulation(500))
        assertTrue(c.controlAll(peer,EpsonTaskControl.PAUSE))
        val paused=r.state.jointState
        r.dispatch(RuntimeCommand.SetDigitalInput(DigitalIoAddress(160),false))
        r.dispatch(RuntimeCommand.AdvanceSimulation(500));assertEquals(paused,r.state.jointState)
        assertTrue(c.controlAll(peer,EpsonTaskControl.RESUME))
        repeat(25) {r.dispatch(RuntimeCommand.AdvanceSimulation(100))}
        assertEquals(20.0,r.state.jointState.values[0],1e-6)
        assertTrue(c.start(peer,"main"));r.dispatch(RuntimeCommand.AdvanceSimulation(100))
        val before=r.state.jointState;c.disconnect(peer)
        assertEquals(before,r.state.jointState);assertNull(r.state.motionOwner);assertNull(r.state.motion)
        assertEquals(TaskStatus.ABORTED,r.state.taskState.tasks.values.single().status)
    }
    @Test fun invalidRuntimeTargetAbortsBeforeMovingOrFollowingOutput() {
        val (r,c)=setup("Function main\nInteger n\nn=In(20)\nDo\nGo JA(1000+n,0,0,0,0,0)\nExit Do\nLoop\nOut 9,52\nFend")
        val before=r.state.jointState
        assertTrue(c.open());assertTrue(c.start(Any(),"main"))
        assertEquals(TaskStatus.ABORTED,r.state.taskState.tasks.values.single().status)
        assertEquals(before,r.state.jointState);assertNull(r.state.motionOwner)
        assertEquals(0,IoRuntime.outputByte(r.state.ioState,9))
    }
    @Test fun hardwareFixtureUsesGuardedRuntimeSegmentsAndReturnsToCapturedPose() {
        val file=sequenceOf(java.io.File("../tools/protocol/examples/UsbComputedMotion.prg"),java.io.File("tools/protocol/examples/UsbComputedMotion.prg")).first {it.isFile}
        val files=EpsonProjectFileStore();val peer=Any()
        check(files.acquire(peer));check(files.commit(peer,"main.prg",file.readBytes()));files.release(peer)
        val r=AppRuntimeFactory.createDefault(mountSchoolGripper=true).runtime
        val c=EpsonSourceProgramController(r,files)
        assertTrue(c.open());assertTrue(c.start(peer,"main"))
        var sawSegments=false
        repeat(400) {
            r.dispatch(RuntimeCommand.AdvanceSimulation(100))
            assertNull("Collision at tick $it: ${r.state.collisionStop}",r.state.collisionStop)
            sawSegments=sawSegments || (r.state.taskState.tasks.values.single().pendingMotionPlan?.size ?: 0)>1
        }
        val task=r.state.taskState.tasks.values.single()
        assertEquals(task.failureMessage,TaskStatus.FINISHED,task.status)
        assertTrue(sawSegments);assertNull(task.pendingMotionPlan);assertNull(r.state.motionOwner)
        assertEquals(52,IoRuntime.outputByte(r.state.ioState,9))
        val expected=C4PointCapture.capture("start",JointState(listOf(20.0,-20.0,35.0,20.0,25.0,-15.0))).pose
        val actual=C4PointCapture.capture("end",r.state.jointState).pose
        assertEquals(expected.x,actual.x,0.02);assertEquals(expected.y,actual.y,0.02);assertEquals(expected.z,actual.z,0.02)
    }
    @Test fun runtimeToolLocalAndPointDefinitionsShareInvocationContext() {
        val seed=JointState(listOf(20.0,-20.0,35.0,20.0,-25.0,-15.0))
        val p=C4PointCapture.capture("seed",seed).pose
        val (r,c)=setup("""
            Function main
              Integer i
              Tool 0
              Go JA(20,-20,35,20,-25,-15)
              For i=1 To 2
                Call visit(i)
              Next
              Out 9,52
            Fend
            Function visit(n As Integer)
              TLSet 1,XY(n*0,0,0,0,0,0)
              Tool 1
              Local 1,XY(n*5,0,0,0,0,0)
              P1=XY(${p.x}+n*5,${p.y},${p.z},${p.rz},${p.ry},${p.rx})/1
              SpeedS 20+n
              AccelS 100+n,100+n
              Move P1
            Fend
        """)
        assertTrue(c.open());assertTrue(c.start(Any(),"main"))
        repeat(100) {r.dispatch(RuntimeCommand.AdvanceSimulation(100))}
        val task=r.state.taskState.tasks.values.single()
        assertEquals(task.failureMessage,TaskStatus.FINISHED,task.status)
        assertEquals(p.x+20,C4PointCapture.capture("end",r.state.jointState).pose.x,0.02)
        assertEquals(22.0,task.motionEnvironment.linearSpeed,0.0)
        assertEquals(1,task.motionEnvironment.selectedTool)
    }

    @Test fun deferredCartesianSingleStepCompletesAllSegmentsBeforeNextSourceAction() {
        val r=AppRuntimeFactory.createDefault().runtime
        val seed=JointState(listOf(20.0,-20.0,35.0,20.0,-25.0,-15.0))
        seed.values.forEachIndexed {i,v->r.dispatch(RuntimeCommand.SetJointValue(i,v))}
        val p=C4PointCapture.capture("seed",seed).pose
        val operands=listOf(p.x+30,p.y,p.z,p.rz,p.ry,p.rx).map {TaskNumericExpression.Number(it)}
        val id=TaskId("deferred-step")
        r.dispatch(RuntimeCommand.LoadTask(TaskProgram(id,"step",listOf(
            SimAction.ExecuteMotion(TaskMotionCommand(TaskMotionOperation.MOVE_POSE,operands)),
            SimAction.SetOutput(DigitalIoAddress(90),true)))))
        r.dispatch(RuntimeCommand.StartTask(id));r.dispatch(RuntimeCommand.PauseTask(id));r.dispatch(RuntimeCommand.StepTask(id))
        assertTrue(r.state.taskState.tasks.getValue(id).pendingMotionPlan!!.size>1)
        repeat(100) {r.dispatch(RuntimeCommand.AdvanceSimulation(100))}
        val task=r.state.taskState.tasks.getValue(id)
        assertEquals(TaskStatus.HALTED,task.status);assertEquals(1,task.actionIndex)
        assertNull(task.pendingMotionPlan);assertFalse(r.state.ioState.outputs[DigitalIoAddress(90)]==true)
        assertEquals(p.x+30,C4PointCapture.capture("end",r.state.jointState).pose.x,0.02)
        r.dispatch(RuntimeCommand.StepTask(id))
        assertEquals(TaskStatus.FINISHED,r.state.taskState.tasks.getValue(id).status)
        assertEquals(true,r.state.ioState.outputs[DigitalIoAddress(90)])
    }
    @Test fun deferredMotionReservesBeforeEarlierOutputsAndCopiesOperandLists() {
        val r=AppRuntimeFactory.createDefault(mountSchoolGripper=true).runtime
        val close=r.state.toolState.definitions.getValue(r.state.toolState.activeToolId!!).gripper!!.closeOutput
        val other=TaskId("other")
        r.dispatch(RuntimeCommand.LoadTask(TaskProgram(other,"other",listOf(SimAction.Delay(1000),SimAction.SetOutput(close,true)))))
        r.dispatch(RuntimeCommand.StartTask(other))
        val id=TaskId("deferred-owner")
        val operands=MutableList<TaskNumericExpression>(6) {TaskNumericExpression.Number(0.0)}
        val program=TaskProgram(id,"owner",listOf(SimAction.SetOutput(DigitalIoAddress(90),true),SimAction.ExecuteMotion(TaskMotionCommand(TaskMotionOperation.GO_JOINTS,operands))))
        r.dispatch(RuntimeCommand.LoadTask(program));operands[0]=TaskNumericExpression.Number(1000.0)
        val before=r.state
        try {r.dispatch(RuntimeCommand.StartTask(id));fail("Conflicting future gripper write must reject before output")} catch(_:IllegalArgumentException) {}
        assertEquals(before,r.state)
        r.dispatch(RuntimeCommand.StopTask(other));r.dispatch(RuntimeCommand.StartTask(id))
        assertEquals(id,r.state.motionOwner)
        assertEquals(0.0,r.state.taskState.tasks.getValue(id).pendingMotionPlan!!.single().target[0],0.0)
        r.dispatch(RuntimeCommand.StopTask(id))
        assertNull(r.state.taskState.tasks.getValue(id).pendingMotionPlan);assertNull(r.state.motionOwner)
    }

    @Test fun collisionAbortAndDisconnectReleaseCapturedMotionWithoutMoving() {
        for(disconnect in listOf(false,true)) {
            val r=AppRuntimeFactory.createDefault(mountSchoolGripper=true).runtime
            r.dispatch(RuntimeCommand.SetJointState(listOf(60.0,-20.0,35.0,20.0,25.0,-15.0)))
            val palm=mx.youteachtk.epsonrasimulator.runtime.motion.C4RobotCollisionGeometry.boxes(mx.youteachtk.epsonrasimulator.kinematics.C4Kinematics.forward(listOf(0.0,-20.0,35.0,20.0,25.0,-15.0)).baseToJointFrames).single {it.id=="robot:J6"}
            val center=palm.transform.translation
            val obstacle=mx.youteachtk.epsonrasimulator.runtime.workcell.WorkcellEntity(
                mx.youteachtk.epsonrasimulator.runtime.workcell.WorkcellEntityId("blocking-fixture"),
                mx.youteachtk.epsonrasimulator.domain.CartesianPose(center.x,center.y,center.z),
                fixture=mx.youteachtk.epsonrasimulator.runtime.workcell.FixtureComponent,
                render=mx.youteachtk.epsonrasimulator.runtime.workcell.RenderPrimitiveComponent(
                    mx.youteachtk.epsonrasimulator.runtime.workcell.WorkcellRenderKind.BOX,mx.youteachtk.epsonrasimulator.kinematics.Vector3(2.0,2.0,2.0)))
            r.dispatch(RuntimeCommand.UpsertWorkcellEntity(obstacle))
            val files=EpsonProjectFileStore();val peer=Any()
            check(files.acquire(peer));check(files.commit(peer,"main.prg","Function main\nDo\nGo JA(-60,-20,35,20,25,-15)\nExit Do\nLoop\nFend".toByteArray()));files.release(peer)
            val c=EpsonSourceProgramController(r,files)
            assertTrue("open",c.open());assertTrue("start: ${r.state.collisionStop}",c.start(peer,"main"))
            r.dispatch(RuntimeCommand.AdvanceSimulation(2000))
            assertNotNull(r.state.collisionStop);assertNotNull(r.state.taskState.tasks.values.single().pendingMotionPlan)
            val before=r.state.jointState
            assertFalse(c.controlAll(Any(),EpsonTaskControl.ABORT))
            assertFalse(c.controlAll(peer,EpsonTaskControl.RESUME))
            if(disconnect) c.disconnect(peer) else assertTrue(c.controlAll(peer,EpsonTaskControl.ABORT))
            val task=r.state.taskState.tasks.values.single()
            assertEquals(TaskStatus.ABORTED,task.status);assertNull(task.pendingMotionPlan)
            assertNull(r.state.motionOwner);assertNull(r.state.motion);assertEquals(before,r.state.jointState)
            assertFalse(r.state.clockState.running)
        }
    }

}

