package mx.youteachtk.epsonrasimulator.epson.protocol

import java.io.File
import mx.youteachtk.epsonrasimulator.runtime.*
import mx.youteachtk.epsonrasimulator.runtime.io.IoRuntime
import mx.youteachtk.epsonrasimulator.runtime.task.TaskStatus
import org.junit.Assert.*
import org.junit.Test

class UsbGlobalArrayExamplesTest {
    private fun setup(name:String):Pair<SharedRuntime,EpsonSourceProgramController> {
        val source=sequenceOf(File("../tools/protocol/examples/$name"),File("tools/protocol/examples/$name")).first {it.exists()}.readBytes()
        val files=EpsonProjectFileStore();val owner=Any()
        check(files.acquire(owner));check(files.commit(owner,"main.prg",source));files.release(owner)
        val runtime=AppRuntimeFactory.createDefault(mountSchoolGripper=true).runtime
        return runtime to EpsonSourceProgramController(runtime,files)
    }
    @Test fun guardedArrayRouteCompletesAndReturnsToFirstPose() {
        val (runtime,controller)=setup("UsbGlobalArrayRoute.prg")
        assertTrue(controller.open());assertTrue(controller.start(Any(),"main"))
        runtime.dispatch(RuntimeCommand.StartClock)
        repeat(240) {
            runtime.dispatch(RuntimeCommand.AdvanceSimulation(100))
            assertNull("Collision at tick $it",runtime.state.collisionStop)
        }
        assertEquals(TaskStatus.FINISHED,runtime.state.taskState.tasks.values.single().status)
        assertEquals(listOf(20.0,-20.0,35.0,20.0,25.0,-15.0),runtime.state.jointState.values)
        assertEquals(52,IoRuntime.outputByte(runtime.state.ioState,9))
    }
    @Test fun invalidIndexAbortsBeforeFollowingMotionAndCompletionByte() {
        val (runtime,controller)=setup("UsbArrayBoundsGuard.prg")
        val pose=runtime.state.jointState
        assertTrue(controller.open());assertTrue(controller.start(Any(),"main"))
        assertEquals(TaskStatus.ABORTED,runtime.state.taskState.tasks.values.single().status)
        assertEquals(pose,runtime.state.jointState)
        assertEquals(2,IoRuntime.outputByte(runtime.state.ioState,9))
        assertNull(runtime.state.motionOwner)
    }
}
