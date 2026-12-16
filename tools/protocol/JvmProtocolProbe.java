import mx.youteachtk.epsonrasimulator.epson.protocol.EpsonSimulationProtocol;
import mx.youteachtk.epsonrasimulator.epson.protocol.EpsonTcpServer;

/** Hosts the actual Android-independent Kotlin implementation for a bounded COM probe. */
public final class JvmProtocolProbe {
    public static void main(String[] args) throws Exception {
        EpsonSimulationProtocol protocol = new EpsonSimulationProtocol(0x1234, () -> "RA SIMULATION 0.1");
        try (EpsonTcpServer server = new EpsonTcpServer(protocol::greeting, protocol::respond)) {
            server.start(11001); // server is hardcoded to loopback internally
            System.out.println("READY 127.0.0.1:11001");
            System.out.flush();
            Thread.sleep(12000); // total lifetime, not extended by peer activity
            for (String line : server.status().getLog()) System.out.println(line);
        }
    }
}
