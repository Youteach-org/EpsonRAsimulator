package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.runtime.*
import mx.youteachtk.epsonrasimulator.runtime.task.*
import org.junit.Assert.*
import org.junit.Test

class EpsonJointMotionControllerTest {
    private val target = listOf(20.0, -20.0, 30.0, 25.0, 15.0, 40.0)

    @Test fun collisionStateIsNotAcknowledgedByRejectionOrCancellation() {
        val bundle = AppRuntimeFactory.createDefault()
        val collision = mx.youteachtk.epsonrasimulator.runtime.motion.CollisionStop("robot", "part", 0, false)
        val runtime = SharedRuntime(bundle.robots, bundle.runtime.state.copy(collisionStop = collision))
        val controller = EpsonJointMotionController(runtime)
        val before = runtime.state
        assertFalse(controller.start(target, 2000) {})
        controller.cancel(); controller.close()
        assertEquals(before, runtime.state)
    }

    @Test fun repeatedCommandsReuseOnlyTheirOwnTask() {
        val runtime = AppRuntimeFactory.createDefault().runtime
        val controller = EpsonJointMotionController(runtime)
        repeat(2) {
            assertTrue(controller.start(target, 2000) {})
            runtime.dispatch(RuntimeCommand.AdvanceSimulation(2000))
        }
        assertEquals(1, runtime.state.taskState.tasks.size)
        controller.close()
        val other = EpsonJointMotionController(runtime)
        val before = runtime.state
        assertFalse(other.start(target, 2000) {})
        assertEquals(before, runtime.state)
        other.close()
    }

    @Test fun completionFollowsRealSixAxisTrajectory() {
        val runtime = AppRuntimeFactory.createDefault().runtime
        val results = mutableListOf<Boolean>()
        val controller = EpsonJointMotionController(runtime)
        assertTrue(controller.start(target, 2000) { results += it })
        assertTrue(results.isEmpty())
        runtime.dispatch(RuntimeCommand.AdvanceSimulation(1000))
        target.indices.forEach { assertEquals(target[it] / 2, runtime.state.jointState.values[it], 0.001) }
        assertTrue(results.isEmpty())
        runtime.dispatch(RuntimeCommand.AdvanceSimulation(1000))
        assertEquals(target, runtime.state.jointState.values)
        assertEquals(listOf(true), results)
        assertNull(runtime.state.motionOwner)
        assertFalse(runtime.state.clockState.running)
        controller.close()
    }

    @Test fun completionPreservesPreviouslyRunningClock() {
        val runtime = AppRuntimeFactory.createDefault().runtime
        runtime.dispatch(RuntimeCommand.StartClock)
        val controller = EpsonJointMotionController(runtime)
        assertTrue(controller.start(target, 2000) {})
        runtime.dispatch(RuntimeCommand.AdvanceSimulation(2000))
        assertTrue(runtime.state.clockState.running)
        controller.close()
    }

    @Test fun disconnectStopsOnlyOwnedMotionAndNeverCompletesSuccessfully() {
        val runtime = AppRuntimeFactory.createDefault().runtime
        val results = mutableListOf<Boolean>()
        val controller = EpsonJointMotionController(runtime)
        assertTrue(controller.start(target, 2000) { results += it })
        runtime.dispatch(RuntimeCommand.AdvanceSimulation(500))
        controller.close()
        val stopped = runtime.state.jointState
        runtime.dispatch(RuntimeCommand.AdvanceSimulation(5000))
        assertEquals(stopped, runtime.state.jointState)
        assertFalse(results.contains(true))
        assertNull(runtime.state.motionOwner)
        assertFalse(controller.start(target, 2000) {})
    }

    @Test fun invalidAndConcurrentCommandsDoNotChangeRuntime() {
        val runtime = AppRuntimeFactory.createDefault().runtime
        val controller = EpsonJointMotionController(runtime)
        val initial = runtime.state
        assertFalse(controller.start(listOf(999.0), 2000) {})
        assertEquals(initial, runtime.state)
        assertTrue(controller.start(target, 2000) {})
        val active = runtime.state
        assertFalse(controller.start(target, 2000) {})
        assertEquals(active, runtime.state)
        val other = EpsonJointMotionController(runtime)
        assertFalse(other.start(target, 2000) {})
        other.close()
        assertEquals(active, runtime.state)
        controller.close()
    }

    @Test fun pausedTrajectoryNeverReportsSuccess() {
        val runtime = AppRuntimeFactory.createDefault().runtime
        val results = mutableListOf<Boolean>()
        val controller = EpsonJointMotionController(runtime)
        assertTrue(controller.start(target, 2000) { results += it })
        runtime.dispatch(RuntimeCommand.PauseTask(requireNotNull(runtime.state.motionOwner)))
        assertEquals(listOf(false), results)
        controller.close()
    }
}
