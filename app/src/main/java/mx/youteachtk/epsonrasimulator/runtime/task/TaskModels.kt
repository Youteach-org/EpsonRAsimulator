package mx.youteachtk.epsonrasimulator.runtime.task

import mx.youteachtk.epsonrasimulator.programming.SourceRange
import mx.youteachtk.epsonrasimulator.domain.JointState
import mx.youteachtk.epsonrasimulator.runtime.tool.ToolRuntimeId
import mx.youteachtk.epsonrasimulator.runtime.io.DigitalIoAddress
import mx.youteachtk.epsonrasimulator.runtime.io.IoState

@JvmInline
value class TaskId(val value: String) {
    init {
        require(value.isNotBlank()) {
            "Task id must not be blank"
        }
    }
}

enum class TaskStatus {
    READY,
    RUNNING,
    WAITING,
    PAUSED,
    HALTED,
    FINISHED,
    ABORTED
}

data class DebugSourceLocation(
    val programName: String,
    val functionName: String? = null,
    val range: SourceRange? = null
)

sealed interface SimAction {
    val sourceRange: SourceRange?

    data class EnterLocalFrame(val scope:String,val declarations:List<mx.youteachtk.epsonrasimulator.runtime.data.SpelVariableDeclaration>,val scalarCount:Int,override val sourceRange:SourceRange?=null):SimAction {
        init {require(scope.length in 1..130 && scalarCount in 0..2000)}
    }
    data class LeaveLocalFrame(val scope:String,override val sourceRange:SourceRange?=null):SimAction
    data class AssignArray(val target:TaskArrayReference,val indices:List<TaskNumericExpression>,val expression:TaskNumericExpression,override val sourceRange:SourceRange?=null):SimAction {
        init {TaskNumericExpression.StoredElement(target,indices).validate();expression.validate()}
    }
    data class AssignText(val target:TaskArrayReference,val expression:TaskStringExpression,override val sourceRange:SourceRange?=null):SimAction {
        init {require(target.name.endsWith('$'));expression.validate()}
    }
    data class ResizeArray(val target:TaskArrayReference,val bounds:List<TaskNumericExpression>,val preserve:Boolean,override val sourceRange:SourceRange?=null):SimAction {
        init {require(bounds.size in 1..3);bounds.forEach {it.validate()}}
    }

    data class ExecuteMotion(val command: TaskMotionCommand,override val sourceRange: SourceRange? = null): SimAction

    data class JumpTo(val targetIndex: Int, override val sourceRange: SourceRange? = null): SimAction
    data class BranchTo(val condition: DigitalInputCondition, val falseTargetIndex: Int,
        override val sourceRange: SourceRange? = null): SimAction {
        init { condition.validate() }
    }

    data class AssignGlobal(val name:String,val indices:List<TaskNumericExpression>,val expression:TaskNumericExpression,
        override val sourceRange:SourceRange?=null):SimAction {
        init {TaskNumericExpression.GlobalElement(name,indices).validate();expression.validate()}
    }

    data class AssignNumeric(
        val name: String,
        val type: TaskNumericType,
        val expression: TaskNumericExpression,
        val initializesLocal: Boolean = false,
        override val sourceRange: SourceRange? = null
    ): SimAction {
        init { require(name.length in 1..130);expression.validate() }
    }

    /** Read the input at execution time; false skips forward over the true arm. */
    data class BranchInput(
        val address: DigitalIoAddress,
        val expected: Boolean,
        val skipCount: Int,
        override val sourceRange: SourceRange? = null
    ) : SimAction

    data class BranchCondition(
        val condition: DigitalInputCondition,
        val skipCount: Int,
        override val sourceRange: SourceRange? = null
    ) : SimAction {
        init { condition.validate() }
    }

    data class Jump(
        val skipCount: Int,
        override val sourceRange: SourceRange? = null
    ) : SimAction

    data class WaitForGripper(
        val toolId: ToolRuntimeId,
        val closed: Boolean,
        override val sourceRange: SourceRange? = null,
        val openingMm: Double? = null
    ) : SimAction

    /** Local joint interpolation; not a SPEL+ Go/Move instruction. */
    data class MoveJoints(
        val target: JointState,
        val durationMillis: Long,
        override val sourceRange: SourceRange? = null,
        val cartesianContinuation: Boolean = false,
        val timing: mx.youteachtk.epsonrasimulator.runtime.motion.MotionProfileSlice? = null
    ) : SimAction

