// Read-only byte-batch snapshot of the owned Android simulator over virtual USB.
// Before launching: verify the only present Epson USB controller is the owned
// USB/IP device, finish/stop the task, disconnect RC+ GUI, and create a fresh
// virtual USB session. Never use with a physical controller attached.
// Compile x86 /link:<installed Interop.WBProxy70Lib.dll>; runner MUST enforce
// an external timeout (for example 20 seconds) because native COM can block.
using System;
using System.Runtime.InteropServices;
using WBProxy70Lib;

class UsbAllIoStateProbe {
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
            Console.Error.WriteLine("Usage: UsbAllIoStateProbe --isolated-usb-lab");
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
            object allInput, allOutput, memory;
            result = controller.SpelGetAllIo(out allInput, out allOutput);
            int[] inputWords = allInput as int[], outputWords = allOutput as int[];
            if (result != 0 || inputWords == null || outputWords == null || inputWords.Length != 128 || outputWords.Length != 128)
                throw new InvalidOperationException("Unexpected standard I/O inventory: " + result);
            byte[] inputSnapshot = new byte[512], outputSnapshot = new byte[512];
            Buffer.BlockCopy(inputWords, 0, inputSnapshot, 0, 512);
            Buffer.BlockCopy(outputWords, 0, outputSnapshot, 0, 512);
            result = controller.SpelGetAllMemio(out memory);
            if (result != 0 || !(memory is int[]) || ((int[])memory).Length != 0)
                throw new InvalidOperationException("Memory I/O inventory must be empty");
            Console.WriteLine("standard_input_bits=4096 standard_output_bits=4096 memory_bits=0");
            foreach (bool input in new bool[] {true, false}) {
                foreach (int port in new int[] {0, 8, 9}) {
                    object data;
                    result = input ? controller.SpelGetIoIN(port, 2, out data)
                                   : controller.SpelGetIoOUT(port, 2, out data);
                    byte[] bytes = data as byte[];
                    if (result != 0 || bytes == null || bytes.Length != 2)
                        throw new InvalidOperationException("Invalid byte batch: " + result);
                    for (int offset = 0; offset < 2; offset++) {
                        int expected = 0;
                        for (int bit = 0; bit < 8; bit++)
                            expected |= ReadBit(controller, (port + offset) * 8 + bit, input) << bit;
                        if (bytes[offset] != expected || bytes[offset] != (input ? inputSnapshot : outputSnapshot)[port + offset])
                            throw new InvalidOperationException("Batch differs from quiescent individual bits");
                    }
                    Console.WriteLine("method=" + (input ? "IN" : "OUT") + " port=" + port +
                        " bytes=" + bytes[0] + "," + bytes[1] + " matches_bits=true");
                }
            }
            Console.WriteLine("ANDROID_USB_ALL_IO_READS_OK=true");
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
