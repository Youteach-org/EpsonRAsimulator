package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.domain.EpsonRobotCatalog
import mx.youteachtk.epsonrasimulator.runtime.*
import mx.youteachtk.epsonrasimulator.runtime.io.DigitalIoAddress
import mx.youteachtk.epsonrasimulator.runtime.task.*
import java.util.Locale
import mx.youteachtk.epsonrasimulator.runtime.data.*
import kotlin.math.ceil
import kotlin.math.abs
import kotlin.math.acos
import mx.youteachtk.epsonrasimulator.runtime.motion.RuntimeMotionPlanner
import mx.youteachtk.epsonrasimulator.runtime.motion.CartesianMotionTiming
import mx.youteachtk.epsonrasimulator.runtime.motion.MotionProfileSlice
import mx.youteachtk.epsonrasimulator.domain.CartesianPose
import mx.youteachtk.epsonrasimulator.kinematics.*

enum class EpsonTaskControl { PAUSE, HALT, RESUME, ABORT }

/** Independent, deliberately bounded source subset. All calls run on the runtime owner thread.
 * Local numeric variables, arithmetic, bounded static For/Next, no-argument Call,
 * Speed/SpeedS, Wait/Wait Sw, bounded runtime If Sw/Else/EndIf, On/Off, Go JA/XY, linear Move, source Pn points
 * uploaded .pts, LoadPoints/Merge, Local frames and TLSet/Tool are supported. XY uses the simulator's Z-up base; explicit
 * tool definitions are program-local TCP frames, not replacement CAD tools.
 * Runtime Do/Loop, non-static For/Next and scalar ByVal/return functions use bounded
 * call-site inlining with invocation-time captures and resets. Recursion/ByRef and
 * motion/configuration executes through typed deferred planning from the current pose.
 * Source and static trajectories validate before start; runtime targets validate on entry.
 * Continuations are duplicated per path, bounded to 4096 actions and fewer than 16
 * nested/continuation decision levels; no sensor is sampled while planning. Compiled Epson .obj
 * files are never interpreted; source must be present. Unknown syntax fails closed.
 */
