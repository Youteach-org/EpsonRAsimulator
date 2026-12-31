package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.runtime.*
import mx.youteachtk.epsonrasimulator.runtime.task.*
import mx.youteachtk.epsonrasimulator.kinematics.*
import org.junit.Assert.*
import org.junit.Test

class EpsonLocalConversionTest {
    private fun run(body: String): SharedRuntime {
        val files=EpsonProjectFileStore(); val owner=Any()
        check(files.acquire(owner))
        check(files.commit(owner,"main.prg",("Function main\n$body\nFend").toByteArray()))
        files.release(owner)
        val runtime=AppRuntimeFactory.createDefault(mountSchoolGripper=true).runtime
        val controller=EpsonSourceProgramController(runtime,files)
        assertTrue(controller.lastOpenError,controller.open())
        assertTrue(controller.start(owner,"main"))
        return runtime
    }

    @Test fun conversionChangesCoordinatesButPreservesPhysicalPointAndPosture() {
        val r=run("Local 1,XY(100,200,300,90,0,0)\nP1=XY(110,220,330,40,50,60)/R/A/F\nP2=P1@1\nP3=P1/1")
        val task=r.state.taskState.tasks.values.single()
        assertEquals(task.failureMessage,TaskStatus.FINISHED,task.status)
        val e=task.motionEnvironment; val p=e.points
        assertEquals(20.0,p.getValue(2).pose.x,1e-6)
        assertEquals(-10.0,p.getValue(2).pose.y,1e-6)
        assertEquals(30.0,p.getValue(2).pose.z,1e-6)
        assertEquals(-50.0,p.getValue(2).pose.rz,1e-6)
        assertEquals(1,p.getValue(2).local)
        assertEquals(p.getValue(1).configuration,p.getValue(2).configuration)
        assertEquals(p.getValue(1).pose,p.getValue(3).pose)
        assertTrue(SimulationPoseTransforms.fromPose(p.getValue(1).pose).approximatelyEquals(e.locals.getValue(1)*SimulationPoseTransforms.fromPose(p.getValue(2).pose),1e-6))
    }

    @Test fun conversionBetweenTiltedFramesRetainsBaseFrameTransform() {
        val r=run("Local 1,XY(100,20,30,25,15,-20)\nLocal 2,XY(-20,60,70,-35,10,25)\nP1=XY(10,20,30,40,50,60)/1/R/A/F\nP2=P1@2")
        val task=r.state.taskState.tasks.values.single()
        assertEquals(task.failureMessage,TaskStatus.FINISHED,task.status)
        val e=task.motionEnvironment; val p=e.points
        assertEquals(2,p.getValue(2).local)
        assertTrue((e.locals.getValue(1)*SimulationPoseTransforms.fromPose(p.getValue(1).pose)).approximatelyEquals(e.locals.getValue(2)*SimulationPoseTransforms.fromPose(p.getValue(2).pose),1e-6))
        assertEquals(1,p.getValue(1).local)
    }

    @Test fun undefinedDestinationFrameAbortsWithoutOverwritingPoint() {
        for((source,destination) in listOf(0 to 15,15 to 0)) {
            val r=run("P1=XY(10,20,30,0,0,0)/$source\nP2=XY(40,50,60,0,0,0)\nP2=P1@$destination")
            val task=r.state.taskState.tasks.values.single()
            assertEquals(TaskStatus.ABORTED,task.status)
            assertEquals(40.0,task.motionEnvironment.points.getValue(2).pose.x,0.0)
            assertEquals(List(6){0.0},r.state.jointState.values)
        }
    }

    @Test fun hereConversionCapturesExecutionPoseInDestinationLocal() {
        val r=run("Local 1,XY(100,20,30,25,15,-20)\nGo JA(20,-20,35,20,-25,-15)\nP1=Here@1")
        repeat(200){r.dispatch(RuntimeCommand.AdvanceSimulation(100))}
        val task=r.state.taskState.tasks.values.single()
        assertEquals(task.failureMessage,TaskStatus.FINISHED,task.status)
        val e=task.motionEnvironment; val p=e.points.getValue(1)
        val tcp=SimulationFrames.cadToSimulationTransform*C4Kinematics.forward(r.state.jointState.values).baseToTcp*e.tool
        assertEquals(1,p.local)
        assertTrue(tcp.approximatelyEquals(e.locals.getValue(1)*SimulationPoseTransforms.fromPose(p.pose),0.005))
        assertNull(r.state.motionOwner)
    }

