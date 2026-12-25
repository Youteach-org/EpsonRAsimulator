package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.runtime.*
import mx.youteachtk.epsonrasimulator.runtime.io.DigitalIoAddress
import java.net.InetAddress
import java.net.ServerSocket
import java.net.InetSocketAddress

/** Owned loopback-only native COM acceptance host; never loads a project. */
object EpsonNativeBatchIoFixture {
    @JvmStatic fun main(args: Array<String>) {
        require(args.contentEquals(arrayOf("--owned-loopback")))
        val runtime = AppRuntimeFactory.createDefault().runtime
        for (port in 0..14) for (bit in 0..7) {
            runtime.dispatch(RuntimeCommand.SetDigitalInput(DigitalIoAddress(port * 8 + bit),
                ((161 + port) and (1 shl bit)) != 0))
            runtime.dispatch(RuntimeCommand.SetDigitalOutput(DigitalIoAddress(port * 8 + bit),
                ((81 + port) and (1 shl bit)) != 0))
        }
        val before = runtime.state
        val io = runtimeIoProtocol(0x1234, runtime)
        val configuration = EpsonRobotConfigurationProtocol(0x1234) {
            EpsonRobotConfigurationSnapshot(mx.youteachtk.epsonrasimulator.domain.EpsonRobotCatalog.C4_A601S)
        }
        val base = EpsonSimulationProtocol(0x1234)
        ServerSocket().use { server ->
            server.bind(InetSocketAddress(InetAddress.getByName("127.0.0.1"), 11101))
            server.soTimeout = 5000
            println("READY 127.0.0.1:11101")
            server.accept().use { peer ->
                peer.soTimeout = 3000
                val output = peer.getOutputStream()
                output.write(EpsonFrameCodec.encode(base.greeting()))
                val deadline = System.nanoTime() + 12_000_000_000L
                var frames = 0
                while (System.nanoTime() < deadline) {
                    val request = EpsonFrameCodec.read(peer.getInputStream(), 65536) ?: break
                    check(++frames <= 256)
                    if (request.opcode in listOf(0xfL, 0x10L)) continue
                    val reply = configuration.respond(request) ?: io.respond(request)
                        ?: EpsonFrame(request.fieldA, 0x1234, 0x66, 4660, 0, ByteArray(4))
                    output.write(EpsonFrameCodec.encode(reply))
                    output.flush()
                }
            }
        }
        check(before == runtime.state)
        println("RUNTIME_BATCH_READS_NO_MUTATION=true")
    }
}
