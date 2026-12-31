package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.domain.CartesianPose
import mx.youteachtk.epsonrasimulator.domain.JointState
import mx.youteachtk.epsonrasimulator.kinematics.C4PointCapture
import mx.youteachtk.epsonrasimulator.runtime.*
import mx.youteachtk.epsonrasimulator.runtime.io.IoRuntime
import mx.youteachtk.epsonrasimulator.runtime.task.TaskStatus
import org.junit.Assert.*
import org.junit.Test
import java.util.Locale

class UsbProfiledMotionExampleTest {
    @Test fun capturedSourceFinishesAtSeedPoseWithCompletionByte() {
        val seed=JointState(listOf(20.0,-20.0,35.0,20.0,25.0,-15.0))
        val start=C4PointCapture.capture("start",seed).pose
        fun xy(p:CartesianPose)=listOf(p.x,p.y,p.z,p.rz,p.ry,p.rx).joinToString(",") {String.format(Locale.ROOT,"%.9f",it)}
        val source="""
            Function main
              Tool 0
              P0 = XY(${xy(start)})/R/A/F
              P1 = XY(${xy(start.copy(x=start.x+30))})/R/A/F
              P2 = XY(${xy(start.copy(rz=start.rz+10))})/R/A/F
              Out 9, 2
              Speed 50
              Go JA(20,-20,35,20,25,-15)
              SpeedS 20
              AccelS 100,100
              Move P1
              Move P0
              SpeedR 20
              AccelR 40,40
              Move P2 ROT
              Move P0 ROT
              Out 9, 52
            Fend
        """.trimIndent()
        println("PROFILED_SOURCE_BEGIN\n$source\nPROFILED_SOURCE_END")
        val files=EpsonProjectFileStore();val owner=Any()
        check(files.acquire(owner));check(files.commit(owner,"main.prg",source.toByteArray()));files.release(owner)
        val runtime=AppRuntimeFactory.createDefault(mountSchoolGripper=true).runtime
        // This factory flag mounts the VisualLab gripper and enables the collision guard.
        assertEquals(List(6) {0.0},runtime.state.jointState.values)
        assertNotNull(runtime.state.toolState.activeToolId)
        assertTrue(runtime.state.workcellState.entities.isEmpty())
        val controller=EpsonSourceProgramController(runtime,files)
        assertTrue(controller.open());assertTrue(controller.start(Any(),"main"))
        runtime.dispatch(RuntimeCommand.StartClock)
        repeat(300) {
            runtime.dispatch(RuntimeCommand.AdvanceSimulation(100))
            assertNull("Guarded sample blocked at step $it: ${runtime.state.collisionStop}",runtime.state.collisionStop)
        }
        assertEquals(TaskStatus.FINISHED,runtime.state.taskState.tasks.values.single().status)
        assertEquals(52,IoRuntime.outputByte(runtime.state.ioState,9))
        val end=C4PointCapture.capture("end",runtime.state.jointState).pose
        assertEquals(start.x,end.x,0.02);assertEquals(start.y,end.y,0.02);assertEquals(start.z,end.z,0.02)
        assertEquals(start.rx,end.rx,0.02);assertEquals(start.ry,end.ry,0.02);assertEquals(start.rz,end.rz,0.02)
    }
}
