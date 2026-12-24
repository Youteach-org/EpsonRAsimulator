package mx.youteachtk.epsonrasimulator.epson.protocol

import java.io.File
import mx.youteachtk.epsonrasimulator.runtime.*
import mx.youteachtk.epsonrasimulator.runtime.task.*
import org.junit.Assert.*
import org.junit.Test

class EpsonJointLimitSweepTest {
    @Test fun nearLimitSweepCompletesWithCollisionProtection() {
        val files=EpsonProjectFileStore(); val owner=Any()
        assertTrue(files.acquire(owner))
        assertTrue(files.commit(owner,"main.prg",File("../tools/protocol/examples/UsbJointLimitSweep.prg").readBytes()))
        files.release(owner)
        val runtime=AppRuntimeFactory.createDefault().runtime
        val controller=EpsonSourceProgramController(runtime,files)
        assertTrue(controller.open()); assertTrue(controller.start(owner,"main"))
        val moves=runtime.state.taskState.tasks.values.single().program.actions.filterIsInstance<SimAction.MoveJoints>()
        assertEquals(13,moves.size)
        repeat(3000) { runtime.dispatch(RuntimeCommand.AdvanceSimulation(50)) }
        assertNull(runtime.state.collisionStop)
        assertEquals(TaskStatus.FINISHED,runtime.state.taskState.tasks.values.single().status)
        assertEquals(moves.last().target,runtime.state.jointState)
    }
}
