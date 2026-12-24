package mx.youteachtk.epsonrasimulator.epson.protocol

import java.io.File
import mx.youteachtk.epsonrasimulator.runtime.*
import mx.youteachtk.epsonrasimulator.runtime.io.DigitalIoAddress
import mx.youteachtk.epsonrasimulator.runtime.task.*
import org.junit.Assert.*
import org.junit.Test

class EpsonWarehouseInspectionTest {
    @Test fun publishedInspectionCompletesThreeStationsAndReturnsWithoutCollision() {
        verifyInspection("UsbWarehouseInspection.prg", 1)
    }

    @Test fun fiveCyclesCompleteWithoutCollision() {
        verifyInspection("UsbWarehouseFiveCycles.prg", 5)
    }

    private fun verifyInspection(example: String, cycles: Int) {
        val source=File("../tools/protocol/examples/" + example).readBytes()
        val files=EpsonProjectFileStore(); val owner=Any()
        assertTrue(files.acquire(owner)); assertTrue(files.commit(owner,"main.prg",source)); files.release(owner)
        val runtime=AppRuntimeFactory.createDefault().runtime
        val controller=EpsonSourceProgramController(runtime,files)
        assertTrue(controller.open()); assertTrue(controller.start(owner,"main"))
        val task=runtime.state.taskState.tasks.values.single()
        val moves=task.program.actions.filterIsInstance<SimAction.MoveJoints>()
        assertEquals(10 * cycles,moves.size)
        var inspections=0; var before=false
        repeat(2000 * cycles) {
            runtime.dispatch(RuntimeCommand.AdvanceSimulation(50))
            val now=runtime.state.ioState.outputs[DigitalIoAddress(73)]==true
            if(now && !before) inspections++
            before=now
        }
        assertNull(runtime.state.collisionStop)
        assertEquals(TaskStatus.FINISHED,runtime.state.taskState.tasks.values.single().status)
        assertEquals(3 * cycles,inspections)
        assertEquals(false,runtime.state.ioState.outputs[DigitalIoAddress(73)])
        assertEquals(true,runtime.state.ioState.outputs[DigitalIoAddress(74)])
        assertEquals(moves.last().target,runtime.state.jointState)
    }
}
