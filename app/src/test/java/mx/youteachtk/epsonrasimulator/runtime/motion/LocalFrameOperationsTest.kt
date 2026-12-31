package mx.youteachtk.epsonrasimulator.runtime.motion

import mx.youteachtk.epsonrasimulator.domain.CartesianPose
import mx.youteachtk.epsonrasimulator.kinematics.Matrix4
import mx.youteachtk.epsonrasimulator.kinematics.SimulationPoseTransforms
import mx.youteachtk.epsonrasimulator.kinematics.Vector3
import mx.youteachtk.epsonrasimulator.runtime.task.TaskMotionEnvironment
import mx.youteachtk.epsonrasimulator.runtime.task.TaskMotionPoint
import mx.youteachtk.epsonrasimulator.runtime.task.TaskPointConfiguration
import org.junit.Assert.*
import org.junit.Test

class LocalFrameOperationsTest {
    private fun pose(x: Double, y: Double, z: Double = 0.0, u: Double = 0.0,
                     v: Double = 0.0, w: Double = 0.0) = CartesianPose(x, y, z, w, v, u)

    private fun assertPosition(expected: Vector3, actual: Vector3) {
        assertEquals(expected.x, actual.x, 1e-8)
        assertEquals(expected.y, actual.y, 1e-8)
        assertEquals(expected.z, actual.z, 1e-8)
    }

    @Test fun administrationDefinesReadsAndUndefinesOnlyTheRequestedFrame() {
        val original = TaskMotionEnvironment(speedPercent = 37)
        val first = LocalFrameOperations.define(original, 1,
            SimulationPoseTransforms.fromPose(pose(100.0, 200.0, 30.0, 90.0)))
        val both = LocalFrameOperations.define(first, 15,
            SimulationPoseTransforms.fromPose(pose(-20.0, 50.0, 15.0, -30.0, 20.0, 10.0)))
        val point = LocalFrameOperations.point(both, 1)
        assertEquals(0, point.local)
        assertPosition(Vector3(100.0, 200.0, 30.0), Vector3(point.pose.x, point.pose.y, point.pose.z))
        assertEquals(90.0, point.pose.rz, 1e-8)
        val cleared = LocalFrameOperations.clear(both, 1)
        assertFalse(cleared.locals.containsKey(1))
        assertTrue(cleared.locals.getValue(0).approximatelyEquals(Matrix4.identity()))
        assertTrue(cleared.locals.getValue(15).approximatelyEquals(both.locals.getValue(15)))
        assertEquals(37, cleared.speedPercent)
        assertEquals(setOf(0), original.locals.keys)
        assertEquals(setOf(0, 1, 15), both.locals.keys)
        assertThrows(IllegalArgumentException::class.java) { LocalFrameOperations.point(cleared, 1) }
    }

    @Test fun administrationTruncatesNumericIndicesButRejectsBaseAndOutOfRangeValues() {
        assertEquals(1, LocalFrameOperations.checkedIndex(1.0))
        assertEquals(15, LocalFrameOperations.checkedIndex(15.0))
        assertEquals(1, LocalFrameOperations.checkedIndex(1.5))
        assertEquals(15, LocalFrameOperations.checkedIndex(15.9))
        for (number in listOf(0.0, 0.999, 16.0, -1.0, Double.NaN,
            Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY)) {
            assertThrows(IllegalArgumentException::class.java) { LocalFrameOperations.checkedIndex(number) }
        }
        for (number in listOf(-1, 0, 16, Int.MAX_VALUE)) {
            assertThrows(IllegalArgumentException::class.java) {
                LocalFrameOperations.define(TaskMotionEnvironment(), number, Matrix4.identity())
            }
            assertThrows(IllegalArgumentException::class.java) {
                LocalFrameOperations.point(TaskMotionEnvironment(), number)
            }
            assertThrows(IllegalArgumentException::class.java) {
                LocalFrameOperations.clear(TaskMotionEnvironment(), number)
            }
        }
    }

