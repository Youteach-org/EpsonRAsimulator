package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.runtime.*
import mx.youteachtk.epsonrasimulator.runtime.task.*
import mx.youteachtk.epsonrasimulator.runtime.io.IoRuntime
import org.junit.Assert.*
import org.junit.Test

class EpsonPointAccessTest {
    private fun run(body:String):SharedRuntime {
        return runSource("Function main\n$body\nFend")
    }
    private fun runSource(source:String):SharedRuntime {
        val files=EpsonProjectFileStore();val owner=Any()
        check(files.acquire(owner));check(files.commit(owner,"main.prg",source.toByteArray()));files.release(owner)
        val r=AppRuntimeFactory.createDefault(mountSchoolGripper=true).runtime
        val c=EpsonSourceProgramController(r,files)
        assertTrue(c.lastOpenError,c.open());assertTrue(c.start(owner,"main"))
        repeat(1000) {r.dispatch(RuntimeCommand.AdvanceSimulation(100))}
        return r
    }
    private fun finished(r:SharedRuntime):TaskMotionEnvironment {
        val t=r.state.taskState.tasks.values.single()
        assertEquals(t.failureMessage,TaskStatus.FINISHED,t.status)
        return t.motionEnvironment
    }
    @Test fun coordinateReadsAndWritesKeepAxisOrderLocalAndWinding() {
        val r=run("""
            Integer n
            n=7
            P7=XY(1,2,3,4,5,6)/2/J4F1/J6F2
            CX(P(n))=CX(P7)+10
            CY(P7)=CY(P7)+20
            CZ(P7)=CZ(P7)+30
            CU(P7)=CU(P7)+40
            CV(P7)=CV(P7)+50
            CW(P7)=CW(P7)+60
            P8=XY(CX(P7),CY(P7),CZ(P7),CU(P7),CV(P7),CW(P7))
            Out 9,59
        """.trimIndent())
        val e=finished(r);val p=e.points.getValue(7)
        listOf(11.0,22.0,33.0,44.0,55.0,66.0).forEachIndexed {i,v->
            assertEquals(v,TaskPointExpression.coordinates(p.pose)[i],0.0)
            assertEquals(v,TaskPointExpression.coordinates(e.points.getValue(8).pose)[i],0.0)
        }
        assertEquals(2,p.local);assertEquals(1,p.configuration.j4);assertEquals(2,p.configuration.j6)
        assertEquals(59,IoRuntime.outputByte(r.state.ioState,9))
    }
    @Test fun distanceIgnoresOrientationAndHandlesPointExpressions() {
        val r=run("P1=XY(10,20,30,80,20,10)\nP2=XY(13,24,42,-80,-20,-10)\nOut 9,Dist(P1,P2)\nOut 10,Dist(P1,P1+X(3)+Y(4))")
        finished(r);assertEquals(13,IoRuntime.outputByte(r.state.ioState,9));assertEquals(5,IoRuntime.outputByte(r.state.ioState,10))
    }
    @Test fun existenceDeletionAndClearObserveCurrentPointMemory() {
        val r=run("""
            Integer first,last
            first=1
            last=3
            Local 2,XY(10,20,30,0)
            TLSet 1,XY(0,0,10,0,0,0)
            P1=XY(1,2,3,0)
            P3=XY(4,5,6,0)
            P4=XY(7,8,9,0)
            Out 9,-PDef(P(first))*10-PDef(3)
            PDel first,last
            Out 10,PDef(P1)+PDef(P3)-PDef(P4)
            PDel 999
            ClearPoints
            Out 11,-PDef(P4)
            Out 12,-LocalDef(2)
        """.trimIndent())
        val e=finished(r);assertTrue(e.points.isEmpty());assertTrue(e.locals.containsKey(2));assertTrue(e.tools.containsKey(1))
        assertEquals(11,IoRuntime.outputByte(r.state.ioState,9));assertEquals(1,IoRuntime.outputByte(r.state.ioState,10))
        assertEquals(0,IoRuntime.outputByte(r.state.ioState,11));assertEquals(1,IoRuntime.outputByte(r.state.ioState,12))
    }
    @Test fun hereCoordinateAndDistanceQueriesReadCompletedMotion() {
        val r=run("Go JA(20,-20,35,20,-25,-15)\nP0=Here\nMove P0+X(3)+Y(4)\nP1=XY(CX(Here),CY(Here),CZ(Here),CU(Here),CV(Here),CW(Here))\nIf Abs(Dist(P0,Here)-5)<0.01 Then\nOut 9,59\nEndIf\nP2=Here")
        val e=finished(r);assertEquals(59,IoRuntime.outputByte(r.state.ioState,9))
        TaskPointExpression.coordinates(e.points.getValue(1).pose).zip(TaskPointExpression.coordinates(e.points.getValue(2).pose)).forEach {(a,b)->assertEquals(a,b,1e-6)}
        assertNull(r.state.collisionStop)
    }
    @Test fun invalidCoordinateOrRangeWriteDoesNotChangePriorPoints() {
        for(bad in listOf("CX(P1)=2001","CU(P1)=361","PDel 3,1","PDel -1,0")) {
            val r=run("P1=XY(10,20,30,0)\nP3=XY(40,50,60,0)\n$bad\nOut 9,59")
            val t=r.state.taskState.tasks.values.single();assertEquals(bad,TaskStatus.ABORTED,t.status)
            assertEquals(setOf(1,3),t.motionEnvironment.points.keys);assertEquals(10.0,t.motionEnvironment.points.getValue(1).pose.x,0.0)
            assertEquals(0,IoRuntime.outputByte(r.state.ioState,9))
        }
    }
    @Test fun deletedCoordinateReadStopsBeforeLaterOutput() {
        val r=run("P1=XY(1,2,3,0)\nPDel 1\nOut 9,CX(P1)\nOut 10,59")
        val t=r.state.taskState.tasks.values.single();assertEquals(TaskStatus.ABORTED,t.status);assertTrue(t.motionEnvironment.points.isEmpty())
        assertEquals(0,IoRuntime.outputByte(r.state.ioState,9));assertEquals(0,IoRuntime.outputByte(r.state.ioState,10))
    }
    @Test fun rawCoordinatesDoNotNeedLocalButDistanceConvertsBothOperands() {
        val r=run("Local 1,XY(100,200,300,90)\nP1=XY(10,20,30,0)/1\nP2=XY(80,210,330,0)\nOut 9,Dist(P1,P2)\nOut 10,CX(P1)\nOut 11,CX(P1@0)\nP3=XY(12,3,4,0)/14\nCX(P3)=17\nOut 12,CX(P3)\nOut 13,Dist(P3,P3)")
        val t=r.state.taskState.tasks.values.single();assertEquals(TaskStatus.ABORTED,t.status)
        assertEquals(0,IoRuntime.outputByte(r.state.ioState,9));assertEquals(10,IoRuntime.outputByte(r.state.ioState,10))
        assertEquals(80,IoRuntime.outputByte(r.state.ioState,11));assertEquals(17,IoRuntime.outputByte(r.state.ioState,12))
    }
    @Test fun pointAccessTruncatesFractionalSelectorsAndEqualDeletionIsInclusive() {
        val r=run("P0=XY(9,8,7,0)\nP1=XY(1,2,3,0)\nCX(P(1.9))=11\nOut 9,CX(P(1.9))\nOut 10,CX(P(-0.9))\nOut 11,-PDef(P(1.9))\nPDel 1.9,1.9\nOut 12,PDef(P1)\nPDel -0.9\nOut 13,PDef(P0)")
        val e=finished(r);assertTrue(e.points.isEmpty())
        assertEquals(11,IoRuntime.outputByte(r.state.ioState,9));assertEquals(9,IoRuntime.outputByte(r.state.ioState,10));assertEquals(1,IoRuntime.outputByte(r.state.ioState,11))
        assertEquals(0,IoRuntime.outputByte(r.state.ioState,12));assertEquals(0,IoRuntime.outputByte(r.state.ioState,13))
    }
    @Test fun upperRangeFailureRetainsNativePartialDeletionAndStopsLaterEffects() {
        val r=run("P998=XY(1,2,3,0)\nP999=XY(4,5,6,0)\nPDel 999,1000\nOut 9,59")
        val t=r.state.taskState.tasks.values.single();assertEquals(TaskStatus.ABORTED,t.status)
        assertEquals(setOf(998),t.motionEnvironment.points.keys);assertEquals(0,IoRuntime.outputByte(r.state.ioState,9))
    }
    @Test fun undefinedSetterCannotCreatePointAndInvalidRhsCannotChangeExistingPoint() {
        for(bad in listOf("CX(P2)=1","CX(P1)=1/0")) {
            val r=run("P1=XY(10,20,30,0)\n$bad\nOut 9,59")
            val t=r.state.taskState.tasks.values.single();assertEquals(TaskStatus.ABORTED,t.status)
            assertEquals(setOf(1),t.motionEnvironment.points.keys);assertEquals(10.0,t.motionEnvironment.points.getValue(1).pose.x,0.0)
            assertEquals(0,IoRuntime.outputByte(r.state.ioState,9))
        }
    }
    @Test fun nestedPointQueryAndCallsEvaluateOnceInSourceOrder() {
        val r=runSource("""
            Global Integer calls
            Function main
              P1=XY(1,2,3,0)
              CX(P(Choose()))=CX(P1)+Bump()
              Out 9,calls
              Out 10,CX(P1)
            Fend
            Function Choose As Integer
              calls=calls+1
              Choose=1
            Fend
            Function Bump As Integer
              calls=calls+1
              CX(P1)=90
              Bump=5
            Fend
        """.trimIndent())
        finished(r);assertEquals(2,IoRuntime.outputByte(r.state.ioState,9));assertEquals(6,IoRuntime.outputByte(r.state.ioState,10))
    }
    @Test fun pointQueriesRejectMalformedSyntaxBeforeStartingAnyTask() {
        for(body in listOf("Out 9,CX(1)","CX(1)=2","Out 9,Dist(1,2)","Out 9,PDef(1+1)","Out 9,PDef(1.9)","CX(Here)=2","CX(P1+X(1))=2","ClearPoints 1","PDel P1","Out 9,Dist(Here)","Integer n\nn=1\nOut 9,PDef(n)")) {
            val files=EpsonProjectFileStore();val owner=Any();check(files.acquire(owner));check(files.commit(owner,"main.prg",("Function main\n$body\nFend").toByteArray()));files.release(owner)
            val r=AppRuntimeFactory.createDefault().runtime;val c=EpsonSourceProgramController(r,files)
            assertFalse(body,c.open());assertTrue(r.state.taskState.tasks.isEmpty())
        }
    }
    @Test fun scientificIntegralLiteralPdefMatchesNativeLexer() {
        val r=run("P1=XY(1,2,3,0)\nOut 9,-PDef(1e0)")
        finished(r);assertEquals(1,IoRuntime.outputByte(r.state.ioState,9))
    }
    @Test fun measuredSpiralInspectionCompletesWithReturnPoseAndClearedPoints() {
        val file=sequenceOf(java.io.File("../tools/protocol/examples/UsbMeasuredSpiralInspection.prg"),java.io.File("tools/protocol/examples/UsbMeasuredSpiralInspection.prg")).first {it.isFile}
        val r=runSource(file.readText());val e=finished(r)
        assertEquals(59,IoRuntime.outputByte(r.state.ioState,9));assertEquals(4,IoRuntime.outputByte(r.state.ioState,10));assertEquals(0,IoRuntime.outputByte(r.state.ioState,11))
        assertTrue(e.points.isEmpty());assertNull(r.state.collisionStop);assertNull(r.state.motionOwner)
        listOf(25.0,-25.0,40.0,40.0,-30.0,-25.0).forEachIndexed {i,q->assertEquals(q,r.state.jointState[i],0.01)}
    }
}
