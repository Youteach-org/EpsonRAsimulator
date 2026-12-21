package mx.youteachtk.epsonrasimulator.kinematics

import mx.youteachtk.epsonrasimulator.domain.JointState
import org.junit.Assert.*
import org.junit.Test

class CartesianLinearPathTest {
    @Test fun translationWithRotationKeepsTcpStraightAndReachesOrientation() {
        val q=JointState(listOf(20.0,-20.0,35.0,20.0,25.0,-15.0))
        val tool=Matrix4.translation(Vector3(0.0,0.0,50.0))
        val start=C4Kinematics.forward(q.values).baseToTcp*tool
        val delta=Vector3(10.0,-10.0,10.0)
        val target=Matrix4.translation(delta)*start*Matrix4.rotation(Vector3(0.0,0.0,1.0),10.0)
        val path=CartesianLinearPath.plan(q,tool,target)
        var prior=q
        for(sample in path) {
            for(i in 0..10) {
                val f=i/10.0
                val joints=prior.values.zip(sample.joints.values).map {(a,b)->a+(b-a)*f}
                val p=(C4Kinematics.forward(joints).baseToTcp*tool).translation-start.translation
                val along=(p.x*delta.x+p.y*delta.y+p.z*delta.z)/300.0
                assertTrue((p-delta*along).length<0.04)
            }
            prior=sample.joints
        }
        val actual=C4Kinematics.forward(prior.values).baseToTcp*tool
        for(r in 0..2) for(c in 0..2) assertEquals(target[r,c],actual[r,c],0.0001)
    }
}
