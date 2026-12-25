package mx.youteachtk.epsonrasimulator.runtime.motion

import mx.youteachtk.epsonrasimulator.domain.JointState
import mx.youteachtk.epsonrasimulator.runtime.*
import mx.youteachtk.epsonrasimulator.runtime.task.*
import org.junit.Assert.*
import org.junit.Test

class ProfiledJointMotionTest {
    private val zero=JointState(List(6) { 0.0 })
    private fun joint1(value:Double)=JointState(listOf(value,0.0,0.0,0.0,0.0,0.0))
    private val profile=ScalarMotionProfile.plan(100.0,100.0,100.0,100.0)

    @Test fun adjacentChordsShareAccelerationPhaseInsteadOfRestartingAtRest() {
        val first=MotionProfileSlice(profile,0.0,0.5)
        val second=MotionProfileSlice(profile,0.5,1.0)
        assertEquals(1000L,first.durationMillis)
        assertEquals(1000L,second.durationMillis)
        val a=JointMotion(TaskId("a"),0,zero,joint1(50.0),first.durationMillis,timing=first)
        val b=JointMotion(TaskId("a"),1,joint1(50.0),joint1(100.0),second.durationMillis,timing=second)
        assertEquals(12.5,a.advance(500).joints()[0],1e-9)
        assertEquals(87.5,b.advance(500).joints()[0],1e-9)
        assertEquals(joint1(50.0),a.advance(1000).joints())
        assertEquals(joint1(100.0),b.advance(1000).joints())
    }

    @Test fun catalogFloorLimitsPeakSpeedRatherThanOnlyAverageSpeed() {
        val fast=ScalarMotionProfile.plan(1.0,100.0,10000.0,10000.0)
        val timing=MotionProfileSlice(fast,0.0,1.0)
        val motion=JointMotion(TaskId("a"),0,zero,joint1(90.0),timing.durationMillis,timing=timing)
        assertEquals(400L,motion.durationMillis)
        for(t in 1L..motion.durationMillis) {
            assertTrue((motion.jointsAtMillis(t.toDouble())[0]-motion.jointsAtMillis(t-1.0)[0])*1000 <=450.000001)
        }
    }

    @Test fun continuousSamplingAndPartitionedAdvanceUseTheSameShape() {
        val timing=MotionProfileSlice(profile,0.0,1.0)
        val motion=JointMotion(TaskId("a"),0,zero,joint1(100.0),2000,timing=timing)
        assertEquals(3.125,motion.jointsAtMillis(250.0)[0],1e-9)
        assertEquals(motion.advance(1500).joints(),motion.advance(400).advance(1100).joints())
        assertEquals(joint1(100.0),motion.jointsAtMillis(100000.0))
        assertThrows(IllegalArgumentException::class.java) { motion.jointsAtMillis(Double.NaN) }
    }

    @Test fun runtimeActionPassesProfileThroughToLiveMotion() {
        val runtime=AppRuntimeFactory.createDefault().runtime
        runtime.dispatch(RuntimeCommand.SetJointState(zero.values))
        val id=TaskId("profile")
        val timing=MotionProfileSlice(profile,0.0,1.0)
        runtime.dispatch(RuntimeCommand.LoadTask(TaskProgram(id,"Profile",listOf(SimAction.MoveJoints(joint1(20.0),2000,timing=timing)))))
        runtime.dispatch(RuntimeCommand.StartTask(id))
        runtime.dispatch(RuntimeCommand.StartClock)
        runtime.dispatch(RuntimeCommand.AdvanceSimulation(500))
        assertEquals(2.5,runtime.state.jointState[0],1e-9)
        runtime.dispatch(RuntimeCommand.AdvanceSimulation(1500))
        assertEquals(TaskStatus.FINISHED,runtime.state.taskState.tasks.getValue(id).status)
        assertEquals(joint1(20.0),runtime.state.jointState)
    }

    @Test fun slicesRejectInvalidFractionsAndRoundDurationConservatively() {
        for(pair in listOf(-0.1 to 0.5,0.5 to 0.5,0.9 to 0.1,0.0 to 1.1,Double.NaN to 1.0)) {
            assertThrows(IllegalArgumentException::class.java) { MotionProfileSlice(profile,pair.first,pair.second) }
        }
        val timing=MotionProfileSlice(ScalarMotionProfile.plan(1.0,3.0,null,null),0.0,0.25)
        assertEquals(84L,timing.durationMillis)
        assertEquals(0.5,timing.progress(0.5),1e-12)
        assertThrows(IllegalArgumentException::class.java) { timing.progress(Double.NaN) }
    }
    @Test fun unrepresentablePeakSpeedFloorRejectsRatherThanSaturatingTheClock() {
        val timing=MotionProfileSlice(profile,0.0,1e-100)
        assertThrows(IllegalArgumentException::class.java) {
            JointMotion(TaskId("overflow"),0,zero,joint1(100.0),timing.durationMillis,timing=timing)
        }
    }
}
