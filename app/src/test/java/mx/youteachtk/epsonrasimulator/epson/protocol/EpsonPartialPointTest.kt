package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.runtime.*
import mx.youteachtk.epsonrasimulator.runtime.io.IoRuntime
import mx.youteachtk.epsonrasimulator.runtime.task.*
import org.junit.Assert.*
import org.junit.Test

class EpsonPartialPointTest {
    private data class Result(val runtime: SharedRuntime, val task: SimTaskState, val files: EpsonProjectFileStore)

    private fun run(body: String): Result {
        val files = EpsonProjectFileStore()
        val owner = Any()
        check(files.acquire(owner))
        check(files.commit(owner, "main.prg", "Function main\n$body\nFend".toByteArray()))
        files.release(owner)
        val runtime = AppRuntimeFactory.createDefault(mountSchoolGripper = true).runtime
        val controller = EpsonSourceProgramController(runtime, files)
        assertTrue(controller.lastOpenError, controller.open())
        assertTrue(controller.start(owner, "main"))
        repeat(1000) { runtime.dispatch(RuntimeCommand.AdvanceSimulation(100)) }
        return Result(runtime, runtime.state.taskState.tasks.values.single(), files)
    }

    @Test fun eachCoordinateCanBeTaughtAndReadWhileOtherComponentsRemainUndefined() {
        val axes = listOf("X", "Y", "Z", "U", "V", "W")
        for ((index, axis) in axes.withIndex()) {
            val result = run("PLabel 7,\"Inspect\"\nC$axis(P7)=23\nOut 9,C$axis(Inspect)\nOut 10,-PDef(P7)\nOut 11,C${axes[(index + 1) % axes.size]}(P7)\nOut 12,62")
            assertEquals(axis, 23, IoRuntime.outputByte(result.runtime.state.ioState, 9))
            assertEquals(axis, 1, IoRuntime.outputByte(result.runtime.state.ioState, 10))
            assertEquals(axis, TaskStatus.ABORTED, result.task.status)
            assertEquals(axis, 0, IoRuntime.outputByte(result.runtime.state.ioState, 12))
            val point = result.task.motionEnvironment.points.getValue(7)
            assertEquals("Inspect", point.label)
            assertFalse(point.coordinatesDefined)
            assertFalse(point.configuration.isSpecified)
        }
    }

    @Test fun sixIndependentCoordinateAssignmentsProduceACompletePoseWithoutInventingFlags() {
        val result = run("""
            PLabel 7,"Inspect"
            CX(P7)=11
            CY(P7)=22
            CZ(P7)=33
            CU(P7)=44
            CV(P7)=55
            CW(P7)=66
            Out 9,CX(P7)+CY(P7)+CZ(P7)
            Out 10,CU(P7)+CV(P7)+CW(P7)
        """.trimIndent())
        assertEquals(result.task.failureMessage, TaskStatus.FINISHED, result.task.status)
        assertEquals(66, IoRuntime.outputByte(result.runtime.state.ioState, 9))
        assertEquals(165, IoRuntime.outputByte(result.runtime.state.ioState, 10))
        val point = result.task.motionEnvironment.points.getValue(7)
        assertTrue(point.coordinatesDefined)
        assertFalse(point.configuration.isSpecified)
        assertEquals(listOf(11.0, 22.0, 33.0, 44.0, 55.0, 66.0), TaskPointExpression.coordinates(point.pose))
    }

    @Test fun saveAndReloadKeepTheTaughtCoordinateAndUndefinedSiblings() {
        val result = run("PLabel 7,\"Inspect\"\nCX(P7)=23\nSavePoints \"partial\"\nCX(P7)=99\nClearPoints\nLoadPoints \"partial\"\nOut 9,CX(P7)\nOut 10,PNumber(\"Inspect\")\nOut 11,CY(P7)")
        assertEquals(23, IoRuntime.outputByte(result.runtime.state.ioState, 9))
        assertEquals(7, IoRuntime.outputByte(result.runtime.state.ioState, 10))
        assertEquals(TaskStatus.ABORTED, result.task.status)
        assertEquals(23.0, result.task.motionEnvironment.points.getValue(7).pose.x, 0.0)
        assertFalse(result.task.motionEnvironment.points.getValue(7).coordinatesDefined)
        assertFalse(EpsonPointTable.parse(result.files.snapshot().getValue("partial.pts")).getValue(7).coordinatesDefined)
    }

    @Test fun invalidCoordinateValueRetainsEarlierPartialDefinition() {
        for (bad in listOf("CY(P7)=2001", "CU(P7)=361", "CX(P7)=1/0")) {
            val result = run("PLabel 7,\"Inspect\"\nCX(P7)=23\n$bad\nOut 9,62")
            assertEquals(bad, TaskStatus.ABORTED, result.task.status)
            assertEquals(bad, 23.0, result.task.motionEnvironment.points.getValue(7).pose.x, 0.0)
            assertFalse(result.task.motionEnvironment.points.getValue(7).coordinatesDefined)
            assertEquals(0, IoRuntime.outputByte(result.runtime.state.ioState, 9))
        }
    }

