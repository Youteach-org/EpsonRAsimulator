package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.domain.CartesianPose
import mx.youteachtk.epsonrasimulator.runtime.*
import mx.youteachtk.epsonrasimulator.runtime.io.IoRuntime
import org.junit.Assert.*
import org.junit.Test

class EpsonPointEditorStateTest {
    private val guid="12345678-1234-1234-1234-123456789abc"
    private class Fixture(val files:EpsonProjectFileStore,val runtime:SharedRuntime,val controller:EpsonSourceProgramController,val owner:Any)
    private fun fixture(body:String="Out 9,CX(P1)"):Fixture {
        val files=EpsonProjectFileStore();val owner=Any();check(files.acquire(owner))
        check(files.commit(owner,"editor.sprj",("SystemProperties {\nsGUID=\"$guid\"\n}").toByteArray()))
        check(files.commit(owner,"main.prg","Function main\n$body\nFend".toByteArray()))
        check(files.commit(owner,"robot1.pts",table(11.0)));files.release(owner)
        val runtime=AppRuntimeFactory.createDefault(mountSchoolGripper=true).runtime
        val controller=EpsonSourceProgramController(runtime,files)
        return Fixture(files,runtime,controller,owner)
    }
    private fun table(x:Double)=EpsonPointTable.encode(mapOf(1 to EpsonPointData(CartesianPose(x,2.0,3.0,0.0,0.0,0.0))))
    @Test fun identityRequiresOpenProjectAndIsClearedByClose() {
        val f=fixture();assertNull(f.controller.editorProjectIdentity())
        assertTrue(f.controller.open());assertEquals("editor" to guid,f.controller.editorProjectIdentity())
        assertTrue(f.controller.closeProject());assertNull(f.controller.editorProjectIdentity())
    }
    @Test fun committedEditorTableChangesNextRunWithoutRecompilingSource() {
        val f=fixture();assertTrue(f.controller.open());val bytes=table(23.0)
        assertTrue(f.controller.canCommitPointFile("robot1.pts",bytes))
        check(f.files.acquire(f.owner));check(f.files.commit(f.owner,"robot1.pts",bytes));f.files.release(f.owner)
        f.controller.pointFileCommitted("robot1.pts",bytes)
        assertEquals(23.0,f.controller.editorPoint(1)!!.pose.x,0.0)
        assertTrue(f.controller.start(f.owner,"main"));f.runtime.dispatch(RuntimeCommand.AdvanceSimulation(100))
        assertEquals(23,IoRuntime.outputByte(f.runtime.state.ioState,9))
    }
    @Test fun runningAndPausedTaskRejectEditorWrites() {
        val f=fixture("Wait 10\nOut 9,CX(P1)");assertTrue(f.controller.open());assertTrue(f.controller.start(f.owner,"main"))
        assertFalse(f.controller.canCommitPointFile("robot1.pts",table(23.0)))
        assertTrue(f.controller.controlAll(f.owner,EpsonTaskControl.PAUSE))
        assertFalse(f.controller.canCommitPointFile("robot1.pts",table(23.0)))
        assertFalse(f.controller.start(f.owner,"main"))
    }
    @Test fun invalidPointsAndChangedProjectCannotRefreshOldProgram() {
        val f=fixture();assertTrue(f.controller.open())
        assertFalse(f.controller.canCommitPointFile("robot1.pts","invalid".toByteArray()))
        check(f.files.acquire(f.owner));check(f.files.commit(f.owner,"other.sprj",byteArrayOf()));f.files.release(f.owner)
        assertNull(f.controller.editorProjectIdentity());assertNull(f.controller.editorPoint(1))
        assertFalse(f.controller.canCommitPointFile("robot1.pts",table(23.0)))
        assertFalse(f.controller.start(f.owner,"main"))
    }
    @Test fun livePointsComeFromTheOwnedTaskAfterItRuns() {
        val f=fixture("CX(P1)=31\nOut 9,CX(P1)");assertTrue(f.controller.open())
        assertEquals(11.0,f.controller.editorPoint(1)!!.pose.x,0.0)
        assertTrue(f.controller.start(f.owner,"main"));f.runtime.dispatch(RuntimeCommand.AdvanceSimulation(100))
        assertEquals(31.0,f.controller.editorPoint(1)!!.pose.x,0.0)
    }
    @Test fun sameProjectFilenameWithAnotherGuidCannotExposeOrRunPreviousPoints() {
        val f=fixture("SavePoints \"previous\"\nOut 9,CX(P1)");assertTrue(f.controller.open())
        check(f.files.acquire(f.owner))
        check(f.files.commit(f.owner,"editor.sprj",("SystemProperties {\nsGUID=\"${guid.replace('1','2')}\"\n}").toByteArray()))
        f.files.release(f.owner)
        assertNull(f.controller.editorProjectIdentity());assertNull(f.controller.editorPoint(1))
        assertFalse(f.controller.canCommitPointFile("robot1.pts",table(23.0)))
        assertFalse(f.controller.start(f.owner,"main"))
        assertFalse(f.files.snapshot().containsKey("previous.pts"))
    }
    @Test fun switchingAwayAndBackDoesNotReviveTheOldOpenProgram() {
        val f=fixture();assertTrue(f.controller.open());check(f.files.acquire(f.owner))
        check(f.files.commit(f.owner,"other.sprj",byteArrayOf()))
        check(f.files.commit(f.owner,"editor.sprj",("sGUID=\"$guid\"\n").toByteArray()));f.files.release(f.owner)
        assertNull(f.controller.editorProjectIdentity());assertNull(f.controller.editorPoint(1))
        assertFalse(f.controller.start(f.owner,"main"))
    }
}
