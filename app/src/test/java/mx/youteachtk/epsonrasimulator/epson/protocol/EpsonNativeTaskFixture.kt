package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.runtime.*
import mx.youteachtk.epsonrasimulator.runtime.task.*

/** Only on the unit-test classpath; used by the bounded native interoperability probe. */
object EpsonNativeTaskFixture {
    @JvmStatic fun waiting(): TaskRuntimeState {
        val runtime=AppRuntimeFactory.createDefault().runtime
        val id=TaskId("native-task")
        runtime.dispatch(RuntimeCommand.LoadTask(TaskProgram(id,"Native waiting task",listOf(SimAction.Delay(1000)))))
        runtime.dispatch(RuntimeCommand.StartClock)
        runtime.dispatch(RuntimeCommand.StartTask(id))
        runtime.dispatch(RuntimeCommand.AdvanceSimulation(1))
        check(runtime.state.taskState.tasks.getValue(id).status==TaskStatus.WAITING)
        return runtime.state.taskState
    }
}
