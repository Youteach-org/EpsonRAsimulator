package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.domain.*
import mx.youteachtk.epsonrasimulator.domain.CartesianPose
import mx.youteachtk.epsonrasimulator.kinematics.*
import mx.youteachtk.epsonrasimulator.runtime.*
import mx.youteachtk.epsonrasimulator.runtime.task.*
import mx.youteachtk.epsonrasimulator.runtime.training.SchoolGripper
import org.junit.Assert.*
import org.junit.Test
import java.util.Locale

class EpsonLinearProgramTest {
    private fun controller(source: String): Pair<SharedRuntime,EpsonSourceProgramController> {
        val files=EpsonProjectFileStore();val owner=Any()
        check(files.acquire(owner));check(files.commit(owner,"main.prg",source.toByteArray()));files.release(owner)
        val runtime=AppRuntimeFactory.createDefault(mountSchoolGripper=true).runtime
        return runtime to EpsonSourceProgramController(runtime,files)
    }
    private fun xy(p: CartesianPose)=listOf(p.x,p.y,p.z,p.rz,p.ry,p.rx).joinToString(",") {String.format(Locale.ROOT,"%.6f",it)}
    @Test fun pointsAndToolProduceStraightTcpPathThroughRuntime() {
        val seed=JointState(listOf(20.0,-20.0,35.0,20.0,-25.0,-15.0))
        val tool=SchoolGripper.config().toolTcp
        val start=C4PointCapture.capture("start",seed,tool).pose
        val end=start.copy(x=start.x+30,y=start.y+15)
        val source="""
            Function main
              TLSet 1, XY(0,0,0,0,0,0)
              Tool 1
              TLSet 1, XY(${xy(tool)})
              P1 = XY(${xy(end)})
              SpeedS 10
              Go JA(20,-20,35,20,-25,-15)
              Move P1
              On 74
            Fend
        """.trimIndent()
        val (runtime,c)=controller(source)
        assertTrue(c.open());assertTrue(c.start(Any(),"main"))
        val moves=runtime.state.taskState.tasks.values.single().program.actions.filterIsInstance<SimAction.MoveJoints>()
        assertTrue(moves.size>2)
        var prior=seed
        val a=Vector3(start.x,start.y,start.z);val delta=Vector3(30.0,15.0,0.0)
        for(move in moves.drop(1)) {
            assertTrue(move.cartesianContinuation)
            for(i in 0..20) {
                val t=i/20.0
                val q=JointState(prior.values.zip(move.target.values).map {(x,y)->x+(y-x)*t})
                val p=C4PointCapture.capture("sample",q,tool).pose
                val d=Vector3(p.x,p.y,p.z)-a
                val along=(d.x*delta.x+d.y*delta.y)/1125.0
                assertTrue("TCP bowed from line",(d-delta*along).length<0.04)
            }
            prior=move.target
        }
        val actual=C4PointCapture.capture("end",prior,tool).pose
        assertEquals(end.x,actual.x,0.02);assertEquals(end.y,actual.y,0.02)
        repeat(2000){runtime.dispatch(RuntimeCommand.AdvanceSimulation(10))}
        assertEquals(TaskStatus.FINISHED,runtime.state.taskState.tasks.values.single().status)
    }
    @Test fun undefinedPointsToolsAndUnreachableLineHaveNoSideEffects() {
        for(body in listOf("On 73\nMove P99", "On 73\nTool 4\nGo XY(0,0,0,0,0,0)",
            "On 73\nMove XY(1500,1500,1500,0,0,0)")) {
            val(runtime,c)=controller("Function main\n$body\nFend")
            assertTrue(c.open());assertFalse(c.start(Any(),"main"))
            assertTrue(runtime.state.taskState.tasks.isEmpty())
        }
    }
    @Test fun rectangleExampleFinishesWithMountedToolAndSourcePoints() {
        val q=JointState(listOf(20.0,-20.0,35.0,20.0,-25.0,-15.0))
        val tool=SchoolGripper.config().toolTcp
        val p=C4PointCapture.capture("base",q,tool).pose
        val source="""
            Function main
              Call setup
              Off 75
              Tool 1
              SpeedS 10
              Go JA(20,-20,35,20,-25,-15)
              Move P1
              On 73
              Move P2
              Move P3
              Move P4
              Move P1
              Off 73
              Move P0
              On 75
            Fend
            Function setup
              TLSet 1, XY(${xy(tool)})
              P0 = XY(${xy(p)})
              P1 = XY(${xy(p.copy(z=p.z+15))})
              P2 = XY(${xy(p.copy(x=p.x+30,z=p.z+15))})
              P3 = XY(${xy(p.copy(x=p.x+30,y=p.y+20,z=p.z+15))})
              P4 = XY(${xy(p.copy(y=p.y+20,z=p.z+15))})
            Fend
        """.trimIndent()
        val(runtime,c)=controller(source);assertTrue(c.open());assertTrue(c.start(Any(),"main"))
        repeat(600){runtime.dispatch(RuntimeCommand.AdvanceSimulation(50))}
        assertEquals(TaskStatus.FINISHED,runtime.state.taskState.tasks.values.single().status)
        val actual=C4PointCapture.capture("actual",runtime.state.jointState,tool).pose
        assertEquals(p.x,actual.x,0.02);assertEquals(p.y,actual.y,0.02);assertEquals(p.z,actual.z,0.02)
        println("RECTANGLE_SOURCE_BEGIN\n$source\nRECTANGLE_SOURCE_END")
    }
    @Test fun toolZeroUsesFlangeEvenWithPhysicalGripperMounted() {
        val q=JointState(listOf(20.0,-20.0,35.0,20.0,25.0,-15.0))
        val p=C4PointCapture.capture("flange",q).pose
        val(runtime,c)=controller("Function main\nTool 0\nGo JA(20,-20,35,20,25,-15)\nGo XY(${xy(p)})\nFend")
        assertTrue(c.open());assertTrue(c.start(Any(),"main"))
        val last=runtime.state.taskState.tasks.values.single().program.actions.filterIsInstance<SimAction.MoveJoints>().last()
        val actual=C4PointCapture.capture("actual",last.target).pose
        assertEquals(p.x,actual.x,0.02);assertEquals(p.y,actual.y,0.02);assertEquals(p.z,actual.z,0.02)
    }
}
