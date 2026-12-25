package mx.youteachtk.epsonrasimulator.runtime.motion

import mx.youteachtk.epsonrasimulator.domain.CartesianPose
import mx.youteachtk.epsonrasimulator.domain.JointState
import mx.youteachtk.epsonrasimulator.kinematics.*
import mx.youteachtk.epsonrasimulator.runtime.SimulationDomainState
import mx.youteachtk.epsonrasimulator.runtime.task.TaskId
import mx.youteachtk.epsonrasimulator.runtime.workcell.*
import org.junit.Assert.*
import org.junit.Test

class ProfiledCollisionTimingTest {
    @Test fun movingFixtureMeetsAcceleratingWristAtQuarterTimeButMissesLinearMotion() {
        fun q(j1:Double)=JointState(listOf(j1,-20.0,35.0,20.0,25.0,-15.0))
        val start=q(60.0);val end=q(-60.0)
        // A triangular profile covers 1/8 of the path in 1/4 of the time:
        // J1 is 45 degrees at 500 ms, whereas constant speed puts it at 30.
        val wrist=C4RobotCollisionGeometry.boxes(C4Kinematics.forward(q(45.0).values).baseToJointFrames).single {it.id=="robot:J6"}
        val center=wrist.transform.translation
        val id=WorkcellEntityId("timed-crossing")
        val fixture=WorkcellEntity(id,CartesianPose(center.x,center.y,center.z-250.0),fixture=FixtureComponent,
            actuator=LinearActuatorComponent(Vector3.Z,1000.0,500.0),actuatorState=LinearActuatorState(0.0),
            render=RenderPrimitiveComponent(WorkcellRenderKind.BOX,Vector3(25.0,25.0,25.0)))
        val beginCell=WorkcellState(listOf(id),mapOf(id to fixture))
        val endCell=WorkcellState(listOf(id),mapOf(id to fixture.copy(actuatorState=LinearActuatorState(1000.0))))
        val timing=MotionProfileSlice(ScalarMotionProfile.plan(100.0,100.0,100.0,100.0),0.0,1.0)
        val profiled=JointMotion(TaskId("profile"),0,start,end,2000,timing=timing)
        val begin=SimulationDomainState(jointState=start,workcellState=beginCell,motion=profiled,collisionGuardEnabled=true)
        val finish=begin.copy(jointState=end,workcellState=endCell,motion=null)
        assertNull(TrainingCollisionGuard.check(begin.copy(motion=JointMotion(TaskId("linear"),0,start,end,2000)),finish,2000))
        val collision=TrainingCollisionGuard.check(begin,finish,2000)
        assertNotNull(collision)
        assertFalse("Expected a resolved contact, not a budget stop",collision!!.uncertain)
        assertTrue(collision.firstId==id.value || collision.secondId==id.value)
    }
}

