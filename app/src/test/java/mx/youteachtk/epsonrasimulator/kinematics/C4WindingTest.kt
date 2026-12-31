package mx.youteachtk.epsonrasimulator.kinematics

import mx.youteachtk.epsonrasimulator.domain.JointState
import mx.youteachtk.epsonrasimulator.runtime.task.TaskPointConfiguration
import org.junit.Assert.*
import org.junit.Test

class C4WindingTest {
    private fun pose(j4: Double, j6: Double) = JointState(listOf(20.0,-20.0,35.0,j4,25.0,j6))

    @Test fun windingFlagsUseEpsonAsymmetricBoundaryIntervals() {
        for ((angle, flag) in listOf(-200.0 to 1,-180.0 to 1,-179.999 to 0,180.0 to 0,180.001 to 1,200.0 to 1)) {
            assertTrue("J4=$angle should have flag $flag", C4ConfigurationIk.matches(pose(angle,0.0),TaskPointConfiguration(j4=flag)))
            assertFalse("J4=$angle must reject other flag", C4ConfigurationIk.matches(pose(angle,0.0),TaskPointConfiguration(j4=1-flag)))
        }
        for ((angle, flag) in listOf(-360.0 to 2,-359.999 to 1,-180.0 to 1,-179.999 to 0,180.0 to 0,180.001 to 1,360.0 to 1)) {
            assertTrue("J6=$angle should have flag $flag", C4ConfigurationIk.matches(pose(0.0,angle),TaskPointConfiguration(j6=flag)))
            assertFalse("J6=$angle must reject adjacent flag", C4ConfigurationIk.matches(pose(0.0,angle),TaskPointConfiguration(j6=if(flag==0)1 else 0)))
        }
    }

    @Test fun nonprincipalFlagsSelectTheRequestedEquivalentWithAnActiveTool() {
        val tool=Matrix4.translation(Vector3(10.0,20.0,-70.0))*Matrix4.rotation(Vector3.Z,35.0)
        for ((targetJ4,targetJ6) in listOf(190.0 to 210.0,-190.0 to -210.0)) {
            val expected=pose(targetJ4,targetJ6)
            val seed=pose(if(targetJ4>0)-170.0 else 170.0,if(targetJ6>0)-150.0 else 150.0)
            val target=C4Kinematics.forward(expected.values).baseToTcp*tool
            val requested=C4ConfigurationIk.configuration(expected).copy(j4=1,j6=1)
            val actual=C4ConfigurationIk.solve(target,seed,tool,requested)
            assertNotNull("Missing winding solution for $expected",actual)
            assertEquals(targetJ4,actual!![3],0.001)
            assertEquals(targetJ6,actual[5],0.001)
            assertTrue((C4Kinematics.forward(actual.values).baseToTcp*tool).approximatelyEquals(target,0.005))
        }
    }

    @Test fun legalMetadataCannotMakeTheSolverExceedC4JointLimits() {
        val q=pose(20.0,20.0)
        val target=C4Kinematics.forward(q.values).baseToTcp
        for(flag in listOf(2,127)) {
            assertNull(C4ConfigurationIk.solve(target,q,Matrix4.identity(),C4ConfigurationIk.configuration(q).copy(j6=flag)))
        }
        assertNull(C4ConfigurationIk.solve(target,q,Matrix4.identity(),C4ConfigurationIk.configuration(q).copy(j4=1)))
        for(flag in listOf(-1,128)) {
            try { TaskPointConfiguration(j4=flag); fail("Accepted invalid J4 flag $flag") } catch(expected:IllegalArgumentException) { }
        }
        for(flag in listOf(-1,128)) {
            try { TaskPointConfiguration(j6=flag); fail("Accepted invalid J6 flag $flag") } catch(expected:IllegalArgumentException) { }
        }
    }

    @Test fun captureRetainsBothWindingFlagsFromCurrentJointState() {
        assertEquals(TaskPointConfiguration(1,1,2,1,1),C4ConfigurationIk.captureConfiguration(pose(190.0,-210.0)))
        assertEquals(TaskPointConfiguration(1,1,2,0,2),C4ConfigurationIk.captureConfiguration(pose(20.0,-360.0)))
    }

