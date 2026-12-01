package mx.youteachtk.epsonrasimulator.runtime

import kotlinx.coroutines.runBlocking
import mx.youteachtk.epsonrasimulator.domain.JointState
import mx.youteachtk.epsonrasimulator.kinematics.*
import mx.youteachtk.epsonrasimulator.runtime.training.SchoolGripper
import mx.youteachtk.epsonrasimulator.runtime.workcell.*
import mx.youteachtk.epsonrasimulator.ui.visual.training.UserSequenceController
import org.junit.Assert.*
import org.junit.Test

/** Offline reproduction of the displayed pickup coordinates, with all six outlets. */
class PickupRangeLatencyTest {
    @Test(timeout=60000) fun measureHeldFuseRangesAtReportedPickup() = runBlocking {
        val bundle=AppRuntimeFactory.createDefault(mountSchoolGripper=true)
        val tcp=SchoolGripper.config().toolTcp
        var q=JointState(listOf(76.1,-57.8,-4.3,0.0,-27.9,-75.5))
        fun position()=SimulationFrames.cadToSimulation((C4Kinematics.forward(q.values).baseToTcp*SimulationPoseTransforms.fromPose(tcp)).translation)
        val goal=Vector3(-424.5,111.3,48.7)
        while((goal-position()).length>.01) {
            val delta=goal-position()
            q=CartesianJogPath.plan(q,tcp,delta*(minOf(19.0,delta.length)/delta.length),true,fixedJ6Degrees=q[5]).last()
        }
        val r=SharedRuntime(bundle.robots,bundle.runtime.state.copy(jointState=q,toolState=SchoolGripper.mountedState(q.values)))
        r.dispatch(RuntimeCommand.UpsertWorkcellEntity(SchoolEnclosure.entity()))
        SchoolFuseSupply.outlets.forEachIndexed {i,outlet->
            r.dispatch(RuntimeCommand.UpsertWorkcellEntity(SchoolFuseSupply.part(WorkcellEntityId(SchoolFuseSupply.PREFIX+i),outlet)))
        }
        val controller=UserSequenceController(r)
        assertTrue(controller.error,controller.teachGripper(true))
        assertTrue(r.state.workcellState.attachments.isNotEmpty())
        val pickup=r.state
        val blockedPath=CartesianJogPath.plan(q,tcp,Vector3(.1,0.0,0.0),true,fixedJ6Degrees=q[5])
        val rejected=r.prepareCartesianSafePrefix(pickup,blockedPath)
        assertNotNull("Sideways fine jog must reject the outlet wall",rejected.collision)
        assertEquals(pickup,r.state)
        val upwardPath=CartesianJogPath.plan(q,tcp,Vector3(0.0,0.0,.1),true,fixedJ6Degrees=q[5])
        val upward=r.prepareCartesianSafePrefix(pickup,upwardPath)
        assertNull("A rejected side step must not lock upward motion",upward.collision)
        r.applyCartesianFrame(upward,upward.durationSeconds)
        for(axis in 0..2) {
            val start=System.nanoTime()
            val range=KinematicRangeCalculator.calculate(r.state,axis,true,fixedJ6Degrees=q[5])
            val geometryMs=(System.nanoTime()-start)/1e6
            var firstMs:Double?=null
            val certificate=CertifiedCartesianAxis.prepareProgressive(r,r.state,range) {
                if(firstMs==null) firstMs=(System.nanoTime()-start)/1e6
            }
            println("PICKUP_RANGE axis=$axis geometryMs=$geometryMs firstSafeMs=$firstMs totalMs=${(System.nanoTime()-start)/1e6} safe=${certificate.minimum}..${certificate.maximum}")
            if(axis==2) {
                assertTrue("Full upward path unavailable",certificate.maximum>500.0)
                val id=r.state.workcellState.attachments.keys.single()
                val initialZ=WorkcellRuntime.entityPose(r.state.workcellState,id).z
                val drag=certificate.beginDrag(r)
                for(z in listOf(100.0,200.0,300.0,450.0)) {
                    drag.moveTo(r,z)
                    assertNull(r.state.collisionStop)
                    assertTrue(id in r.state.workcellState.attachments)
                    assertEquals(initialZ+z-certificate.origin,WorkcellRuntime.entityPose(r.state.workcellState,id).z,0.05)
                }
            }
        }
        assertNull(r.state.collisionStop)
    }
}
