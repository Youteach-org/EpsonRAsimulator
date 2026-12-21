package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.domain.EpsonRobotCatalog
import mx.youteachtk.epsonrasimulator.runtime.*
import mx.youteachtk.epsonrasimulator.runtime.io.DigitalIoAddress
import mx.youteachtk.epsonrasimulator.runtime.task.*
import java.util.Locale
import kotlin.math.ceil

enum class EpsonTaskControl { PAUSE, HALT, RESUME, ABORT }

/** Independent, deliberately bounded source subset. All calls run on the runtime owner thread.
 * Function/Fend, Call without arguments, Speed, literal Wait, Wait Sw = On/Off,
 * On/Off and literal Go JA are
 * supported. Every source is validated before any task starts. Compiled Epson .obj
 * files are never interpreted; source must be present. Unknown syntax fails closed.
 */
class EpsonSourceProgramController(private val runtime: SharedRuntime, private val files: EpsonProjectFileStore) {
    private val id=TaskId("epson-source-program")
    private var functions: Map<String,List<SimAction>>? = null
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
        if (runtime.state.activeRobotId != EpsonRobotCatalog.C4_A601S.id) return false
        return try { functions=compile(files.snapshot()); true } catch (_: IllegalArgumentException) { false }
    }
    fun start(peer: Any, function: String): Boolean {
        val actions=functions?.get(function.lowercase(Locale.ROOT)) ?: return false
        if(actions.isEmpty()) return false // configuration-only helpers are callable, not runnable entry points
        val state=runtime.state
        if (state.activeRobotId != EpsonRobotCatalog.C4_A601S.id || state.collisionStop != null || state.motionOwner != null ||
            state.taskState.tasks.values.any { it.status in ACTIVE }) return false
        val existing=state.taskState.tasks[id]?.program
        if (existing != null && existing !== ownedProgram || existing == null && state.taskState.order.size >= 32) return false
        val scaled=actions.map { if(it is SimAction.MoveJoints) it.copy(durationMillis=ceil(it.durationMillis*100.0/speedFactor).toLong()) else it }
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
    }
    private fun compile(snapshot: Map<String,ByteArray>): Map<String,List<SimAction>> {
        val definitions=linkedMapOf<String,MutableList<Instruction>>()
        var instructions=0
        val sources=snapshot.filterKeys { it.endsWith(".prg") }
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
        fun expand(name: String, stack: Set<String>, result: MutableList<SimAction>) {
            require(++expansionVisits <= 16384)
            require(name !in stack && stack.size < 32)
            for (instruction in requireNotNull(definitions[name])) {
                require(++expansionVisits <= 16384)
                when(instruction) {
                    is Instruction.Action -> {
                        require(result.size < 4096)
                        val action=instruction.action
                        result.add(if(action is SimAction.MoveJoints) action.copy(durationMillis=ceil(action.durationMillis*100.0/speed).toLong()) else action)
                    }
                    is Instruction.Call -> expand(instruction.name,stack+name,result)
                    is Instruction.Speed -> speed=instruction.percent
                }
            }
        }
        return definitions.keys.associateWith { name -> speed=100; mutableListOf<SimAction>().also { expand(name,emptySet(),it) } }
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
    }
}
