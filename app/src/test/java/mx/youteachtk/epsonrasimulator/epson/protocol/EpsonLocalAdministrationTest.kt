package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.runtime.*
import mx.youteachtk.epsonrasimulator.runtime.task.*
import mx.youteachtk.epsonrasimulator.runtime.io.IoRuntime
import org.junit.Assert.*
import org.junit.Test

class EpsonLocalAdministrationTest {
    private fun run(body:String):SharedRuntime {
        val files=EpsonProjectFileStore();val owner=Any()
        check(files.acquire(owner));check(files.commit(owner,"main.prg",("Function main\n$body\nFend").toByteArray()));files.release(owner)
        val runtime=AppRuntimeFactory.createDefault(mountSchoolGripper=true).runtime
        val controller=EpsonSourceProgramController(runtime,files)
        assertTrue(controller.lastOpenError,controller.open());assertTrue(controller.start(owner,"main"))
        repeat(1000) {runtime.dispatch(RuntimeCommand.AdvanceSimulation(100))}
        return runtime
    }
    @Test fun dynamicLocalDefinitionReadAndClearKeepIndependentFrames() {
        val r=run("Integer n\nn=2\nLocal n,XY(100,20,30,40,10,-20)\nP1=Local(n)\nLocal 3,Local(n)\nLocalClr n\nP2=Local(3)\nOut 9,58")
        val t=r.state.taskState.tasks.values.single();assertEquals(t.failureMessage,TaskStatus.FINISHED,t.status)
        assertEquals(t.motionEnvironment.points[1],t.motionEnvironment.points[2]);assertFalse(t.motionEnvironment.locals.containsKey(2))
        assertEquals(58,IoRuntime.outputByte(r.state.ioState,9))
    }
    @Test fun clearedLocalReadFailsBeforeOverwritingDestination() {
        val r=run("Local 2,XY(1,2,3,4,5,6)\nP1=XY(50,60,70,0,0,0)\nLocalClr 2\nP1=Local(2)\nOut 9,58")
        val t=r.state.taskState.tasks.values.single();assertEquals(TaskStatus.ABORTED,t.status)
        assertEquals(50.0,t.motionEnvironment.points.getValue(1).pose.x,0.0);assertEquals(0,IoRuntime.outputByte(r.state.ioState,9))
    }
    @Test fun windingReadSetAndAutoQueryAreOrderedAtRuntime() {
        val r=run("Integer a,b\nP1=XY(10,20,30,0,0,0)\nJ4Flag P1,1\nJ6Flag P1,2\na=J4Flag(P1)\nb=J6Flag(P1)\nOut 9,a*10+b\nAutoLJM On\nOut 10,AutoLJM\nAutoLJM Off\nOut 11,AutoLJM")
        val t=r.state.taskState.tasks.values.single();assertEquals(t.failureMessage,TaskStatus.FINISHED,t.status)
        assertEquals(12,IoRuntime.outputByte(r.state.ioState,9));assertEquals(1,IoRuntime.outputByte(r.state.ioState,10));assertEquals(0,IoRuntime.outputByte(r.state.ioState,11))
    }
    @Test fun currentWindingFunctionsReadAfterCompletedMotion() {
        val r=run("Go JA(20,-20,35,190,-25,210)\nOut 9,J4Flag*10+J6Flag()\nP1=Here\nOut 10,J4Flag(P1)*10+J6Flag(Here)")
        val t=r.state.taskState.tasks.values.single();assertEquals(t.failureMessage,TaskStatus.FINISHED,t.status)
        assertEquals(11,IoRuntime.outputByte(r.state.ioState,9));assertEquals(11,IoRuntime.outputByte(r.state.ioState,10))
    }