    @Test fun partialPointCannotMoveAfterReadingItsOneDefinedCoordinate() {
        val result = run("PLabel 7,\"Inspect\"\nCX(P7)=23\nOut 9,CX(P7)\nGo P7\nOut 10,62")
        assertEquals(23, IoRuntime.outputByte(result.runtime.state.ioState, 9))
        assertEquals(TaskStatus.ABORTED, result.task.status)
        assertEquals(0, IoRuntime.outputByte(result.runtime.state.ioState, 10))
        assertNull(result.runtime.state.motion)
    }

    @Test fun partialCopiesAndDefinedAxisAdjustmentsPreserveOtherDefinitionsAndLabels() {
        val result = run("PLabel 7,\"Source\"\nPLabel 8,\"Destination\"\nCX(P7)=5\nP8=P7\nP9=P7:X(12)\nP10=P7+X(2)\nOut 9,CX(P8)+CX(P9)+CX(P10)\nP11=P7+Y(2)")
        assertEquals(24, IoRuntime.outputByte(result.runtime.state.ioState, 9))
        assertEquals(TaskStatus.ABORTED, result.task.status)
        assertFalse(result.task.motionEnvironment.points.containsKey(11))
        assertEquals("Destination", result.task.motionEnvironment.points.getValue(8).label)
        for (number in 7..10) assertEquals(262142, result.task.motionEnvironment.points.getValue(number).undefinedMask)
    }

    @Test fun postureModifiersAndWindingStatementsDefineOnlyTheirOwnFlags() {
        val result = run("PLabel 7,\"Inspect\"\nCX(P7)=5\nP8=P7/L\nP9=P7/B\nP10=P7/F\nP11=P7/R/A/NF/J4F0/J6F0\nSavePoints \"flags\"")
        assertEquals(result.task.failureMessage, TaskStatus.FINISHED, result.task.status)
        val points = result.task.motionEnvironment.points
        assertEquals(261630, points.getValue(8).undefinedMask)
        assertEquals(261118, points.getValue(9).undefinedMask)
        assertEquals(260094, points.getValue(10).undefinedMask)
        assertEquals(246270, points.getValue(11).undefinedMask)
        assertEquals(TaskPointConfiguration(hand = 2), points.getValue(8).configuration)
        assertEquals(TaskPointConfiguration(elbow = 2), points.getValue(9).configuration)
        assertEquals(TaskPointConfiguration(wrist = 2), points.getValue(10).configuration)
        assertEquals(TaskPointConfiguration.NATIVE_XY, points.getValue(11).configuration)
        val saved = EpsonPointTable.parse(result.files.snapshot().getValue("flags.pts"))
        for (number in 7..11) assertEquals(points.getValue(number).undefinedMask, saved.getValue(number).undefinedMask)

        val winding = run("PLabel 7,\"Inspect\"\nCX(P7)=11\nCY(P7)=22\nCZ(P7)=33\nCU(P7)=44\nCV(P7)=55\nCW(P7)=66\nJ4Flag P7,1\nJ6Flag P7,-1\nOut 9,J4Flag(P7)\nOut 10,J6Flag(P7)\nSavePoints \"winding\"")
        assertEquals(winding.task.failureMessage, TaskStatus.FINISHED, winding.task.status)
        assertEquals(249792, winding.task.motionEnvironment.points.getValue(7).undefinedMask)
        assertEquals(1, IoRuntime.outputByte(winding.runtime.state.ioState, 9))
        assertEquals(0, IoRuntime.outputByte(winding.runtime.state.ioState, 10))
    }

    @Test fun distanceRequiresOnlyXYZAndStillValidatesTheLocal() {
        val result = run("PLabel 7,\"Inspect\"\nCX(P7)=4\nCY(P7)=6\nCZ(P7)=15\nOut 9,Dist(P7,XY(1,2,3,0))\nOut 10,CU(P7)")
        assertEquals(13, IoRuntime.outputByte(result.runtime.state.ioState, 9))
        assertEquals(TaskStatus.ABORTED, result.task.status)
        assertEquals(262136, result.task.motionEnvironment.points.getValue(7).undefinedMask)
    }

    @Test fun absoluteCoordinateModifierDefinesAnUndefinedComponent() {
        val result = run("PLabel 7,\"Inspect\"\nCX(P7)=11\nP8=P7:Y(12)\nOut 9,CX(P8)+CY(P8)\nSavePoints \"absolute\"")
        assertEquals(result.task.failureMessage, TaskStatus.FINISHED, result.task.status)
        assertEquals(23, IoRuntime.outputByte(result.runtime.state.ioState, 9))
        assertEquals(262140, result.task.motionEnvironment.points.getValue(8).undefinedMask)
        assertEquals(262142, result.task.motionEnvironment.points.getValue(7).undefinedMask)
    }

