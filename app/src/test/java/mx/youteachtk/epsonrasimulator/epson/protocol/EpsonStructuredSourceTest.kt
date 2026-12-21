package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.runtime.*
import mx.youteachtk.epsonrasimulator.runtime.task.*
import mx.youteachtk.epsonrasimulator.kinematics.*
import org.junit.Assert.*
import org.junit.Test

class EpsonStructuredSourceTest {
    private fun controller(source: String, mounted: Boolean=false): Pair<SharedRuntime,EpsonSourceProgramController> {
        val files=EpsonProjectFileStore(); val owner=Any()
        check(files.acquire(owner)); check(files.commit(owner,"main.prg",source.toByteArray())); files.release(owner)
        val runtime=AppRuntimeFactory.createDefault(mountSchoolGripper=mounted).runtime
        return runtime to EpsonSourceProgramController(runtime,files)
    }
    @Test fun localsArithmeticAndNestedDescendingLoopsProduceDifferentTargets() {
        val (runtime,c)=controller("""
            Function main
              Integer row, col
              Real offset
              offset = 2 + 3 * 4
              For row = 1 To 2
                For col = 2 To 0 Step -1
                  Go JA(offset + row * 2, -col, col / 2, 0, 0, -(row + col))
                Next col
              Next row
              Call helper
              Go JA(offset, 0, 0, 0, 0, 0)
            Fend
            Function helper
              Real offset
              offset = 99
              Wait 0.01
            Fend
        """.trimIndent())
        assertTrue(c.open()); assertTrue(c.start(Any(),"main"))
        val moves=runtime.state.taskState.tasks.values.single().program.actions.filterIsInstance<SimAction.MoveJoints>()
        assertEquals(7,moves.size)
        assertEquals(listOf(16.0,16.0,16.0,18.0,18.0,18.0,14.0),moves.map { it.target[0] })
        assertEquals(listOf(-2.0,-1.0,0.0,-2.0,-1.0,0.0,0.0),moves.map { it.target[1] })
        assertEquals(1.0,moves[0].target[2],0.0)
    }
    @Test(timeout=3000) fun invalidOrExcessiveProgramsRejectBeforeAnySideEffect() {
        for(body in listOf(
            "Integer i\nFor i=0 To 2 Step 0\nOn 73\nNext i",
            "Integer i\nFor i=0 To 1000000\nOn 73\nNext i",
            "Integer i\nFor i=0 To 2\nOn 73\nNext j",
            "Real x\nx = 1 / 0\nOn 73",
            "Go JA(missing,0,0,0,0,0)",
            "Integer i\nFor i=2 To 1\nUnsupported\nNext i",
            "Integer i\nFor i=2 To 1\nCall missing\nNext i\nOn 73",
            "Integer i\nFor i=2 To 1\nCall main\nNext i\nOn 73",
            "Integer i\nFor i=0 To 2\nOn 73"
        )) {
            val (runtime,c)=controller("Function main\n$body\nFend")
            assertFalse(body,c.open()); assertTrue(runtime.state.taskState.tasks.isEmpty())
        }
    }
    @Test fun cartesianGoSolvesActualTargetFromCurrentSeedAndRejectsUnreachableAtomically() {
        val q=listOf(20.0,-20.0,35.0,20.0,25.0,-15.0)
        val pose=C4PointCapture.capture("target",mx.youteachtk.epsonrasimulator.domain.JointState(q)).pose
        val xy=listOf(pose.x,pose.y,pose.z,pose.rz,pose.ry,pose.rx).joinToString(",")
        val (runtime,c)=controller("Function main\nGo JA(20,-20,35,20,25,-15)\nGo XY($xy)\nFend")
        assertTrue(c.open()); assertTrue(c.start(Any(),"main"))
        val target=runtime.state.taskState.tasks.values.single().program.actions.filterIsInstance<SimAction.MoveJoints>().last().target
        val actual=C4PointCapture.capture("actual",target).pose
        assertEquals(pose.x,actual.x,0.02); assertEquals(pose.y,actual.y,0.02); assertEquals(pose.z,actual.z,0.02)
        val (other,bad)=controller("Function main\nOn 73\nGo XY(1500,1500,1500,0,0,0)\nFend")
        assertTrue(bad.open()); assertFalse(bad.start(Any(),"main"))
        assertTrue(other.state.taskState.tasks.isEmpty())
    }
    @Test fun mountedToolGridVisitsSixCalculatedCartesianDestinations() {
        val q=mx.youteachtk.epsonrasimulator.domain.JointState(listOf(20.0,-20.0,35.0,20.0,25.0,-15.0))
        val tcp=mx.youteachtk.epsonrasimulator.runtime.training.SchoolGripper.config().toolTcp
        val pose=C4PointCapture.capture("grid",q,tcp).pose
        fun n(v: Double)=String.format(java.util.Locale.ROOT,"%.6f",v)
        val source="""
            Function main
              Integer row, col
              Real x, y
              Off 74
              Speed 50
              Go JA(20,-20,35,20,25,-15)
              For row = 0 To 1
                y = ${n(pose.y)} + row * 10
                For col = 0 To 2
                  x = ${n(pose.x)} + col * 10
                  Go XY(x,y,${n(pose.z)},${n(pose.rz)},${n(pose.ry)},${n(pose.rx)})
                  On 73
                  Wait 0.5
                  Off 73
                Next col
              Next row
              On 74
            Fend
        """.trimIndent()
        val (runtime,c)=controller(source,true)
        assertTrue(c.open()); assertTrue(c.start(Any(),"main"))
        val moves=runtime.state.taskState.tasks.values.single().program.actions.filterIsInstance<SimAction.MoveJoints>()
        assertEquals(7,moves.size)
        for(index in 0..5) {
            val actual=C4PointCapture.capture("sample",moves[index+1].target,tcp).pose
            assertEquals(pose.x+index%3*10,actual.x,0.03)
            assertEquals(pose.y+index/3*10,actual.y,0.03)
            assertEquals(pose.z,actual.z,0.03)
            val expected=SimulationPoseTransforms.fromPose(pose)
            val rotation=SimulationPoseTransforms.fromPose(actual)
            for(r in 0..2) for(col in 0..2) assertEquals(expected[r,col],rotation[r,col],0.0001)
        }
        repeat(500) {runtime.dispatch(RuntimeCommand.AdvanceSimulation(100))}
        assertEquals(TaskStatus.FINISHED,runtime.state.taskState.tasks.values.single().status)
        println("GRID_SOURCE_BEGIN\n$source\nGRID_SOURCE_END")
    }
}