    @Test fun pairCalibrationAndBaseUAgreeWithNativeReference() {
        val r=run("P20=XY(10,20,30,40)/6\nP21=XY(110,20,50,80)/6\nP22=XY(100,200,60,70)\nP23=XY(100,350,110,100)\nLocal 6,(P20:P22),(P21:P23),BaseU\nP1=Local(6)\nP2=P20@0\nOut 9,-LocalDef(6)")
        val t=r.state.taskState.tasks.values.single();assertEquals(t.failureMessage,TaskStatus.FINISHED,t.status)
        val p=t.motionEnvironment.points
        listOf(120.0,215.0,45.0,90.0,0.0,0.0).zip(TaskPointExpression.coordinates(p.getValue(1).pose)).forEach {(expected,actual)->assertEquals(expected,actual,1e-6)}
        assertEquals(65.0,p.getValue(2).pose.rz,1e-6);assertEquals(1,IoRuntime.outputByte(r.state.ioState,9))
    }
    @Test fun invalidCalibrationAndFlagWriteRetainPreviousState() {
        for(bad in listOf("Local 2,P1,P1,P1", "J6Flag P1,128")) {
            val r=run("Local 2,XY(100,20,30,0)\nP1=XY(1,2,3,0)/J6F1\n$bad\nOut 9,58")
            val t=r.state.taskState.tasks.values.single();assertEquals(TaskStatus.ABORTED,t.status)
            assertEquals(100.0,t.motionEnvironment.locals.getValue(2).translation.x,0.0)
            assertEquals(1,t.motionEnvironment.points.getValue(1).configuration.j6);assertEquals(0,IoRuntime.outputByte(r.state.ioState,9))
        }
    }
    @Test fun calibratedWindingInspectionCompletesWithExpectedPoseAndOutputs() {
        val file=sequenceOf(java.io.File("../tools/protocol/examples/UsbCalibratedWindingInspection.prg"),java.io.File("tools/protocol/examples/UsbCalibratedWindingInspection.prg")).first {it.isFile}
        val r=run(file.readText().substringAfter("Function main").substringBeforeLast("Fend"))
        val t=r.state.taskState.tasks.values.single();assertEquals(t.failureMessage,TaskStatus.FINISHED,t.status)
        assertNull(r.state.collisionStop);assertNull(r.state.motionOwner)
        assertEquals(58,IoRuntime.outputByte(r.state.ioState,9));assertEquals(11,IoRuntime.outputByte(r.state.ioState,10));assertEquals(11,IoRuntime.outputByte(r.state.ioState,11))
        listOf(20.0,-20.0,35.0,170.0,-25.0,170.0).forEachIndexed {i,q->assertEquals(q,r.state.jointState[i],0.01)}
        assertEquals(setOf(0),t.motionEnvironment.locals.keys)
    }

    @Test fun malformedNestedPointAndNativeInvalidPairsRejectNormally() {
        for(body in listOf("Local 1,Bogus(1)","Out 9,J4Flag(Bogus(1))", "P1=XY(0,0,0,0)/6\nP2=XY(100,0,0,0)/6\nP3=XY(0,0,0,0)\nP4=XY(100,0,0,0)\nLocal 6,(P1/6:P3),(P2:P4)")) {
            val files=EpsonProjectFileStore();val owner=Any();check(files.acquire(owner));check(files.commit(owner,"main.prg",("Function main\n$body\nFend").toByteArray()));files.release(owner)
            val r=AppRuntimeFactory.createDefault().runtime;val c=EpsonSourceProgramController(r,files)
            assertFalse(body,c.open());assertTrue(r.state.taskState.tasks.isEmpty())
        }
    }
    @Test fun storedCurrentZeroReferenceUsesCanonicalPoseBoundary() {
        val r=run("P0=Here\nP1=JA(20,-20,35,20,-25,-15)\nP2=LJM(P1,P0)\nOut 9,58")
        val t=r.state.taskState.tasks.values.single();assertEquals(t.failureMessage,TaskStatus.FINISHED,t.status)
        assertEquals(58,IoRuntime.outputByte(r.state.ioState,9));assertEquals(List(6){0.0},r.state.jointState.values)
    }
    @Test fun loadedPointArgumentsAreIndependentOfCallerOwnedLists() {
        val indices=mutableListOf(1,2,3,4,5,6)
        val modifiers=mutableListOf<TaskPointExpression.Modifier>(TaskPointExpression.Adjustment(0,'+',7))
        val points=mutableListOf(TaskPointExpression(TaskPointExpression.Base.Coordinates(indices),modifiers=modifiers))
        val command=TaskMotionCommand(TaskMotionOperation.SET_LOCAL,listOf(1.0,10.0,20.0,30.0,0.0,0.0,0.0,5.0).map {TaskNumericExpression.Number(it)},pointArguments=points)
        val id=TaskId("snapshot");val loaded=TaskRuntime.load(TaskRuntimeState(),TaskProgram(id,"snapshot",listOf(SimAction.ExecuteMotion(command))))
        points.clear();indices[0]=2;modifiers.clear()
        val result=TaskRuntime.evaluate(TaskRuntime.start(loaded,id),mx.youteachtk.epsonrasimulator.runtime.io.IoState(),0)
        val task=result.taskState.tasks.getValue(id);assertEquals(task.failureMessage,TaskStatus.FINISHED,task.status)
        assertEquals(15.0,task.motionEnvironment.locals.getValue(1).translation.x,0.0)
    }
}
