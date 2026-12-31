package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.domain.JointState
import mx.youteachtk.epsonrasimulator.kinematics.C4ConfigurationIk
import mx.youteachtk.epsonrasimulator.kinematics.C4PointCapture
import mx.youteachtk.epsonrasimulator.runtime.*
import mx.youteachtk.epsonrasimulator.runtime.task.*
import org.junit.Assert.*
import org.junit.Test

class EpsonNativePointDefaultsTest {
    private val q=JointState(listOf(20.0,-20.0,35.0,20.0,25.0,-15.0))
    private fun xy():String { val p=C4PointCapture.capture("target",q).pose;return listOf(p.x,p.y,p.z,p.rz,p.ry,p.rx).joinToString(",") }
    private fun setup(body:String):Pair<SharedRuntime,EpsonSourceProgramController> {
        val files=EpsonProjectFileStore();val owner=Any();check(files.acquire(owner))
        check(files.commit(owner,"main.prg",("Function main\nTool 0\n"+body+"\nFend").toByteArray()));files.release(owner)
        val runtime=AppRuntimeFactory.createDefault().runtime
        return runtime to EpsonSourceProgramController(runtime,files)
    }
    @Test fun staticPointAssignmentAndLiteralMotionUseNativeNoFlipDefault() {
        for(target in listOf("P0","XY(${xy()})")) {
            val(runtime,c)=setup("P0=XY(${xy()})\nGo JA(20,-20,35,20,25,-15)\nGo $target")
            assertTrue(c.lastOpenError,c.open());assertTrue(c.start(Any(),"main"))
            val destination=runtime.state.taskState.tasks.values.single().program.actions.filterIsInstance<SimAction.MoveJoints>().last().target
            assertEquals(TaskPointConfiguration(1,1,1),C4ConfigurationIk.configuration(destination))
            assertTrue(destination[3]>-180 && destination[3]<=180 && destination[5]>-180 && destination[5]<=180)
        }
    }
    @Test fun runtimePointAssignmentResetsPriorFlagsToNativeDefaults() {
        val(runtime,c)=setup("P0=XY(${xy()})/L/B/F\nP(0)=XY(${xy()})\nOut 9,54")
        assertTrue(c.lastOpenError,c.open());assertTrue(c.start(Any(),"main"))
        val task=runtime.state.taskState.tasks.values.single()
        assertEquals(TaskPointConfiguration(1,1,1,0,0),task.motionEnvironment.points.getValue(0).configuration)
    }
    @Test fun nativeMoveKeepsContinuousWristDespiteDefaultPointFlag() {
        val(runtime,c)=setup("Go JA(20,-20,35,20,25,-15)\nMove XY(${xy()})")
        assertTrue(c.open());assertTrue(c.start(Any(),"main"))
        repeat(300){runtime.dispatch(RuntimeCommand.AdvanceSimulation(50))}
        val task=runtime.state.taskState.tasks.values.single();assertEquals(task.failureMessage,TaskStatus.FINISHED,task.status)
        q.values.forEachIndexed {i,value->assertEquals(value,runtime.state.jointState[i],0.01)}
    }
}
