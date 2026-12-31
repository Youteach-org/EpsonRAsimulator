package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.domain.JointState
import mx.youteachtk.epsonrasimulator.kinematics.*
import mx.youteachtk.epsonrasimulator.runtime.*
import mx.youteachtk.epsonrasimulator.runtime.task.*
import org.junit.Assert.*
import org.junit.Test

class EpsonPointTableTest {
    @Test fun importedWindingFlagsAreRetainedWithinNativeMetadataRanges() {
        for(flag in listOf(1,2,127)) {
            val points=EpsonPointTable.parse(fixture().replace("nJ4Flag=0","nJ4Flag=$flag").replace("nJ6Flag=0","nJ6Flag=$flag").toByteArray())
            assertEquals(TaskPointConfiguration(1,1,1,flag,flag),points.getValue(1).configuration)
        }
    }
    @Test fun nativePostureFlagsAreRetainedAndInvalidFlagsRejected() {
        val points=EpsonPointTable.parse(fixture().replace("nHand=1","nHand=2").replace("nElbow=1","nElbow=2").toByteArray())
        assertEquals(TaskPointConfiguration(2,2,1,0,0),points.getValue(1).configuration)
        for(field in listOf("nHand","nElbow","nWrist")) {
            try { EpsonPointTable.parse(fixture().replace("$field=1","$field=3").toByteArray());fail("Accepted $field=3") }
            catch(expected:IllegalArgumentException) { }
        }
    }
    @Test fun importedOppositeWristDoesNotOverrideContinuousMovePosture() {
        val q=JointState(listOf(20.0,-20.0,35.0,20.0,25.0,-15.0))
        val world=SimulationPoseTransforms.fromPose(C4PointCapture.capture("seed",q).pose)
        val point=SimulationPoseTransforms.fromPose(mx.youteachtk.epsonrasimulator.domain.CartesianPose(10.0,20.0,30.0,60.0,50.0,40.0))
        val frame=SimulationPoseTransforms.toPose(world*point.inverseRigid())
        val xy=listOf(frame.x,frame.y,frame.z,frame.rz,frame.ry,frame.rx).joinToString(",")
        val(runtime,c)=controller("Function main\nTool 0\nLocal 1,XY($xy)\nGo JA(20,-20,35,20,25,-15)\nOn 73\nMove P1\nFend",fixture())
        assertTrue(c.open());assertTrue(c.start(Any(),"main"))
        repeat(300){runtime.dispatch(RuntimeCommand.AdvanceSimulation(50))}
        val task=runtime.state.taskState.tasks.values.single();assertEquals(task.failureMessage,TaskStatus.FINISHED,task.status)
        q.values.forEachIndexed {i,value->assertEquals(value,runtime.state.jointState[i],0.01)}
    }
    private fun fixture()=requireNotNull(javaClass.getResourceAsStream("/epson/points-v2.pts")).bufferedReader().readText()
    private fun controller(source:String,table:String):Pair<SharedRuntime,EpsonSourceProgramController> {
        val files=EpsonProjectFileStore();val o=Any();check(files.acquire(o))
        check(files.commit(o,"main.prg",source.toByteArray()));check(files.commit(o,"robot1.pts",table.toByteArray()));files.release(o)
        val runtime=AppRuntimeFactory.createDefault().runtime
        return runtime to EpsonSourceProgramController(runtime,files)
    }
    @Test fun malformedNativeTableRejectsProjectBeforeAnyTask() {
        for(table in listOf(fixture().replace("nNumberOfPoints=2","2"),fixture().replace("nNumberOfPoints=2","nNumberOfPoints=3"),
            fixture().replace("rX=10.000000","rX=NaN"),fixture().replace("nLocal=1","nLocal=16"),
            fixture().replace("nJ6Flag=0","nJ6Flag=128"),fixture().replace("nJ4Flag=0","nJ4Flag=128"),fixture().replace("nNumber=2","nNumber=1"))) {
            val(runtime,c)=controller("Function main\nOn 73\nFend",table)
            assertFalse(c.open());assertTrue(runtime.state.taskState.tasks.isEmpty())
        }
    }
    @Test fun importedPointUsesTranslatedRotatedLocalIncludingOrientation() {
        val q=JointState(listOf(20.0,-20.0,35.0,20.0,25.0,-15.0))
        val world=SimulationPoseTransforms.fromPose(C4PointCapture.capture("seed",q).pose)
        // Choose frame so fixture P1 maps exactly to known reachable world pose.
        val point=SimulationPoseTransforms.fromPose(mx.youteachtk.epsonrasimulator.domain.CartesianPose(10.0,20.0,30.0,60.0,50.0,40.0))
        val frame=SimulationPoseTransforms.toPose(world*point.inverseRigid())
        val v=listOf(frame.x,frame.y,frame.z,frame.rz,frame.ry,frame.rx).joinToString(",")
        val(runtime,c)=controller("Function main\nTool 0\nLocal 1, XY($v)\nGo JA(20,-20,35,20,25,-15)\nMove P1\nFend",fixture().replace("nWrist=1","nWrist=2"))
        assertTrue(c.open());assertTrue(c.start(Any(),"main"))
        val target=runtime.state.taskState.tasks.values.single().program.actions.filterIsInstance<SimAction.MoveJoints>().last().target
        val actual=SimulationPoseTransforms.fromPose(C4PointCapture.capture("actual",target).pose)
        for(r in 0..2) for(col in 0..3) assertEquals(world[r,col],actual[r,col],if(col==3)0.02 else 0.0001)
    }
    @Test fun undefinedLocalRejectsWithoutPartialIo() {
        val(runtime,c)=controller("Function main\nOn 73\nMove P1\nFend",fixture())
        assertTrue(c.open());assertFalse(c.start(Any(),"main"));assertTrue(runtime.state.taskState.tasks.isEmpty())
    }