    data class WaitForInput(
        val address: DigitalIoAddress,
        val expected: Boolean = true,
        override val sourceRange: SourceRange? = null
    ) : SimAction

    data class SetOutput(
        val address: DigitalIoAddress,
        val value: Boolean,
        override val sourceRange: SourceRange? = null
    ) : SimAction

    /** Atomic eight-bit output write, evaluated against the pre-write snapshot. */
    data class SetOutputByte(
        val port: Int,
        val expression: TaskNumericExpression,
        override val sourceRange: SourceRange? = null
    ) : SimAction {
        init {
            require(port in 0..511) { "Output byte port outside 0..511" }
            expression.validate()
        }
    }

    data class Delay(
        val durationMillis: Long,
        override val sourceRange: SourceRange? = null
    ) : SimAction {
        init {
            require(durationMillis >= 0L) {
                "Delay duration must be non-negative"
            }
        }
    }
}

sealed interface TaskAction {
    data class SetOutput(
        val index: Int,
        val value: Boolean
    ) : TaskAction

    data class WaitForInput(
        val index: Int,
        val expected: Boolean = true
    ) : TaskAction

    data class WaitDuration(
        val durationMillis: Long
    ) : TaskAction {
        init {
            require(durationMillis >= 0L) {
                "Wait duration must be non-negative"
            }
        }
    }
}

data class TaskInstruction(
    val action: TaskAction,
    val location: DebugSourceLocation? = null
)

data class TaskProgram(
    val id: TaskId,
    val displayName: String,
    val actions: List<SimAction>,
    val sourceName: String? = null,
    val functionName: String? = null,
    val legacyLocations: List<DebugSourceLocation?> =
        List(actions.size) { null },
    val initialMotionEnvironment: TaskMotionEnvironment = TaskMotionEnvironment.DEFAULT
) {
    init {
        require(displayName.isNotBlank()) {
            "Program display name must not be blank"
        }
        require(legacyLocations.size == actions.size) {
            "Legacy debug locations must align with actions"
        }
        actions.forEachIndexed { index, action ->
            val target = when(action) {
                is SimAction.JumpTo -> action.targetIndex
                is SimAction.BranchTo -> action.falseTargetIndex
                else -> null
            }
            if(target != null) require(target in 0..actions.size) { "Branch target outside program" }
            val skip = when (action) {
                is SimAction.BranchInput -> action.skipCount
                is SimAction.BranchCondition -> action.skipCount
                is SimAction.Jump -> action.skipCount
                else -> null
            }
            if (skip != null) require(skip >= 0 && skip <= actions.size - index - 1) {
                "Branch must target a later action or the end of the program"
            }
        }
    }

    constructor(
        name: String,
        instructions: List<TaskInstruction>
    ) : this(
        id = TaskId(name),
        displayName = name,
        actions = instructions.map { instruction ->
            instruction.action.toSimAction(
                instruction.location?.range
            )
        },
        sourceName = name,
        functionName = null,
        legacyLocations = instructions.map { it.location }
    )

    val name: String
        get() = displayName

    val instructions: List<TaskInstruction>
        get() = actions.mapIndexed { index, action ->
            TaskInstruction(
                action = action.toLegacyTaskAction(),
                location = legacyLocations[index]
            )
        }
}

sealed interface TaskWaitingReason {
    data class Gripper(val toolId: ToolRuntimeId, val closed: Boolean) : TaskWaitingReason
    data object Motion : TaskWaitingReason
    data class Input(
        val address: DigitalIoAddress,
        val expected: Boolean
    ) : TaskWaitingReason

    data class Delay(
        val deadlineMillis: Long
    ) : TaskWaitingReason {
        init {
            require(deadlineMillis >= 0L) {
                "Delay deadline must be non-negative"
            }
        }
    }
}

