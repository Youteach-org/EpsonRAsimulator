package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.runtime.*
import mx.youteachtk.epsonrasimulator.runtime.io.IoRuntime
import mx.youteachtk.epsonrasimulator.runtime.task.TaskStatus
import org.junit.Assert.*
import org.junit.Test

class EpsonPartialInspectionRouteTest {
    @Test fun teachesIndependentCoordinatesThenInspectsThreeDifferentHeights() {
        val files=EpsonProjectFileStore();val peer=Any();check(files.acquire(peer))
        check(files.commit(peer,"lab.sprj","SystemProperties {}".toByteArray()))
        check(files.commit(peer,"main.prg",java.io.File("../tools/protocol/examples/UsbPartialPointInspection.prg").readBytes()));files.release(peer)
        val runtime=AppRuntimeFactory.createDefault(mountSchoolGripper=true).runtime
        val controller=EpsonSourceProgramController(runtime,files)
        assertTrue(controller.lastOpenError,controller.open());assertTrue(controller.start(peer,"main"))
        val positions=mutableSetOf<List<Double>>()
        repeat(2000){runtime.dispatch(RuntimeCommand.AdvanceSimulation(50));positions.add(runtime.state.jointState.values)}
        val task=runtime.state.taskState.tasks.values.single()
        assertEquals(task.failureMessage,TaskStatus.FINISHED,task.status)
        assertTrue(positions.size>30);assertNull(runtime.state.collisionStop)
        assertEquals(62,IoRuntime.outputByte(runtime.state.ioState,9));assertEquals(4,IoRuntime.outputByte(runtime.state.ioState,10));assertEquals(77,IoRuntime.outputByte(runtime.state.ioState,11))
        val stage=EpsonPointTable.parse(files.snapshot().getValue("partial_stage.pts")).getValue(200)
        assertEquals(262142,stage.undefinedMask)
        val final=EpsonPointTable.parse(files.snapshot().getValue("robot1.pts"))
        assertEquals(262142,final.getValue(299).undefinedMask);assertTrue(final.getValue(200).coordinatesDefined)
        assertTrue(controller.start(peer,"runedit"));repeat(2000){runtime.dispatch(RuntimeCommand.AdvanceSimulation(50))}
        assertEquals(63,IoRuntime.outputByte(runtime.state.ioState,9));assertEquals(TaskStatus.FINISHED,runtime.state.taskState.tasks.values.single().status)
        // The hardware acceptance also reopens Android after installing an APK.
        // This entry point must establish a safe joint pose before its linear route.
        val reopened=AppRuntimeFactory.createDefault(mountSchoolGripper=true).runtime
        val next=EpsonSourceProgramController(reopened,files)
        assertTrue(next.lastOpenError,next.open());assertTrue(next.start(Any(),"runedit"))
        repeat(2000){reopened.dispatch(RuntimeCommand.AdvanceSimulation(50))}
        val restoredTask=reopened.state.taskState.tasks.values.single()
        assertEquals(restoredTask.failureMessage,TaskStatus.FINISHED,restoredTask.status)
        assertNull(reopened.state.collisionStop)
        assertEquals(63,IoRuntime.outputByte(reopened.state.ioState,9))
        assertEquals(77,IoRuntime.outputByte(reopened.state.ioState,11))
    }
}
