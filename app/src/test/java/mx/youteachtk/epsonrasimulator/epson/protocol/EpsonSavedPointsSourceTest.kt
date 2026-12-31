package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.runtime.*
import mx.youteachtk.epsonrasimulator.runtime.task.*
import mx.youteachtk.epsonrasimulator.runtime.io.IoRuntime
import org.junit.Assert.*
import org.junit.Test

class EpsonSavedPointsSourceTest {
    private fun run(body:String):SharedRuntime {
        val files=EpsonProjectFileStore();val owner=Any()
        check(files.acquire(owner));check(files.commit(owner,"main.prg","Function main\n$body\nFend".toByteArray()));files.release(owner)
        val runtime=AppRuntimeFactory.createDefault(mountSchoolGripper=true).runtime
        val c=EpsonSourceProgramController(runtime,files)
        assertTrue(c.lastOpenError,c.open());assertTrue(c.start(owner,"main"))
        repeat(1000) {runtime.dispatch(RuntimeCommand.AdvanceSimulation(100))}
        return runtime
    }
    private fun finished(r:SharedRuntime):TaskMotionEnvironment {
        val task=r.state.taskState.tasks.values.single()
        assertEquals(task.failureMessage,TaskStatus.FINISHED,task.status)
        return task.motionEnvironment
    }
    @Test fun labelledRackRouteMovesSixAxesAndFinishes() {
        val files=EpsonProjectFileStore();val owner=Any();check(files.acquire(owner))
        val source=java.io.File("../tools/protocol/examples/UsbSavedLabelRoute.prg").readBytes()
        check(files.commit(owner,"main.prg",source));files.release(owner)
        val r=AppRuntimeFactory.createDefault(mountSchoolGripper=true).runtime
        val c=EpsonSourceProgramController(r,files)
        assertTrue(c.lastOpenError,c.open());assertTrue(c.start(owner,"main"))
        val observed=mutableSetOf<List<Double>>()
        repeat(1000) {r.dispatch(RuntimeCommand.AdvanceSimulation(100));observed.add(r.state.jointState.values)}
        finished(r);assertEquals(60,IoRuntime.outputByte(r.state.ioState,9));assertEquals(4,IoRuntime.outputByte(r.state.ioState,10));assertEquals(103,IoRuntime.outputByte(r.state.ioState,11))
        assertTrue(observed.size>30);assertNull(r.state.collisionStop)
        listOf(25.0,-25.0,40.0,40.0,-30.0,-25.0).zip(r.state.jointState.values).forEach {(a,b)->assertEquals(a,b,0.01)}
        assertTrue(c.start(owner,"restore"));repeat(1000) {r.dispatch(RuntimeCommand.AdvanceSimulation(100))}
        finished(r);assertEquals(61,IoRuntime.outputByte(r.state.ioState,9))
    }
    @Test fun saveClearReloadRestoresLabelsCoordinatesAndConfiguration() {
        val r=run("""
            P7=XY(1,2,3,4,5,6)/2/J4F1/J6F2
            PLabel 7,"Inspection"
            SavePoints "route.pts"
            ClearPoints
            LoadPoints "route.pts"
            Out 9,PNumber("inspection")
            Out 10,PNumber(Inspection)
            Out 11,PNumber(PLabel$(P7))
        """.trimIndent())
        val e=finished(r);val p=e.points.getValue(7)
        assertEquals("Inspection",p.label);assertEquals(2,p.local);assertEquals(1,p.configuration.j4);assertEquals(2,p.configuration.j6)
        assertEquals(1.0,p.pose.x,0.0)
        for(port in 9..11) assertEquals(7,IoRuntime.outputByte(r.state.ioState,port))
    }
    @Test fun localStringsSelectFileAndLabelAtRuntime() {
        val r=run("""
            String label$, file$
            P3=XY(1,2,3,0)
            label$="Station"
            file$="saved"+".pts"
            PLabel 3,label$
            label$=PLabel$(3)
            SavePoints file$
            PDel 3
            LoadPoints file$
            If PLabel$(P3)=label$ Then
                Out 9,PNumber(label$)
            EndIf
        """.trimIndent())
        finished(r);assertEquals(3,IoRuntime.outputByte(r.state.ioState,9))
    }
    @Test fun duplicateLabelFailsWithoutChangingEitherPoint() {
        val r=run("P1=XY(1,2,3,0)\nP2=XY(4,5,6,0)\nPLabel 1,\"Pick\"\nPLabel 2,\"pick\"\nOut 9,60")
        val t=r.state.taskState.tasks.values.single();assertEquals(TaskStatus.ABORTED,t.status)
        assertEquals("Pick",t.motionEnvironment.points.getValue(1).label)
        assertEquals("",t.motionEnvironment.points.getValue(2).label);assertEquals(0,IoRuntime.outputByte(r.state.ioState,9))
    }
    @Test fun overwriteUsesIndependentSnapshotAndClearDoesNotDeleteFile() {
        val r=run("P1=XY(1,2,3,0)\nSavePoints \"route.pts\"\nCX(P1)=8\nSavePoints \"route.pts\"\nCX(P1)=9\nClearPoints\nLoadPoints \"route.pts\"\nOut 9,CX(P1)")
        finished(r);assertEquals(8,IoRuntime.outputByte(r.state.ioState,9))
    }
}
