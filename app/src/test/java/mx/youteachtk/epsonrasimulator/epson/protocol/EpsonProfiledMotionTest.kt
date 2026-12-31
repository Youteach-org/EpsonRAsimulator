package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.domain.*
import mx.youteachtk.epsonrasimulator.domain.CartesianPose
import mx.youteachtk.epsonrasimulator.kinematics.C4PointCapture
import mx.youteachtk.epsonrasimulator.runtime.*
import mx.youteachtk.epsonrasimulator.runtime.task.*
import org.junit.Assert.*
import org.junit.Test
import java.util.Locale

class EpsonProfiledMotionTest {
    private val seed=JointState(listOf(20.0,-20.0,35.0,20.0,-25.0,-15.0))
    private val start=C4PointCapture.capture("start",seed).pose
    private fun xy(p:CartesianPose)=listOf(p.x,p.y,p.z,p.rz,p.ry,p.rx).joinToString(",") {String.format(Locale.ROOT,"%.9f",it)}
    private fun prepare(body:String):Pair<SharedRuntime,EpsonSourceProgramController> {
        val files=EpsonProjectFileStore();val owner=Any()
        check(files.acquire(owner));check(files.commit(owner,"main.prg",("Function main\nTool 0\n$body\nFend").toByteArray()));files.release(owner)
        val runtime=AppRuntimeFactory.createDefault().runtime
        runtime.dispatch(RuntimeCommand.SetJointState(seed.values))
        return runtime to EpsonSourceProgramController(runtime,files)
    }
    @Test fun accelSChangesActualPositionOverTimeAcrossIkChords() {
        val (runtime,controller)=prepare("SpeedS 100\nAccelS 100\nMove XY(${xy(start.copy(x=start.x+30))})")
        assertTrue(controller.open());assertTrue(controller.start(Any(),"main"))
        val moves=runtime.state.taskState.tasks.values.single().program.actions.filterIsInstance<SimAction.MoveJoints>()
        assertTrue(moves.all {it.timing!=null})
        assertTrue(moves.sumOf {it.durationMillis} in 1095..1200)
        runtime.dispatch(RuntimeCommand.StartClock)
        runtime.dispatch(RuntimeCommand.AdvanceSimulation(250))
        val actual=C4PointCapture.capture("quarter",runtime.state.jointState).pose
        assertEquals(3.125,actual.x-start.x,0.1)
        runtime.dispatch(RuntimeCommand.AdvanceSimulation(2000))
        assertEquals(TaskStatus.FINISHED,runtime.state.taskState.tasks.values.single().status)
        assertEquals(start.x+30,C4PointCapture.capture("end",runtime.state.jointState).pose.x,0.02)
    }
    @Test fun rotAllowsOrientationOnlyMoveWithAngularSpeedAndAcceleration() {
        val (runtime,controller)=prepare("SpeedS 0.1\nSpeedR 10\nAccelR 20\nMove XY(${xy(start.copy(rz=start.rz+10))}) ROT")
        assertTrue(controller.open());assertTrue(controller.start(Any(),"main"))
        val moves=runtime.state.taskState.tasks.values.single().program.actions.filterIsInstance<SimAction.MoveJoints>()
        assertTrue(moves.all {it.timing!=null})
        assertTrue(moves.sumOf {it.durationMillis} in 1490..1600)
        runtime.dispatch(RuntimeCommand.StartClock)
        runtime.dispatch(RuntimeCommand.AdvanceSimulation(3000))
        assertEquals(TaskStatus.FINISHED,runtime.state.taskState.tasks.values.single().status)
        val end=C4PointCapture.capture("end",runtime.state.jointState).pose
        assertEquals(start.x,end.x,0.02);assertEquals(start.y,end.y,0.02);assertEquals(start.z,end.z,0.02)
    }
    @Test fun invalidLimitsAndUnsupportedBlendingFailBeforeLoadingTask() {
        for(setting in listOf("AccelS 0","AccelS 1e309","AccelS NaN","AccelS -1,20","AccelR 5001","SpeedR 0","SpeedR 1001","CP On","Accel 10,10")) {
            val (runtime,controller)=prepare("$setting\nMove XY(${xy(start.copy(x=start.x+10))})")
            assertFalse(setting,controller.open());assertTrue(runtime.state.taskState.tasks.isEmpty())
        }
    }
    @Test fun nativeSpeedFactorOverflowRejectsBeforeTaskOrIoChanges() {
        val (runtime,controller)=prepare("AccelS 1e-29\nMove XY(${xy(start.copy(x=start.x+30))})")
        assertTrue(controller.open());assertTrue(controller.setSpeedFactor(1))
        val before=runtime.state
        assertFalse(controller.start(Any(),"main"))
        assertEquals(before,runtime.state)
    }
}


