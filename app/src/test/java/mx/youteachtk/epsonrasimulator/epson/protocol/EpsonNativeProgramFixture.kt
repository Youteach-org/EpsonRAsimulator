package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.runtime.*
import mx.youteachtk.epsonrasimulator.runtime.task.TaskStatus
import mx.youteachtk.epsonrasimulator.runtime.io.DigitalIoAddress
import java.nio.file.Files
import java.nio.file.Paths
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** Windows-only bounded interoperability host on the test classpath, using the real runtime. */
object EpsonNativeProgramFixture {
    @JvmStatic fun main(args: Array<String>) {
        val owner=Executors.newSingleThreadScheduledExecutor()
        try {
            val runtime=owner.submit<SharedRuntime> { AppRuntimeFactory.createDefault().runtime }.get()
            val files=EpsonProjectFileStore()
            val programs=EpsonSourceProgramController(runtime,files)
            val base=EpsonSimulationProtocol(0x1234)
            val commands=EpsonCommandProtocol(base)
            val motion=owner.submit<EpsonJointMotionController> { EpsonJointMotionController(runtime) }.get()
            var waitingOn=false; var finishedOff=false; var aborted=false; var tickError: Throwable?=null
            owner.submit {
                runtime.subscribe { state ->
                    for (task in state.taskState.tasks.values) if (task.program.functionName == "main") {
                        waitingOn = waitingOn || task.status == TaskStatus.WAITING && state.ioState.outputs[DigitalIoAddress(73)] == true
                        finishedOff = finishedOff || task.status == TaskStatus.FINISHED && state.ioState.outputs[DigitalIoAddress(73)] == false
                        aborted = aborted || task.status == TaskStatus.ABORTED
                    }
                }
            }.get()
            val ticker=owner.scheduleAtFixedRate({
                try { if (runtime.state.clockState.running) runtime.dispatch(RuntimeCommand.AdvanceSimulation(16)) }
                catch (error: Throwable) { tickError=error }
            },16,16,TimeUnit.MILLISECONDS)
            EpsonTcpServer(base::greeting,commands::exchange).use { server ->
                server.setSessionFactory { emit,abort ->
                    EpsonRemoteMotionSession(base,commands,motion,{ owner.execute(it) },emit,abort,
                        EpsonRobotConfigurationProtocol(0x1234) { EpsonRobotConfigurationSnapshot(runtime.activeRobot()) },
                        EpsonControllerStateProtocol(0x1234) { EpsonControllerStateSnapshot(runtime.state.collisionStop != null) },
                        EpsonTaskStatusProtocol(0x1234) { runtime.state.taskState },
                        EpsonFileTransferProtocol(0x1234,files),EpsonProgramProtocol(0x1234,programs))
                }
                server.start(11001)
                println("READY 127.0.0.1:11001")
                Thread.sleep(12000)
            }
            ticker.cancel(false)
            owner.submit {
                val exact=files.snapshot()["nativeprogramprobe.prg"]?.contentEquals(Files.readAllBytes(Paths.get(".work/NativeProgramProbe.prg"))) == true
                println("UPLOADED_SOURCE_EXACT=$exact")
                println("RUNTIME_PROGRAM_EFFECTS=${waitingOn && finishedOff && aborted}")
                motion.close()
                check(exact && waitingOn && finishedOff && aborted && tickError == null)
            }.get()
        } finally { owner.shutdownNow(); owner.awaitTermination(3,TimeUnit.SECONDS) }
    }
}