class EpsonSourceProgramController(private val runtime: SharedRuntime, private val files: EpsonProjectFileStore, private val preservedRepository:PreservedVariableRepository?=null) {
    private val id=TaskId("epson-source-program")
    init {
        runtime.setPointSaveCommitHandler {program,save ->
            require(program===ownedProgram && program.id==id) {"Point save belongs to a different program owner"}
            require(files.activeProjectIdentity()==startedProjectIdentity && files.activeProjectGeneration()==startedProjectGeneration) {"Project changed during task execution"}
            val points=save.points.mapValues {(_,p)->EpsonPointData(p.pose,p.local,p.label,p.configuration,p.undefinedMask)}
            files.savePoints(save.file,EpsonPointFileEnvelope.wrap(EpsonPointTable.encode(points)))
            pointTables=pointTables+(save.file to points)
            pointSaveObservers[owner]?.invoke(save.file)
        }
    }
    private sealed interface Step {
        data class ActionBlock(val actions: List<SimAction>): Step
        data class Action(val action: SimAction): Step
        data class Cartesian(val coordinates: List<Double>,val durationMillis: Long): Step
        data class Motion(val statement:EpsonMotionStatement,val durationMillis:Long):Step
        data class Conditional(val condition: DigitalInputCondition,
            val yes: List<Step>, val no: List<Step>): Step
    }
    private data class ResolutionContext(
        val seed: mx.youteachtk.epsonrasimulator.domain.JointState,
        val tool: Matrix4,
        val selectedTool: Int? = null,
        val tools: Map<Int,Matrix4> = mapOf(0 to Matrix4.identity()),
        val points: Map<Int,EpsonPointData>,
        val locals: Map<Int,Matrix4> = mapOf(0 to Matrix4.identity()),
        val linearSpeed: Double = 100.0,
        val linearAcceleration: Double? = null,
        val linearDeceleration: Double? = null,
        val rotationSpeed: Double? = null,
        val rotationAcceleration: Double? = null,
        val rotationDeceleration: Double? = null
    )
    private var preservedDeclarations:List<SpelVariableDeclaration> = emptyList()
    private var globalDeclarations:List<SpelVariableDeclaration> = emptyList()
    private var globalProjectId:String = ""
    private var requiredArguments: Set<String> = emptySet()
    private var functions: Map<String,List<Step>>? = null
    private var pointTables: Map<String,Map<Int,EpsonPointData>> = emptyMap()
    private var ownedProgram: TaskProgram? = null
    private var startedProjectName:String? = null
    private var startedProjectIdentity:String? = null
    private var startedProjectGeneration=-1L
    private var openedProjectName:String? = null
    private var openedProjectIdentity:String? = null
    private var openedProjectGeneration=-1L
    private var openedProjectGuid:String? = null
    private var editorPoints:Map<Int,EpsonPointData>? = null
    private var owner: Any? = null
    private val pointSaveObservers=java.util.IdentityHashMap<Any,(String)->Unit>()
    internal fun observePointSaves(peer:Any,listener:(String)->Unit):RuntimeSubscription {
        pointSaveObservers[peer]=listener
        return RuntimeSubscription {if(pointSaveObservers[peer]===listener) pointSaveObservers.remove(peer)}
    }
    var speedFactor: Int = 100
        private set
    val isOpen: Boolean get() = functions != null
    /** Owner-thread view shared by the native editor and the next source run. */
    internal fun editorProjectIdentity():Pair<String,String>? {
        if(!isOpen || (openedProjectIdentity!=files.activeProjectIdentity() || openedProjectGeneration!=files.activeProjectGeneration())) return null
        return (openedProjectName?.substringBeforeLast('.') ?: return null) to (openedProjectGuid ?: return null)
    }
    internal fun editorCurrentPointFile():String? = if(isOpen && (openedProjectIdentity==files.activeProjectIdentity() && openedProjectGeneration==files.activeProjectGeneration())) "robot1.pts" else null
    internal fun editorPoint(index:Int):EpsonPointData? {
        if(!isOpen || (openedProjectIdentity!=files.activeProjectIdentity() || openedProjectGeneration!=files.activeProjectGeneration())) return null
        editorPoints?.let {return it[index]}
        val task=runtime.state.taskState.tasks[id]
        if(task!=null && task.program===ownedProgram && startedProjectIdentity==openedProjectIdentity && startedProjectGeneration==openedProjectGeneration) {
            return task.motionEnvironment.points[index]?.let {EpsonPointData(it.pose,it.local,it.label,it.configuration,it.undefinedMask)}
        }
        return pointTables["robot1.pts"]?.get(index)
    }
    internal fun canCommitPointFile(name:String,bytes:ByteArray):Boolean {
        if(!name.endsWith(".pts",true)) return false
        if(runtime.state.taskState.tasks.values.any {it.status in ACTIVE}) return false
        if(isOpen && (openedProjectIdentity!=files.activeProjectIdentity() || openedProjectGeneration!=files.activeProjectGeneration())) return false
        return try {EpsonPointTable.parse(bytes);true} catch(_:IllegalArgumentException){false}
    }
    internal fun pointFileCommitted(name:String,bytes:ByteArray) {
        if(!isOpen || (openedProjectIdentity!=files.activeProjectIdentity() || openedProjectGeneration!=files.activeProjectGeneration())) return
        check(canCommitPointFile(name,bytes))
        val key=name.lowercase(Locale.ROOT);val points=EpsonPointTable.parse(bytes)
        pointTables=pointTables+(key to points)
        if(key=="robot1.pts") editorPoints=points
    }
    var lastOpenError: String? = null
        private set

    fun setSpeedFactor(value: Int): Boolean {
        if (value !in 1..100 || runtime.state.taskState.tasks.values.any { it.status in ACTIVE }) return false
        speedFactor=value
        return true
    }
    fun controlAll(peer: Any, operation: EpsonTaskControl): Boolean =
        control(peer,runtime.state.taskState.order.indexOf(id)+1,operation)

    /** Subscribe only on the runtime owner thread; never expose another peer's task. */
    fun observe(peer: Any, listener: (Int,SimTaskState) -> Unit): RuntimeSubscription = runtime.subscribe { state ->
        val task=state.taskState.tasks[id]
        if(owner === peer && task != null && task.program === ownedProgram)
            listener(state.taskState.order.indexOf(id)+1,task)
    }

