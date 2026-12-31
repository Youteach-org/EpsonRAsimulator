package mx.youteachtk.epsonrasimulator.runtime

import mx.youteachtk.epsonrasimulator.domain.JointState
import mx.youteachtk.epsonrasimulator.domain.EpsonRobotCatalog
import mx.youteachtk.epsonrasimulator.kinematics.C4Kinematics
import mx.youteachtk.epsonrasimulator.kinematics.SimulationFrames
import mx.youteachtk.epsonrasimulator.kinematics.SimulationPoseTransforms
import mx.youteachtk.epsonrasimulator.domain.RobotDefinition
import mx.youteachtk.epsonrasimulator.domain.TeachPoint
import mx.youteachtk.epsonrasimulator.runtime.clock.SimulationClockState
import mx.youteachtk.epsonrasimulator.runtime.io.IoState
import mx.youteachtk.epsonrasimulator.runtime.task.TaskRuntimeState
import mx.youteachtk.epsonrasimulator.runtime.tool.ToolRuntimeState
import mx.youteachtk.epsonrasimulator.runtime.workcell.WorkcellState
import mx.youteachtk.epsonrasimulator.robot.RobotRegistry
import mx.youteachtk.epsonrasimulator.runtime.training.*
import mx.youteachtk.epsonrasimulator.runtime.task.TaskStatus
import mx.youteachtk.epsonrasimulator.runtime.task.TaskRuntime
import mx.youteachtk.epsonrasimulator.runtime.tool.ToolRuntime
import mx.youteachtk.epsonrasimulator.runtime.io.IoRuntime