    @Test fun negativeFullTurnHasItsOwnBoundaryFlag() {
        val target=C4Kinematics.forward(pose(20.0,0.0).values).baseToTcp
        val requested=C4ConfigurationIk.configuration(pose(20.0,0.0)).copy(j4=0,j6=2)
        val actual=C4ConfigurationIk.solve(target,pose(20.0,0.0),Matrix4.identity(),requested)
        assertNotNull(actual)
        assertEquals(-360.0,actual!![5],0.001)
    }

    @Test fun exactWindingAndJointLimitEndpointsSurviveToolTransformRoundTrip() {
        val tool=Matrix4.translation(Vector3(10.0,20.0,-70.0))*
            Matrix4.rotation(Vector3.Z,35.0)*Matrix4.rotation(Vector3.X,17.0)
        // Literal flags are from native reference observations, not the classifier under test.
        val j4Cases=listOf(-200.0 to 1,-180.0 to 1,180.0 to 0,200.0 to 1)
        val j6Cases=listOf(-360.0 to 2,-180.0 to 1,180.0 to 0,360.0 to 1)
        val failures=mutableListOf<String>()
        for((j2,j3) in listOf(-20.0 to 35.0,-45.0 to 65.0,10.0 to 20.0)) {
            for(j5 in listOf(-25.0,25.0)) for((j4,j4Flag) in j4Cases) for((j6,j6Flag) in j6Cases) {
                val expected=JointState(listOf(20.0,j2,j3,j4,j5,j6))
                val target=C4Kinematics.forward(expected.values).baseToTcp*tool
                val requested=C4ConfigurationIk.configuration(expected).copy(j4=j4Flag,j6=j6Flag)
                val actual=C4ConfigurationIk.solve(target,expected,tool,requested)
                if(actual==null || expected.values.indices.any { kotlin.math.abs(expected[it]-actual[it])>0.001 }) {
                    failures.add("${expected.values} /J4F$j4Flag/J6F$j6Flag -> ${actual?.values}")
                }
            }
        }
        assertTrue("Endpoint round trips failed:\n${failures.joinToString("\n")}",failures.isEmpty())
    }

    @Test fun exactBoundaryWindingOverrideSelectsTheOtherFullTurn() {
        val tool=Matrix4.translation(Vector3(10.0,20.0,-70.0))*Matrix4.rotation(Vector3.X,17.0)
        val seed=JointState(listOf(20.0,-20.0,35.0,-180.0,-25.0,180.0))
        val target=C4Kinematics.forward(seed.values).baseToTcp*tool
        val requested=C4ConfigurationIk.configuration(seed).copy(j4=1,j6=1)
        val actual=C4ConfigurationIk.solve(target,seed,tool,requested)
        assertNotNull(actual)
        assertEquals(-180.0,actual!![5],0.000001)
        assertEquals(-180.0,actual[3],0.000001)
    }

    @Test fun nearbyValuesKeepStrictWindingAndDoNotExtendPhysicalLimits() {
        for((angle,flag) in listOf(-180.000001 to 1,-179.999999 to 0,179.999999 to 0,180.000001 to 1)) {
            val q=pose(angle,angle)
            val config=C4ConfigurationIk.configuration(q).copy(j4=flag,j6=flag)
            assertTrue(C4ConfigurationIk.matches(q,config))
            val actual=C4ConfigurationIk.solve(C4Kinematics.forward(q.values).baseToTcp,q,Matrix4.identity(),config)
            assertNotNull(actual)
            assertEquals(angle,actual!![3],1e-8)
            assertEquals(angle,actual[5],1e-8)
        }
        val outside=pose(200.000001,0.0)
        assertNull(C4ConfigurationIk.solve(C4Kinematics.forward(outside.values).baseToTcp,pose(200.0,0.0),
            Matrix4.identity(),C4ConfigurationIk.configuration(outside).copy(j4=1,j6=0)))
    }
}
