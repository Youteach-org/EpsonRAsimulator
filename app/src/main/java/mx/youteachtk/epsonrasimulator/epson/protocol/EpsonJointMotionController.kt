package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.domain.EpsonRobotCatalog
import mx.youteachtk.epsonrasimulator.runtime.*
import mx.youteachtk.epsonrasimulator.runtime.task.*

/** Owning-thread adapter to the existing trajectory/collision engine.
 * This class does not parse SPEL or claim controller negotiation. Network callers
 * must dispatch every call to the runtime's owning thread.
 */
class EpsonJointMotionController(private val runtime: SharedRuntime) : AutoCloseable {
    private val id = TaskId("epson-remote-motion")
    private var program: TaskProgram? = null
    private var completion: ((Boolean) -> Unit)? = null
    private var startedClock = false
    private var closed = false
    private val subscription = runtime.subscribe { state ->
        val callback = completion
        if (callback != null) {
            val status = state.taskState.tasks[id]?.status
            if (state.collisionStop != null || status in setOf(TaskStatus.PAUSED, TaskStatus.HALTED,
                    TaskStatus.ABORTED, TaskStatus.FINISHED) || status == null) {
                completion = null
                if (status == TaskStatus.FINISHED && startedClock &&
                    state.taskState.tasks.values.none { it.status in setOf(TaskStatus.RUNNING,
                        TaskStatus.WAITING, TaskStatus.PAUSED, TaskStatus.HALTED) }) {
                    startedClock = false
                    runtime.dispatch(RuntimeCommand.PauseClock)
                }
                callback(state.collisionStop == null && status == TaskStatus.FINISHED)
            }
        }
    }

    fun start(angles: List<Double>, durationMillis: Long, finished: (Boolean) -> Unit): Boolean {
        val state = runtime.state
        if (closed || completion != null || durationMillis !in 1..120_000 ||
            state.activeRobotId != EpsonRobotCatalog.C4_A601S.id ||
            state.motionOwner != null || state.collisionStop != null ||
            state.taskState.tasks.values.any { it.status in setOf(TaskStatus.RUNNING,
                TaskStatus.WAITING, TaskStatus.PAUSED, TaskStatus.HALTED) }) return false
        // Never replace a task belonging to the user or another controller instance.
        val existing = state.taskState.tasks[id]?.program
        if (existing != null && existing !== program) return false
        val definitions = runtime.activeRobot().joints
        if (angles.size != definitions.size || angles.indices.any {
                !angles[it].isFinite() || !definitions[it].contains(angles[it]) }) return false
        val target = try { runtime.activeRobot().validatedState(angles.toList()) }
            catch (_: IllegalArgumentException) { return false }
        val next = TaskProgram(id, "Epson remote joint motion",
            listOf(SimAction.MoveJoints(target, durationMillis)))
        runtime.dispatch(if (existing == null) RuntimeCommand.LoadTask(next)
            else RuntimeCommand.ReloadTerminalTask(existing, next))
        program = runtime.state.taskState.tasks.getValue(id).program
        try {
            runtime.dispatch(RuntimeCommand.StartTask(id))
            completion = finished
            startedClock = !state.clockState.running
            runtime.dispatch(RuntimeCommand.StartClock)
        } catch (_: IllegalArgumentException) {
            completion = null
            if (runtime.state.motionOwner == id && runtime.state.collisionStop == null)
                runtime.dispatch(RuntimeCommand.StopTask(id))
            return false
        }
        return true
    }

    /** Disconnect cancellation cannot acknowledge or clear a collision. */
    fun cancel() {
        val callback = completion
        completion = null
        if (program != null && runtime.state.taskState.tasks[id]?.program === program &&
            runtime.state.motionOwner == id && runtime.state.collisionStop == null)
            runtime.dispatch(RuntimeCommand.StopTask(id))
        callback?.invoke(false)
    }

    override fun close() {
        if (closed) return
        closed = true
        cancel()
        subscription.cancel()
    }
}