    @Test fun pointArithmeticAppliesOnlyDefinedRightComponentsAndRequiresThoseOnTheLeft() {
        val result = run("PLabel 7,\"Inspect\"\nCX(P7)=11\nP8=P7+P7\nP9=XY(1,2,3,4,5,6)+P7\nP10=XY(1,2,3,4,5,6)-P7\nOut 9,CX(P8)+CX(P9)\nP11=P7+XY(1,2,3,0)")
        assertEquals(34, IoRuntime.outputByte(result.runtime.state.ioState, 9))
        assertEquals(TaskStatus.ABORTED, result.task.status)
        assertEquals(262142, result.task.motionEnvironment.points.getValue(8).undefinedMask)
        assertEquals(listOf(12.0, 2.0, 3.0, 4.0, 5.0, 6.0), TaskPointExpression.coordinates(result.task.motionEnvironment.points.getValue(9).pose))
        assertEquals(listOf(-10.0, 2.0, 3.0, 4.0, 5.0, 6.0), TaskPointExpression.coordinates(result.task.motionEnvironment.points.getValue(10).pose))
        assertFalse(result.task.motionEnvironment.points.containsKey(11))
    }

    @Test fun partialLocalConversionPreservesMaskAndOnlyStoresDefinedOutputComponents() {
        val result = run("PLabel 1,\"XOnly\"\nCX(P1)=11\nPLabel 2,\"YOnly\"\nCY(P2)=22\nPLabel 4,\"UOnly\"\nCU(P4)=44\nP20=P1:Y(12)\nLocal 2,XY(10,20,30,90,0,0)\nP21=P1@0\nP22=P1/3\nP43=P1@2\nP44=P4@2\nP45=P2@2\nP46=P20@2\nSavePoints \"converted\"")
        assertEquals(result.task.failureMessage, TaskStatus.FINISHED, result.task.status)
        val points = result.task.motionEnvironment.points
        assertEquals(262142, points.getValue(21).undefinedMask)
        assertEquals(262142, points.getValue(22).undefinedMask)
        assertEquals(3, points.getValue(22).local)
        assertEquals(listOf(-20.0, 0.0, 0.0, 0.0, 0.0, 0.0), TaskPointExpression.coordinates(points.getValue(43).pose).map { kotlin.math.round(it * 1e6) / 1e6 })
        assertEquals(262142, points.getValue(43).undefinedMask)
        assertEquals(-46.0, points.getValue(44).pose.rz, 1e-6)
        assertEquals(262135, points.getValue(44).undefinedMask)
        assertEquals(10.0, points.getValue(45).pose.y, 1e-6)
        assertEquals(262141, points.getValue(45).undefinedMask)
        assertEquals(-8.0, points.getValue(46).pose.x, 1e-6)
        assertEquals(-1.0, points.getValue(46).pose.y, 1e-6)
        assertEquals(262140, points.getValue(46).undefinedMask)
    }

    @Test fun leastJointMotionDefinesItsReturnedFlagsAndNativeMaskBeforeSaving() {
        val result = run("Go JA(20,-20,35,20,-25,-15)\nP0=Here\nPLabel 7,\"Inspect\"\nCX(P7)=CX(P0)\nCY(P7)=CY(P0)\nCZ(P7)=CZ(P0)\nCU(P7)=CU(P0)\nCV(P7)=CV(P0)\nCW(P7)=CW(P0)\nP8=LJM(P7,P0)\nOut 9,J4Flag(P8)\nSavePoints \"leastjoint\"")
        assertEquals(result.task.failureMessage, TaskStatus.FINISHED, result.task.status)
        val point = result.task.motionEnvironment.points.getValue(8)
        assertEquals(0, point.undefinedMask)
        assertEquals(TaskPointConfiguration.NATIVE_XY, point.configuration)
        assertEquals(0, EpsonPointTable.parse(result.files.snapshot().getValue("leastjoint.pts")).getValue(8).undefinedMask)
    }

    @Test fun localValueDefinesItsReturnedFlagsAndNativeMaskBeforeSaving() {
        val result = run("PLabel 7,\"Inspect\"\nCX(P7)=11\nCY(P7)=22\nCZ(P7)=33\nCU(P7)=44\nCV(P7)=55\nCW(P7)=66\nLocal 1,P7\nP8=Local(1)\nOut 9,J4Flag(P8)\nSavePoints \"localvalue\"")
        assertEquals(result.task.failureMessage, TaskStatus.FINISHED, result.task.status)
        val point = result.task.motionEnvironment.points.getValue(8)
        assertEquals(0, point.undefinedMask)
        assertEquals(TaskPointConfiguration.NATIVE_XY, point.configuration)
        assertEquals(0, EpsonPointTable.parse(result.files.snapshot().getValue("localvalue.pts")).getValue(8).undefinedMask)
    }
}
