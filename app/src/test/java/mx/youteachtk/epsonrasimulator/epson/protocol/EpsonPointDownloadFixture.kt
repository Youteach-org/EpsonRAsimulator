package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.domain.CartesianPose
import mx.youteachtk.epsonrasimulator.runtime.AppRuntimeFactory
import mx.youteachtk.epsonrasimulator.runtime.RuntimeCommand
import mx.youteachtk.epsonrasimulator.runtime.SharedRuntime
import mx.youteachtk.epsonrasimulator.runtime.task.TaskStatus
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.nio.file.Paths
import java.security.MessageDigest
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** Manual Windows interoperability fixture, confined to the test classpath and loopback 11001. */
object EpsonPointDownloadFixture {
    @JvmStatic fun main(args: Array<String>) {
        require(args.size == 2 && args[0] == "--owned-loopback-download")
        require(Regex("[A-Za-z0-9_-]{1,32}").matches(args[1]))
        val repository = Paths.get("").toAbsolutePath().normalize()
        check(Files.isRegularFile(repository.resolve("app/build.gradle.kts"))) { "Run from the owned simulator repository" }
        val directory = repository.resolve(".work/point-download-${args[1]}")
        check(!Files.exists(directory)) { "Use a fresh probe run name" }
        Files.createDirectories(directory.resolve("expected"))
        Files.createDirectories(directory.resolve("actual"))
        val owner = Executors.newSingleThreadExecutor()
        var motion: EpsonJointMotionController? = null
        try {
            val runtime = owner.submit<SharedRuntime> { AppRuntimeFactory.createDefault().runtime }.get()
            val files = EpsonProjectFileStore()
            val programs = owner.submit<EpsonSourceProgramController> { EpsonSourceProgramController(runtime, files) }.get()
            motion = owner.submit<EpsonJointMotionController> { EpsonJointMotionController(runtime) }.get()
            val pointBytes = EpsonPointFileEnvelope.wrap(EpsonPointTable.encode((0 until 400).associateWith { number ->
                EpsonPointData(CartesianPose(number * 0.25, 22.5, 333.75, 12.25, -23.5, 34.75), label = "Download$number")
            }), 1_800_000_000_000L)
            check(pointBytes.size >= 70001)
            val largeSource = buildString {
                append("Function download_padding\r\nFend\r\n")
                repeat(900) { append("' "); append("download fixture padding ".repeat(4)); append("\r\n") }
            }.toByteArray(Charsets.US_ASCII)
            check(largeSource.size >= 70001)
            val writer = Any()
            check(files.acquire(writer))
            try {
                check(files.commit(writer, "downloadfixture.sprj", "SystemProperties {\r\nsGUID=\"00000000-0000-0000-0000-000000001101\"\r\n}\r\n".toByteArray()))
                check(files.commit(writer, "main.prg", "Function main\r\nSavePoints \"native_runtime\"\r\nFend\r\n".toByteArray()))
                check(files.commit(writer, "native+large.prg", largeSource))
                check(files.commit(writer, "robot1.pts", pointBytes))
            } finally { files.release(writer) }
            owner.submit {
                check(programs.open()) { programs.lastOpenError.orEmpty() }
                check(programs.start(writer, "main"))
                repeat(20) { runtime.dispatch(RuntimeCommand.AdvanceSimulation(100)) }
                val task = runtime.state.taskState.tasks.values.single()
                check(task.status == TaskStatus.FINISHED) { task.failureMessage.orEmpty() }
                check(runtime.state.motion == null)
            }.get()
            val names = listOf("robot1.pts", "native_runtime.pts", "native+large.prg")
            val snapshot = files.snapshot()
            val manifest = names.joinToString("\n", postfix = "\n") { name ->
                val bytes = snapshot.getValue(name)
                check(bytes.size >= 70001)
                val information = requireNotNull(files.fileInformation(name))
                check(ByteBuffer.wrap(information).order(ByteOrder.LITTLE_ENDIAN).getShort(8).toInt() == 0)
                if (name.endsWith(".pts")) {
                    check(bytes.take(96).toByteArray().toString(Charsets.US_ASCII).contains(",CS:00000,"))
                    check(EpsonPointTable.parse(bytes).size == 400)
                }
                Files.write(directory.resolve("expected").resolve(name), bytes)
                "$name\t${bytes.size}\t${sha256(bytes)}"
            }
            Files.writeString(directory.resolve("manifest.tsv"), manifest, Charsets.US_ASCII)
            val base = EpsonSimulationProtocol(0x1234)
            val commands = EpsonCommandProtocol(base)
            val controller = requireNotNull(motion)
            EpsonTcpServer(base::greeting, commands::exchange).use { server ->
                server.setIdleTimeoutMillis(60000)
                server.setSessionFactory { emit, abort ->
                    EpsonRemoteMotionSession(base, commands, controller, { owner.execute(it) }, emit, abort,
                        EpsonRobotConfigurationProtocol(0x1234) { EpsonRobotConfigurationSnapshot(runtime.activeRobot()) },
                        EpsonControllerStateProtocol(0x1234) { EpsonControllerStateSnapshot(runtime.state.collisionStop != null) },
                        EpsonTaskStatusProtocol(0x1234) { runtime.state.taskState },
                        EpsonFileTransferProtocol(0x1234, files, programs::canCommitPointFile, programs::pointFileCommitted, { !programs.isOpen }),
                        EpsonProgramProtocol(0x1234, programs), points = EpsonPointEditorProtocol(0x1234,
                            programs::editorPoint, programs::editorCurrentPointFile, programs::editorProjectIdentity))
                }
                check(server.start(11001) == 11001)
                println("ZERO_TRANSFER_METADATA=true ENVT_CS_ZERO=true")
                println(manifest.trimEnd())
                println("READY 127.0.0.1:11001 RUN=${args[1]}")
                System.out.flush()
                val completed = directory.resolve("probe.complete")
                val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(60)
                while (!Files.exists(completed) && System.nanoTime() < deadline) Thread.sleep(100)
                check(Files.exists(completed) && Files.readString(completed).trim() == "SUCCESS") { "Native export probe failed or timed out" }
                check(server.status().connections == 1L)
                check(server.status().sentBytes >= names.sumOf { snapshot.getValue(it).size.toLong() })
                println("NATIVE_EXPORTS_EXACT=true")
                println("SERVER_SENT_BYTES=${server.status().sentBytes}")
            }
        } finally {
            try { motion?.let { active -> owner.submit { active.close() }.get(3, TimeUnit.SECONDS) } }
            finally {
                owner.shutdownNow()
                owner.awaitTermination(3, TimeUnit.SECONDS)
            }
        }
    }

    private fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes)
        .joinToString("") { "%02x".format(it.toInt() and 255) }
}