    @Test fun clearingAnUndefinedLocalIsIdempotent() {
        val environment = TaskMotionEnvironment()
        assertEquals(environment, LocalFrameOperations.clear(environment, 14))
    }

    @Test fun directDefinitionRetainsLocalMetadataForThePointFunction() {
        val supplied = TaskMotionPoint(pose(10.0, 20.0, 30.0, 200.0, 22.0, 33.0),
            local = 2, configuration = TaskPointConfiguration(2, 2, 2, 2, 3))
        val environment = LocalFrameOperations.define(TaskMotionEnvironment(), 7, supplied)
        val expected = supplied.copy(configuration = TaskPointConfiguration.NATIVE_XY, undefinedMask = 0)
        assertEquals(expected, LocalFrameOperations.point(environment, 7))
        assertEquals(expected, environment.localDefinitions[7])
        val physical = LocalFrameOperations.toBase(environment, TaskMotionPoint(pose(0.0, 0.0), 7))
        assertPosition(Vector3(10.0, 20.0, 30.0), Vector3(physical.x, physical.y, physical.z))
        val cleared = LocalFrameOperations.clear(environment, 7)
        assertFalse(cleared.localDefinitions.containsKey(7))
    }

    @Test fun baseUUsesTheSelectedPairsOrientationDifferenceWithoutChangingItsGeometry() {
        val local1 = pose(10.0, 20.0, 30.0, 40.0)
        val base1 = pose(100.0, 200.0, 60.0, 70.0)
        val local2 = pose(110.0, 20.0, 50.0, 80.0)
        val base2 = pose(100.0, 350.0, 110.0, 100.0)
        val cases = listOf(
            LocalFrameOperations.PairAlignment.MIDPOINT to 25.0,
            LocalFrameOperations.PairAlignment.LEFT to 30.0,
            LocalFrameOperations.PairAlignment.RIGHT to 20.0)
        for ((alignment, expectedOffset) in cases) {
            val offset = LocalFrameOperations.uOffsetFromPairs(local1, base1, local2, base2, alignment)
            assertEquals(expectedOffset, offset, 0.0)
        }
        assertEquals(0.0, LocalFrameOperations.uOffsetFromPairs(
            pose(0.0, 0.0), pose(0.0, 0.0, u = 170.0),
            pose(100.0, 0.0), pose(100.0, 0.0, u = -170.0)), 0.0)
        val geometry = LocalFrameOperations.fromPairs(local1, base1, local2, base2)
        val environment = LocalFrameOperations.define(TaskMotionEnvironment(), 6, geometry, uOffset = 25.0)
        assertEquals(90.0, LocalFrameOperations.point(environment, 6).pose.rz, 1e-8)
        val actual = LocalFrameOperations.toBase(environment, TaskMotionPoint(local1, 6))
        assertPosition(Vector3(100.0, 225.0, 75.0), Vector3(actual.x, actual.y, actual.z))
        assertEquals(65.0, actual.rz, 1e-8)
        val restored = LocalFrameOperations.fromBase(environment, actual, 6)
        assertPosition(Vector3(10.0, 20.0, 30.0), Vector3(restored.x, restored.y, restored.z))
        assertEquals(40.0, restored.rz, 1e-8)
    }

    @Test fun redefiningOrClearingAFrameRemovesItsPreviousBaseUCorrection() {
        val geometry = SimulationPoseTransforms.fromPose(pose(100.0, 200.0, 30.0, 90.0))
        val corrected = LocalFrameOperations.define(TaskMotionEnvironment(), 1, geometry, uOffset = 25.0)
        val redefined = LocalFrameOperations.define(corrected, 1, geometry)
        assertFalse(redefined.localUOffsets.containsKey(1))
        assertEquals(130.0, LocalFrameOperations.toBase(redefined,
            TaskMotionPoint(pose(10.0, 20.0, 30.0, 40.0), 1)).rz, 1e-8)
        val cleared = LocalFrameOperations.clear(corrected, 1)
        assertFalse(cleared.localUOffsets.containsKey(1))
        assertFalse(cleared.localDefinitions.containsKey(1))
        assertFalse(cleared.locals.containsKey(1))
    }

