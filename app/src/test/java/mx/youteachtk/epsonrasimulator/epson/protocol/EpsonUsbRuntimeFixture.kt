package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.runtime.*
import mx.youteachtk.epsonrasimulator.ui.rcplus.command.RcCommandExecutionResult
import mx.youteachtk.epsonrasimulator.ui.rcplus.command.RcLocalSpelCommandGateway
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** Manual USB interoperability fixture: actual runtime, no user project or hardware. */
object EpsonUsbRuntimeFixture {
    @JvmStatic fun main(args: Array<String>) {
        val seconds=args.singleOrNull()?.toIntOrNull() ?: 900
        require(seconds in 1..3600)
        val owner=Executors.newSingleThreadScheduledExecutor()
        try {
            val runtime=owner.submit<SharedRuntime> { AppRuntimeFactory.createDefault().runtime }.get()
            val files=EpsonProjectFileStore()
            val programs=EpsonSourceProgramController(runtime,files)
            val base=EpsonSimulationProtocol(0x1234)
            val gateway=RcLocalSpelCommandGateway(runtime)
            val commands=EpsonCommandProtocol(base) {
                (gateway.execute(it) as? RcCommandExecutionResult.Success)?.outputLines?.singleOrNull()
            }
            val motion=owner.submit<EpsonJointMotionController> { EpsonJointMotionController(runtime) }.get()
            val ticker=owner.scheduleAtFixedRate({
                if (runtime.state.clockState.running) runtime.dispatch(RuntimeCommand.AdvanceSimulation(16))
            },16,16,TimeUnit.MILLISECONDS)
            try {
                EpsonTcpServer(base::greeting,commands::exchange).use { server ->
                    server.setIdleTimeoutMillis(300000)
                    server.setSessionFactory { emit,abort ->
                        EpsonRemoteMotionSession(base,commands,motion,{ owner.execute(it) },emit,abort,
                            EpsonRobotConfigurationProtocol(0x1234) { EpsonRobotConfigurationSnapshot(runtime.activeRobot()) },
                            EpsonControllerStateProtocol(0x1234) { EpsonControllerStateSnapshot(runtime.state.collisionStop != null) },
                            EpsonTaskStatusProtocol(0x1234) { runtime.state.taskState },
                            EpsonFileTransferProtocol(0x1234,files),EpsonProgramProtocol(0x1234,programs))
                    }
                    server.start(11002)
                    println("READY runtime loopback:11002; simulation only; lifetime=${seconds}s")
                    var received=-1L
                    repeat(seconds) {
                        Thread.sleep(1000)
                        if (ticker.isDone) ticker.get() // surface runtime failures
                        owner.submit {
                            println("JOINTS=${runtime.state.jointState.values} OWNER=${runtime.state.motionOwner}")
                        }.get()
                        val status=server.status()
                        if (status.received != received) {
                            received=status.received
                            status.log.takeLast(40).forEach(::println)
                        }
                    }
                }
            } finally {
                ticker.cancel(false)
                owner.submit { motion.close() }.get()
            }
        } finally { owner.shutdownNow(); owner.awaitTermination(3,TimeUnit.SECONDS) }
    }
}