    fun open(): Boolean {
        lastOpenError=null
        if (runtime.state.taskState.tasks.values.any { it.status in ACTIVE }) {
            lastOpenError="Stop the active task before opening the project"
            return false
        }
        functions=null
        openedProjectName=null;openedProjectIdentity=null;openedProjectGeneration=-1L;openedProjectGuid=null;editorPoints=null
        requiredArguments=emptySet()
        pointTables=emptyMap()
        if (runtime.state.activeRobotId != EpsonRobotCatalog.C4_A601S.id) {
            lastOpenError="RC+ source execution requires the simulated C4-A601S"
            return false
        }
        return try {
            val snapshot=files.snapshot()
            val tables=snapshot.filterKeys {it.endsWith(".pts")}.mapValues {EpsonPointTable.parse(it.value)}
            val compiled=compile(snapshot)
            globalProjectId=java.security.MessageDigest.getInstance("SHA-256").run {
                val projectName=files.activeProjectName().orEmpty().toByteArray(Charsets.UTF_8)
                update(java.nio.ByteBuffer.allocate(4).putInt(projectName.size).array());update(projectName)
                snapshot.filterKeys {it.endsWith(".prg") || it.endsWith(".pts")}.toSortedMap().forEach {(path,bytes)->
                    val name=path.toByteArray(Charsets.UTF_8)
                    update(java.nio.ByteBuffer.allocate(4).putInt(name.size).array());update(name)
                    update(java.nio.ByteBuffer.allocate(4).putInt(bytes.size).array());update(bytes)
                }
                digest().joinToString("") {"%02x".format(it.toInt() and 255)}
            }
            openedProjectName=files.activeProjectName()
            openedProjectIdentity=files.activeProjectIdentity()
            openedProjectGeneration=files.activeProjectGeneration()
            openedProjectGuid=openedProjectName?.let {snapshot[it]}?.toString(Charsets.US_ASCII)?.let {
                Regex("(?m)^\\s*sGUID=\"([0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12})\"\\s*$").find(it)?.groupValues?.get(1)
            }
            pointTables=tables;editorPoints=tables["robot1.pts"].orEmpty();functions=compiled;true
        } catch (error: java.io.IOException) {
            lastOpenError="Point storage could not be read: ${error.message}";false
        } catch (error: IllegalArgumentException) {
            lastOpenError=(error.message?.takeIf { it.isNotBlank() && it!="Failed requirement." }
                ?: "Source or point data exceeds the supported syntax, values or execution limits").take(250)
            false
        }
    }
    /** A reconnected GUI closes the previous project before recompiling.
     * Keep committed files and terminal task identity for a later reopen. */
    fun closeProject(): Boolean {
        if (runtime.state.taskState.tasks.values.any { it.status in ACTIVE }) return false
        functions=null
        openedProjectName=null;openedProjectIdentity=null;openedProjectGeneration=-1L;openedProjectGuid=null;editorPoints=null
        requiredArguments=emptySet()
        pointTables=emptyMap()
        owner=null
        return true
    }
    fun start(peer: Any, function: String, resetGlobals:Boolean=false): Boolean {
        if((openedProjectIdentity!=files.activeProjectIdentity() || openedProjectGeneration!=files.activeProjectGeneration())) return false
        if(function.lowercase(Locale.ROOT) in requiredArguments) return false
        val actions=functions?.get(function.lowercase(Locale.ROOT)) ?: return false
        if(actions.isEmpty()) return false // configuration-only helpers are callable, not runnable entry points
        val state=runtime.state
        if (state.activeRobotId != EpsonRobotCatalog.C4_A601S.id || state.collisionStop != null || state.motionOwner != null ||
            state.taskState.tasks.values.any { it.status in ACTIVE }) return false
        val existing=state.taskState.tasks[id]?.program
        if (existing != null && existing !== ownedProgram || existing == null && state.taskState.order.size >= 32) return false
        // Resolve the entire trajectory before loading any task or changing I/O.
        // Replan from the current pose on every start, never a stale open-project seed.
        val resolved=try {
            var cartesianCount=0
            var resolvedCount=0
            val tcp=state.toolState.activeToolId?.let {state.toolState.definitions.getValue(it).tool.tcp} ?: CartesianPose(0.0,0.0,0.0)
            fun resolve(path: List<Step>, context: ResolutionContext, baseIndex: Int = 0): List<SimAction> {
            var seed=context.seed
            var tool=context.tool
            var selectedTool=context.selectedTool
            val tools=context.tools.toMutableMap()
            val points=context.points.toMutableMap()
            val locals=context.locals.toMutableMap()
            var linearSpeed=context.linearSpeed
            var linearAcceleration=context.linearAcceleration
            var linearDeceleration=context.linearDeceleration
            var rotationSpeed=context.rotationSpeed
            var rotationAcceleration=context.rotationAcceleration
            var rotationDeceleration=context.rotationDeceleration
            val result=mutableListOf<SimAction>()
            for(step in path) {
                val action=when(step) {
                    is Step.Conditional -> {
                        val fork=ResolutionContext(seed,tool,selectedTool,tools.toMap(),points.toMap(),locals.toMap(),linearSpeed,linearAcceleration,linearDeceleration,rotationSpeed,rotationAcceleration,rotationDeceleration)
                        val yes=resolve(step.yes,fork,baseIndex+result.size+1)
                        val no=resolve(step.no,fork,baseIndex+result.size+yes.size+2)
                        resolvedCount+=2;require(resolvedCount<=4096)
                        result+=if(step.condition is DigitalInputCondition.Input)
                            SimAction.BranchInput(step.condition.address,step.condition.expected,yes.size+1)
                        else SimAction.BranchCondition(step.condition,yes.size+1)
                        result+=yes
                        result+=SimAction.Jump(no.size)
                        result+=no
                        return result
                    }
                    is Step.ActionBlock -> {
                        val offset=baseIndex+result.size
                        for(item in step.actions) {
                            require(++resolvedCount<=4096)
                            result+=when(item) {
                                is SimAction.JumpTo -> item.copy(targetIndex=item.targetIndex+offset)
                                is SimAction.BranchTo -> item.copy(falseTargetIndex=item.falseTargetIndex+offset)
                                else -> item
                            }
                        }
                        continue
                    }
                    is Step.Action -> step.action
                    is Step.Motion -> {
                        when(val s=step.statement) {
                            is EpsonMotionStatement.DefinePoint -> {points[s.index]=EpsonPointData(s.pose,s.local,points[s.index]?.label.orEmpty());continue}
                            is EpsonMotionStatement.LoadPoints -> {
                                val loaded=requireNotNull(pointTables[s.file])
                                if(!s.merge) points.clear()
                                points.putAll(loaded)
                                val labels=points.values.map {it.label.lowercase(Locale.ROOT)}.filter {it.isNotEmpty()}
                                require(labels.distinct().size==labels.size)
                                continue
                            }
                            is EpsonMotionStatement.DefineLocal -> {locals[s.index]=SimulationPoseTransforms.fromPose(s.pose);continue}
                            is EpsonMotionStatement.DefineTool -> {
                                tools[s.index]=SimulationPoseTransforms.fromPose(s.pose)
                                if(selectedTool==s.index) tool=tools.getValue(s.index)
                                continue
                            }
                            is EpsonMotionStatement.SelectTool -> {tool=requireNotNull(tools[s.index]);selectedTool=s.index;continue}
                            is EpsonMotionStatement.LinearSpeed -> {linearSpeed=s.mmPerSecond;continue}
                            is EpsonMotionStatement.LinearAcceleration -> {linearAcceleration=s.acceleration;linearDeceleration=s.deceleration;continue}
                            is EpsonMotionStatement.RotationSpeed -> {rotationSpeed=s.degreesPerSecond;continue}
                            is EpsonMotionStatement.RotationAcceleration -> {rotationAcceleration=s.acceleration;rotationDeceleration=s.deceleration;continue}
                            is EpsonMotionStatement.Move -> {
                                require(++cartesianCount<=32)
                                val point=s.pose?.let {EpsonPointData(it)} ?: requireNotNull(if(s.label!=null) points.values.singleOrNull {it.label.equals(s.label,true)} else points[s.point])
                                require(point.coordinatesDefined) {"Point has undefined coordinates"}
                                val frame=requireNotNull(locals[s.local ?: point.local])
                                val target=SimulationFrames.cadToSimulationTransform.inverseRigid()*frame*SimulationPoseTransforms.fromPose(point.pose)
                                val environment=TaskMotionEnvironment(tool=tool,linearSpeed=linearSpeed,linearAcceleration=linearAcceleration,linearDeceleration=linearDeceleration,rotationSpeed=rotationSpeed,rotationAcceleration=rotationAcceleration,rotationDeceleration=rotationDeceleration)
                                val planned=RuntimeMotionPlanner.planCartesian(seed,tool,target,s.linear,step.durationMillis,environment,s.rot,point.configuration)
                                resolvedCount+=planned.size;require(resolvedCount<=4096)
                                result+=planned;seed=planned.last().target
                                continue
                            }
                        }
                    }
                    is Step.Cartesian -> {
                        require(++cartesianCount<=32)
                        val v=step.coordinates
                        val world=SimulationPoseTransforms.fromPose(CartesianPose(v[0],v[1],v[2],v[5],v[4],v[3]))
                        val target=SimulationFrames.cadToSimulationTransform.inverseRigid()*world
                        val joints=requireNotNull(C4ConfigurationIk.solve(target,seed,tool,TaskPointConfiguration.NATIVE_XY))
                        SimAction.MoveJoints(joints,step.durationMillis)
                    }
                }
                if(action is SimAction.MoveJoints) seed=action.target
                require(++resolvedCount<=4096)
                result+=action
            }
            return result
            }
            resolve(actions,ResolutionContext(state.jointState,SimulationPoseTransforms.fromPose(tcp),points=pointTables["robot1.pts"].orEmpty())).also {require(it.any {action -> action !is SimAction.AssignNumeric || !action.initializesLocal})}
        } catch(_: IllegalArgumentException) { return false }
        val scaled=try {
            resolved.map {
                if(it is SimAction.MoveJoints) {
                    val duration=ceil(it.durationMillis.toDouble()*100.0/speedFactor)
                    require(duration.isFinite() && duration>=1.0 && duration<Long.MAX_VALUE.toDouble()) { "Scaled motion duration exceeds clock range" }
                    it.copy(durationMillis=duration.toLong())
                } else it
            }
        } catch(_:IllegalArgumentException) { return false }
        val tables=pointTables.mapValues {(_,points)->points.mapValues {(_,point)->TaskMotionPoint(point.pose,point.local,point.label,point.configuration,point.undefinedMask)}}
        val tcp=state.toolState.activeToolId?.let {state.toolState.definitions.getValue(it).tool.tcp} ?: CartesianPose(0.0,0.0,0.0)
        val environment=TaskMotionEnvironment(tool=SimulationPoseTransforms.fromPose(tcp),points=tables["robot1.pts"].orEmpty(),pointTables=tables,nativeSpeedFactor=speedFactor)
        val next=TaskProgram(id,function,scaled,sourceName="RC+ uploaded source",functionName=function,initialMotionEnvironment=environment)
        return try {
            val globals=if(resetGlobals || state.taskState.globalProjectId!=globalProjectId)
                SpelVariableStore(SpelVariableLifetime.GLOBAL).declare(*globalDeclarations.toTypedArray()) else state.taskState.globalVariables
            val preserved=if(state.taskState.globalProjectId==globalProjectId) state.taskState.preservedVariables else {
                val loaded=preservedRepository?.load(globalProjectId)
                if(loaded==null) SpelVariableStore(SpelVariableLifetime.PRESERVED).declare(*preservedDeclarations.toTypedArray())
                else {
                    require(loaded.lifetime==SpelVariableLifetime.PRESERVED)
                    val entries=loaded.exportSnapshot().entries.associateBy {it.name.lowercase(Locale.ROOT)}
                    require(entries.keys==preservedDeclarations.map {it.name.lowercase(Locale.ROOT)}.toSet()) {"Preserved schema mismatch"}
                    preservedDeclarations.forEach {declaration ->
                        val entry=entries.getValue(declaration.name.lowercase(Locale.ROOT))
                        require(entry.type==declaration.type && entry.upperBounds.size==declaration.upperBounds.size) {"Preserved schema mismatch"}
                    }
                    loaded
                }
            }
            runtime.dispatch(if (existing == null) RuntimeCommand.LoadTask(next,globals,globalProjectId,preserved) else RuntimeCommand.ReloadTerminalTask(existing,next,globals,globalProjectId,preserved))
            ownedProgram=runtime.state.taskState.tasks.getValue(id).program
            editorPoints=null
            startedProjectName=files.activeProjectName()
            startedProjectIdentity=files.activeProjectIdentity()
            startedProjectGeneration=files.activeProjectGeneration()
            owner=peer
            if(runtime.state.taskState.tasks[id]?.failureMessage?.startsWith("Preserved persistence failed")==true) return false
            runtime.dispatch(RuntimeCommand.StartTask(id))
            if(runtime.state.taskState.tasks[id]?.failureMessage?.startsWith("Preserved persistence failed")==true) return false
            runtime.dispatch(RuntimeCommand.StartClock)
            true
        } catch (_: java.io.IOException) {false} catch (_: IllegalArgumentException) {
            disconnect(peer); false
        }
    }
    fun control(peer: Any, slot: Int, operation: EpsonTaskControl): Boolean {
        val state=runtime.state
        val task=state.taskState.tasks[id] ?: return false
        if (owner !== peer || task.program !== ownedProgram || slot != state.taskState.order.indexOf(id)+1 ||
            (state.collisionStop != null && operation != EpsonTaskControl.ABORT) || task.status !in ACTIVE) return false
        if (operation == EpsonTaskControl.RESUME && task.status !in setOf(TaskStatus.HALTED,TaskStatus.PAUSED)) return false
        return try {
            runtime.dispatch(when(operation) {
                EpsonTaskControl.PAUSE -> RuntimeCommand.PauseTask(id)
                EpsonTaskControl.HALT -> RuntimeCommand.HaltTask(id)
                EpsonTaskControl.RESUME -> RuntimeCommand.ResumeTask(id)
                EpsonTaskControl.ABORT -> RuntimeCommand.StopTask(id)
            })
            true
        } catch (_: IllegalArgumentException) { false }
    }
    fun disconnect(peer: Any) {
        if (owner !== peer) return
        val state=runtime.state
        val task=state.taskState.tasks[id]
        if (task?.program === ownedProgram && task != null &&
            task.status !in setOf(TaskStatus.FINISHED,TaskStatus.ABORTED)) runtime.dispatch(RuntimeCommand.StopTask(id))
        owner=null
    }

