package mx.youteachtk.epsonrasimulator.runtime.motion

import mx.youteachtk.epsonrasimulator.domain.EpsonRobotCatalog
import mx.youteachtk.epsonrasimulator.domain.JointState
import mx.youteachtk.epsonrasimulator.kinematics.C4ConfigurationIk
import mx.youteachtk.epsonrasimulator.kinematics.C4Kinematics
import mx.youteachtk.epsonrasimulator.kinematics.Matrix4
import mx.youteachtk.epsonrasimulator.runtime.task.TaskMotionEnvironment
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class RuntimeWindingMotionTest {
    private fun joints(j4:Double=20.0,j6:Double=15.0) =
        JointState(listOf(20.0,-20.0,35.0,j4,-25.0,j6))
    private val environment=TaskMotionEnvironment(rotationSpeed=20.0,rotationAcceleration=50.0,rotationDeceleration=50.0)

    @Test fun moveCrossesPositiveAndNegativeWindingBoundariesContinuously() {
        for(axis in listOf(3,5)) for(direction in listOf(-1.0,1.0)) {
            val seed=joints().let {q->JointState(q.values.mapIndexed {i,v->if(i==axis) direction*179.0 else v})}
            val wanted=JointState(seed.values.mapIndexed {i,v->if(i==axis) direction*181.0 else v})
            val configuration=C4ConfigurationIk.captureConfiguration(wanted)
            val target=C4Kinematics.forward(wanted.values).baseToTcp
            val actions=RuntimeMotionPlanner.planCartesian(seed,Matrix4.identity(),target,true,1000,environment,
                rotation=true,configuration=configuration)
            assertTrue(actions.size>1)
            var previous=seed
            for(action in actions) {
                assertTrue(action.cartesianContinuation)
                assertTrue(action.durationMillis>0)
                assertTrue(action.target.values.indices.all {i->abs(action.target[i]-previous[i])<2.0})
                assertTrue(action.target.values.indices.all {i->EpsonRobotCatalog.C4_A601S.joints[i].contains(action.target[i])})
                assertTrue(C4ConfigurationIk.matches(action.target,configuration.copy(j4=null,j6=null)))
                previous=action.target
            }
            assertEquals("axis $axis direction $direction",wanted[axis],actions.last().target[axis],0.02)
            assertTrue(C4ConfigurationIk.matches(actions.last().target,configuration))
        }
    }

    @Test fun moveUsesContinuousEndpointEvenWhenStoredWindingRequestsAnotherEquivalent() {
        for(axis in listOf(3,5)) {
            val seed=JointState(joints().values.mapIndexed {i,v->if(i==axis) 179.0 else v})
            val wanted=JointState(seed.values.mapIndexed {i,v->if(i==axis) -179.0 else v})
            val actions=RuntimeMotionPlanner.planCartesian(seed,Matrix4.identity(),C4Kinematics.forward(wanted.values).baseToTcp,
                true,1000,environment,rotation=true,configuration=C4ConfigurationIk.captureConfiguration(wanted))
            assertEquals(181.0,actions.last().target[axis],0.02)
            var previous=seed
            for(action in actions) {
                assertTrue(action.target.values.indices.all {i->abs(action.target[i]-previous[i])<2.0})
                previous=action.target
            }
        }
    }

    @Test fun moveReachesExactHalfTurnAndPhysicalLimitEndpoints() {
        for(axis in listOf(3,5)) for(direction in listOf(-1.0,1.0)) {
            val limit=EpsonRobotCatalog.C4_A601S.joints[axis].maxValue
            for(endpoint in listOf(180.0,limit)) {
                val seed=JointState(joints().values.mapIndexed {i,v->if(i==axis) direction*(endpoint-1.0) else v})
                val wanted=JointState(seed.values.mapIndexed {i,v->if(i==axis) direction*endpoint else v})
                val configuration=C4ConfigurationIk.captureConfiguration(wanted)
                val actions=RuntimeMotionPlanner.planCartesian(seed,Matrix4.identity(),C4Kinematics.forward(wanted.values).baseToTcp,
                    true,1000,environment,rotation=true,configuration=configuration)
                assertTrue("axis $axis endpoint ${direction*endpoint}",C4ConfigurationIk.matches(actions.last().target,configuration))
                assertEquals(wanted[axis],actions.last().target[axis],0.000001)
            }
        }
    }

    @Test fun movePreservesContinuousWristAndElbowDespiteTargetFlags() {
        val seed=joints()
        val wanted=joints(j4=22.0)
        val actual=C4ConfigurationIk.captureConfiguration(wanted)
        for(requested in listOf(actual.copy(wrist=3-actual.wrist!!),actual.copy(elbow=3-actual.elbow!!))) {
            val actions=RuntimeMotionPlanner.planCartesian(seed,Matrix4.identity(),C4Kinematics.forward(wanted.values).baseToTcp,
                true,1000,environment,rotation=true,configuration=requested)
            assertTrue(actions.all {C4ConfigurationIk.matches(it.target,actual.copy(j4=null,j6=null))})
            assertEquals(wanted[3],actions.last().target[3],0.000001)
        }
    }

    @Test fun moveStillRejectsHandChangesAndPhysicalLimitCrossing() {
        val seed=joints(j4=199.0)
        val wanted=joints(j4=201.0)
        assertThrows(IllegalArgumentException::class.java) {
            RuntimeMotionPlanner.planCartesian(seed,Matrix4.identity(),C4Kinematics.forward(wanted.values).baseToTcp,
                true,1000,environment,rotation=true,configuration=C4ConfigurationIk.captureConfiguration(wanted))
        }
        val ordinary=joints()
        val configuration=C4ConfigurationIk.captureConfiguration(ordinary)
        assertThrows(IllegalArgumentException::class.java) {
            RuntimeMotionPlanner.planCartesian(ordinary,Matrix4.identity(),C4Kinematics.forward(ordinary.values).baseToTcp,
                true,1000,environment,rotation=true,configuration=configuration.copy(hand=3-configuration.hand!!))
        }
    }
}