    @Test fun loadPointsReplaceAndMergeUseOnlyUploadedTables() {
        val q=JointState(listOf(20.0,-20.0,35.0,20.0,-25.0,-15.0))
        val p=C4PointCapture.capture("seed",q).pose
        val xy=listOf(p.x,p.y,p.z,p.rz,p.ry,p.rx).joinToString(",")
        for(merge in listOf(false,true)) {
            val source="Function main\nTool 0\nP8=XY($xy)\nLoadPoints \"robot1.pts\"${if(merge) ", Merge" else ""}\nGo JA(20,-20,35,20,-25,-15)\nMove P8\nFend"
            val(runtime,c)=controller(source,"sVersion=\"2.0.0\"\nnNumberOfPoints=0\n")
            assertTrue(c.open());assertEquals(merge,c.start(Any(),"main"))
            if(!merge) assertTrue(runtime.state.taskState.tasks.isEmpty())
        }
        val(runtime,c)=controller("Function main\nOn 73\nLoadPoints \"missing.pts\"\nFend",fixture())
        assertTrue(c.open());assertFalse(c.start(Any(),"main"));assertTrue(runtime.state.taskState.tasks.isEmpty())
    }
    @Test fun labelsResolvePointNumberAndSourceLocalSuffixOverridesStoredFrame() {
        val q=JointState(listOf(20.0,-20.0,35.0,20.0,25.0,-15.0))
        val world=SimulationPoseTransforms.fromPose(C4PointCapture.capture("seed",q).pose)
        val point=SimulationPoseTransforms.fromPose(mx.youteachtk.epsonrasimulator.domain.CartesianPose(10.0,20.0,30.0,60.0,50.0,40.0))
        val frame=SimulationPoseTransforms.toPose(world*point.inverseRigid())
        val xy=listOf(frame.x,frame.y,frame.z,frame.rz,frame.ry,frame.rx).joinToString(",")
        val table=fixture().replaceFirst("sLabel=\"\"","sLabel=\"Inspection\"")
        val(runtime,c)=controller("Function main\nTool 0\nLocal 2, XY($xy)\nGo JA(20,-20,35,20,25,-15)\nMove inspection /2\nFend",table.replace("nWrist=1","nWrist=2"))
        assertTrue(c.open());assertTrue(c.start(Any(),"main"))
        val target=runtime.state.taskState.tasks.values.single().program.actions.filterIsInstance<SimAction.MoveJoints>().last().target
        val actual=SimulationPoseTransforms.fromPose(C4PointCapture.capture("actual",target).pose)
        for(r in 0..2) for(col in 0..3) assertEquals(world[r,col],actual[r,col],if(col==3)0.02 else 0.0001)
    }

