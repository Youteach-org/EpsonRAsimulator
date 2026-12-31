package mx.youteachtk.epsonrasimulator.kinematics

import mx.youteachtk.epsonrasimulator.domain.CartesianPose
import mx.youteachtk.epsonrasimulator.domain.JointState
import mx.youteachtk.epsonrasimulator.runtime.motion.LocalFrameOperations
import mx.youteachtk.epsonrasimulator.runtime.task.TaskMotionEnvironment
import mx.youteachtk.epsonrasimulator.runtime.task.TaskMotionPoint
import mx.youteachtk.epsonrasimulator.runtime.task.TaskPointConfiguration
import org.junit.Assert.*
import org.junit.Test

class C4LeastJointMotionTest {
    private fun joints(j4:Double,j5:Double=-25.0,j6:Double)=JointState(listOf(20.0,-20.0,35.0,j4,j5,j6))
    private fun point(q:JointState,environment:TaskMotionEnvironment=TaskMotionEnvironment.DEFAULT,local:Int=0):TaskMotionPoint {
        val world=SimulationFrames.cadToSimulationTransform*C4Kinematics.forward(q.values).baseToTcp*environment.tool
        return TaskMotionPoint(SimulationPoseTransforms.toPose(environment.locals.getValue(local).inverseRigid()*world),
            local,"target",C4ConfigurationIk.captureConfiguration(q))
    }
    private fun solve(point:TaskMotionPoint,reference:JointState,environment:TaskMotionEnvironment=TaskMotionEnvironment.DEFAULT):JointState {
        val target=SimulationFrames.cadToSimulationTransform.inverseRigid()*SimulationPoseTransforms.fromPose(LocalFrameOperations.toBase(environment,point))
        return requireNotNull(C4ConfigurationIk.solve(target,reference,environment.tool,point.configuration))
    }

    @Test fun windingOnlyModeChoosesNearbyEquivalentWithoutChangingWrist() {
        val reference=joints(170.0,j6=170.0)
        val original=point(joints(-170.0,j6=-170.0))
        val converted=C4LeastJointMotion.convert(original,null,TaskMotionEnvironment.DEFAULT,reference,2)
        assertEquals(original.pose,converted.pose)
        assertEquals(original.local,converted.local)
        assertEquals(original.label,converted.label)
        assertEquals(original.configuration.wrist,converted.configuration.wrist)
        val target=solve(converted,reference)
        assertEquals(190.0,target[3],0.0001)
        assertEquals(190.0,target[5],0.0001)
        assertEquals(1,converted.configuration.j4)
        assertEquals(1,converted.configuration.j6)
    }

    @Test fun eachModePrioritizesItsDocumentedJoint() {
        val reference=joints(20.0,j6=15.0)
        val original=point(joints(190.0,-30.0,-150.0))
        for(mode in 1..4) {
            val converted=C4LeastJointMotion.convert(original,null,TaskMotionEnvironment.DEFAULT,reference,mode)
            val target=solve(converted,reference)
            assertEquals(original.configuration.hand,converted.configuration.hand)
            assertEquals(original.configuration.elbow,converted.configuration.elbow)
            assertEquals(if(mode==1 || mode==4) 10.0 else 190.0,target[3],0.0001)
            assertEquals(if(mode==1 || mode==4) 30.0 else -30.0,target[4],0.0001)
            assertEquals(if(mode==1 || mode==4) 30.0 else -150.0,target[5],0.0001)
        }
    }

    @Test fun explicitReferenceUsesItsLocalAndToolAndPreservesTargetLocal() {
        val local1=SimulationPoseTransforms.fromPose(CartesianPose(10.0,20.0,30.0,10.0,-15.0,25.0))
        val local2=SimulationPoseTransforms.fromPose(CartesianPose(-35.0,5.0,40.0,-12.0,20.0,-30.0))
        val environment=TaskMotionEnvironment(tool=SimulationPoseTransforms.fromPose(CartesianPose(8.0,-3.0,25.0,5.0,10.0,15.0)),
            locals=mapOf(0 to Matrix4.identity(),1 to local1,2 to local2))
        val reference=joints(170.0,j6=170.0)
        val original=point(joints(-170.0,j6=-170.0),environment,2)
        val converted=C4LeastJointMotion.convert(original,point(reference,environment,1),environment,null,2)
        assertEquals(original.pose,converted.pose)
        assertEquals(2,converted.local)
        val target=solve(converted,reference,environment)
        assertEquals(190.0,target[3],0.0001)
        assertEquals(190.0,target[5],0.0001)
    }

    @Test fun referencePostureReplacesTargetPostureAndWindingOnlyModeKeepsReferenceWrist() {
        val reference=joints(170.0,j6=170.0)
        val original=point(joints(-170.0,j6=-170.0)).let {
            it.copy(configuration=it.configuration.copy(hand=2,elbow=2,wrist=2))
        }
        for(mode in 1..4) {
            val converted=C4LeastJointMotion.convert(original,point(reference),TaskMotionEnvironment.DEFAULT,null,mode)
            assertEquals(C4ConfigurationIk.captureConfiguration(reference).copy(j4=1,j6=1),converted.configuration)
        }
    }

    @Test fun planarLocalTargetUsesBaseUCorrectionForLeastJointSelection() {
        val environment=TaskMotionEnvironment(locals=mapOf(0 to Matrix4.identity(),1 to Matrix4.rotation(Vector3.Z,45.0)),
            localUOffsets=mapOf(1 to 90.0))
        val reference=JointState(listOf(0.0,-20.0,35.0,0.0,-105.0,170.0))
        val originalWorld=point(JointState(reference.values.mapIndexed {i,v->if(i==5) -170.0 else v})).let {
            it.copy(pose=it.pose.copy(rx=0.0,ry=0.0))
        }
        val original=originalWorld.copy(pose=LocalFrameOperations.fromBase(environment,originalWorld.pose,1),local=1)
        val converted=C4LeastJointMotion.convert(original,null,environment,reference,2)
        val target=solve(converted,reference,environment)
        assertEquals(original.pose,converted.pose)
        assertEquals(1,converted.local)
        assertEquals(190.0,target[5],0.0001)
    }

    @Test fun explicitCurrentZeroReferenceEqualsOmittedHereReference() {
        val seed=JointState(List(6){0.0})
        val target=point(joints(20.0,j6=15.0))
        val here=point(seed).copy(configuration=TaskPointConfiguration.NATIVE_XY)
        val omitted=C4LeastJointMotion.convert(target,null,TaskMotionEnvironment.DEFAULT,seed,2)
        val explicit=C4LeastJointMotion.convert(target,here,TaskMotionEnvironment.DEFAULT,seed,2)
        assertEquals(omitted,explicit)
    }

    @Test fun rejectsUnsupportedModeMissingReferenceAndUnreachableGeometry() {
        val reference=joints(20.0,j6=15.0)
        val target=point(reference)
        for(mode in listOf(0,5)) assertThrows(IllegalArgumentException::class.java) {
            C4LeastJointMotion.convert(target,null,TaskMotionEnvironment.DEFAULT,reference,mode)
        }
        assertThrows(IllegalArgumentException::class.java) {
            C4LeastJointMotion.convert(target,null,TaskMotionEnvironment.DEFAULT,null,1)
        }
        assertThrows(IllegalArgumentException::class.java) {
            C4LeastJointMotion.convert(target.copy(pose=CartesianPose(1800.0,1800.0,1800.0)),null,TaskMotionEnvironment.DEFAULT,reference,1)
        }
    }
}