data class SimTaskState(
    val program: TaskProgram,
    val status: TaskStatus = TaskStatus.READY,
    val actionIndex: Int = 0,
    val waitingReason: TaskWaitingReason? = null,
    val delayDeadlineMillis: Long? = null,
    val breakpoints: Set<Int> = emptySet(),
    val statusBeforePause: TaskStatus? = null,
    val suppressBreakpointOnce: Int? = null,
    val numericValues: Map<String,Double> = emptyMap(),
    val localFrames:Map<String,TaskLocalFrame> = emptyMap(),
    val failureMessage: String? = null,
    val motionEnvironment: TaskMotionEnvironment = program.initialMotionEnvironment,
    val pendingMotionPlan: List<SimAction.MoveJoints>? = null,
    val pendingMotionSegment: Int = 0
) {
    init {
        require(pendingMotionPlan==null && pendingMotionSegment==0 ||
            pendingMotionPlan!=null && pendingMotionPlan.size in 1..4096 && pendingMotionSegment in pendingMotionPlan.indices)
        require(actionIndex in 0..program.actions.size) {
            "Task action index outside program"
        }
        require(breakpoints.all { it in program.actions.indices }) {
            "Breakpoint outside program"
        }
        require(delayDeadlineMillis == null || delayDeadlineMillis >= 0L) {
            "Delay deadline must be non-negative"
        }
        require(statusBeforePause != TaskStatus.PAUSED) {
            "Paused task cannot record PAUSED as its prior status"
        }
    }
}

data class TaskRuntimeState(
    val order: List<TaskId> = emptyList(),
    val tasks: Map<TaskId, SimTaskState> = emptyMap(),
    val globalVariables:mx.youteachtk.epsonrasimulator.runtime.data.SpelVariableStore=mx.youteachtk.epsonrasimulator.runtime.data.SpelVariableStore.EMPTY_GLOBAL,
    val preservedVariables:mx.youteachtk.epsonrasimulator.runtime.data.SpelVariableStore=mx.youteachtk.epsonrasimulator.runtime.data.SpelVariableStore.EMPTY_PRESERVED,
    val globalProjectId:String?=null
) {
    init {
        require(order.distinct().size == order.size) {
            "Task order must not contain duplicates"
        }
        require(order.all(tasks::containsKey)) {
            "Task order references a missing task"
        }
        require(tasks.keys.all(order::contains)) {
            "Task map contains a task missing from order"
        }
        require(tasks.all { (id, task) -> id == task.program.id }) {
            "Task map key must match program task id"
        }
    }
}

data class TaskEvaluationResult(
    val taskState: TaskRuntimeState,
    val ioState: IoState
)

sealed interface TaskWaitReason {
    data class Input(
        val index: Int,
        val expected: Boolean
    ) : TaskWaitReason

    data class UntilTime(
        val targetTimeMillis: Long
    ) : TaskWaitReason
}

data class TaskSnapshot(
    val id: TaskId,
    val programName: String,
    val status: TaskStatus,
    val instructionIndex: Int,
    val currentLocation: DebugSourceLocation?,
    val waitReason: TaskWaitReason?,
    val breakpoints: Set<Int>
)

private fun TaskAction.toSimAction(
    sourceRange: SourceRange?
): SimAction =
    when (this) {
        is TaskAction.SetOutput ->
            SimAction.SetOutput(
                address = DigitalIoAddress(index),
                value = value,
                sourceRange = sourceRange
            )

        is TaskAction.WaitForInput ->
            SimAction.WaitForInput(
                address = DigitalIoAddress(index),
                expected = expected,
                sourceRange = sourceRange
            )

        is TaskAction.WaitDuration ->
            SimAction.Delay(
                durationMillis = durationMillis,
                sourceRange = sourceRange
            )
    }

private fun SimAction.toLegacyTaskAction(): TaskAction =
    when (this) {
        is SimAction.ExecuteMotion -> throw IllegalArgumentException("Runtime motion requires the canonical coordinator")
        is SimAction.JumpTo, is SimAction.BranchTo -> throw IllegalArgumentException("Canonical control flow has no legacy equivalent")
        is SimAction.SetOutputByte, is SimAction.MoveJoints, is SimAction.WaitForGripper, is SimAction.BranchInput, is SimAction.BranchCondition, is SimAction.Jump, is SimAction.EnterLocalFrame, is SimAction.LeaveLocalFrame, is SimAction.AssignText, is SimAction.AssignArray, is SimAction.ResizeArray, is SimAction.AssignGlobal, is SimAction.AssignNumeric -> throw IllegalArgumentException("Canonical actions have no legacy SPEL+ equivalent")
        is SimAction.SetOutput ->
            TaskAction.SetOutput(
                index = address.value,
                value = value
            )

        is SimAction.WaitForInput ->
            TaskAction.WaitForInput(
                index = address.value,
                expected = expected
            )

        is SimAction.Delay ->
            TaskAction.WaitDuration(durationMillis)
    }