    @Test fun baseUCorrectionOnlyAppliesToPlanarInputOrientations() {
        val geometry = SimulationPoseTransforms.fromPose(pose(120.0, 215.0, 45.0, 90.0))
        val environment = LocalFrameOperations.define(TaskMotionEnvironment(), 6, geometry, uOffset = 25.0)
        val physical = LocalFrameOperations.toBase(environment,
            TaskMotionPoint(pose(10.0, 20.0, 30.0, 40.0, 20.0, 30.0), 6))
        assertEquals(130.0, physical.rz, 1e-8)
        assertEquals(20.0, physical.ry, 1e-8)
        assertEquals(30.0, physical.rx, 1e-8)
        val local = LocalFrameOperations.fromBase(environment,
            pose(100.0, 225.0, 75.0, 65.0, 20.0, 30.0), 6)
        assertEquals(-25.0, local.rz, 1e-8)
        assertEquals(20.0, local.ry, 1e-8)
        assertEquals(30.0, local.rx, 1e-8)
    }

    @Test fun planarBaseUConversionPreservesUnnormalizedNativeUValues() {
        val offset = LocalFrameOperations.uOffsetFromPairs(
            pose(0.0, 0.0, u = 170.0), pose(0.0, 0.0, u = -170.0),
            pose(100.0, 0.0, u = 170.0), pose(100.0, 0.0, u = -170.0))
        assertEquals(-340.0, offset, 0.0)
        val environment = LocalFrameOperations.define(TaskMotionEnvironment(), 6, Matrix4.identity(), uOffset = offset)
        assertEquals(-340.0, LocalFrameOperations.toBase(environment,
            TaskMotionPoint(pose(0.0, 0.0), 6)).rz, 0.0)
        assertEquals(340.0, LocalFrameOperations.fromBase(environment, pose(0.0, 0.0), 6).rz, 0.0)
        val inBase = LocalFrameOperations.toBase(environment, TaskMotionPoint(pose(0.0, 0.0), 6))
        assertEquals(-340.0, LocalFrameOperations.fromBase(environment, inBase, 0).rz, 0.0)
    }

    @Test fun conversionAllowsBaseFrameButRejectsUndefinedOrInvalidFrames() {
        val environment = TaskMotionEnvironment()
        val original = pose(10.0, 20.0, 30.0, 40.0, 50.0, 60.0)
        assertTrue(SimulationPoseTransforms.fromPose(original).approximatelyEquals(
            SimulationPoseTransforms.fromPose(LocalFrameOperations.toBase(environment, TaskMotionPoint(original)))))
        assertTrue(SimulationPoseTransforms.fromPose(original).approximatelyEquals(
            SimulationPoseTransforms.fromPose(LocalFrameOperations.fromBase(environment, original, 0))))
        for (local in listOf(-1, 1, 15, 16)) {
            assertThrows(IllegalArgumentException::class.java) {
                LocalFrameOperations.toBase(environment, TaskMotionPoint(original, local))
            }
            assertThrows(IllegalArgumentException::class.java) {
                LocalFrameOperations.fromBase(environment, original, local)
            }
        }
    }

    @Test fun baseURejectsNonfiniteOrientationCorrections() {
        for (bad in listOf(Double.NaN, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY)) {
            assertThrows(IllegalArgumentException::class.java) {
                LocalFrameOperations.define(TaskMotionEnvironment(), 1, Matrix4.identity(), uOffset = bad)
            }
            assertThrows(IllegalArgumentException::class.java) {
                LocalFrameOperations.uOffsetFromPairs(pose(0.0, 0.0, u = bad), pose(0.0, 0.0),
                    pose(100.0, 0.0), pose(100.0, 0.0))
            }
        }
    }