    @Test fun nativeOrdinalIsNotPointNumberAndTriangleFinishesWithMountedTool() {
        val table=requireNotNull(javaClass.getResourceAsStream("/epson/triangle-v2.pts")).readBytes()
        val source=requireNotNull(javaClass.getResourceAsStream("/epson/triangle.prg")).readBytes()
        val points=EpsonPointTable.parse(table)
        assertEquals(setOf(0,1,2,3),points.keys)
        val files=EpsonProjectFileStore();val owner=Any();check(files.acquire(owner))
        check(files.commit(owner,"main.prg",source));check(files.commit(owner,"robot1.pts",table));files.release(owner)
        val runtime=AppRuntimeFactory.createDefault(mountSchoolGripper=true).runtime
        val c=EpsonSourceProgramController(runtime,files)
        assertTrue(c.open())
        check(files.acquire(owner));check(files.commit(owner,"robot1.pts","invalid".toByteArray()));files.release(owner)
        assertTrue(c.start(owner,"main"))
        assertTrue(runtime.state.taskState.tasks.values.single().program.actions.filterIsInstance<SimAction.MoveJoints>().size>10)
        repeat(800){runtime.dispatch(RuntimeCommand.AdvanceSimulation(50))}
        assertEquals(TaskStatus.FINISHED,runtime.state.taskState.tasks.values.single().status)
        val actual=C4PointCapture.capture("actual",runtime.state.jointState,mx.youteachtk.epsonrasimulator.runtime.training.SchoolGripper.config().toolTcp).pose
        assertEquals(-206.885689,actual.x,0.02);assertEquals(501.579413,actual.y,0.02);assertEquals(721.319482,actual.z,0.02)
        assertFalse(c.open());assertFalse(c.isOpen);assertFalse(c.start(owner,"main"))
    }
    @Test fun sourceOverridesAndLocalDefinitionsDoNotLeakToNextEntry() {
        val q=JointState(listOf(20.0,-20.0,35.0,20.0,-25.0,-15.0))
        val p=C4PointCapture.capture("seed",q).pose
        val xy=listOf(p.x,p.y,p.z,p.rz,p.ry,p.rx).joinToString(",")
        val source="Function main\nTool 0\nLocal 1, XY(0,0,0,0,0,0)\nP1=XY($xy)/0\nGo JA(20,-20,35,20,-25,-15)\nMove P1\nFend\nFunction nextRun\nTool 0\nMove P1\nFend"
        val(runtime,c)=controller(source,fixture());assertTrue(c.open());assertTrue(c.start(Any(),"main"))
        repeat(500){runtime.dispatch(RuntimeCommand.AdvanceSimulation(50))}
        assertEquals(TaskStatus.FINISHED,runtime.state.taskState.tasks.values.single().status)
        // Original imported P1 requires Local 1, which nextRun does not define.
        assertFalse(c.start(Any(),"nextRun"))
    }
    @Test fun updatingCoordinatesPreservesImportedLabel() {
        val q=JointState(listOf(20.0,-20.0,35.0,20.0,-25.0,-15.0))
        val p=C4PointCapture.capture("seed",q).pose
        val xy=listOf(p.x,p.y,p.z,p.rz,p.ry,p.rx).joinToString(",")
        val table=fixture().replaceFirst("sLabel=\"\"","sLabel=\"Inspection\"")
        val(runtime,c)=controller("Function main\nTool 0\nP1=XY($xy)/0\nGo JA(20,-20,35,20,-25,-15)\nMove Inspection\nFend",table)
        assertTrue(c.open());assertTrue(c.start(Any(),"main"))
        val last=runtime.state.taskState.tasks.values.single().program.actions.filterIsInstance<SimAction.MoveJoints>().last().target
        val actual=C4PointCapture.capture("actual",last).pose
        assertEquals(p.x,actual.x,0.02);assertEquals(p.y,actual.y,0.02);assertEquals(p.z,actual.z,0.02)
    }
}