    private sealed interface Instruction {
        data class ActionBlock(val actions: List<SimAction>): Instruction
        data class Action(val action: SimAction): Instruction
        data class Call(val name: String): Instruction
        data class Speed(val percent: Int): Instruction
        data class Cartesian(val coordinates: List<Double>): Instruction
        data class Motion(val statement:EpsonMotionStatement):Instruction
        data class Conditional(val condition: DigitalInputCondition): Instruction
        data object Otherwise: Instruction
        data object EndConditional: Instruction
    }
    private fun compile(snapshot: Map<String,ByteArray>): Map<String,List<Step>> {
        val definitions=linkedMapOf<String,MutableList<Instruction>>()
        var instructions=0
        val expanded=EpsonStructuredSource.expand(snapshot)
        globalDeclarations=expanded.globals.filter {it.name.lowercase(Locale.ROOT) !in expanded.preserved}
        preservedDeclarations=expanded.globals.filter {it.name.lowercase(Locale.ROOT) in expanded.preserved}
        requiredArguments=expanded.requiredArguments
        val sources=expanded.sources.filterKeys { it.endsWith(".prg") }
        require(sources.isNotEmpty())
        for (bytes in sources.values) {
            require(bytes.all { (it.toInt() and 255) in 32..126 || it.toInt() in listOf(9,10,13) })
            var current: MutableList<Instruction>? = null
            for (raw in bytes.toString(Charsets.US_ASCII).lineSequence()) {
                val line=raw.substringBefore('\'').trim()
                if (line.isEmpty()) continue
                val start=FUNCTION.matchEntire(line)
                if (start != null) {
                    require(current == null && definitions.size < 128)
                    val name=start.groupValues[1].lowercase(Locale.ROOT)
                    require(name !in definitions)
                    current=mutableListOf(); definitions[name]=current; continue
                }
                if (line.equals("Fend",true)) { require(current != null); current=null; continue }
                val target=requireNotNull(current)
                require(++instructions <= 4096)
                if(line.startsWith("@Runtime ")) {
                    target.add(Instruction.ActionBlock(expanded.runtimeFunctions.getValue(line.removePrefix("@Runtime "))));continue
                }
                if(line.startsWith("@Action ")) {
                    target.add(Instruction.Action(expanded.actions[line.removePrefix("@Action ").toInt()]));continue
                }
                val branch=CONDITIONAL.matchEntire(line)
                if(branch!=null) {
                    val condition=expanded.conditions[branch.groupValues[1].removePrefix("@").toInt()]
                    target.add(Instruction.Conditional(condition));continue
                }
                if(line.equals("Else",true)) {target.add(Instruction.Otherwise);continue}
                if(line.equals("EndIf",true)) {target.add(Instruction.EndConditional);continue}
                EpsonMotionStatement.parse(line)?.let {target.add(Instruction.Motion(it))}?.also {continue}
                val call=CALL.matchEntire(line)
                if (call != null) { target.add(Instruction.Call(call.groupValues[1].lowercase(Locale.ROOT))); continue }
                val speed=SPEED.matchEntire(line)
                if (speed != null) {
                    val value=requireNotNull(speed.groupValues[1].toIntOrNull()); require(value in 1..100)
                    target.add(Instruction.Speed(value)); continue
                }
                val wait=WAIT.matchEntire(line)
                val input=INPUT.matchEntire(line)
                val output=OUTPUT.matchEntire(line)
                val move=GO.matchEntire(line)
                val cartesian=XY.matchEntire(line)
                if(cartesian!=null) {
                    val values=cartesian.groupValues[1].split(',').map {requireNotNull(it.trim().toDoubleOrNull())}
                    require(values.size==6 && values.all {it.isFinite()})
                    require(values.take(3).all {kotlin.math.abs(it)<=2000} && values.drop(3).all {kotlin.math.abs(it)<=360})
                    target.add(Instruction.Cartesian(values));continue
                }
                val action: SimAction = when {
                    input != null -> {
                        val address=requireNotNull(input.groupValues[1].toIntOrNull()); require(address in 0..4095)
                        SimAction.WaitForInput(DigitalIoAddress(address),input.groupValues[2].equals("On",true))
                    }
                    wait != null -> {
                        val seconds=requireNotNull(wait.groupValues[1].toDoubleOrNull())
                        require(seconds.isFinite() && seconds in 0.0..120.0)
                        SimAction.Delay(ceil(seconds*1000).toLong())
                    }
                    output != null -> {
                        val address=requireNotNull(output.groupValues[2].toIntOrNull())
                        require(address in 0..4095)
                        SimAction.SetOutput(DigitalIoAddress(address),output.groupValues[1].equals("On",true))
                    }
                    move != null -> {
                        val angles=move.groupValues[1].split(',').map { requireNotNull(it.trim().toDoubleOrNull()) }
                        require(angles.size == 6 && angles.all { it.isFinite() })
                        require(angles.indices.all { runtime.activeRobot().joints[it].contains(angles[it]) })
                        SimAction.MoveJoints(runtime.activeRobot().validatedState(angles),2000)
                    }
                    else -> throw IllegalArgumentException("Unsupported SPEL source statement")
                }
                target.add(Instruction.Action(action))
            }
            require(current == null)
        }
        require(definitions.isNotEmpty())
        var expansionVisits=0
        fun inline(name: String, stack: Set<String>, result: MutableList<Instruction>) {
            require(++expansionVisits<=16384 && name !in stack && stack.size<32)
            for(instruction in requireNotNull(definitions[name])) {
                require(++expansionVisits<=16384)
                if(instruction is Instruction.Call) inline(instruction.name,stack+name,result)
                else {require(result.size<4096);result.add(instruction)}
            }
        }
        var stepCount=0
        fun expand(body: List<Instruction>, initialSpeed: Int, decisionDepth: Int = 0): List<Step> {
            require(decisionDepth<16) { "Too many runtime decisions on one path" }
            val result=mutableListOf<Step>()
            var speed=initialSpeed
            for((index,instruction) in body.withIndex()) {
                require(++expansionVisits<=16384)
                if(instruction is Instruction.Conditional) {
                    var nesting=0;var otherwise=-1;var end=-1
                    for(i in index+1 until body.size) {
                        when(body[i]) {
                            is Instruction.Conditional -> nesting++
                            Instruction.EndConditional -> if(nesting==0) {end=i;break} else nesting--
                            Instruction.Otherwise -> if(nesting==0) {require(otherwise<0);otherwise=i}
                            else -> Unit
                        }
                    }
                    require(end>=0)
                    val tail=body.drop(end+1)
                    val yes=body.subList(index+1,if(otherwise<0) end else otherwise)+tail
                    val no=(if(otherwise<0) emptyList() else body.subList(otherwise+1,end))+tail
                    require(++stepCount<=4096)
                    result.add(Step.Conditional(instruction.condition,expand(yes,speed,decisionDepth+1),expand(no,speed,decisionDepth+1)))
                    // Each arm owns its continuation: speed/configuration and later
                    // Cartesian planning follow the actual path, not the other arm.
                    return result
                }
                when(instruction) {
                    is Instruction.ActionBlock -> {require(++stepCount<=4096);result.add(Step.ActionBlock(instruction.actions))}
                    is Instruction.Speed -> speed=instruction.percent
                    is Instruction.Action -> {
                        require(++stepCount<=4096)
                        val action=instruction.action
                        result.add(Step.Action(if(action is SimAction.MoveJoints) action.copy(durationMillis=ceil(action.durationMillis*100.0/speed).toLong()) else action))
                    }
                    is Instruction.Cartesian -> {require(++stepCount<=4096);result.add(Step.Cartesian(instruction.coordinates,ceil(2000*100.0/speed).toLong()))}
                    is Instruction.Motion -> {require(++stepCount<=4096);result.add(Step.Motion(instruction.statement,ceil(2000*100.0/speed).toLong()))}
                    else -> throw IllegalArgumentException("Unbalanced conditional")
                }
            }
            return result
        }
        return definitions.keys.associateWith { name ->
            stepCount=0
            val inlined=mutableListOf<Instruction>();inline(name,emptySet(),inlined)
            expand(inlined,100)
        }
    }
    private companion object {
        val ACTIVE=setOf(TaskStatus.RUNNING,TaskStatus.WAITING,TaskStatus.PAUSED,TaskStatus.HALTED)
        val FUNCTION=Regex("Function\\s+([A-Za-z_][A-Za-z0-9_]*)",RegexOption.IGNORE_CASE)
        val CALL=Regex("Call\\s+([A-Za-z_][A-Za-z0-9_]*)",RegexOption.IGNORE_CASE)
        val WAIT=Regex("Wait\\s+(\\S+)",RegexOption.IGNORE_CASE)
        val INPUT=Regex("Wait\\s+Sw\\s*\\(\\s*(\\d+)\\s*\\)\\s*=\\s*(On|Off)",RegexOption.IGNORE_CASE)
        val CONDITIONAL=Regex("If\\s+(.+)\\s+Then",RegexOption.IGNORE_CASE)
        val SPEED=Regex("Speed\\s+(\\d+)",RegexOption.IGNORE_CASE)
        val OUTPUT=Regex("(On|Off)\\s+(\\d+)",RegexOption.IGNORE_CASE)
        val GO=Regex("Go\\s+JA\\s*\\(([^()]*)\\)",RegexOption.IGNORE_CASE)
        val XY=Regex("Go\\s+XY\\s*\\(([^()]*)\\)",RegexOption.IGNORE_CASE)
    }
}
