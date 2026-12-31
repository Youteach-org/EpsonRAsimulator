package mx.youteachtk.epsonrasimulator.epson.protocol

import java.io.File
import mx.youteachtk.epsonrasimulator.runtime.*
import mx.youteachtk.epsonrasimulator.runtime.io.IoRuntime
import mx.youteachtk.epsonrasimulator.runtime.task.TaskStatus
import mx.youteachtk.epsonrasimulator.kinematics.C4PointCapture
import mx.youteachtk.epsonrasimulator.domain.JointState
import org.junit.Assert.*
import org.junit.Test

class EpsonIndexedPointsTest {
    private fun setup(source:String):Pair<SharedRuntime,EpsonSourceProgramController> {
        val files=EpsonProjectFileStore();val owner=Any();check(files.acquire(owner))
        check(files.commit(owner,"main.prg",source.toByteArray()));files.release(owner)
        val r=AppRuntimeFactory.createDefault(mountSchoolGripper=true).runtime
        return r to EpsonSourceProgramController(r,files)
    }
    @Test fun indexedPointTableRunsWithToolAndLocalFrame() {
        val source=sequenceOf(File("../tools/protocol/examples/UsbIndexedPoints.prg"),File("tools/protocol/examples/UsbIndexedPoints.prg")).first {it.isFile}.readText()
        val (r,c)=setup(source)
        assertTrue(c.lastOpenError,c.open());assertTrue(c.start(Any(),"main"))
        repeat(700) {r.dispatch(RuntimeCommand.AdvanceSimulation(100));assertNull(r.state.collisionStop)}
        val task=r.state.taskState.tasks.values.single()
        assertEquals(task.failureMessage,TaskStatus.FINISHED,task.status)
        assertEquals(54,IoRuntime.outputByte(r.state.ioState,9))
        assertEquals(1,task.motionEnvironment.selectedTool)
        assertEquals(setOf(0,1,2,3,4),task.motionEnvironment.points.keys)
        assertTrue(task.motionEnvironment.points.values.all {it.local==1})
        val expected=C4PointCapture.capture("seed",JointState(listOf(20.0,-20.0,35.0,20.0,25.0,-15.0))).pose
        val actual=C4PointCapture.capture("end",r.state.jointState).pose
        assertEquals(expected.x,actual.x,0.02);assertEquals(expected.y,actual.y,0.02);assertEquals(expected.z,actual.z,0.02)
    }
    @Test fun invalidDynamicDefinitionNeverWritesOrMoves() {
        for(index in listOf("-1","1000","0.5")) {
            val (r,c)=setup("Function main\nDouble slot\nslot=$index\nP(slot)=XY(1,2,3,0,0,0)\nGo P(slot)\nOut 9,54\nFend")
            val before=r.state.jointState
            assertTrue(c.open());assertTrue(c.start(Any(),"main"))
            assertEquals(TaskStatus.ABORTED,r.state.taskState.tasks.values.single().status)
            assertTrue(r.state.taskState.tasks.values.single().motionEnvironment.points.isEmpty())
            assertEquals(before,r.state.jointState);assertEquals(0,IoRuntime.outputByte(r.state.ioState,9))
        }
    }
    @Test fun missingIndexedTargetAbortsBeforeFollowingEffects() {
        val (r,c)=setup("Function main\nInteger slot\nslot=7\nMove P(slot)\nOut 9,54\nFend")
        val before=r.state.jointState
        assertTrue(c.open());assertTrue(c.start(Any(),"main"))
        assertEquals(TaskStatus.ABORTED,r.state.taskState.tasks.values.single().status)
        assertEquals(before,r.state.jointState);assertEquals(0,IoRuntime.outputByte(r.state.ioState,9))
    }
    @Test fun indexFunctionIsEvaluatedOnceBeforeCoordinates() {
        val (r,c)=setup("""
            Global Integer slot
            Function main
              slot=0
              P(nextSlot())=XY(slot,2,3,0,0,0)
              Out 9,54
            Fend
            Function nextSlot As Integer
              slot=slot+1
              nextSlot=slot
            Fend
        """.trimIndent())
        assertTrue(c.open());assertTrue(c.start(Any(),"main"))
        val task=r.state.taskState.tasks.values.single()
        assertEquals(TaskStatus.FINISHED,task.status)
        assertEquals(setOf(1),task.motionEnvironment.points.keys)
        assertEquals(1.0,task.motionEnvironment.points.getValue(1).pose.x,0.0)
    }
}