    @Test fun definitionRejectsNonfiniteAndUnsupportedTranslation() {
        for (value in listOf(Double.NaN, Double.POSITIVE_INFINITY, -2000.001, 2000.001)) {
            assertThrows(IllegalArgumentException::class.java) {
                LocalFrameOperations.define(TaskMotionEnvironment(), 1,
                    Matrix4.translation(Vector3(value, 0.0, 0.0)))
            }
        }
        for (value in listOf(-2000.0, 2000.0)) {
            val result = LocalFrameOperations.define(TaskMotionEnvironment(), 1,
                Matrix4.translation(Vector3(value, 0.0, 0.0)))
            assertEquals(value, LocalFrameOperations.point(result, 1).pose.x, 0.0)
        }
    }

    @Test fun twoPairsAlignMidpointsWithoutScalingWhenDistancesDiffer() {
        val frame = LocalFrameOperations.fromPairs(
            pose(10.0, 20.0, 5.0, 140.0), pose(100.0, 200.0, 40.0, -70.0),
            pose(110.0, 20.0, 15.0, -30.0), pose(100.0, 350.0, 70.0, 60.0))
        assertPosition(Vector3(120.0, 215.0, 45.0), frame.translation)
        assertPosition(Vector3(100.0, 275.0, 55.0), frame.transformPoint(Vector3(60.0, 20.0, 10.0)))
        assertPosition(Vector3(100.0, 225.0, 50.0), frame.transformPoint(Vector3(10.0, 20.0, 5.0)))
        assertEquals(90.0, SimulationPoseTransforms.toPose(frame).rz, 1e-8)
    }

    @Test fun twoPairsLeftAndRightAlignmentIncludeTheSelectedZOffset() {
        val left = LocalFrameOperations.fromPairs(
            pose(10.0, 20.0, 5.0), pose(100.0, 200.0, 40.0),
            pose(110.0, 20.0, 15.0), pose(100.0, 350.0, 70.0),
            LocalFrameOperations.PairAlignment.LEFT)
        val right = LocalFrameOperations.fromPairs(
            pose(10.0, 20.0, 5.0), pose(100.0, 200.0, 40.0),
            pose(110.0, 20.0, 15.0), pose(100.0, 350.0, 70.0),
            LocalFrameOperations.PairAlignment.RIGHT)
        assertPosition(Vector3(120.0, 190.0, 35.0), left.translation)
        assertPosition(Vector3(100.0, 200.0, 40.0), left.transformPoint(Vector3(10.0, 20.0, 5.0)))
        assertPosition(Vector3(120.0, 240.0, 55.0), right.translation)
        assertPosition(Vector3(100.0, 350.0, 70.0), right.transformPoint(Vector3(110.0, 20.0, 15.0)))
    }

    @Test fun twoPairsMeasureRotationRelativeToTheLocalPairDirection() {
        val frame = LocalFrameOperations.fromPairs(
            pose(0.0, 0.0), pose(100.0, 200.0),
            pose(0.0, 100.0), pose(200.0, 200.0))
        assertPosition(Vector3(150.0, 190.0, 0.0), frame.transformPoint(Vector3(10.0, 50.0, 0.0)))
        assertEquals(-90.0, SimulationPoseTransforms.toPose(frame).rz, 1e-8)
    }

    @Test fun twoPairsRejectAnUndefinedXYDirectionInEitherCoordinateSystem() {
        val origin = pose(0.0, 0.0)
        val alongX = pose(100.0, 0.0)
        val sameXY = pose(0.0, 0.0, 100.0)
        assertThrows(IllegalArgumentException::class.java) {
            LocalFrameOperations.fromPairs(origin, origin, sameXY, alongX)
        }
        assertThrows(IllegalArgumentException::class.java) {
            LocalFrameOperations.fromPairs(origin, origin, alongX, sameXY)
        }
    }