    @Test fun nativeConversionOrderAndRightTermPrecedence() {
        val r=run("Local 1,XY(100,200,30,90,0,0)\nLocal 2,XY(-20,50,15,-30,20,10)\nP1=XY(110,220,50,40,50,60)/F\nP2=XY(1,2,3,4,5,6)/F\nP3=P1@1\nP4=P3@0\nP5=P1@1+X(10)\nP6=P1+X(10)@1\nP7=P1+P2@1\nP8=P1@1+P2\nP9=P3@2")
        val task=r.state.taskState.tasks.values.single()
        assertEquals(task.failureMessage,TaskStatus.FINISHED,task.status)
        val p=task.motionEnvironment.points
        assertEquals(110.0,p.getValue(4).pose.x,1e-6)
        assertEquals(220.0,p.getValue(4).pose.y,1e-6)
        assertEquals(0,p.getValue(4).local)
        assertEquals(30.0,p.getValue(5).pose.x,1e-6)
        assertEquals(-10.0,p.getValue(5).pose.y,1e-6)
        assertEquals(20.0,p.getValue(6).pose.x,1e-6)
        assertEquals(-20.0,p.getValue(6).pose.y,1e-6)
        assertEquals(-88.0,p.getValue(7).pose.x,1e-6)
        assertEquals(319.0,p.getValue(7).pose.y,1e-6)
        assertEquals(23.0,p.getValue(7).pose.z,1e-6)
        assertEquals(0,p.getValue(7).local)
        assertEquals(21.0,p.getValue(8).pose.x,1e-6)
        assertEquals(-8.0,p.getValue(8).pose.y,1e-6)
        assertEquals(1,p.getValue(8).local)
        val tilted=p.getValue(9).pose
        listOf(13.949,216.350,4.828,45.862,47.710,26.038).zip(listOf(tilted.x,tilted.y,tilted.z,tilted.rz,tilted.ry,tilted.rx)).forEach {(expected,actual)->assertEquals(expected,actual,0.001)}
    }

    @Test fun relabelAndConvertCanBeChainedInSourceOrder() {
        val r=run("Local 1,XY(100,200,30,90,0,0)\nLocal 2,XY(-50,25,10,-30,0,0)\nP1=XY(110,220,50,40,50,60)/F\nP2=P1/1@0\nP3=P1@1/0\nP4=P1@1@2\nP5=P1@2")
        val t=r.state.taskState.tasks.values.single()
        assertEquals(t.failureMessage,TaskStatus.FINISHED,t.status)
        val p=t.motionEnvironment.points
        assertEquals(-120.0,p.getValue(2).pose.x,1e-6)
        assertEquals(310.0,p.getValue(2).pose.y,1e-6)
        assertEquals(20.0,p.getValue(3).pose.x,1e-6)
        assertEquals(-10.0,p.getValue(3).pose.y,1e-6)
        assertEquals(0,p.getValue(3).local)
        assertTrue(SimulationPoseTransforms.fromPose(p.getValue(4).pose).approximatelyEquals(SimulationPoseTransforms.fromPose(p.getValue(5).pose),1e-6))
    }

    @Test fun tiltedFixtureInspectionCompletesGuardedMotionWithWindingChanges() {
        val file=sequenceOf(java.io.File("../tools/protocol/examples/UsbTiltedFixtureInspection.prg"),java.io.File("tools/protocol/examples/UsbTiltedFixtureInspection.prg")).first {it.isFile}
        val r=run(file.readText().substringAfter("Function main").substringBeforeLast("Fend"))
        repeat(1500){r.dispatch(RuntimeCommand.AdvanceSimulation(100));assertNull(r.state.collisionStop)}
        val t=r.state.taskState.tasks.values.single()
        assertEquals(t.failureMessage,TaskStatus.FINISHED,t.status)
        assertEquals(57,mx.youteachtk.epsonrasimulator.runtime.io.IoRuntime.outputByte(r.state.ioState,9))
        listOf(20.0,-20.0,35.0,190.0,-25.0,210.0).forEachIndexed {i,value -> assertEquals(value,r.state.jointState[i],0.01)}
        assertEquals(1,t.motionEnvironment.points.getValue(1).local)
        assertEquals(2,t.motionEnvironment.points.getValue(3).local)
    }
}
