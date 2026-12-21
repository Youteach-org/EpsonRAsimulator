package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.domain.EpsonRobotCatalog
import mx.youteachtk.epsonrasimulator.runtime.*
import mx.youteachtk.epsonrasimulator.runtime.io.DigitalIoAddress
import mx.youteachtk.epsonrasimulator.runtime.task.*
import java.util.Locale
import kotlin.math.ceil
import mx.youteachtk.epsonrasimulator.domain.CartesianPose
import mx.youteachtk.epsonrasimulator.kinematics.*

enum class EpsonTaskControl { PAUSE, HALT, RESUME, ABORT }

/** Independent, deliberately bounded source subset. All calls run on the runtime owner thread.
 * Local numeric variables, arithmetic, bounded For/Next, no-argument Call,
 * Speed/SpeedS, Wait/Wait Sw, On/Off, Go JA/XY, linear Move, source Pn points
 * uploaded .pts, LoadPoints/Merge, Local frames and TLSet/Tool are supported. XY uses the simulator's Z-up base; explicit
 * tool definitions are program-local TCP frames, not replacement CAD tools.
 * Every source is validated before any task starts. Compiled Epson .obj
 * files are never interpreted; source must be present. Unknown syntax fails closed.
 */
class EpsonSourceProgramController(private val runtime: SharedRuntime, private val files: EpsonProjectFileStore) {
    private val id=TaskId("epson-source-program")
    private sealed interface Step {
        data class Action(val action: SimAction): Step
        data class Cartesian(val coordinates: List<Double>,val durationMillis: Long): Step
        data class Motion(val statement:EpsonMotionStatement,val durationMillis:Long):Step
    }
    private var functions: Map<String,List<Step>>? = null
    private var pointTables: Map<String,Map<Int,EpsonPointData>> = emptyMap()
    private var ownedProgram: TaskProgram? = null
    private var owner: Any? = null
    var speedFactor: Int = 100
        private set
    val isOpen: Boolean get() = functions != null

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
        if (runtime.state.taskState.tasks.values.any { it.status in ACTIVE }) return false
        functions=null
        pointTables=emptyMap()
        if (runtime.state.activeRobotId != EpsonRobotCatalog.C4_A601S.id) return false
        return try {
            val snapshot=files.snapshot()
            val tables=snapshot.filterKeys {it.endsWith(".pts")}.mapValues {EpsonPointTable.parse(it.value)}
            val compiled=compile(snapshot)
            pointTables=tables;functions=compiled;true
        } catch (_: IllegalArgumentException) { false }
    }
    /** A reconnected GUI closes the previous project before recompiling.
     * Keep committed files and terminal task identity for a later reopen. */
    fun closeProject(): Boolean {
        if (runtime.state.taskState.tasks.values.any { it.status in ACTIVE }) return false
        functions=null
        pointTables=emptyMap()
        owner=null
        return true
    }
    fun start(peer: Any, function: String): Boolean {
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
            var seed=state.jointState
            var cartesianCount=0
            val tcp=state.toolState.activeToolId?.let {state.toolState.definitions.getValue(it).tool.tcp} ?: CartesianPose(0.0,0.0,0.0)
            var tool=SimulationPoseTransforms.fromPose(tcp)
            var selectedTool:Int?=null
            val tools=mutableMapOf(0 to Matrix4.identity())
            val points=pointTables["robot1.pts"].orEmpty().toMutableMap()
            val locals=mutableMapOf(0 to Matrix4.identity())
            var linearSpeed=100.0
            val result=mutableListOf<SimAction>()
            for(step in actions) {
                val action=when(step) {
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
                            is EpsonMotionStatement.Move -> {
                                require(++cartesianCount<=32)
                                val point=s.pose?.let {EpsonPointData(it)} ?: requireNotNull(if(s.label!=null) points.values.singleOrNull {it.label.equals(s.label,true)} else points[s.point])
                                val frame=requireNotNull(locals[s.local ?: point.local])
                                val target=SimulationFrames.cadToSimulationTransform.inverseRigid()*frame*SimulationPoseTransforms.fromPose(point.pose)
                                if(s.linear) {
                                    val start=C4Kinematics.forward(seed.values).baseToTcp*tool
                                    val samples=CartesianLinearPath.plan(seed,tool,target)
                                    val duration=maxOf(1.0,(target.translation-start.translation).length*1000/linearSpeed)
                                    var previous=0.0
                                    for(sample in samples) {
                                        require(result.size<4096)
                                        result+=SimAction.MoveJoints(sample.joints,ceil(duration*(sample.fraction-previous)).toLong().coerceAtLeast(1),cartesianContinuation=true)
                                        previous=sample.fraction
                                    }
                                    seed=samples.last().joints
                                    continue
                                }
                                SimAction.MoveJoints(requireNotNull(CartesianJogPath.solve(target,seed,tool,true)),step.durationMillis)
                            }
                        }
                    }
                    is Step.Cartesian -> {
                        require(++cartesianCount<=32)
                        val v=step.coordinates
                        val world=SimulationPoseTransforms.fromPose(CartesianPose(v[0],v[1],v[2],v[5],v[4],v[3]))
                        val target=SimulationFrames.cadToSimulationTransform.inverseRigid()*world
                        val joints=requireNotNull(CartesianJogPath.solve(target,seed,tool,true))
                        SimAction.MoveJoints(joints,step.durationMillis)
                    }
                }
                if(action is SimAction.MoveJoints) seed=action.target
                require(result.size<4096)
                result+=action
            }
            require(result.isNotEmpty())
            result
        } catch(_: IllegalArgumentException) { return false }
        val scaled=resolved.map { if(it is SimAction.MoveJoints) it.copy(durationMillis=ceil(it.durationMillis*100.0/speedFactor).toLong()) else it }
        val next=TaskProgram(id,function,scaled,sourceName="RC+ uploaded source",functionName=function)
        return try {
            runtime.dispatch(if (existing == null) RuntimeCommand.LoadTask(next) else RuntimeCommand.ReloadTerminalTask(existing,next))
            ownedProgram=runtime.state.taskState.tasks.getValue(id).program
            owner=peer
            runtime.dispatch(RuntimeCommand.StartTask(id))
            runtime.dispatch(RuntimeCommand.StartClock)
            true
        } catch (_: IllegalArgumentException) {
            disconnect(peer); false
        }
    }
    fun control(peer: Any, slot: Int, operation: EpsonTaskControl): Boolean {
        val state=runtime.state
        val task=state.taskState.tasks[id] ?: return false
        if (owner !== peer || task.program !== ownedProgram || slot != state.taskState.order.indexOf(id)+1 ||
            state.collisionStop != null || task.status !in ACTIVE) return false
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
        if (task?.program === ownedProgram && task != null && state.collisionStop == null &&
            task.status !in setOf(TaskStatus.FINISHED,TaskStatus.ABORTED)) runtime.dispatch(RuntimeCommand.StopTask(id))
        owner=null
    }

    private sealed interface Instruction {
        data class Action(val action: SimAction): Instruction
        data class Call(val name: String): Instruction
        data class Speed(val percent: Int): Instruction
        data class Cartesian(val coordinates: List<Double>): Instruction
        data class Motion(val statement:EpsonMotionStatement):Instruction
    }
    private fun compile(snapshot: Map<String,ByteArray>): Map<String,List<Step>> {
        val definitions=linkedMapOf<String,MutableList<Instruction>>()
        var instructions=0
        val sources=EpsonStructuredSource.expand(snapshot).filterKeys { it.endsWith(".prg") }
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
        var speed=100
        fun expand(name: String, stack: Set<String>, result: MutableList<Step>) {
            require(++expansionVisits <= 16384)
            require(name !in stack && stack.size < 32)
            for (instruction in requireNotNull(definitions[name])) {
                require(++expansionVisits <= 16384)
                when(instruction) {
                    is Instruction.Action -> {
                        require(result.size < 4096)
                        val action=instruction.action
                        result.add(Step.Action(if(action is SimAction.MoveJoints) action.copy(durationMillis=ceil(action.durationMillis*100.0/speed).toLong()) else action))
                    }
                    is Instruction.Call -> expand(instruction.name,stack+name,result)
                    is Instruction.Speed -> speed=instruction.percent
                    is Instruction.Cartesian -> {require(result.size<4096);result.add(Step.Cartesian(instruction.coordinates,ceil(2000*100.0/speed).toLong()))}
                    is Instruction.Motion -> {require(result.size<4096);result.add(Step.Motion(instruction.statement,ceil(2000*100.0/speed).toLong()))}
                }
            }
        }
        return definitions.keys.associateWith { name -> speed=100; mutableListOf<Step>().also { expand(name,emptySet(),it) } }
    }
    private companion object {
        val ACTIVE=setOf(TaskStatus.RUNNING,TaskStatus.WAITING,TaskStatus.PAUSED,TaskStatus.HALTED)
        val FUNCTION=Regex("Function\\s+([A-Za-z_][A-Za-z0-9_]*)",RegexOption.IGNORE_CASE)
        val CALL=Regex("Call\\s+([A-Za-z_][A-Za-z0-9_]*)",RegexOption.IGNORE_CASE)
        val WAIT=Regex("Wait\\s+(\\S+)",RegexOption.IGNORE_CASE)
        val INPUT=Regex("Wait\\s+Sw\\s*\\(\\s*(\\d+)\\s*\\)\\s*=\\s*(On|Off)",RegexOption.IGNORE_CASE)
        val SPEED=Regex("Speed\\s+(\\d+)",RegexOption.IGNORE_CASE)
        val OUTPUT=Regex("(On|Off)\\s+(\\d+)",RegexOption.IGNORE_CASE)
        val GO=Regex("Go\\s+JA\\s*\\(([^()]*)\\)",RegexOption.IGNORE_CASE)
        val XY=Regex("Go\\s+XY\\s*\\(([^()]*)\\)",RegexOption.IGNORE_CASE)
    }
}
