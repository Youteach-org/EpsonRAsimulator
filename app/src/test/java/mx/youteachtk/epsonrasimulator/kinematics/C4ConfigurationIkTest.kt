package mx.youteachtk.epsonrasimulator.kinematics

import mx.youteachtk.epsonrasimulator.domain.JointState
import mx.youteachtk.epsonrasimulator.runtime.task.TaskPointConfiguration
import org.junit.Assert.*
import org.junit.Test

class C4ConfigurationIkTest {
    @Test fun matchesNativeVirtualControllerClassification() {
        // Measured with Hand/Elbow/Wrist(JA(...)) on the isolated Epson C4 reference.
        val fixtures=listOf(
            listOf(20.0,-20.0,35.0,20.0,25.0,-15.0) to TaskPointConfiguration(1,1,2),
            listOf(20.0,-20.0,35.0,20.0,-25.0,-15.0) to TaskPointConfiguration(1,1,1),
            listOf(0.0,-100.0,150.0,0.0,30.0,0.0) to TaskPointConfiguration(1,2,2),
            listOf(0.0,50.0,35.0,0.0,30.0,0.0) to TaskPointConfiguration(2,2,1),
            listOf(0.0,50.0,150.0,20.0,30.0,-15.0) to TaskPointConfiguration(2,1,1),
            listOf(0.0,50.0,150.0,20.0,-30.0,-15.0) to TaskPointConfiguration(2,1,2),
            listOf(0.0,-20.0,120.0,20.0,-30.0,-15.0) to TaskPointConfiguration(1,2,1))
        fixtures.forEach {(q,c)->assertEquals(q.toString(),c,C4ConfigurationIk.configuration(JointState(q)))}
    }
    @Test fun recoversRequestedBranchFromDistantSeedWithTool() {
        val tool=Matrix4.translation(Vector3(10.0,20.0,-70.0))*Matrix4.rotation(Vector3.Z,35.0)
        val seed=JointState(listOf(-30.0,-45.0,60.0,-40.0,-35.0,70.0))
        for(q in listOf(listOf(20.0,-20.0,35.0,20.0,25.0,-15.0),listOf(20.0,-20.0,35.0,20.0,-25.0,-15.0),listOf(0.0,-100.0,150.0,30.0,25.0,-15.0),listOf(0.0,50.0,35.0,20.0,30.0,-15.0),listOf(0.0,50.0,150.0,20.0,-30.0,-15.0))) {
            val target=C4Kinematics.forward(q).baseToTcp*tool
            val config=C4ConfigurationIk.configuration(JointState(q))
            val result=C4ConfigurationIk.solve(target,seed,tool,config)
            assertNotNull("No solution for $q ($config)",result)
            assertEquals(config,C4ConfigurationIk.configuration(result!!))
            assertTrue(target.approximatelyEquals(C4Kinematics.forward(result.values).baseToTcp*tool,0.005))
        }
    }
    @Test fun bothWristBranchesHaveSameCartesianPose() {
        val q=JointState(listOf(20.0,-20.0,35.0,20.0,25.0,-15.0))
        val target=C4Kinematics.forward(q.values).baseToTcp
        val config=C4ConfigurationIk.configuration(q)
        val flipped=config.copy(wrist=if(config.wrist==1) 2 else 1)
        val result=C4ConfigurationIk.solve(target,q,Matrix4.identity(),flipped)
        assertNotNull(result)
        assertEquals(flipped,C4ConfigurationIk.configuration(result!!))
        assertTrue(target.approximatelyEquals(C4Kinematics.forward(result.values).baseToTcp,0.005))
        assertTrue(q[4]*result[4]<0)
    }
    @Test fun importedZeroWindingFlagsChoosePrincipalEquivalentAndRespectEndpoints() {
        val seed=JointState(listOf(20.0,-20.0,35.0,190.0,25.0,210.0))
        val target=C4Kinematics.forward(seed.values).baseToTcp
        val requested=C4ConfigurationIk.configuration(seed).copy(j4=0,j6=0)
        val result=C4ConfigurationIk.solve(target,seed,Matrix4.identity(),requested)
        assertNotNull(result)
        assertTrue(C4ConfigurationIk.matches(result!!,requested))
        assertEquals(-170.0,result[3],0.001);assertEquals(-150.0,result[5],0.001)
        val q=seed.values.toMutableList();q[3]=180.0;q[5]=180.0
        assertTrue(C4ConfigurationIk.matches(JointState(q),TaskPointConfiguration(j4=0,j6=0)))
        q[3]=-180.0;assertFalse(C4ConfigurationIk.matches(JointState(q),TaskPointConfiguration(j4=0)))
        q[5]=-180.0;assertFalse(C4ConfigurationIk.matches(JointState(q),TaskPointConfiguration(j6=0)))
    }
    @Test fun unreachableAndSingularRequestsDoNotInventSolutions() {
        val q=JointState(List(6){0.0})
        assertNull(C4ConfigurationIk.solve(Matrix4.translation(Vector3(3000.0,0.0,0.0)),q,Matrix4.identity(),TaskPointConfiguration(1,1,1)))
        assertFalse(C4ConfigurationIk.matches(q,TaskPointConfiguration(wrist=1)))
    }
}