    @Test fun threePointsBuildARightHanded3DFrameAndIgnorePointOrientations() {
        for (alignment in LocalFrameOperations.AxisAlignment.entries) {
            val frame = LocalFrameOperations.fromAxes(
                pose(10.0, 20.0, 30.0, 95.0, -70.0, 140.0),
                pose(10.0, 120.0, 30.0, -50.0, 80.0, 20.0),
                pose(10.0, 20.0, 130.0, 15.0, -45.0, -25.0), alignment)
            assertPosition(Vector3(10.0, 20.0, 30.0), frame.translation)
            assertPosition(Vector3(17.0, 25.0, 36.0), frame.transformPoint(Vector3(5.0, 6.0, 7.0)))
            assertTrue((frame.inverseRigid() * frame).approximatelyEquals(Matrix4.identity()))
        }
    }

    @Test fun nonorthogonalAxesFollowTheSelectedNativeAlignment() {
        val origin = pose(10.0, 20.0, 30.0)
        val x = pose(110.0, 20.0, 30.0)
        val y = pose(80.0, 120.0, 130.0)
        val xAligned = SimulationPoseTransforms.toPose(LocalFrameOperations.fromAxes(origin, x, y))
        assertEquals(0.0, xAligned.rz, 1e-8)
        assertEquals(0.0, xAligned.ry, 1e-8)
        assertEquals(45.0, xAligned.rx, 1e-8)
        val yAligned = SimulationPoseTransforms.toPose(LocalFrameOperations.fromAxes(
            origin, x, y, LocalFrameOperations.AxisAlignment.Y))
        // Independent native virtual reference, displayed to three decimal places.
        assertEquals(-19.290, yAligned.rz, 0.001)
        assertEquals(18.281, yAligned.ry, 0.001)
        assertEquals(41.867, yAligned.rx, 0.001)
    }

    @Test fun threePointsRejectZeroLengthAndCollinearAxes() {
        val origin = pose(10.0, 20.0, 30.0)
        val x = pose(110.0, 20.0, 30.0)
        val y = pose(10.0, 120.0, 30.0)
        for (alignment in LocalFrameOperations.AxisAlignment.entries) {
            for ((axisX, axisY) in listOf(origin to y, x to origin, x to x,
                x to pose(-90.0, 20.0, 30.0))) {
                assertThrows(IllegalArgumentException::class.java) {
                    LocalFrameOperations.fromAxes(origin, axisX, axisY, alignment)
                }
            }
        }
    }

    @Test fun calibrationsRejectNonfiniteCoordinatesAndUnsupportedInputBounds() {
        val origin = pose(0.0, 0.0)
        val x = pose(100.0, 0.0)
        val y = pose(0.0, 100.0)
        for (invalid in listOf(pose(Double.NaN, 0.0), pose(0.0, Double.NEGATIVE_INFINITY),
            pose(0.0, 0.0, 2000.001), pose(-2000.001, 0.0))) {
            assertThrows(IllegalArgumentException::class.java) {
                LocalFrameOperations.fromPairs(invalid, origin, x, x)
            }
            assertThrows(IllegalArgumentException::class.java) {
                LocalFrameOperations.fromPairs(origin, invalid, x, x)
            }
            assertThrows(IllegalArgumentException::class.java) {
                LocalFrameOperations.fromPairs(origin, origin, invalid, x)
            }
            assertThrows(IllegalArgumentException::class.java) {
                LocalFrameOperations.fromPairs(origin, origin, x, invalid)
            }
            assertThrows(IllegalArgumentException::class.java) {
                LocalFrameOperations.fromAxes(origin, invalid, y)
            }
            assertThrows(IllegalArgumentException::class.java) {
                LocalFrameOperations.fromAxes(invalid, x, y)
            }
            assertThrows(IllegalArgumentException::class.java) {
                LocalFrameOperations.fromAxes(origin, x, invalid)
            }
        }
    }

    @Test fun calibrationRejectsAnOriginOutsideTheSupportedRangeAfterSolving() {
        assertThrows(IllegalArgumentException::class.java) {
            LocalFrameOperations.fromPairs(pose(-2000.0, 0.0), pose(1900.0, 0.0),
                pose(-1900.0, 0.0), pose(2000.0, 0.0))
        }
    }
}
