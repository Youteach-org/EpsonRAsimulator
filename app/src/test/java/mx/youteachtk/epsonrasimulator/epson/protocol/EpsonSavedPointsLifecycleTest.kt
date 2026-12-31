package mx.youteachtk.epsonrasimulator.epson.protocol
import mx.youteachtk.epsonrasimulator.runtime.*
import mx.youteachtk.epsonrasimulator.runtime.task.*
import mx.youteachtk.epsonrasimulator.runtime.io.IoRuntime
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException
import java.nio.file.Files

class EpsonSavedPointsLifecycleTest {
    private class Session(repo:SavedPointRepository?,project:String="lab.sprj") {
        val files=EpsonProjectFileStore(repo)
        val runtime=AppRuntimeFactory.createDefault(mountSchoolGripper=true).runtime
        val controller=EpsonSourceProgramController(runtime,files)
        val peer=Any()
        init {upload(project,ByteArray(0))}
        fun upload(name:String,bytes:ByteArray) {check(files.acquire(peer));try {check(files.commit(peer,name,bytes))} finally {files.release(peer)}}
        fun run(body:String):SimTaskState {
            upload("main.prg","Function main\n$body\nFend".toByteArray())
            assertTrue(controller.lastOpenError,controller.open());assertTrue(controller.start(peer,"main"))
            repeat(1000) {runtime.dispatch(RuntimeCommand.AdvanceSimulation(100))}
            return runtime.state.taskState.tasks.values.single()
        }
    }
    @Test fun savedFileSurvivesNewControllerAndRuntimeAndIsProjectScoped() {
        val directory=Files.createTempDirectory("epson-save-test").toFile()
        try {
            val first=Session(EpsonSavedPointRepository(directory))
            assertEquals(TaskStatus.FINISHED,first.run("P6=XY(12,34,56,0)\nPLabel 6,\"Saved\"\nSavePoints \"route\"").status)
            val second=Session(EpsonSavedPointRepository(directory))
            val t=second.run("LoadPoints \"route.pts\"\nOut 9,PNumber(\"Saved\")\nOut 10,CX(P6)")
            assertEquals(t.failureMessage,TaskStatus.FINISHED,t.status)
            assertEquals(6,IoRuntime.outputByte(second.runtime.state.ioState,9));assertEquals(12,IoRuntime.outputByte(second.runtime.state.ioState,10))
            assertEquals(TaskStatus.ABORTED,Session(EpsonSavedPointRepository(directory),"different.sprj").run("ClearPoints\nLoadPoints \"route.pts\"").status)
        } finally {directory.deleteRecursively()}
    }
    @Test fun failedStorageStopsBeforeFollowingOutputOrMotionAndRetainsPreviousFile() {
        val backing=mutableMapOf<String,ByteArray>();var writes=0
        val repo=object:SavedPointRepository {
            override fun load(project:String)=backing.toMap()
            override fun save(project:String,files:Map<String,ByteArray>) {if(++writes==2) throw IOException("test full disk");backing.clear();backing.putAll(files)}
        }
        val s=Session(repo)
        val t=s.run("P1=XY(1,2,3,0)\nSavePoints \"route\"\nCX(P1)=9\nSavePoints \"route\"\nOut 9,60\nGo JA(20,-20,35,20,-25,-15)")
        assertEquals(TaskStatus.ABORTED,t.status);assertTrue(t.failureMessage.orEmpty().contains("Point persistence failed"))
        assertEquals(2,writes);assertEquals(0,IoRuntime.outputByte(s.runtime.state.ioState,9))
        assertNull(s.runtime.state.motion);assertEquals(1.0,EpsonPointTable.parse(backing.getValue("route.pts")).getValue(1).pose.x,0.0)
        assertEquals(1.0,t.motionEnvironment.pointTables.getValue("route.pts").getValue(1).pose.x,0.0)
    }
    @Test fun savedFilesAreAvailableOnNextStartWithoutReopeningProject() {
        val s=Session(null)
        s.upload("main.prg","Function save\nP1=XY(5,6,7,0)\nSavePoints \"restart\"\nFend\nFunction restore\nLoadPoints \"restart.pts\"\nOut 9,CX(P1)\nFend".toByteArray())
        assertTrue(s.controller.open());assertTrue(s.controller.start(s.peer,"save"));repeat(20) {s.runtime.dispatch(RuntimeCommand.AdvanceSimulation(100))}
        assertTrue(s.controller.start(s.peer,"restore"));repeat(20) {s.runtime.dispatch(RuntimeCommand.AdvanceSimulation(100))}
        assertEquals(5,IoRuntime.outputByte(s.runtime.state.ioState,9))
    }
    @Test fun labelOnlyPointRoundTripsButCannotBeUsedForMotion() {
        val s=Session(null)
        val t=s.run("PLabel 7,\"OnlyLabel\"\nSavePoints \"partial\"\nClearPoints\nLoadPoints \"partial.pts\"\nOut 9,PNumber(PLabel$(7))\nGo P7\nOut 10,60")
        assertEquals(TaskStatus.ABORTED,t.status);assertEquals(7,IoRuntime.outputByte(s.runtime.state.ioState,9))
        assertEquals(0,IoRuntime.outputByte(s.runtime.state.ioState,10));assertFalse(t.motionEnvironment.points.getValue(7).coordinatesDefined)
    }
    @Test fun invalidLabelAllocatesPartialSlotAndCaseOnlyRenameKeepsOriginal() {
        val s=Session(null);val t=s.run("PLabel 4,\"bad label\"\nOut 9,60")
        assertEquals(TaskStatus.ABORTED,t.status);assertFalse(t.motionEnvironment.points.getValue(4).coordinatesDefined)
        val r=Session(null).run("P1=XY(1,2,3,0)\nPLabel 1,\"Pick\"\nPLabel 1,\"PICK\"")
        assertEquals(TaskStatus.ABORTED,r.status);assertEquals("Pick",r.motionEnvironment.points.getValue(1).label)
    }
    @Test fun pendingSaveRejectsProjectSwitchAndForeignControllerHandler() {
        for(replaceHandler in listOf(false,true)) {
            val s=Session(null)
            s.upload("main.prg","Function main\nP1=XY(1,2,3,0)\nWait 1\nSavePoints \"owned\"\nOut 9,60\nFend".toByteArray())
            assertTrue(s.controller.open());assertTrue(s.controller.start(s.peer,"main"))
            val foreign=EpsonProjectFileStore()
            if(replaceHandler) EpsonSourceProgramController(s.runtime,foreign) else s.upload("other.sprj",ByteArray(0))
            repeat(40) {s.runtime.dispatch(RuntimeCommand.AdvanceSimulation(100))}
            val task=s.runtime.state.taskState.tasks.values.single()
            assertEquals(TaskStatus.ABORTED,task.status);assertEquals(0,IoRuntime.outputByte(s.runtime.state.ioState,9))
            assertFalse(s.files.snapshot().containsKey("owned.pts"));assertFalse(foreign.snapshot().containsKey("owned.pts"))
        }
    }
    @Test fun saveAndLoadNormalizeExtensionAndPartialFlagsCanBeTaughtIndependently() {
        val s=Session(null)
        val t=s.run("P1=XY(1,2,3,0)\nSavePoints \"route.other.ext\"\nClearPoints\nLoadPoints \"route.other.ext\"\nOut 9,CX(P1)")
        assertEquals(TaskStatus.FINISHED,t.status);assertEquals(1,IoRuntime.outputByte(s.runtime.state.ioState,9))
        for(axis in listOf(4,6)) {
            val u=Session(null).run("PLabel 7,\"OnlyLabel\"\nJ${axis}Flag P7,1\nOut 9,60")
            assertEquals(TaskStatus.FINISHED,u.status);assertFalse(u.motionEnvironment.points.getValue(7).coordinatesDefined)
            assertEquals(if(axis==4) 253951 else 258047,u.motionEnvironment.points.getValue(7).undefinedMask)
            assertEquals(if(axis==4) TaskPointConfiguration(j4=1) else TaskPointConfiguration(j6=1),u.motionEnvironment.points.getValue(7).configuration)
        }
    }
}
