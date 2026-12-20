import mx.youteachtk.epsonrasimulator.epson.protocol.EpsonSimulationProtocol;
import mx.youteachtk.epsonrasimulator.epson.protocol.EpsonTcpServer;
import mx.youteachtk.epsonrasimulator.epson.protocol.EpsonCommandProtocol;
import mx.youteachtk.epsonrasimulator.epson.protocol.EpsonSimulationIdentity;

/** Hosts the actual Android-independent Kotlin implementation for a bounded COM probe. */
public final class JvmProtocolProbe {
    public static void main(String[] args) throws Exception {
        EpsonSimulationProtocol protocol = new EpsonSimulationProtocol(0x1234,
            () -> new EpsonSimulationIdentity("Epson RA Simulator", "RA-SIM-0001", 1),
            () -> System.nanoTime() / 1_000_000L, () -> "RA SIMULATION 0.1");
        // Test evaluator only; Android uses its existing RcLocalSpelCommandGateway.
        EpsonCommandProtocol commands = new EpsonCommandProtocol(protocol, text -> text.equals("Print 123") ? "123" : null);
        try (EpsonTcpServer server = new EpsonTcpServer(protocol::greeting, commands::exchange)) {
            server.start(11001); // server is hardcoded to loopback internally
            System.out.println("READY 127.0.0.1:11001");
            System.out.flush();
            Thread.sleep(12000); // total lifetime, not extended by peer activity
            for (String line : server.status().getLog()) System.out.println(line);
        }
    }
}
