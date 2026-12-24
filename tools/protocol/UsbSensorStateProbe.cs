// Read-only single-bit snapshot of the owned Android simulator over virtual USB.
// Before launching: verify the only present Epson USB controller is the owned
// USB/IP device, finish/stop the task, disconnect RC+ GUI, and create a fresh
// virtual USB session. Never use with a physical controller attached.
// Compile x86 /link:<installed Interop.WBProxy70Lib.dll>; runner MUST enforce
// an external timeout (for example 20 seconds) because native COM can block.
using System;
using System.Runtime.InteropServices;
using WBProxy70Lib;

class UsbSensorStateProbe {
    static int ReadBit(IWBPController23 controller, int address, bool input) {
        int value;
        int result = input ? controller.SpelGetIoBit(address, out value)
                           : controller.SpelGetIoOPort(address, out value);
        if (result != 0)
            throw new InvalidOperationException((input ? "Input " : "Output ") + address +
                " read failed: " + result);
        if (value != 0 && value != 1)
            throw new InvalidOperationException((input ? "Input " : "Output ") + address +
                " returned noncanonical bit: " + value);
        return value;
    }

    [STAThread] static int Main(string[] args) {
        if (args.Length != 1 || args[0] != "--isolated-usb-lab") {
            Console.Error.WriteLine("Usage: UsbSensorStateProbe --isolated-usb-lab");
            return 2;
        }
        object instance = null;
        IWBPController23 controller = null;
        bool connected = false;
        try {
            Type type = Type.GetTypeFromProgID("WBProxy70.WBPController");
            if (type == null) throw new InvalidOperationException("Installed Epson COM controller is unavailable");
            instance = Activator.CreateInstance(type);
            controller = (IWBPController23)instance;
            string name, mac;
            int result = controller.SpelConnectUSB2(2, 0, 1538559, 0, out name, out mac);
            if (result != 0) {
                Console.Error.WriteLine("USB_CONNECT=" + result);
                return 1;
            }
            connected = true;
            string model, robotName, serial;
            int family, robotType; object joints; bool extra;
            result = controller.SpelGetManipulator3(1, out model, out robotName, out serial,
                out family, out robotType, out joints, out extra);
            if (result != 0 || model != "C4-A601S" || serial != "RA-SIM-0001") {
                Console.Error.WriteLine("SIMULATOR_IDENTITY_REJECTED result=" + result);
                return 1;
            }
            // Only observed read APIs. No upload/open/start, I/O writes, motion,
            // task control, clock changes or project access occurs here.
            int source = ReadBit(controller, 64, true);
            int destination = ReadBit(controller, 65, true);
            int gripper = ReadBit(controller, 0, false);
            int busy = ReadBit(controller, 73, false);
            int complete = ReadBit(controller, 74, false);
            int error = ReadBit(controller, 75, false);
            int outbound = ReadBit(controller, 76, false);
            int returned = ReadBit(controller, 77, false);
            int occupied = ReadBit(controller, 78, false);
            int empty = ReadBit(controller, 79, false);
            int both = ReadBit(controller, 80, false);
            // These are sequential readings, not an atomic runtime snapshot.
            Console.WriteLine("{\"read_ok\":true,\"model\":\"C4-A601S\",\"serial\":\"RA-SIM-0001\"," +
                "\"inputs\":{\"64\":" + source + ",\"65\":" + destination + "}," +
                "\"outputs\":{\"0\":" + gripper + ",\"73\":" + busy + ",\"74\":" + complete +
                ",\"75\":" + error + ",\"76\":" + outbound + ",\"77\":" + returned +
                ",\"78\":" + occupied + ",\"79\":" + empty + ",\"80\":" + both + "}}");
            return 0;
        } catch (Exception error) {
            Console.Error.WriteLine(error.GetType().Name + ": " + error.Message);
            return 2;
        } finally {
            if (connected && controller != null) try { controller.SpelDisconnect(); } catch { }
            if (instance != null && Marshal.IsComObject(instance)) Marshal.FinalReleaseComObject(instance);
        }
    }
}
