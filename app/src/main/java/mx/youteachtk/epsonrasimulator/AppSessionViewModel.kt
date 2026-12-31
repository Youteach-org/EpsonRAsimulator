package mx.youteachtk.epsonrasimulator

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import mx.youteachtk.epsonrasimulator.runtime.clock.SimulationTicker
import mx.youteachtk.epsonrasimulator.project.persistence.DocumentTreeSelection
import mx.youteachtk.epsonrasimulator.project.persistence.ProjectPersistenceController
import mx.youteachtk.epsonrasimulator.project.persistence.ProjectPersistenceState
import mx.youteachtk.epsonrasimulator.project.persistence.ProjectPersistenceSubscription
import mx.youteachtk.epsonrasimulator.project.persistence.PersistenceStartupStatus
import mx.youteachtk.epsonrasimulator.project.persistence.ProjectReplacementDecision
import mx.youteachtk.epsonrasimulator.project.persistence.session.AppProjectSessionPersistence
import mx.youteachtk.epsonrasimulator.project.persistence.session.PersistedExperience
import mx.youteachtk.epsonrasimulator.ui.visual.programming.VisualProgrammingSession
import mx.youteachtk.epsonrasimulator.runtime.AppRuntimeBundle
import mx.youteachtk.epsonrasimulator.runtime.AppRuntimeFactory
import mx.youteachtk.epsonrasimulator.ui.rcplus.RcPlusWorkspaceCatalog
import mx.youteachtk.epsonrasimulator.ui.rcplus.command.RcCommandWindowSession
import mx.youteachtk.epsonrasimulator.ui.rcplus.project.RcProjectNavigationSession
import mx.youteachtk.epsonrasimulator.ui.rcplus.robotmanager.RcRobotManagerSession
import mx.youteachtk.epsonrasimulator.ui.rcplus.run.RcRunWindowSession
import mx.youteachtk.epsonrasimulator.ui.rcplus.workspace.RcWorkspaceSession

enum class AppExperience {
    RCPLUS_TRAINER,
    VISUAL_LAB
}