class SharedRuntime(
    private val robots: RobotRegistry,
    initialState: SharedRuntimeState,
    private val mountSchoolGripperOnRestore: Boolean = false
) {
    private var preservedCommitHandler:((String,mx.youteachtk.epsonrasimulator.runtime.data.SpelVariableStore)->Unit)?=null
    fun setPreservedCommitHandler(handler:((String,mx.youteachtk.epsonrasimulator.runtime.data.SpelVariableStore)->Unit)?) {preservedCommitHandler=handler}
    private var pointSaveCommitHandler:((mx.youteachtk.epsonrasimulator.runtime.task.TaskProgram,mx.youteachtk.epsonrasimulator.runtime.task.PendingPointSave)->Unit)?=null
    fun setPointSaveCommitHandler(handler:((mx.youteachtk.epsonrasimulator.runtime.task.TaskProgram,mx.youteachtk.epsonrasimulator.runtime.task.PendingPointSave)->Unit)?) {pointSaveCommitHandler=handler}
    private val listeners = linkedSetOf<(SharedRuntimeState) -> Unit>()

    var state: SharedRuntimeState = initialState
        private set

    init {
        val robot = robots.require(initialState.activeRobotId)
        validateInitialJointState(robot, initialState)
        check(initialState.connectionMode == ConnectionMode.LOCAL_SIMULATION) {
            "Only Local Simulation is executable in this phase"
        }
    }

    fun activeRobot(): RobotDefinition = robots.require(state.activeRobotId)

    fun dispatch(command: RuntimeCommand): SharedRuntimeState {
        val current = state
        if (current.trainingCell != null && command is RuntimeCommand.SetToolMountPose) {
            require(false) { "Training tool mount follows the robot flange" }
        }
        if (current.motionOwner == UserTrainingSequence.TASK_ID) {
            require(command !is RuntimeCommand.SaveTeachPoint && command !is RuntimeCommand.RemoveTeachPoint) {
                "Detén Mi secuencia antes de cambiar posiciones"
            }
        }
        if (current.motionOwner != null) {
            require(command !is RuntimeCommand.SetJointValue && command !is RuntimeCommand.SetJointState &&
                command != RuntimeCommand.ResetJoints && command !is RuntimeCommand.SelectRobot &&
                command !is RuntimeCommand.SelectFunctionalTool && command !is RuntimeCommand.SetToolMountPose &&
                command !is RuntimeCommand.UpsertWorkcellEntity && command !is RuntimeCommand.RemoveWorkcellEntity &&
                command !is RuntimeCommand.SetWorkcellEntityPose && command !is RuntimeCommand.SetSignalBindings &&
                command != RuntimeCommand.ResetClock) { "A training task owns robot motion" }
        }
        var next = when (command) {
            RuntimeCommand.AcknowledgeManualCollision -> {
                require(current.motionOwner==null) { "Detén el programa antes de corregir el choque" }
                current.copy(collisionStop=null)
            }
            is RuntimeCommand.StartCartesianJog, RuntimeCommand.GoHome -> {
                require(current.motionOwner == null && current.collisionStop == null) { "Detén el movimiento activo primero" }
                require(current.activeRobotId == EpsonRobotCatalog.C4_A601S.id)
                val targets=if(command is RuntimeCommand.StartCartesianJog) command.targets else listOf(
                    current.teachPoints["HOME"]?.let { requireNotNull(it.preferredJointState) { "HOME no conserva valores J; define HOME de nuevo" } }
                        ?: EpsonRobotCatalog.C4_A601S.zeroState())
                require(targets.size in 1..8192)
                require(current.taskState.tasks.values.none { it.status in setOf(TaskStatus.RUNNING,TaskStatus.WAITING,TaskStatus.PAUSED,TaskStatus.HALTED) })
                var accepted=current
                for(target in targets) {
                    val validated=activeRobot().validatedState(target.values)
                    var attempted=accepted.copy(jointState=validated)
                    if(attempted.toolState.activeToolId!=null) attempted=attempted.withSimulation(
                        SimulationCoordinator.setToolMountPose(attempted.simulationDomain(),SimulationPoseTransforms.toPose(
                            SimulationFrames.cadToSimulationTransform*C4Kinematics.forward(validated.values).baseToTcp)))
                    val collision=mx.youteachtk.epsonrasimulator.runtime.motion.TrainingCollisionGuard.check(
                        accepted.simulationDomain(),attempted.simulationDomain())
                    if(collision!=null) {
                        accepted=accepted.withSimulation(SimulationCoordinator.collisionStoppedAfterManualApproach(
                            accepted.simulationDomain(),attempted.simulationDomain(),collision))
                        break
                    }
                    accepted=attempted
                }
                accepted
            }
            is RuntimeCommand.SetGripperOpening -> {
                require(current.motionOwner==null && current.collisionStop==null)
                require(current.taskState.tasks.values.none {it.status in setOf(TaskStatus.RUNNING,TaskStatus.WAITING,TaskStatus.PAUSED,TaskStatus.HALTED)})
                val id=requireNotNull(current.toolState.activeToolId)
                val spec=requireNotNull(current.toolState.definitions.getValue(id).gripper)
                require(command.mm.isFinite() && command.mm in spec.minimumOpeningWidthMm..spec.openWidthMm)
                val old=current.toolState.gripperStates.getValue(id)
                val closing=command.closed ?: (command.mm<old.openingWidthMm || command.mm==old.openingWidthMm && old.targetClosed==true)
                val tools=current.toolState.copy(gripperStates=current.toolState.gripperStates+
                    (id to mx.youteachtk.epsonrasimulator.runtime.tool.TwoFingerGripperState(command.mm,command.mm,closing)))
                val attempted=current.copy(toolState=tools,ioState=IoRuntime.setOutput(current.ioState,spec.closeOutput,closing))
                val collision=mx.youteachtk.epsonrasimulator.runtime.motion.TrainingCollisionGuard.check(current.simulationDomain(),attempted.simulationDomain())
                if(collision!=null) current.withSimulation(SimulationCoordinator.collisionStopped(current.simulationDomain(),collision))
                else attempted.withSimulation(SimulationCoordinator.setToolMountPose(attempted.simulationDomain(),tools.mountPose))
            }
            is RuntimeCommand.SetUserSequence, RuntimeCommand.LoadUserSequenceExample -> {
                require(current.motionOwner == null && current.taskState.tasks[UserTrainingSequence.TASK_ID]?.status !in
                    setOf(TaskStatus.RUNNING, TaskStatus.WAITING, TaskStatus.PAUSED, TaskStatus.HALTED)) {
                    "Detén la ejecución antes de editar Mi secuencia"
                }
                if (command is RuntimeCommand.SetUserSequence) current.copy(userSequence = command.sequence.snapshot()).withoutUserSequenceRun()
                else {
                    val (sequence, points) = UserSequenceExample.build(current)
                    current.copy(userSequence = sequence, teachPoints = current.teachPoints + points).withoutUserSequenceRun()
                }
            }
            RuntimeCommand.StartUserSequence -> {
                require(current.motionOwner == null && current.collisionStop == null) { "Detén y corrige el movimiento bloqueado primero" }
                require(current.taskState.tasks.values.none { it.status in setOf(TaskStatus.RUNNING, TaskStatus.WAITING, TaskStatus.PAUSED, TaskStatus.HALTED) }) {
                    "Detén las tareas activas antes de ejecutar Mi secuencia"
                }
                val compiled = UserSequenceCompiler.compile(current.userSequence, current)
                val id = UserTrainingSequence.TASK_ID
                val tasks = current.taskState.copy(order = current.taskState.order.filter { it != id }, tasks = current.taskState.tasks - id)
                val prepared = current.copy(taskState = TaskRuntime.load(tasks, compiled.program), userSequenceActionSteps = compiled.actionSteps)
                val started = SimulationCoordinator.startTask(prepared.simulationDomain(), id)
                prepared.withSimulation(if (started.motionOwner == id) SimulationCoordinator.startClock(started) else started)
            }
            RuntimeCommand.RemoveTrainingCell -> {
                require(current.motionOwner == null) { "Detén el movimiento antes de quitar la demostración" }
                val ids=setOf(TrainingCellFactory.PART_ID,
                    TrainingCellFactory.SOURCE_SENSOR_ID, TrainingCellFactory.DESTINATION_SENSOR_ID,
                    mx.youteachtk.epsonrasimulator.runtime.workcell.WorkcellEntityId("training-source"),
                    mx.youteachtk.epsonrasimulator.runtime.workcell.WorkcellEntityId("training-destination"))
                val id=TrainingSequence.TASK_ID
                val removedInputs=current.workcellState.bindings.filterIsInstance<mx.youteachtk.epsonrasimulator.runtime.workcell.SignalBinding.SensorToInput>()
                    .filter { it.sensorId in ids }.map { it.input }
                current.copy(trainingCell=null,trainingGraspSucceeded=false,
                    ioState=current.ioState.copy(
                        inputs=current.ioState.inputs + removedInputs.associateWith { false },
                        inputLabels=current.ioState.inputLabels - removedInputs.toSet()),
                    workcellState=current.workcellState.copy(
                        order=current.workcellState.order.filterNot {it in ids},
                        entities=current.workcellState.entities-ids,
                        attachments=current.workcellState.attachments-ids,
                        bindings=current.workcellState.bindings.filterNot {
                            it is mx.youteachtk.epsonrasimulator.runtime.workcell.SignalBinding.SensorToInput && it.sensorId in ids
                        }),
                    taskState=current.taskState.copy(order=current.taskState.order.filterNot {it==id},tasks=current.taskState.tasks-id))
            }
            is RuntimeCommand.ConfigureTrainingCell -> {
                require(current.motionOwner == null && current.taskState.tasks.values.none {
                    it.status in setOf(TaskStatus.RUNNING, TaskStatus.WAITING, TaskStatus.PAUSED, TaskStatus.HALTED)
                }) { "Stop active tasks before replacing the training cell" }
                require(current.activeRobotId == EpsonRobotCatalog.C4_A601S.id) { "Training cell requires C4" }
                val definition = TrainingCellFactory.build(command.config)
                require(current.workcellState.bindings.none {
                    it is mx.youteachtk.epsonrasimulator.runtime.workcell.SignalBinding.OutputToActuator &&
                        it.output == definition.config.closeOutput
                }) { "Training gripper output is already bound to an actuator" }
                val enclosure=current.workcellState.entities[mx.youteachtk.epsonrasimulator.runtime.workcell.SchoolEnclosure.id]
                val entities=definition.entities+listOfNotNull(enclosure)
                val workcell=WorkcellState(order = entities.map { it.id }, entities = entities.associateBy { it.id }, bindings=definition.bindings)
                val sensorIo=mx.youteachtk.epsonrasimulator.runtime.workcell.WorkcellRuntime.evaluateSensors(
                    workcell, IoRuntime.setOutput(current.ioState, definition.config.closeOutput, false)).ioState
                val tools = ToolRuntime.select(ToolRuntime.register(ToolRuntimeState(), definition.tool), definition.tool.id)
                current.copy(
                    trainingCell = definition.config,
                    trainingGraspSucceeded = false,
                    collisionStop = null,
                    clockState = SimulationClockState(),
                    ioState = sensorIo.copy(inputLabels=sensorIo.inputLabels + mapOf(
                        TrainingCellFactory.SOURCE_INPUT to "Training source presence",
                        TrainingCellFactory.DESTINATION_INPUT to "Training destination presence")),
                    toolState = tools.copy(mountPose = SimulationPoseTransforms.toPose(
                        SimulationFrames.cadToSimulationTransform * C4Kinematics.forward(current.jointState.values).baseToTcp)),
                    workcellState = workcell,
                    taskState = TaskRuntime.load(TaskRuntimeState(), definition.program),
                    motion = null, motionOwner = null, motionSingleStep = false
                ).also { configured ->
                    require(mx.youteachtk.epsonrasimulator.runtime.motion.TrainingCollisionGuard.check(
                        configured.simulationDomain(), configured.simulationDomain()) == null) {
                        "Move the robot clear before setting up this training cell"
                    }
                }
            }
            is RuntimeCommand.SelectRobot -> {
                val robot = robots.require(command.robotId)
                current.copy(
                    activeRobotId = robot.id,
                    jointState = robot.zeroState()
                )
            }

            is RuntimeCommand.SetJointValue -> {
                val robot = activeRobot()
                require(command.index in robot.joints.indices) {
                    "Joint index out of range: ${command.index}"
                }
                require(command.value.isFinite()) {
                    "Joint value must be finite"
                }
                val values = current.jointState.values.toMutableList()
                values[command.index] = robot.joints[command.index].clamp(command.value)
                current.copy(jointState = robot.validatedState(values))
            }

            is RuntimeCommand.SetJointState -> {
                requireFinite(command.values)
                current.copy(jointState = activeRobot().validatedState(command.values))
            }

            RuntimeCommand.ResetJoints ->
                current.copy(jointState = activeRobot().zeroState())

            is RuntimeCommand.SaveTeachPoint ->
                current.copy(
                    teachPoints = current.teachPoints + (command.point.name to command.point)
                )

            is RuntimeCommand.RemoveTeachPoint ->
                current.copy(teachPoints = current.teachPoints - command.name)

            is RuntimeCommand.SetConnectionMode -> {
                check(command.mode == ConnectionMode.LOCAL_SIMULATION) {
                    "Only Local Simulation is executable in this phase"
                }
                current.copy(connectionMode = command.mode)
            }

            RuntimeCommand.StartClock ->
                current.withSimulation(
                    SimulationCoordinator.startClock(current.simulationDomain())
                )

            RuntimeCommand.PauseClock ->
                current.withSimulation(
                    SimulationCoordinator.pauseClock(current.simulationDomain())
                )

            RuntimeCommand.ResetClock ->
                current.withSimulation(
                    SimulationCoordinator.resetClock(current.simulationDomain())
                )

            is RuntimeCommand.SetClockSpeedScale ->
                current.withSimulation(
                    SimulationCoordinator.setClockSpeedScale(
                        current.simulationDomain(),
                        command.value
                    )
                )

            is RuntimeCommand.AdvanceSimulation ->
                current.withSimulation(
                    SimulationCoordinator.advance(
                        current.simulationDomain(),
                        command.deltaMillis
                    )
                )

            is RuntimeCommand.SetDigitalInput -> {
                require(current.workcellState.bindings.none {
                    it is mx.youteachtk.epsonrasimulator.runtime.workcell.SignalBinding.SensorToInput && it.input == command.address
                }) { "Input is controlled by a workcell sensor" }
                current.withSimulation(
                    SimulationCoordinator.setInput(
                        current.simulationDomain(),
                        command.address,
                        command.value
                    )
                )
            }

            is RuntimeCommand.SetDigitalOutput ->
                current.withSimulation(
                    SimulationCoordinator.setOutput(
                        current.simulationDomain(),
                        command.address,
                        command.value
                    )
                )

            is RuntimeCommand.SetInputLabel ->
                current.withSimulation(
                    SimulationCoordinator.setInputLabel(
                        current.simulationDomain(),
                        command.address,
                        command.label
                    )
                )

            is RuntimeCommand.SetOutputLabel ->
                current.withSimulation(
                    SimulationCoordinator.setOutputLabel(
                        current.simulationDomain(),
                        command.address,
                        command.label
                    )
                )

            is RuntimeCommand.LoadTask -> {
                require(command.globals==null && command.preserved==null || current.taskState.tasks.values.none {it.status !in setOf(TaskStatus.READY,TaskStatus.FINISHED,TaskStatus.ABORTED)}) {"Cannot replace globals while tasks are active"}
                val loaded=current.withSimulation(SimulationCoordinator.loadTask(current.simulationDomain(),command.program))
                if(command.globals==null && command.preserved==null) loaded else {
                    require(command.globals==null || command.globals.lifetime==mx.youteachtk.epsonrasimulator.runtime.data.SpelVariableLifetime.GLOBAL)
                    require(command.preserved==null || command.preserved.lifetime==mx.youteachtk.epsonrasimulator.runtime.data.SpelVariableLifetime.PRESERVED)
                    loaded.copy(taskState=loaded.taskState.copy(globalVariables=command.globals ?: current.taskState.globalVariables,preservedVariables=command.preserved ?: current.taskState.preservedVariables,globalProjectId=command.globalProjectId))
                }
            }
            is RuntimeCommand.ReloadTerminalTask -> {
                require(command.globals==null && command.preserved==null || current.taskState.tasks.values.none {it.status !in setOf(TaskStatus.READY,TaskStatus.FINISHED,TaskStatus.ABORTED)}) {"Cannot replace globals while tasks are active"}
                val id = command.expected.id
                val task = requireNotNull(current.taskState.tasks[id])
                require(task.program === command.expected && command.replacement.id == id)
                require(task.status in setOf(TaskStatus.FINISHED, TaskStatus.ABORTED) && current.motionOwner != id)
                val unloaded = current.taskState.copy(order = current.taskState.order.filter { it != id },tasks = current.taskState.tasks - id)
                val loaded=TaskRuntime.load(unloaded,command.replacement).copy(order=current.taskState.order)
                if(command.globals==null && command.preserved==null) current.copy(taskState=loaded) else {
                    require(command.globals==null || command.globals.lifetime==mx.youteachtk.epsonrasimulator.runtime.data.SpelVariableLifetime.GLOBAL)
                    require(command.preserved==null || command.preserved.lifetime==mx.youteachtk.epsonrasimulator.runtime.data.SpelVariableLifetime.PRESERVED)
                    current.copy(taskState=loaded.copy(globalVariables=command.globals ?: current.taskState.globalVariables,preservedVariables=command.preserved ?: current.taskState.preservedVariables,globalProjectId=command.globalProjectId))
                }
            }

            is RuntimeCommand.StartTask ->
                current.withSimulation(
                    SimulationCoordinator.startTask(
                        current.simulationDomain(),
                        command.id
                    )
                )

            is RuntimeCommand.PauseTask ->
                current.withSimulation(
                    SimulationCoordinator.pauseTask(
                        current.simulationDomain(),
                        command.id
                    )
                )

            is RuntimeCommand.ResumeTask ->
                current.withSimulation(
                    SimulationCoordinator.resumeTask(
                        current.simulationDomain(),
                        command.id
                    )
                )

            is RuntimeCommand.HaltTask ->
                current.withSimulation(
                    SimulationCoordinator.haltTask(
                        current.simulationDomain(),
                        command.id
                    )
                )

            is RuntimeCommand.StepTask ->
                current.withSimulation(
                    SimulationCoordinator.stepTask(
                        current.simulationDomain(),
                        command.id
                    )
                )

            is RuntimeCommand.StopTask ->
                current.withSimulation(
                    SimulationCoordinator.stopTask(
                        current.simulationDomain(),
                        command.id
                    )
                )

            is RuntimeCommand.SetTaskBreakpoint ->
                current.withSimulation(
                    SimulationCoordinator.setTaskBreakpoint(
                        current.simulationDomain(),
                        command.id,
                        command.instructionIndex,
                        command.enabled
                    )
                )

            RuntimeCommand.RefillSchoolFuses -> current.copy(workcellState=mx.youteachtk.epsonrasimulator.runtime.workcell.SchoolFuseSupply.refill(current))

            is RuntimeCommand.UpsertWorkcellEntity ->
                current.withSimulation(
                    SimulationCoordinator.upsertWorkcellEntity(
                        current.simulationDomain(),
                        command.entity
                    )
                )

            is RuntimeCommand.RemoveWorkcellEntity ->
                current.withSimulation(
                    SimulationCoordinator.removeWorkcellEntity(
                        if(command.id==mx.youteachtk.epsonrasimulator.runtime.workcell.SchoolEnclosure.id)
                            current.copy(workcellState=mx.youteachtk.epsonrasimulator.runtime.workcell.SchoolFuseSupply.removeLoose(current.workcellState)).simulationDomain()
                        else current.simulationDomain(),
                        command.id
                    )
                )

            is RuntimeCommand.SetWorkcellEntityPose ->
                current.withSimulation(
                    SimulationCoordinator.setWorkcellEntityPose(
                        current.simulationDomain(),
                        command.id,
                        command.pose
                    )
                )

            is RuntimeCommand.SetSignalBindings ->
                current.withSimulation(
                    SimulationCoordinator.setSignalBindings(
                        current.simulationDomain(),
                        command.bindings
                    )
                )

            is RuntimeCommand.RegisterFunctionalTool ->
                current.withSimulation(
                    SimulationCoordinator.registerFunctionalTool(
                        current.simulationDomain(),
                        command.definition
                    )
                )

            is RuntimeCommand.SelectFunctionalTool ->
                current.withSimulation(
                    SimulationCoordinator.selectFunctionalTool(
                        current.simulationDomain(),
                        command.id,
                        if (current.activeRobotId == EpsonRobotCatalog.C4_A601S.id) {
                            SimulationPoseTransforms.toPose(
                                SimulationFrames.cadToSimulationTransform *
                                    C4Kinematics.forward(current.jointState.values).baseToTcp
                            )
                        } else null
                    )
                )

            is RuntimeCommand.SetToolMountPose ->
                current.withSimulation(
                    SimulationCoordinator.setToolMountPose(
                        current.simulationDomain(),
                        command.pose
                    )
                )
        }

        if (next.jointState != current.jointState &&
            next.activeRobotId == EpsonRobotCatalog.C4_A601S.id &&
            next.toolState.activeToolId != null
        ) {
            // Functional geometry is flange-local. The tool TCP offset is applied
            // by its consumers, never a second time to the mounting transform.
            val mount = SimulationPoseTransforms.toPose(
                SimulationFrames.cadToSimulationTransform *
                    C4Kinematics.forward(next.jointState.values).baseToTcp
            )
            if (next.toolState.mountPose != mount) {
                next = next.withSimulation(
                    SimulationCoordinator.setToolMountPose(next.simulationDomain(), mount)
                )
            }
        }

        if ((current.trainingCell != null || mountSchoolGripperOnRestore || mx.youteachtk.epsonrasimulator.runtime.workcell.SchoolEnclosure.enabled(current.workcellState)) && current.activeRobotId == EpsonRobotCatalog.C4_A601S.id && next.activeRobotId == EpsonRobotCatalog.C4_A601S.id && command !is RuntimeCommand.AdvanceSimulation) {
            val manualMotion = command is RuntimeCommand.SetJointValue || command is RuntimeCommand.SetJointState || command == RuntimeCommand.ResetJoints
            val geometryEdit = command is RuntimeCommand.UpsertWorkcellEntity || command is RuntimeCommand.SetWorkcellEntityPose ||
                command is RuntimeCommand.SelectFunctionalTool || command is RuntimeCommand.SelectRobot
            if (manualMotion || geometryEdit) {
                if (current.collisionStop != null) return current
                val collision = mx.youteachtk.epsonrasimulator.runtime.motion.TrainingCollisionGuard.check(
                    if (manualMotion) current.simulationDomain() else next.simulationDomain(), next.simulationDomain())
                if (collision != null) next = current.withSimulation(
                    SimulationCoordinator.collisionStopped(current.simulationDomain(),collision))
            }
        }

        if (next.motionOwner == mx.youteachtk.epsonrasimulator.runtime.training.TrainingSequence.TASK_ID &&
            TrainingCellFactory.PART_ID in next.workcellState.attachments) {
            next = next.copy(trainingGraspSucceeded = true)
        }
        // Terminal transitions release function-local storage, including collision aborts.
        if(next.taskState.tasks.values.any {it.status in setOf(TaskStatus.ABORTED,TaskStatus.FINISHED) && it.localFrames.isNotEmpty()}) {
            next=next.copy(taskState=next.taskState.copy(tasks=next.taskState.tasks.mapValues {(_,task)->
                if(task.status in setOf(TaskStatus.ABORTED,TaskStatus.FINISHED)) task.copy(localFrames=emptyMap()) else task
            }))
        }
        val projectId=next.taskState.globalProjectId
        val commit=preservedCommitHandler
        if(commit!=null && projectId!=null && (next.taskState.preservedVariables !== current.taskState.preservedVariables || projectId!=current.taskState.globalProjectId)) {
            try {commit(projectId,next.taskState.preservedVariables)} catch(failure:Exception) {
                val failed=next.taskState.tasks.filter {(id,task)->task!=current.taskState.tasks[id] || task.status in setOf(TaskStatus.RUNNING,TaskStatus.WAITING,TaskStatus.PAUSED,TaskStatus.HALTED)}.mapValues {(_,task)->
                    task.copy(status=TaskStatus.ABORTED,localFrames=emptyMap(),waitingReason=null,delayDeadlineMillis=null,statusBeforePause=null,
                        pendingMotionPlan=null,pendingMotionSegment=0,failureMessage="Preserved persistence failed: ${failure.message ?: "storage error"}")
                }
                next=current.copy(taskState=current.taskState.copy(order=(current.taskState.order+failed.keys).distinct(),tasks=current.taskState.tasks+failed),
                    motion=null,motionOwner=null,motionSingleStep=false,clockState=mx.youteachtk.epsonrasimulator.runtime.clock.SimulationClock.pause(current.clockState))
            }
        }
        // SavePoints stops the task drain until durable storage accepts this snapshot.
        // Later outputs/motions cannot run while this write is pending.
        for((id,task) in next.taskState.tasks) {
            val saved=task.motionEnvironment.pendingPointSave ?: continue
            val updated=try {
                requireNotNull(pointSaveCommitHandler) {"Point persistence is unavailable"}.invoke(task.program,saved)
                task.copy(motionEnvironment=task.motionEnvironment.copy(pendingPointSave=null,
                    pointTables=task.motionEnvironment.pointTables+(saved.file to saved.points.toMap())))
            } catch(failure:Exception) {
                task.copy(status=TaskStatus.ABORTED,localFrames=emptyMap(),waitingReason=null,
                    pendingMotionPlan=null,pendingMotionSegment=0,delayDeadlineMillis=null,statusBeforePause=null,
                    motionEnvironment=task.motionEnvironment.copy(pendingPointSave=null),failureMessage="Point persistence failed: ${failure.message ?: "storage error"}")
            }
            next=next.copy(taskState=next.taskState.copy(tasks=next.taskState.tasks+(id to updated)))
            if(updated.status==TaskStatus.ABORTED && next.motionOwner==id) next=next.copy(motion=null,motionOwner=null,motionSingleStep=false)
        }
        if (next != current) {
            state = next
            listeners.toList().forEach { it(next) }
        }

        return state
    }


    fun restoreLocalPersistentSession(
        robotId: String,
        jointValues: List<Double>,
        teachPoints: Map<String, TeachPoint>,
        trainingCell: mx.youteachtk.epsonrasimulator.runtime.training.TrainingCellConfig? = null,
        userSequence: UserTrainingSequence = UserTrainingSequence(),
        enclosureEnabled: Boolean = false
    ): SharedRuntimeState {
        val next = prepareLocalPersistentSession(robotId, jointValues, teachPoints, trainingCell, userSequence, enclosureEnabled)
        if (next != state) {
            state = next
            listeners.toList().forEach { it(next) }
        }
        return state
    }

    fun prepareLocalPersistentSession(
        robotId: String,
        jointValues: List<Double>,
        teachPoints: Map<String, TeachPoint>,
        trainingCell: mx.youteachtk.epsonrasimulator.runtime.training.TrainingCellConfig? = null,
        userSequence: UserTrainingSequence = UserTrainingSequence(),
        enclosureEnabled: Boolean = false
    ): SharedRuntimeState {
        val robot = robots.require(robotId)
        validatePersistentJointValues(robot, jointValues)

        val restoredPoints = linkedMapOf<String, TeachPoint>()
        teachPoints.toSortedMap().forEach { (name, point) ->
            require(name.isNotBlank() && point.name == name) {
                "Teach-point map key must match a non-blank point name"
            }
            requireFinitePose(point)
            val preferred = point.preferredJointState
            if (preferred != null) {
                validatePersistentJointValues(robot, preferred.values)
            }
            restoredPoints[name] = point.copy(
                preferredJointState =
                    preferred?.let { JointState(it.values.toList()) }
            )
        }

        val definition = trainingCell?.let {
            require(robot.id == EpsonRobotCatalog.C4_A601S.id) { "Training cell requires C4" }
            TrainingCellFactory.build(it)
        }
        val restoredTools = definition?.let {
            ToolRuntime.select(ToolRuntime.register(ToolRuntimeState(), it.tool), it.tool.id).copy(
                mountPose = SimulationPoseTransforms.toPose(
                    SimulationFrames.cadToSimulationTransform * C4Kinematics.forward(jointValues).baseToTcp))
        } ?: if(mountSchoolGripperOnRestore && robot.id == EpsonRobotCatalog.C4_A601S.id)
            SchoolGripper.mountedState(jointValues) else ToolRuntimeState()
        require(!enclosureEnabled || robot.id == EpsonRobotCatalog.C4_A601S.id) { "Enclosure requires C4" }
        val entities=definition?.entities.orEmpty()+if(enclosureEnabled) listOf(mx.youteachtk.epsonrasimulator.runtime.workcell.SchoolEnclosure.entity()) else emptyList()
        val restoredWorkcell=WorkcellState(order = entities.map { it.id }, entities = entities.associateBy { it.id },
            bindings=definition?.bindings.orEmpty())
        val restoredIo=mx.youteachtk.epsonrasimulator.runtime.workcell.WorkcellRuntime.evaluateSensors(restoredWorkcell,IoState()).ioState
        val next = state.copy(
            activeRobotId = robot.id,
            jointState = JointState(jointValues.toList()),
            teachPoints = restoredPoints,
            connectionMode = ConnectionMode.LOCAL_SIMULATION,
            clockState = SimulationClockState(),
            ioState = if(definition == null) restoredIo else restoredIo.copy(inputLabels=mapOf(
                TrainingCellFactory.SOURCE_INPUT to "Training source presence",
                TrainingCellFactory.DESTINATION_INPUT to "Training destination presence")),
            taskState = definition?.let { TaskRuntime.load(TaskRuntimeState(), it.program) } ?: TaskRuntimeState(),
            workcellState = restoredWorkcell,
            toolState = restoredTools,
            trainingCell = definition?.config,
            userSequence = userSequence.snapshot(),
            userSequenceActionSteps = emptyList(),
            trainingGraspSucceeded = false,
                    collisionStop = null,
            motion = null,
            motionOwner = null,
            motionSingleStep = false
        )

        require(mx.youteachtk.epsonrasimulator.runtime.motion.TrainingCollisionGuard.check(
            next.simulationDomain(), next.simulationDomain()) == null) {
            "Saved training posture intersects a fixture or part; project was not restored"
        }
        return next
    }

    /** Immutable geometry is checked off the UI thread; playback only samples certified segments. */
    class PreparedCartesianMotion internal constructor(
        internal var expected: SharedRuntimeState,
        internal val nodes: List<JointState>,
        internal val ends: List<Double>,
        internal val collision: mx.youteachtk.epsonrasimulator.runtime.motion.CollisionStop?,
        internal var elapsed: Double = 0.0
    ) {
        val durationSeconds: Double get() = ends.lastOrNull() ?: 0.0
    }

    fun prepareCartesianMotion(baseline: SharedRuntimeState, targets: List<JointState>, checkCancelled: () -> Unit = {}): PreparedCartesianMotion {
        return prepareCartesianPath(baseline,targets,true,checkCancelled)
    }

    /** Keep the last safe node when the caller does not need the exact contact point. */
    internal fun prepareCartesianSafePrefix(baseline: SharedRuntimeState, targets: List<JointState>, checkCancelled: () -> Unit = {}): PreparedCartesianMotion {
        return prepareCartesianPath(baseline,targets,false,checkCancelled)
    }

    private fun prepareCartesianPath(baseline: SharedRuntimeState, targets: List<JointState>, refineContact: Boolean,
                                     checkCancelled: () -> Unit): PreparedCartesianMotion {
        require(baseline.motionOwner==null && baseline.collisionStop==null)
        require(baseline.activeRobotId==EpsonRobotCatalog.C4_A601S.id)
        require(baseline.taskState.tasks.values.none {it.status in setOf(TaskStatus.RUNNING,TaskStatus.WAITING,TaskStatus.PAUSED,TaskStatus.HALTED)})
        require(targets.size in 1..8192)
        var prior=baseline
        val nodes=mutableListOf(baseline.jointState)
        val ends=mutableListOf(0.0)
        var stopped: mx.youteachtk.epsonrasimulator.runtime.motion.CollisionStop? = null
        for(target in targets) {
            checkCancelled()
            val valid=EpsonRobotCatalog.C4_A601S.validatedState(target.values)
            var next=cartesianPose(prior,valid)
            val collision=mx.youteachtk.epsonrasimulator.runtime.motion.TrainingCollisionGuard.check(prior.simulationDomain(),next.simulationDomain())
            if(collision!=null) {
                next=prior.withSimulation(if(refineContact)
                    SimulationCoordinator.collisionStoppedAfterManualApproach(prior.simulationDomain(),next.simulationDomain(),collision)
                    else SimulationCoordinator.collisionStopped(prior.simulationDomain(),collision))
                stopped=next.collisionStop
            }
            val seconds=valid.values.indices.maxOf {j ->
                kotlin.math.abs(next.jointState[j]-prior.jointState[j])/requireNotNull(EpsonRobotCatalog.C4_A601S.joints[j].maxSpeedDegPerSec)
            }
            nodes+=next.jointState
            ends+=ends.last()+seconds.coerceAtLeast(0.000001)
            prior=next
            if(stopped!=null) break
        }
        return PreparedCartesianMotion(baseline,nodes.toList(),ends.toList(),stopped)
    }

    fun cartesianMotionEndState(plan: PreparedCartesianMotion): SharedRuntimeState {
        var end=cartesianPose(plan.expected,plan.nodes.last())
        if(plan.collision!=null) end=end.withSimulation(SimulationCoordinator.collisionStopped(end.simulationDomain(),plan.collision))
        return end
    }

    /** A prefix of certified joint segments is certified too; no geometry is queried again. */
    internal fun cartesianMotionPrefix(plan: PreparedCartesianMotion, upper: Int, fraction: Double): PreparedCartesianMotion {
        require(plan.elapsed == 0.0 && upper in 1..plan.nodes.lastIndex)
        require(fraction.isFinite() && fraction in 0.0..1.0)
        require(state == plan.expected.copy(clockState=state.clockState)) { "Cambió el robot durante el ajuste." }
        val last = JointState(plan.nodes[upper-1].values.zip(plan.nodes[upper].values).map { (a,b) -> a+(b-a)*fraction })
        val endTime = plan.ends[upper-1]+(plan.ends[upper]-plan.ends[upper-1])*fraction
        // The final node of a blocked plan is its verified safe approach, not the rejected posture.
        return PreparedCartesianMotion(state,plan.nodes.take(upper)+last,plan.ends.take(upper)+endTime,null)
    }

    /** Manual teaching can seek either way on an already certified path. No timed playback queue. */
    fun seekCartesianMotion(plan: PreparedCartesianMotion, upper: Int, fraction: Double) {
        require(upper in 1..plan.nodes.lastIndex && fraction.isFinite() && fraction in 0.0..1.0)
        require(state==plan.expected.copy(clockState=state.clockState)) { "Cambió el robot durante el ajuste." }
        val joints=JointState(plan.nodes[upper-1].values.zip(plan.nodes[upper].values).map {(a,b)->a+(b-a)*fraction})
        var next=cartesianPose(state,joints)
        if(upper==plan.nodes.lastIndex && fraction==1.0 && plan.collision!=null)
            next=next.withSimulation(SimulationCoordinator.collisionStopped(next.simulationDomain(),plan.collision))
        if(next!=state) {
            state=next
            plan.expected=next
            listeners.toList().forEach {it(next)}
        }
    }

    fun applyCartesianFrame(plan: PreparedCartesianMotion, elapsedSeconds: Double): Boolean {
        require(elapsedSeconds.isFinite() && elapsedSeconds>=plan.elapsed)
        // Clock ticks alone are harmless; any external geometry, tool, IO or task change invalidates the certificate.
        require(state==plan.expected.copy(clockState=state.clockState)) { "Cambió el robot durante el movimiento." }
        val time=elapsedSeconds.coerceAtMost(plan.durationSeconds)
        val upper=plan.ends.indexOfFirst {it>=time}.coerceAtLeast(0)
        val joints=if(time>=plan.durationSeconds) plan.nodes.last() else if(upper==0) plan.nodes.first() else {
            val t=(time-plan.ends[upper-1])/(plan.ends[upper]-plan.ends[upper-1])
            JointState(plan.nodes[upper-1].values.zip(plan.nodes[upper].values).map {(a,b)->a+(b-a)*t})
        }
        var next=cartesianPose(state,joints)
        val finished=time>=plan.durationSeconds
        if(finished && plan.collision!=null) next=next.withSimulation(SimulationCoordinator.collisionStopped(next.simulationDomain(),plan.collision))
        plan.elapsed=elapsedSeconds
        if(next!=state) {
            state=next
            plan.expected=next
            listeners.toList().forEach {it(next)}
        }
        return finished
    }

    internal fun cartesianPose(base: SharedRuntimeState, joints: JointState): SharedRuntimeState {
        val tools=if(base.toolState.activeToolId==null) base.toolState else base.toolState.copy(
            mountPose=SimulationPoseTransforms.toPose(SimulationFrames.cadToSimulationTransform*C4Kinematics.forward(joints.values).baseToTcp))
        return base.copy(jointState=joints,toolState=tools,
            workcellState=mx.youteachtk.epsonrasimulator.runtime.workcell.WorkcellRuntime.followAttachments(base.workcellState,tools))
    }

    fun subscribe(listener: (SharedRuntimeState) -> Unit): RuntimeSubscription {
        listeners += listener
        listener(state)
        return RuntimeSubscription { listeners -= listener }
    }

    private fun SharedRuntimeState.withoutUserSequenceRun(): SharedRuntimeState = copy(
        taskState = taskState.copy(order = taskState.order.filter { it != UserTrainingSequence.TASK_ID },
            tasks = taskState.tasks - UserTrainingSequence.TASK_ID),
        userSequenceActionSteps = emptyList()
    )

    private fun SharedRuntimeState.simulationDomain(): SimulationDomainState =
        SimulationDomainState(
            clockState = clockState,
            ioState = ioState,
            taskState = taskState,
            workcellState = workcellState,
            toolState = toolState,
            robotId = activeRobotId,
            jointState = jointState,
            motion = motion,
            motionOwner = motionOwner,
            motionSingleStep = motionSingleStep,
            collisionGuardEnabled = activeRobotId == EpsonRobotCatalog.C4_A601S.id && (trainingCell != null || mountSchoolGripperOnRestore || mx.youteachtk.epsonrasimulator.runtime.workcell.SchoolEnclosure.enabled(workcellState)),
            collisionStop = collisionStop
        )

    private fun SharedRuntimeState.withSimulation(
        domain: SimulationDomainState
    ): SharedRuntimeState =
        copy(
            clockState = domain.clockState,
            ioState = domain.ioState,
            taskState = domain.taskState,
            workcellState = domain.workcellState,
            toolState = domain.toolState,
            jointState = domain.jointState,
            motion = domain.motion,
            motionOwner = domain.motionOwner,
            motionSingleStep = domain.motionSingleStep,
            collisionStop = if (motionOwner == UserTrainingSequence.TASK_ID && domain.collisionStop != collisionStop)
                domain.collisionStop?.let { stop -> stop.copy(actionIndex = stop.actionIndex?.let { userSequenceActionSteps.getOrNull(it) }) }
                else domain.collisionStop
        )

    private fun validateInitialJointState(
        robot: RobotDefinition,
        initialState: SharedRuntimeState
    ) {
        require(initialState.jointState.values.size == robot.joints.size) {
            "Initial joint state does not match active robot"
        }
        initialState.jointState.values.forEachIndexed { index, value ->
            require(value.isFinite()) {
                "Initial joint value must be finite"
            }
            require(robot.joints[index].contains(value)) {
                "Initial joint value for ${robot.joints[index].id} is outside its configured range"
            }
        }
    }


    private fun validatePersistentJointValues(
        robot: RobotDefinition,
        values: List<Double>
    ) {
        require(values.size == robot.joints.size) {
            "Persisted joint state must contain exactly ${robot.joints.size} values"
        }
        values.forEachIndexed { index, value ->
            require(value.isFinite()) {
                "Persisted joint value must be finite"
            }
            require(robot.joints[index].contains(value)) {
                "Persisted joint value for ${robot.joints[index].id} is outside its configured range"
            }
        }
    }

    private fun requireFinitePose(point: TeachPoint) {
        val pose = point.pose
        require(
            pose.x.isFinite() &&
                pose.y.isFinite() &&
                pose.z.isFinite() &&
                pose.rx.isFinite() &&
                pose.ry.isFinite() &&
                pose.rz.isFinite()
        ) {
            "Persisted teach-point pose must be finite"
        }
    }

    private fun requireFinite(values: List<Double>) {
        require(values.all(Double::isFinite)) {
            "Joint values must be finite"
        }
    }
}

class RuntimeSubscription(
    private val onCancel: () -> Unit
) {
    private var cancelled = false

    fun cancel() {
        if (!cancelled) {
            cancelled = true
            onCancel()
        }
    }
}
