package mx.youteachtk.epsonrasimulator.runtime.workcell

import mx.youteachtk.epsonrasimulator.domain.CartesianPose
import mx.youteachtk.epsonrasimulator.kinematics.*
import mx.youteachtk.epsonrasimulator.runtime.training.*
import mx.youteachtk.epsonrasimulator.runtime.tool.*
import mx.youteachtk.epsonrasimulator.runtime.io.IoState
import org.junit.Assert.*
import org.junit.Test

class WorldBoxGeometryTest {
    @Test fun trainingGeometryRetainsFullSupportsAndTcpRelativeFingers() {
        val definition = TrainingCellFactory.build(TrainingCellConfig())
        val workcell = WorkcellState(order = definition.entities.map { it.id }, entities = definition.entities.associateBy { it.id },
            bindings = definition.bindings)
        val tools = ToolRuntime.select(ToolRuntime.register(ToolRuntimeState(), definition.tool), definition.tool.id)
            .copy(mountPose = CartesianPose(100.0, 200.0, 300.0, rz = 90.0))
        val boxes = WorkcellGeometry.boxes(workcell, tools).associateBy { it.id }
        assertEquals(6, boxes.size)
        for (id in listOf(TrainingCellFactory.SOURCE_SENSOR_ID, TrainingCellFactory.DESTINATION_SENSOR_ID)) {
            assertNotNull(workcell.entities.getValue(id).sensor)
            assertNull(workcell.entities.getValue(id).collision)
            assertNull(workcell.entities.getValue(id).render)
            assertFalse(boxes.containsKey(id.value))
            assertEquals(Vector3(12.0, 12.0, 12.0), workcell.entities.getValue(id).sensor!!.detectionBox.halfExtents)
        }
        val initialIo = WorkcellRuntime.evaluateSensors(workcell, IoState()).ioState
        assertEquals(true, initialIo.inputs[TrainingCellFactory.SOURCE_INPUT])
        assertEquals(false, initialIo.inputs[TrainingCellFactory.DESTINATION_INPUT])
        val part = workcell.entities.getValue(TrainingCellFactory.PART_ID)
        val placed = workcell.copy(entities = workcell.entities + (part.id to part.copy(
            pose = workcell.entities.getValue(TrainingCellFactory.DESTINATION_SENSOR_ID).pose)))
        val placedIo = WorkcellRuntime.evaluateSensors(placed, initialIo).ioState
        assertEquals(false, placedIo.inputs[TrainingCellFactory.SOURCE_INPUT])
        assertEquals(true, placedIo.inputs[TrainingCellFactory.DESTINATION_INPUT])
        assertEquals(Vector3(60.0, 60.0, 10.0), boxes.getValue("training-source").sizeMm)
        assertEquals(Vector3(60.0, 60.0, 10.0), boxes.getValue("training-destination").sizeMm)
        assertEquals(Vector3(20.0, 20.0, 20.0), boxes.getValue("training-part").sizeMm)
        val finger = boxes.getValue("tool:training-gripper:finger:0")
        assertEquals(Vector3(8.0, 20.0, 30.0), finger.sizeMm)
        // TCP is 35 mm along flange -Z, finger offset rotates into world -Y.
        assertEquals(100.0, finger.transform.translation.x, 1e-9)
        assertEquals(200.0 - (definition.config.openWidthMm / 2 + 4), finger.transform.translation.y, 1e-9)
        assertEquals(265.0, finger.transform.translation.z, 1e-9)
        val palm = boxes.getValue("tool:training-gripper:palm")
        assertEquals(290.0, palm.transform.translation.z, 1e-9)
    }
}