class AppSessionViewModel(
    initialBundle: AppRuntimeBundle = AppRuntimeFactory.createDefault(mountSchoolGripper = true),
    val persistence: ProjectPersistenceController? = null,
    private val preservedVariables: mx.youteachtk.epsonrasimulator.runtime.data.PreservedVariableRepository? = null,
    private val savedPoints: mx.youteachtk.epsonrasimulator.epson.protocol.SavedPointRepository? = null
) : ViewModel() {
    val bundle: AppRuntimeBundle = initialBundle
    private val simulationTicker = SimulationTicker(bundle.runtime, viewModelScope)
    private val epsonProtocol = mx.youteachtk.epsonrasimulator.epson.protocol.EpsonSimulationProtocol(
        java.security.SecureRandom().nextInt(65536))
    // This existing gateway only evaluates Print literals; it never reads/writes runtime.
    private val epsonPrintGateway = mx.youteachtk.epsonrasimulator.ui.rcplus.command.RcLocalSpelCommandGateway(bundle.runtime)
    private val epsonCommands = mx.youteachtk.epsonrasimulator.epson.protocol.EpsonCommandProtocol(epsonProtocol) { text ->
        (epsonPrintGateway.execute(text) as? mx.youteachtk.epsonrasimulator.ui.rcplus.command.RcCommandExecutionResult.Success)
            ?.outputLines?.singleOrNull()
    }
    // One layout feeds both channel inventory and canonical I/O operations.
    private val epsonIoLayout = mx.youteachtk.epsonrasimulator.runtime.io.IoLayout(0..4095, 0..4095)
    private val epsonConfiguration = mx.youteachtk.epsonrasimulator.epson.protocol.EpsonRobotConfigurationProtocol(
        epsonProtocol.greeting().fieldB) {
        mx.youteachtk.epsonrasimulator.epson.protocol.EpsonRobotConfigurationSnapshot(
            bundle.runtime.activeRobot(), ioLayout = epsonIoLayout)
    }
    private val epsonControllerState = mx.youteachtk.epsonrasimulator.epson.protocol.EpsonControllerStateProtocol(
        epsonProtocol.greeting().fieldB) {
        if (bundle.runtime.state.activeRobotId != mx.youteachtk.epsonrasimulator.domain.EpsonRobotCatalog.C4_A601S.id) null
        else mx.youteachtk.epsonrasimulator.epson.protocol.EpsonControllerStateSnapshot(bundle.runtime.state.collisionStop != null)
    }
    private val epsonTasks = mx.youteachtk.epsonrasimulator.epson.protocol.EpsonTaskStatusProtocol(
        epsonProtocol.greeting().fieldB) { bundle.runtime.state.taskState }
    private val epsonIo = mx.youteachtk.epsonrasimulator.epson.protocol.runtimeIoProtocol(
        epsonProtocol.greeting().fieldB, bundle.runtime, epsonIoLayout)
    private val epsonMotion = mx.youteachtk.epsonrasimulator.epson.protocol.EpsonJointMotionController(bundle.runtime)
    private val epsonFiles = mx.youteachtk.epsonrasimulator.epson.protocol.EpsonProjectFileStore(savedPoints)
    private val epsonSourcePrograms = mx.youteachtk.epsonrasimulator.epson.protocol.EpsonSourceProgramController(bundle.runtime,epsonFiles,preservedVariables).also {
        bundle.runtime.setPreservedCommitHandler(preservedVariables?.let { repository ->
            { projectId, store -> repository.save(projectId, store) }
        })
    }
    val epsonServer = mx.youteachtk.epsonrasimulator.epson.protocol.EpsonTcpServer(
        greeting = epsonProtocol::greeting, handler = epsonCommands::exchange).apply {
        // USB enumeration opens the backend before the user presses Connect in RC+.
        // Keep that foreground-only wait bounded, matching the verified USB host.
        setIdleTimeoutMillis(300000)
        setSessionFactory { emit, abort ->
            mx.youteachtk.epsonrasimulator.epson.protocol.EpsonRemoteMotionSession(
                epsonProtocol, epsonCommands, epsonMotion,
                { action -> viewModelScope.launch { action() } }, emit, abort, epsonConfiguration, epsonControllerState, epsonTasks,
                mx.youteachtk.epsonrasimulator.epson.protocol.EpsonFileTransferProtocol(epsonProtocol.greeting().fieldB,epsonFiles,
                    beforePointCommit=epsonSourcePrograms::canCommitPointFile,pointCommitted=epsonSourcePrograms::pointFileCommitted,
                    persistPointCommit={epsonSourcePrograms.editorProjectIdentity()!=null}),
                mx.youteachtk.epsonrasimulator.epson.protocol.EpsonProgramProtocol(epsonProtocol.greeting().fieldB,epsonSourcePrograms,
                    diagnostic=this::reportProgramDiagnostic,emit=emit),
                io = epsonIo,
                points = mx.youteachtk.epsonrasimulator.epson.protocol.EpsonPointEditorProtocol(epsonProtocol.greeting().fieldB,
                    epsonSourcePrograms::editorPoint,epsonSourcePrograms::editorCurrentPointFile,epsonSourcePrograms::editorProjectIdentity))
        }
        setStartAllowed(false)
    }
    fun setForeground(value: Boolean) {
        simulationTicker.setForeground(value)
        epsonServer.setStartAllowed(value)
    }
    val visualProgrammingSession = VisualProgrammingSession()
    val visualProgrammingAdapter = bundle.adapters.visualSourceLanguageFor(
        bundle.runtime.state.simulatorAdapterId
    )

    val simulator = bundle.adapters.requireSimulator(
        bundle.runtime.state.simulatorAdapterId
    )

    val workspaceSession = RcWorkspaceSession(
        commandRegistry = RcPlusWorkspaceCatalog.commandRegistry,
        toolRegistry = RcPlusWorkspaceCatalog.toolRegistry,
        capabilities = simulator.capabilities
    )

    val projectNavigationSession =
        RcProjectNavigationSession()

    val robotManagerSession =
        RcRobotManagerSession()

    val commandWindowSession =
        RcCommandWindowSession()

    val runWindowSession =
        RcRunWindowSession()

    var activeExperience: AppExperience? by mutableStateOf(null)
        private set

    var persistenceState: ProjectPersistenceState by mutableStateOf(
        persistence?.state ?: ProjectPersistenceState(
            startup = PersistenceStartupStatus.READY
        )
    )
        private set

    private val sessionPersistence =
        persistence?.let {
            AppProjectSessionPersistence(
                bundle = bundle,
                workspaceSession = workspaceSession,
                projectNavigationSession =
                    projectNavigationSession,
                robotManagerSession = robotManagerSession,
                visualProgrammingSession =
                    visualProgrammingSession,
                activeExperience = {
                    when (activeExperience) {
                        AppExperience.RCPLUS_TRAINER ->
                            PersistedExperience.RCPLUS_TRAINER
                        AppExperience.VISUAL_LAB ->
                            PersistedExperience.VISUAL_LAB
                        null -> null
                    }
                },
                restoreExperience = { restored ->
                    activeExperience = when (restored) {
                        PersistedExperience.RCPLUS_TRAINER ->
                            AppExperience.RCPLUS_TRAINER
                        PersistedExperience.VISUAL_LAB ->
                            AppExperience.VISUAL_LAB
                        null -> null
                    }
                }
            )
        }

    private var persistenceSubscription:
        ProjectPersistenceSubscription? = null

    init {
        if (persistence != null && sessionPersistence != null) {
            persistence.attachSessionPersistence(
                sessionPersistence
            )
            persistenceSubscription =
                persistence.subscribe {
                    persistenceState = it
                }
            persistence.start()
        }
    }

    fun importTreeSelected(selection: DocumentTreeSelection) {
        persistence?.requestImport(selection)
    }

    fun exportTreeSelected(selection: DocumentTreeSelection) {
        persistence?.exportTo(selection)
    }

    fun createLocalProject(name: String) { persistence?.requestCreateLocal(name) }

    fun saveProject() { persistence?.saveNow() }

    fun resolveProjectReplacement(decision: ProjectReplacementDecision) {
        persistence?.resolveReplacement(decision)
    }

    fun dismissPersistenceMessage() { persistence?.dismissMessage() }

    override fun onCleared() {
        epsonServer.setStartAllowed(false)
        epsonMotion.close()
        simulationTicker.close()
        persistenceSubscription?.cancel()
        persistence?.close()
        super.onCleared()
    }

    fun selectExperience(experience: AppExperience) {
        if (activeExperience == experience) return
        if (activeExperience != null) pauseVisibleSimulation()
        activeExperience = experience
        sessionPersistence?.notifyExternalSessionChange()
    }

    private fun pauseVisibleSimulation() {
        val runtime = bundle.runtime
        val owner = runtime.state.motionOwner
        if (owner != null && runtime.state.taskState.tasks.getValue(owner).status in setOf(
            mx.youteachtk.epsonrasimulator.runtime.task.TaskStatus.RUNNING,
            mx.youteachtk.epsonrasimulator.runtime.task.TaskStatus.WAITING)) {
            runtime.dispatch(mx.youteachtk.epsonrasimulator.runtime.RuntimeCommand.PauseTask(owner))
        }
        runtime.dispatch(mx.youteachtk.epsonrasimulator.runtime.RuntimeCommand.PauseClock)
    }

    fun clearExperience() {
        if (activeExperience == null) return
        pauseVisibleSimulation()
        activeExperience = null
        sessionPersistence?.notifyExternalSessionChange()
    }
}
