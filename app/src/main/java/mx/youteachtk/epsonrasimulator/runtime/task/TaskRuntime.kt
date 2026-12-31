package mx.youteachtk.epsonrasimulator.runtime.task

import mx.youteachtk.epsonrasimulator.runtime.data.*

import mx.youteachtk.epsonrasimulator.runtime.clock.SimulationClock
import mx.youteachtk.epsonrasimulator.domain.JointState
import mx.youteachtk.epsonrasimulator.runtime.io.IoRuntime
import mx.youteachtk.epsonrasimulator.runtime.io.IoState

class TaskRuntime(
    private val clock: SimulationClock,
    private val io: IoRuntime
) {
    private data class TaskRecord(
        val id: TaskId,
        val program: TaskProgram,
        var status: TaskStatus,
        var instructionIndex: Int = 0,
        var waitReason: TaskWaitReason? = null,
        val breakpoints: MutableSet<Int>,
        var suppressBreakpointOnce: Int? = null
    )

    private val tasks = linkedMapOf<TaskId, TaskRecord>()

    fun start(
        id: TaskId,
        program: TaskProgram,
        breakpoints: Set<Int> = emptySet()
    ): TaskSnapshot {
        require(program.actions.none { it is SimAction.ExecuteMotion || it is SimAction.JumpTo || it is SimAction.BranchTo || it is SimAction.SetOutputByte || it is SimAction.MoveJoints || it is SimAction.WaitForGripper || it is SimAction.BranchInput || it is SimAction.BranchCondition || it is SimAction.Jump || it is SimAction.EnterLocalFrame || it is SimAction.LeaveLocalFrame || it is SimAction.AssignText || it is SimAction.AssignArray || it is SimAction.ResizeArray || it is SimAction.AssignGlobal || it is SimAction.AssignNumeric }) {
            "Training motion requires the canonical simulation coordinator"
        }
        require(id !in tasks) {
            "Task id already exists: ${id.value}"
        }
        require(breakpoints.all { it in program.instructions.indices }) {
            "Breakpoint outside program"
        }

        val task = TaskRecord(
            id = id,
            program = program,
            status = TaskStatus.RUNNING,
            breakpoints = breakpoints.toMutableSet()
        )
        tasks[id] = task
        runUntilBlocked(task)
        return snapshot(id)
    }

    fun snapshot(id: TaskId): TaskSnapshot {
        val task = requireTask(id)
        return TaskSnapshot(
            id = task.id,
            programName = task.program.name,
            status = task.status,
            instructionIndex = task.instructionIndex,
            currentLocation = task.program.instructions
                .getOrNull(task.instructionIndex)
                ?.location,
            waitReason = task.waitReason,
            breakpoints = task.breakpoints.toSet()
        )
    }

    fun setBreakpoint(
        id: TaskId,
        instructionIndex: Int,
        enabled: Boolean = true
    ): TaskSnapshot {
        val task = requireTask(id)
        require(instructionIndex in task.program.instructions.indices) {
            "Breakpoint outside program"
        }

        if (enabled) {
            task.breakpoints += instructionIndex
        } else {
            task.breakpoints -= instructionIndex
        }
        return snapshot(id)
    }

    fun pause(id: TaskId): TaskSnapshot {
        val task = requireTask(id)
        require(!task.status.isTerminal()) {
            "Cannot pause terminal task: ${id.value}"
        }
        task.status = TaskStatus.PAUSED
        return snapshot(id)
    }

    fun resume(id: TaskId): TaskSnapshot {
        val task = requireTask(id)
        require(!task.status.isTerminal()) {
            "Cannot resume terminal task: ${id.value}"
        }

        task.status = TaskStatus.RUNNING
        if (task.instructionIndex in task.breakpoints) {
            task.suppressBreakpointOnce = task.instructionIndex
        }
        runUntilBlocked(task)
        return snapshot(id)
    }

    fun step(id: TaskId): TaskSnapshot {
        val task = requireTask(id)
        require(!task.status.isTerminal()) {
            "Cannot step terminal task: ${id.value}"
        }

        task.status = TaskStatus.RUNNING
        executeCurrent(task)

        if (task.status == TaskStatus.RUNNING) {
            task.status =
                if (task.instructionIndex >= task.program.instructions.size) {
                    TaskStatus.FINISHED
                } else {
                    TaskStatus.PAUSED
                }
        }
        return snapshot(id)
    }

    fun refresh(id: TaskId): TaskSnapshot {
        val task = requireTask(id)
        if (task.status != TaskStatus.WAITING) {
            return snapshot(id)
        }

        task.status = TaskStatus.RUNNING
        executeCurrent(task)
        if (task.status == TaskStatus.RUNNING) {
            runUntilBlocked(task)
        }
        return snapshot(id)
    }

    fun stop(id: TaskId): TaskSnapshot {
        val task = requireTask(id)
        if (!task.status.isTerminal()) {
            task.status = TaskStatus.ABORTED
            task.waitReason = null
        }
        return snapshot(id)
    }

    private fun runUntilBlocked(task: TaskRecord) {
        while (task.status == TaskStatus.RUNNING) {
            if (task.instructionIndex >= task.program.instructions.size) {
                task.status = TaskStatus.FINISHED
                return
            }

            val atBreakpoint = task.instructionIndex in task.breakpoints
            if (
                atBreakpoint &&
                task.suppressBreakpointOnce != task.instructionIndex
            ) {
                task.status = TaskStatus.HALTED
                return
            }

            if (task.suppressBreakpointOnce == task.instructionIndex) {
                task.suppressBreakpointOnce = null
            }

            executeCurrent(task)
        }
    }

    private fun executeCurrent(task: TaskRecord) {
        if (task.instructionIndex >= task.program.instructions.size) {
            task.status = TaskStatus.FINISHED
            return
        }

        when (
            val action =
                task.program.instructions[task.instructionIndex].action
        ) {
            is TaskAction.SetOutput -> {
                io.setOutput(action.index, action.value)
                task.waitReason = null
                task.instructionIndex += 1
            }

            is TaskAction.WaitForInput -> {
                if (io.readInput(action.index) == action.expected) {
                    task.waitReason = null
                    task.instructionIndex += 1
                } else {
                    task.waitReason = TaskWaitReason.Input(
                        index = action.index,
                        expected = action.expected
                    )
                    task.status = TaskStatus.WAITING
                }
            }

            is TaskAction.WaitDuration -> {
                val existingTarget =
                    (task.waitReason as? TaskWaitReason.UntilTime)
                        ?.targetTimeMillis

                val target = existingTarget ?: Math.addExact(
                    clock.state.timeMillis,
                    action.durationMillis
                )

                if (clock.state.timeMillis >= target) {
                    task.waitReason = null
                    task.instructionIndex += 1
                } else {
                    task.waitReason = TaskWaitReason.UntilTime(target)
                    task.status = TaskStatus.WAITING
                }
            }
        }
    }

    private fun requireTask(id: TaskId): TaskRecord =
        requireNotNull(tasks[id]) {
            "Unknown task: ${id.value}"
        }

    private fun TaskStatus.isTerminal(): Boolean =
        this == TaskStatus.FINISHED || this == TaskStatus.ABORTED

    companion object {
        private fun validateFrames(frames:Map<String,TaskLocalFrame>) {
            require(frames.values.sumOf {it.store.numericCellCount+it.scalarCount}<=2000 && frames.values.sumOf {it.store.stringCellCount}<=200) {"Active local frames exceed element budget"}
        }
        private class GlobalFrame(var store:SpelVariableStore,var preserved:SpelVariableStore)

        fun load(
            state: TaskRuntimeState,
            program: TaskProgram
        ): TaskRuntimeState {
            require(program.id !in state.tasks) {
                "Task id already exists: ${program.id.value}"
            }

            return state.copy(
                order = state.order + program.id,
                tasks = state.tasks + (
                    program.id to SimTaskState(program = program.copy(
                        actions = program.actions.map { action ->
                            when(action) {
                                is SimAction.MoveJoints -> action.copy(target=JointState(action.target.values.toList()))
                                is SimAction.ExecuteMotion -> action.copy(command=action.command.copy(operands=java.util.Collections.unmodifiableList(action.command.operands.map {it.snapshot()}),
                                    pointExpression=action.command.pointExpression?.snapshot(),pointArguments=java.util.Collections.unmodifiableList(action.command.pointArguments.map {it.snapshot()}),
                                    textArguments=java.util.Collections.unmodifiableList(action.command.textArguments.map {it.snapshot()})))
                                is SimAction.EnterLocalFrame -> action.copy(declarations=java.util.Collections.unmodifiableList(action.declarations.toList()))
                                is SimAction.AssignArray -> action.copy(indices=java.util.Collections.unmodifiableList(action.indices.map {it.snapshot()}),expression=action.expression.snapshot())
                                is SimAction.AssignText -> action.copy(expression=action.expression.snapshot())
                                is SimAction.ResizeArray -> action.copy(bounds=java.util.Collections.unmodifiableList(action.bounds.map {it.snapshot()}))
                                is SimAction.AssignGlobal -> action.copy(indices=java.util.Collections.unmodifiableList(action.indices.map {it.snapshot()}),expression=action.expression.snapshot())
                                is SimAction.AssignNumeric -> action.copy(expression=action.expression.snapshot())
                                is SimAction.SetOutputByte -> action.copy(expression=action.expression.snapshot())
                                is SimAction.BranchTo -> action.copy(condition=action.condition.snapshot())
                                is SimAction.BranchCondition -> action.copy(condition=action.condition.snapshot())
                                else -> action
                            }
                        },
                        legacyLocations = program.legacyLocations.toList(),
                        initialMotionEnvironment = program.initialMotionEnvironment.snapshot()
                    ))
                )
            )
        }

        fun start(
            state: TaskRuntimeState,
            id: TaskId
        ): TaskRuntimeState {
            val task = requireCanonicalTask(state, id)
            require(task.status == TaskStatus.READY) {
                "Task must be READY to start: ${id.value}"
            }

            return replaceCanonicalTask(
                state,
                id,
                task.copy(
                    status = TaskStatus.RUNNING,
                    waitingReason = null,
                    delayDeadlineMillis = null,
                    statusBeforePause = null,
                    numericValues = emptyMap(),
                    localFrames = emptyMap(),
                    failureMessage = null
                )
            )
        }

        fun evaluate(
            state: TaskRuntimeState,
            ioState: IoState,
            timeMillis: Long,
            budget: TaskExecutionBudget = TaskExecutionBudget()
        ): TaskEvaluationResult {
            require(timeMillis >= 0L) {
                "Simulation time must be non-negative"
            }

            val globals=GlobalFrame(state.globalVariables,state.preservedVariables)
            var nextState = state
            var nextIo = ioState

            state.order.forEach { id ->
                val task = nextState.tasks.getValue(id)
                val result = evaluateCanonicalTask(
                    task = task,
                    ioState = nextIo,
                    timeMillis = timeMillis,
                    budget = budget,
                    globals = globals
                )
                nextState = replaceCanonicalTask(
                    nextState,
                    id,
                    result.first
                )
                nextIo = result.second
            }

            return TaskEvaluationResult(
                taskState = nextState.copy(globalVariables=globals.store,preservedVariables=globals.preserved),
                ioState = nextIo
            )
        }

        fun pause(
            state: TaskRuntimeState,
            id: TaskId
        ): TaskRuntimeState {
            val task = requireCanonicalTask(state, id)
            require(
                task.status == TaskStatus.RUNNING ||
                    task.status == TaskStatus.WAITING
            ) {
                "Task must be RUNNING or WAITING to pause: ${id.value}"
            }

            return replaceCanonicalTask(
                state,
                id,
                task.copy(
                    status = TaskStatus.PAUSED,
                    statusBeforePause = task.status
                )
            )
        }

        fun resume(
            state: TaskRuntimeState,
            id: TaskId,
            ioState: IoState,
            timeMillis: Long
        ): TaskRuntimeState {
            require(timeMillis >= 0L) {
                "Simulation time must be non-negative"
            }
            val task = requireCanonicalTask(state, id)

            val resumed = when (task.status) {
                TaskStatus.PAUSED -> {
                    when (task.statusBeforePause) {
                        TaskStatus.WAITING -> {
                            if (
                                currentWaitIsSatisfied(
                                    task,
                                    ioState,
                                    timeMillis
                                )
                            ) {
                                task.copy(
                                    status = TaskStatus.RUNNING,
                                    waitingReason = null,
                                    statusBeforePause = null
                                )
                            } else {
                                task.copy(
                                    status = TaskStatus.WAITING,
                                    statusBeforePause = null
                                )
                            }
                        }

                        TaskStatus.RUNNING ->
                            task.copy(
                                status = TaskStatus.RUNNING,
                                statusBeforePause = null
                            )

                        else ->
                            throw IllegalArgumentException(
                                "Paused task has no resumable prior status: ${id.value}"
                            )
                    }
                }

                TaskStatus.HALTED ->
                    task.copy(
                        status = TaskStatus.RUNNING,
                        statusBeforePause = null,
                        suppressBreakpointOnce = task.actionIndex
                    )

                else ->
                    throw IllegalArgumentException(
                        "Task must be PAUSED or HALTED to resume: ${id.value}"
                    )
            }

            return replaceCanonicalTask(state, id, resumed)
        }

        fun halt(
            state: TaskRuntimeState,
            id: TaskId
        ): TaskRuntimeState {
            val task = requireCanonicalTask(state, id)
            require(
                task.status == TaskStatus.RUNNING ||
                    task.status == TaskStatus.WAITING
            ) {
                "Task must be RUNNING or WAITING to halt: ${id.value}"
            }

            return replaceCanonicalTask(
                state,
                id,
                task.copy(
                    status = TaskStatus.HALTED,
                    statusBeforePause = null
                )
            )
        }

        fun stop(
            state: TaskRuntimeState,
            id: TaskId
        ): TaskRuntimeState {
            val task = requireCanonicalTask(state, id)
            require(
                task.status == TaskStatus.READY ||
                    task.status == TaskStatus.RUNNING ||
                    task.status == TaskStatus.WAITING ||
                    task.status == TaskStatus.PAUSED ||
                    task.status == TaskStatus.HALTED
            ) {
                "Task is already terminal: ${id.value}"
            }

            return replaceCanonicalTask(
                state,
                id,
                task.copy(
                    status = TaskStatus.ABORTED,
                    localFrames=emptyMap(),
                    pendingMotionPlan = null, pendingMotionSegment = 0,
                    waitingReason = null,
                    delayDeadlineMillis = null,
                    statusBeforePause = null
                )
            )
        }

        fun setBreakpoint(
            state: TaskRuntimeState,
            id: TaskId,
            instructionIndex: Int,
            enabled: Boolean = true
        ): TaskRuntimeState {
            val task = requireCanonicalTask(state, id)
            require(instructionIndex in task.program.actions.indices) {
                "Breakpoint outside program"
            }

            val breakpoints =
                if (enabled) {
                    task.breakpoints + instructionIndex
                } else {
                    task.breakpoints - instructionIndex
                }

            return replaceCanonicalTask(
                state,
                id,
                task.copy(breakpoints = breakpoints)
            )
        }

        fun step(
            state: TaskRuntimeState,
            id: TaskId,
            ioState: IoState,
            timeMillis: Long
        ): TaskEvaluationResult {
            require(timeMillis >= 0L) {
                "Simulation time must be non-negative"
            }
            val task = requireCanonicalTask(state, id)
            require(
                task.status == TaskStatus.HALTED ||
                    task.status == TaskStatus.PAUSED
            ) {
                "Task must be HALTED or PAUSED to step: ${id.value}"
            }

            val prepared = task.copy(
                status = TaskStatus.RUNNING,
                statusBeforePause = null
            )
            val globals=GlobalFrame(state.globalVariables,state.preservedVariables)
            val (executed, nextIo) = executeCanonicalActionOnce(
                task = prepared,
                ioState = ioState,
                timeMillis = timeMillis,
                globals = globals
            )

            val finalTask = when {
                executed.status == TaskStatus.WAITING || executed.status == TaskStatus.ABORTED ->
                    executed

                executed.actionIndex >= executed.program.actions.size ->
                    executed.copy(
                        status = TaskStatus.FINISHED,
                    localFrames=emptyMap(),
                        waitingReason = null,
                        delayDeadlineMillis = null,
                        statusBeforePause = null
                    )

                else ->
                    executed.copy(
                        status = TaskStatus.HALTED,
                        statusBeforePause = null
                    )
            }

            return TaskEvaluationResult(
                taskState = replaceCanonicalTask(
                    state,
                    id,
                    finalTask
                ).copy(globalVariables=globals.store,preservedVariables=globals.preserved),
                ioState = nextIo
            )
        }

        private fun currentWaitIsSatisfied(
            task: SimTaskState,
            ioState: IoState,
            timeMillis: Long
        ): Boolean {
            val action =
                task.program.actions.getOrNull(task.actionIndex)
                    ?: return true

            return when (action) {
                is SimAction.ExecuteMotion -> !action.command.isMotion && !action.command.requiresPose
                is SimAction.MoveJoints, is SimAction.WaitForGripper -> false
                is SimAction.WaitForInput ->
                    IoRuntime.input(
                        ioState,
                        action.address
                    ) == action.expected

                is SimAction.Delay -> {
                    val deadline =
                        task.delayDeadlineMillis
                            ?: (task.waitingReason as? TaskWaitingReason.Delay)
                                ?.deadlineMillis
                    deadline != null && timeMillis >= deadline
                }

                is SimAction.JumpTo, is SimAction.BranchTo, is SimAction.SetOutputByte, is SimAction.SetOutput, is SimAction.BranchInput, is SimAction.BranchCondition, is SimAction.Jump, is SimAction.EnterLocalFrame, is SimAction.LeaveLocalFrame, is SimAction.AssignText, is SimAction.AssignArray, is SimAction.ResizeArray, is SimAction.AssignGlobal, is SimAction.AssignNumeric -> true
            }
        }

        private fun executeCanonicalActionOnce(
            task: SimTaskState,
            ioState: IoState,
            timeMillis: Long,
            globals:GlobalFrame
        ): Pair<SimTaskState, IoState> {
            if(task.motionEnvironment.pendingPointSave!=null) return task to ioState
            if (task.actionIndex >= task.program.actions.size) {
                return task.copy(
                    status = TaskStatus.FINISHED,
                    localFrames=emptyMap(),
                    waitingReason = null,
                    delayDeadlineMillis = null,
                    statusBeforePause = null
                ) to ioState
            }

            return try { when (
                val action = task.program.actions[task.actionIndex]
            ) {
                is SimAction.ExecuteMotion -> if(action.command.isMotion || action.command.requiresPose) {
                    task.copy(status=TaskStatus.WAITING,waitingReason=TaskWaitingReason.Motion,delayDeadlineMillis=null) to ioState
                } else {
                    if(action.command.isQuery) {
                        val values=action.command.operands.map {it.value(task.numericValues,ioState,globals.store,globals.preserved,task.localFrames)}
                        val texts=action.command.textArguments.map {it.value(task.motionEnvironment,task.numericValues,ioState,globals.store,globals.preserved,task.localFrames)}
                        val value=if(texts.isNotEmpty()) mx.youteachtk.epsonrasimulator.runtime.motion.TaskPointOperations.textQuery(task.motionEnvironment,action.command,texts)
                            else mx.youteachtk.epsonrasimulator.runtime.motion.TaskFrameOperations.query(task.motionEnvironment,action.command,values,null)
                        task.copy(status=TaskStatus.RUNNING,actionIndex=task.actionIndex+1,numericValues=task.numericValues+(requireNotNull(action.command.name) to value),waitingReason=null,delayDeadlineMillis=null) to ioState
                    } else {
                    val environment=mx.youteachtk.epsonrasimulator.runtime.motion.RuntimeMotionPlanner.configure(task.motionEnvironment,action.command,task.numericValues,ioState,globals.store,globals.preserved,task.localFrames)
                    task.copy(status=TaskStatus.RUNNING,actionIndex=task.actionIndex+1,motionEnvironment=environment,waitingReason=null,delayDeadlineMillis=null) to ioState
                    }
                }
                is SimAction.JumpTo -> task.copy(status=TaskStatus.RUNNING, actionIndex=action.targetIndex, waitingReason=null,delayDeadlineMillis=null) to ioState
                is SimAction.BranchTo -> task.copy(status=TaskStatus.RUNNING, actionIndex=if(action.condition.matches(ioState,task.numericValues,globals.store,globals.preserved,task.localFrames)) task.actionIndex+1 else action.falseTargetIndex,waitingReason=null,delayDeadlineMillis=null) to ioState
                is SimAction.EnterLocalFrame -> {
                    require(action.scope !in task.localFrames) {"Local frame already active"}
                    val store=SpelVariableStore(SpelVariableLifetime.LOCAL).declare(*action.declarations.toTypedArray())
                    val frames=task.localFrames+(action.scope to TaskLocalFrame(store,action.scalarCount))
                    validateFrames(frames)
                    task.copy(status=TaskStatus.RUNNING,actionIndex=task.actionIndex+1,localFrames=frames,waitingReason=null,delayDeadlineMillis=null) to ioState
                }
                is SimAction.LeaveLocalFrame -> {
                    require(action.scope in task.localFrames) {"Local frame is not active"}
                    task.copy(status=TaskStatus.RUNNING,actionIndex=task.actionIndex+1,localFrames=task.localFrames-action.scope,waitingReason=null,delayDeadlineMillis=null) to ioState
                }
                is SimAction.AssignText, is SimAction.AssignArray, is SimAction.ResizeArray -> {
                    val target=when(action) {is SimAction.AssignText->action.target;is SimAction.AssignArray->action.target;else->(action as SimAction.ResizeArray).target}
                    val store=target.store(globals.store,globals.preserved,task.localFrames)
                    val updated=if(action is SimAction.AssignText) {
                        store.write(target.name,SpelValue.Text(action.expression.value(task.motionEnvironment,task.numericValues,ioState,globals.store,globals.preserved,task.localFrames)))
                    } else if(action is SimAction.AssignArray) {
                        val indices=action.indices.map {checkedArrayIndex(it.value(task.numericValues,ioState,globals.store,globals.preserved,task.localFrames))}
                        store.write(target.name,SpelValue.Number(action.expression.value(task.numericValues,ioState,globals.store,globals.preserved,task.localFrames)),indices)
                    } else {
                        action as SimAction.ResizeArray
                        store.redim(target.name,action.bounds.map {checkedArrayIndex(it.value(task.numericValues,ioState,globals.store,globals.preserved,task.localFrames))},action.preserve)
                    }
                    var frames=task.localFrames
                    if(target.localScope!=null) {
                        frames=frames+(target.localScope to frames.getValue(target.localScope).copy(store=updated));validateFrames(frames)
                    } else if(target.preserved) globals.preserved=updated else globals.store=updated
                    task.copy(status=TaskStatus.RUNNING,actionIndex=task.actionIndex+1,localFrames=frames,waitingReason=null,delayDeadlineMillis=null) to ioState
                }
                is SimAction.AssignGlobal -> {
                    val indices=action.indices.map {checkedArrayIndex(it.value(task.numericValues,ioState,globals.store,globals.preserved,task.localFrames))}
                    val value=action.expression.value(task.numericValues,ioState,globals.store,globals.preserved,task.localFrames)
                    val updated=globals.store.write(action.name,SpelValue.Number(value),indices)
                    globals.store=updated
                    task.copy(status=TaskStatus.RUNNING,actionIndex=task.actionIndex+1,waitingReason=null,delayDeadlineMillis=null) to ioState
                }
                is SimAction.AssignNumeric -> {
                    require(action.name in task.numericValues || task.numericValues.size<16384) { "Task local limit exceeded" }
                    val value=action.type.checked(action.expression.value(task.numericValues,ioState,globals.store,globals.preserved,task.localFrames))
                    task.copy(status=TaskStatus.RUNNING, actionIndex=task.actionIndex+1,
                        numericValues=task.numericValues+(action.name to value),
                        waitingReason=null,delayDeadlineMillis=null) to ioState
                }
                is SimAction.BranchInput -> task.copy(
                    status = TaskStatus.RUNNING,
                    actionIndex = task.actionIndex + 1 + if (IoRuntime.input(ioState, action.address) == action.expected) 0 else action.skipCount,
                    waitingReason = null, delayDeadlineMillis = null
                ) to ioState
                is SimAction.BranchCondition -> task.copy(
                    status = TaskStatus.RUNNING,
                    actionIndex = task.actionIndex + 1 + if (action.condition.matches(ioState,task.numericValues,globals.store,globals.preserved,task.localFrames)) 0 else action.skipCount,
                    waitingReason = null, delayDeadlineMillis = null
                ) to ioState
                is SimAction.Jump -> task.copy(
                    status = TaskStatus.RUNNING,
                    actionIndex = task.actionIndex + 1 + action.skipCount,
                    waitingReason = null, delayDeadlineMillis = null
                ) to ioState
                is SimAction.WaitForGripper -> task.copy(
                    status = TaskStatus.WAITING,
                    waitingReason = TaskWaitingReason.Gripper(action.toolId, action.closed),
                    delayDeadlineMillis = null
                ) to ioState
                is SimAction.MoveJoints -> task.copy(
                    status = TaskStatus.WAITING,
                    waitingReason = TaskWaitingReason.Motion,
                    delayDeadlineMillis = null
                ) to ioState
                is SimAction.SetOutputByte -> {
                    val value = action.expression.value(task.numericValues, ioState,globals.store,globals.preserved,task.localFrames)
                    val nextIo = IoRuntime.setOutputByte(ioState, action.port, value)
                    task.copy(status = TaskStatus.RUNNING, actionIndex = task.actionIndex + 1,
                        waitingReason = null, delayDeadlineMillis = null) to nextIo
                }
                is SimAction.SetOutput -> {
                    val nextIo = IoRuntime.setOutput(
                        ioState,
                        action.address,
                        action.value
                    )
                    task.copy(
                        status = TaskStatus.RUNNING,
                        actionIndex = task.actionIndex + 1,
                        waitingReason = null,
                        delayDeadlineMillis = null
                    ) to nextIo
                }

                is SimAction.WaitForInput -> {
                    if (
                        IoRuntime.input(
                            ioState,
                            action.address
                        ) == action.expected
                    ) {
                        task.copy(
                            status = TaskStatus.RUNNING,
                            actionIndex = task.actionIndex + 1,
                            waitingReason = null,
                            delayDeadlineMillis = null
                        ) to ioState
                    } else {
                        task.copy(
                            status = TaskStatus.WAITING,
                            waitingReason =
                                TaskWaitingReason.Input(
                                    address = action.address,
                                    expected = action.expected
                                ),
                            delayDeadlineMillis = null
                        ) to ioState
                    }
                }

                is SimAction.Delay -> {
                    val deadline =
                        task.delayDeadlineMillis
                            ?: safeDeadline(
                                timeMillis,
                                action.durationMillis
                            )

                    if (timeMillis >= deadline) {
                        task.copy(
                            status = TaskStatus.RUNNING,
                            actionIndex = task.actionIndex + 1,
                            waitingReason = null,
                            delayDeadlineMillis = null
                        ) to ioState
                    } else {
                        task.copy(
                            status = TaskStatus.WAITING,
                            waitingReason =
                                TaskWaitingReason.Delay(deadline),
                            delayDeadlineMillis = deadline
                        ) to ioState
                    }
                }
            } } catch (failure: IllegalArgumentException) {
                val failedAction=task.program.actions[task.actionIndex]
                if(failedAction !is SimAction.ExecuteMotion && failedAction !is SimAction.BranchTo && failedAction !is SimAction.EnterLocalFrame && failedAction !is SimAction.LeaveLocalFrame && failedAction !is SimAction.AssignText && failedAction !is SimAction.AssignArray && failedAction !is SimAction.ResizeArray && failedAction !is SimAction.AssignGlobal && failedAction !is SimAction.AssignNumeric && failedAction !is SimAction.BranchCondition && failedAction !is SimAction.SetOutputByte) throw failure
                task.copy(status=TaskStatus.ABORTED,localFrames=emptyMap(),pendingMotionPlan=null,pendingMotionSegment=0,waitingReason=null,delayDeadlineMillis=null,
                    motionEnvironment=(failure as? mx.youteachtk.epsonrasimulator.runtime.motion.PointMutationFailure)?.environment ?: task.motionEnvironment,
                    statusBeforePause=null,failureMessage=failure.message ?: "Numeric execution failed") to ioState
            }
        }


        private fun evaluateCanonicalTask(
            task: SimTaskState,
            ioState: IoState,
            timeMillis: Long,
            budget: TaskExecutionBudget,
            globals:GlobalFrame
        ): Pair<SimTaskState, IoState> {
            if(task.motionEnvironment.pendingPointSave!=null) return task to ioState
            if (
                task.status != TaskStatus.RUNNING &&
                task.status != TaskStatus.WAITING
            ) {
                return task to ioState
            }

            var current = task
            var currentIo = ioState

            while (
                current.status == TaskStatus.RUNNING ||
                current.status == TaskStatus.WAITING
            ) {
                if (current.actionIndex >= current.program.actions.size) {
                    current = current.copy(
                        status = TaskStatus.FINISHED,
                    localFrames=emptyMap(),
                        waitingReason = null,
                        delayDeadlineMillis = null,
                        statusBeforePause = null
                    )
                    break
                }

                if (
                    current.status == TaskStatus.RUNNING &&
                    current.actionIndex in current.breakpoints &&
                    current.suppressBreakpointOnce != current.actionIndex
                ) {
                    current = current.copy(
                        status = TaskStatus.HALTED
                    )
                    break
                }

                if (!budget.consume(current.program.id)) break

                if (current.suppressBreakpointOnce != null) {
                    current = current.copy(suppressBreakpointOnce = null)
                }

                when (
                    val action =
                        current.program.actions[current.actionIndex]
                ) {
                    is SimAction.ExecuteMotion -> {
                        val result=executeCanonicalActionOnce(current,currentIo,timeMillis,globals)
                        current=result.first;currentIo=result.second
                        if(current.status==TaskStatus.WAITING || current.motionEnvironment.pendingPointSave!=null) break
                    }
                    is SimAction.JumpTo, is SimAction.BranchTo, is SimAction.BranchInput, is SimAction.BranchCondition, is SimAction.Jump, is SimAction.EnterLocalFrame, is SimAction.LeaveLocalFrame, is SimAction.AssignText, is SimAction.AssignArray, is SimAction.ResizeArray, is SimAction.AssignGlobal, is SimAction.AssignNumeric -> {
                        val result = executeCanonicalActionOnce(current, currentIo, timeMillis, globals)
                        current = result.first
                    }
                    is SimAction.WaitForGripper -> {
                        current = current.copy(
                            status = TaskStatus.WAITING,
                            waitingReason = TaskWaitingReason.Gripper(action.toolId, action.closed),
                            delayDeadlineMillis = null
                        )
                        break
                    }
                    is SimAction.MoveJoints -> {
                        current = current.copy(
                            status = TaskStatus.WAITING,
                            waitingReason = TaskWaitingReason.Motion,
                            delayDeadlineMillis = null
                        )
                        break
                    }
                    is SimAction.SetOutputByte -> {
                        val result = executeCanonicalActionOnce(current, currentIo, timeMillis, globals)
                        current = result.first
                        currentIo = result.second
                    }
                    is SimAction.SetOutput -> {
                        currentIo = IoRuntime.setOutput(
                            currentIo,
                            action.address,
                            action.value
                        )
                        current = current.copy(
                            status = TaskStatus.RUNNING,
                            actionIndex = current.actionIndex + 1,
                            waitingReason = null,
                            delayDeadlineMillis = null
                        )
                    }

                    is SimAction.WaitForInput -> {
                        if (
                            IoRuntime.input(
                                currentIo,
                                action.address
                            ) == action.expected
                        ) {
                            current = current.copy(
                                status = TaskStatus.RUNNING,
                                actionIndex = current.actionIndex + 1,
                                waitingReason = null,
                                delayDeadlineMillis = null
                            )
                        } else {
                            current = current.copy(
                                status = TaskStatus.WAITING,
                                waitingReason =
                                    TaskWaitingReason.Input(
                                        address = action.address,
                                        expected = action.expected
                                    ),
                                delayDeadlineMillis = null
                            )
                            break
                        }
                    }

                    is SimAction.Delay -> {
                        val deadline =
                            current.delayDeadlineMillis
                                ?: safeDeadline(
                                    timeMillis,
                                    action.durationMillis
                                )

                        if (timeMillis >= deadline) {
                            current = current.copy(
                                status = TaskStatus.RUNNING,
                                actionIndex = current.actionIndex + 1,
                                waitingReason = null,
                                delayDeadlineMillis = null
                            )
                        } else {
                            current = current.copy(
                                status = TaskStatus.WAITING,
                                waitingReason =
                                    TaskWaitingReason.Delay(deadline),
                                delayDeadlineMillis = deadline
                            )
                            break
                        }
                    }
                }
            }

            if (
                current.status == TaskStatus.RUNNING &&
                current.actionIndex >= current.program.actions.size
            ) {
                current = current.copy(
                    status = TaskStatus.FINISHED,
                    localFrames=emptyMap(),
                    waitingReason = null,
                    delayDeadlineMillis = null,
                    statusBeforePause = null
                )
            }

            return current to currentIo
        }

        private fun safeDeadline(
            timeMillis: Long,
            durationMillis: Long
        ): Long {
            require(durationMillis <= Long.MAX_VALUE - timeMillis) {
                "Task delay deadline overflow"
            }
            return timeMillis + durationMillis
        }

        private fun requireCanonicalTask(
            state: TaskRuntimeState,
            id: TaskId
        ): SimTaskState =
            requireNotNull(state.tasks[id]) {
                "Unknown task: ${id.value}"
            }

        private fun replaceCanonicalTask(
            state: TaskRuntimeState,
            id: TaskId,
            task: SimTaskState
        ): TaskRuntimeState =
            state.copy(
                order = state.order,
                tasks = state.tasks + (id to task)
            )
    }
}

/** Evaluation-local cooperative fuel; shared through motion reconciliation, never stored in domain state. */
class TaskExecutionBudget {
    private val used = mutableMapOf<TaskId,Int>()
    fun consume(id: TaskId): Boolean {
        val count=used[id] ?: 0
        if(count>=256) return false
        used[id]=count+1
        return true
    }
}
