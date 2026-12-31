package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.runtime.*
import mx.youteachtk.epsonrasimulator.runtime.task.*
import org.junit.Assert.*
import org.junit.Test

class EpsonWindingSourceTest {
    private fun run(body:String):SharedRuntime {
        val f=EpsonProjectFileStore(); val o=Any(); check(f.acquire(o))
        check(f.commit(o,"main.prg",("Function main\n$body\nFend").toByteArray())); f.release(o)
        val r=AppRuntimeFactory.createDefault(mountSchoolGripper=true).runtime
        val c=EpsonSourceProgramController(r,f)
        assertTrue(c.lastOpenError,c.open()); assertTrue(c.start(o,"main")); return r
    }
    @Test fun sourceWindingOverridesKeepOtherAttributesAndPermitMetadataOutsideRobotRange() {
        val r=run("P1=XY(10,20,30,0,0,0)/L/B/F/J4F1/J6F1\nP2=P1/J6F0\nP3=P1/J4F2/J6F127")
        val t=r.state.taskState.tasks.values.single()
        assertEquals(t.failureMessage,TaskStatus.FINISHED,t.status)
        assertEquals(TaskPointConfiguration(2,2,2,1,1),t.motionEnvironment.points.getValue(1).configuration)
        assertEquals(TaskPointConfiguration(2,2,2,1,0),t.motionEnvironment.points.getValue(2).configuration)
        assertEquals(TaskPointConfiguration(2,2,2,2,127),t.motionEnvironment.points.getValue(3).configuration)
    }
    @Test fun hereRetainsNonprincipalWindingAndGoSelectsRequestedEquivalent() {
        val r=run("Go JA(20,-20,35,190,-25,210)\nP0=Here\nGo P0/J4F0/J6F0\nP1=Here")
        repeat(400){r.dispatch(RuntimeCommand.AdvanceSimulation(100))}
        val t=r.state.taskState.tasks.values.single()
        assertEquals(t.failureMessage,TaskStatus.FINISHED,t.status)
        assertEquals(1,t.motionEnvironment.points.getValue(0).configuration.j4)
        assertEquals(1,t.motionEnvironment.points.getValue(0).configuration.j6)
        assertEquals(0,t.motionEnvironment.points.getValue(1).configuration.j4)
        assertEquals(0,t.motionEnvironment.points.getValue(1).configuration.j6)
        assertEquals(-170.0,r.state.jointState[3],0.01)
        assertEquals(-150.0,r.state.jointState[5],0.01)
    }
}
