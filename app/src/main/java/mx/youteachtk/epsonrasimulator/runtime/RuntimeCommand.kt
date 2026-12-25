package mx.youteachtk.epsonrasimulator.runtime

import mx.youteachtk.epsonrasimulator.domain.CartesianPose
import mx.youteachtk.epsonrasimulator.domain.TeachPoint
import mx.youteachtk.epsonrasimulator.runtime.io.DigitalIoAddress
import mx.youteachtk.epsonrasimulator.runtime.task.TaskId
import mx.youteachtk.epsonrasimulator.runtime.task.TaskProgram
import mx.youteachtk.epsonrasimulator.runtime.tool.FunctionalToolDefinition
import mx.youteachtk.epsonrasimulator.runtime.tool.ToolRuntimeId
import mx.youteachtk.epsonrasimulator.runtime.workcell.SignalBinding
import mx.youteachtk.epsonrasimulator.runtime.workcell.WorkcellEntity
import mx.youteachtk.epsonrasimulator.runtime.workcell.WorkcellEntityId

sealed interface RuntimeCommand {
    data object RemoveTrainingCell : RuntimeCommand
    data class ConfigureTrainingCell(val config: mx.youteachtk.epsonrasimulator.runtime.training.TrainingCellConfig) : RuntimeCommand
    data class SelectRobot(val robotId: String) : RuntimeCommand
    data class SetJointValue(val index: Int, val value: Double) : RuntimeCommand
    data class SetJointState(val values: List<Double>) : RuntimeCommand
    data object ResetJoints : RuntimeCommand
    /** Clear only the manual rejection notice; never resume a program or move geometry. */
    data object AcknowledgeManualCollision : RuntimeCommand
    data class SaveTeachPoint(val point: TeachPoint) : RuntimeCommand
    data class RemoveTeachPoint(val name: String) : RuntimeCommand
    data class SetConnectionMode(val mode: ConnectionMode) : RuntimeCommand

    data object StartClock : RuntimeCommand
    data object PauseClock : RuntimeCommand
    data object ResetClock : RuntimeCommand
    data class SetClockSpeedScale(val value: Double) : RuntimeCommand
    data class AdvanceSimulation(val deltaMillis: Long) : RuntimeCommand

    data class SetDigitalInput(
        val address: DigitalIoAddress,
        val value: Boolean
    ) : RuntimeCommand

    data class SetDigitalOutput(
        val address: DigitalIoAddress,
        val value: Boolean
    ) : RuntimeCommand

    data class SetInputLabel(
        val address: DigitalIoAddress,
        val label: String?
    ) : RuntimeCommand

    data class SetOutputLabel(
        val address: DigitalIoAddress,
        val label: String?
    ) : RuntimeCommand

    data class SetUserSequence(val sequence: mx.youteachtk.epsonrasimulator.runtime.training.UserTrainingSequence) : RuntimeCommand
    data object LoadUserSequenceExample : RuntimeCommand
    data object StartUserSequence : RuntimeCommand
    data class StartCartesianJog(val targets: List<mx.youteachtk.epsonrasimulator.domain.JointState>) : RuntimeCommand
    data object GoHome : RuntimeCommand
    data class SetGripperOpening(val mm: Double, val closed: Boolean? = null) : RuntimeCommand

    data class LoadTask(val program: TaskProgram, val globals:mx.youteachtk.epsonrasimulator.runtime.data.SpelVariableStore?=null, val globalProjectId:String?=null, val preserved:mx.youteachtk.epsonrasimulator.runtime.data.SpelVariableStore?=null) : RuntimeCommand
    /** Replace only the exact completed task held by its owner, never an active task. */
    data class ReloadTerminalTask(val expected: TaskProgram, val replacement: TaskProgram, val globals:mx.youteachtk.epsonrasimulator.runtime.data.SpelVariableStore?=null, val globalProjectId:String?=null, val preserved:mx.youteachtk.epsonrasimulator.runtime.data.SpelVariableStore?=null) : RuntimeCommand
    data class StartTask(val id: TaskId) : RuntimeCommand
    data class PauseTask(val id: TaskId) : RuntimeCommand
    data class ResumeTask(val id: TaskId) : RuntimeCommand
    data class HaltTask(val id: TaskId) : RuntimeCommand
    data class StepTask(val id: TaskId) : RuntimeCommand
    data class StopTask(val id: TaskId) : RuntimeCommand

    data class SetTaskBreakpoint(
        val id: TaskId,
        val instructionIndex: Int,
        val enabled: Boolean = true
    ) : RuntimeCommand

    data class UpsertWorkcellEntity(
        val entity: WorkcellEntity
    ) : RuntimeCommand

    data object RefillSchoolFuses : RuntimeCommand

    data class RemoveWorkcellEntity(
        val id: WorkcellEntityId
    ) : RuntimeCommand

    data class SetWorkcellEntityPose(
        val id: WorkcellEntityId,
        val pose: CartesianPose
    ) : RuntimeCommand

    data class SetSignalBindings(
        val bindings: List<SignalBinding>
    ) : RuntimeCommand

    data class RegisterFunctionalTool(
        val definition: FunctionalToolDefinition
    ) : RuntimeCommand

    data class SelectFunctionalTool(
        val id: ToolRuntimeId
    ) : RuntimeCommand

    data class SetToolMountPose(
        val pose: CartesianPose
    ) : RuntimeCommand
}
