import mx.youteachtk.epsonrasimulator.epson.protocol.EpsonSimulationProtocol;
import mx.youteachtk.epsonrasimulator.epson.protocol.EpsonTcpServer;
import mx.youteachtk.epsonrasimulator.epson.protocol.EpsonCommandProtocol;
import mx.youteachtk.epsonrasimulator.epson.protocol.EpsonSimulationIdentity;
import mx.youteachtk.epsonrasimulator.epson.protocol.EpsonConsoleRegistration;
import mx.youteachtk.epsonrasimulator.epson.protocol.EpsonPeerSession;
import mx.youteachtk.epsonrasimulator.epson.protocol.EpsonFrame;
import java.util.List;
import mx.youteachtk.epsonrasimulator.epson.protocol.EpsonControllerStateProtocol;
import mx.youteachtk.epsonrasimulator.epson.protocol.EpsonControllerStateSnapshot;
import mx.youteachtk.epsonrasimulator.epson.protocol.EpsonRobotConfigurationProtocol;
import mx.youteachtk.epsonrasimulator.epson.protocol.EpsonRobotConfigurationSnapshot;
import mx.youteachtk.epsonrasimulator.domain.EpsonRobotCatalog;

/** Hosts the actual Android-independent Kotlin implementation for a bounded COM probe. */
public final class JvmProtocolProbe {
    public static void main(String[] args) throws Exception {
        final mx.youteachtk.epsonrasimulator.runtime.task.TaskRuntimeState taskFixture =
            args.length == 1 && args[0].equals("--waiting-task")
            ? (mx.youteachtk.epsonrasimulator.runtime.task.TaskRuntimeState)Class.forName(
                "mx.youteachtk.epsonrasimulator.epson.protocol.EpsonNativeTaskFixture").getMethod("waiting").invoke(null)
            : new mx.youteachtk.epsonrasimulator.runtime.task.TaskRuntimeState();
        EpsonSimulationProtocol protocol = new EpsonSimulationProtocol(0x1234,
            () -> new EpsonSimulationIdentity("Epson RA Simulator", "RA-SIM-0001", 1, "02-00-00-00-00-01"),
            () -> System.nanoTime() / 1_000_000L, () -> mx.youteachtk.epsonrasimulator.epson.protocol.EpsonProtocolVersions.CONTROLLER_FEATURE_LEVEL);
        // Test evaluator only; Android uses its existing RcLocalSpelCommandGateway.
        EpsonCommandProtocol commands = new EpsonCommandProtocol(protocol, text -> text.equals("Print 123") ? "123" : null);
        final mx.youteachtk.epsonrasimulator.epson.protocol.EpsonProjectFileStore fileStore =
            new mx.youteachtk.epsonrasimulator.epson.protocol.EpsonProjectFileStore();
        try (EpsonTcpServer server = new EpsonTcpServer(protocol::greeting, commands::exchange)) {
            server.setSessionFactory((emit, abort) -> new EpsonPeerSession() {
                private final EpsonConsoleRegistration console = new EpsonConsoleRegistration(0x1234);
                private final mx.youteachtk.epsonrasimulator.epson.protocol.EpsonFileTransferProtocol files =
                    new mx.youteachtk.epsonrasimulator.epson.protocol.EpsonFileTransferProtocol(0x1234,fileStore);
                private final EpsonRobotConfigurationProtocol configuration = new EpsonRobotConfigurationProtocol(
                    0x1234, () -> new EpsonRobotConfigurationSnapshot(EpsonRobotCatalog.INSTANCE.getC4_A601S(),
                        "RA simulated robot", "RA-SIM-0001"));
                private final EpsonControllerStateProtocol state = new EpsonControllerStateProtocol(0x1234,
                    () -> new EpsonControllerStateSnapshot(false));
                private final mx.youteachtk.epsonrasimulator.epson.protocol.EpsonTaskStatusProtocol tasks =
                    new mx.youteachtk.epsonrasimulator.epson.protocol.EpsonTaskStatusProtocol(0x1234,
                        () -> taskFixture);
                @Override public void receive(EpsonFrame request) {
                    if (args.length == 1 && args[0].equals("--usb-lab") && request.getOpcode()==0x199) {
                        System.out.println("MODE parameter="+request.getParameter()+
                            " length="+request.getDeclaredLength()+
                            " empty="+(request.getDeclaredLength()==1 && request.getWireBody()[0]==0)+
                            " paddingZero="+java.util.Arrays.equals(request.getWireBody(),new byte[4]));
                    }
                    if (args.length == 1 && args[0].equals("--usb-lab") &&
                        (request.getOpcode()==0xd5 || request.getOpcode()==0xdf ||
                         request.getOpcode()==0x279 || request.getOpcode()==0x2bc)) {
                        // Bounded diagnostics for owned-lab startup only, not credentials.
                        byte[] body=request.getWireBody();
                        System.out.println("STARTUP op="+Long.toHexString(request.getOpcode())+
                            " parameter="+request.getParameter()+" body="+
                            java.util.HexFormat.of().formatHex(body,0,Math.min(body.length,64)));
                    }
                    List<EpsonFrame> frames = console.exchange(request);
                    if (frames == null) {
                        EpsonFrame config = configuration.respond(request);
                        if (config != null) frames = java.util.Collections.singletonList(config);
                    }
                    if (frames == null) {
                        EpsonFrame status = state.respond(request);
                        if (status != null) frames = java.util.Collections.singletonList(status);
                    }
                    if (frames == null) {
                        EpsonFrame taskStatus = tasks.respond(request);
                        if (taskStatus != null) frames = java.util.Collections.singletonList(taskStatus);
                    }
                    if (frames == null) {
                        EpsonFrame fileReply = files.respond(request);
                        if (fileReply != null) frames = java.util.Collections.singletonList(fileReply);
                    }
                    if (frames == null) frames = commands.exchange(request);
                    if (!frames.isEmpty()) emit.invoke(frames);
                }
                @Override public void close() { console.close(); files.close(); }
            });
            boolean usbLab = args.length == 1 && args[0].equals("--usb-lab");
            int port = usbLab ? 11002 : 11001;
            if (usbLab) server.setIdleTimeoutMillis(300000);
            server.start(port); // server is hardcoded to loopback internally
            System.out.println("READY 127.0.0.1:" + port);
            System.out.flush();
            if (usbLab) {
                long received = -1;
                for (int second=0; second<900; second++) {
                    Thread.sleep(1000);
                    if (server.status().getReceived()!=received) {
                        received=server.status().getReceived();
                        System.out.println("USB_LAB received="+received);
                        for (String line : server.status().getLog()) System.out.println(line);
                        System.out.flush();
                    }
                }
            } else Thread.sleep(12000);
            for (String line : server.status().getLog()) System.out.println(line);
        }
        if (args.length == 1 && args[0].equals("--upload-file")) {
            byte[] expected = java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(".work/NativeProgramProbe.prg"));
            boolean exact = java.util.Arrays.equals(expected,fileStore.snapshot().get("nativeprogramprobe.prg"));
            System.out.println("UPLOADED_SOURCE_EXACT=" + exact);
            if (!exact) throw new AssertionError("Uploaded source differs from the native sender's file");
        }
    }
}
