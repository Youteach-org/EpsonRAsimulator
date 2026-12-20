// Compile x86 with /link:<installed Interop.WBProxy70Lib.dll>.
// Run under an external total timeout. Only loopback:11003 is allowed.
// Does not load a project, execute a program or send motion commands.
using System;
using System.Runtime.InteropServices;
using WBProxy70Lib;

class LoopbackNegotiationProbe {
    [STAThread] static int Main() {
        object instance = null;
        IWBPController23 controller = null;
        try {
            instance = Activator.CreateInstance(Type.GetTypeFromProgID("WBProxy70.WBPController"));
            controller = (IWBPController23)instance;
            string name, mac;
            int connected = controller.SpelConnectETH3("", "127.0.0.1", 2, 524289, 1538559, 11003, 1, out name, out mac);
            // This zero alone does NOT establish a valid controller handshake.
            Console.WriteLine("ConnectETH3 result=" + connected + " (not proof of negotiation)");
            string actualMac, typeName;
            int kind;
            int macResult = controller.SpelGetMacAddress2(out actualMac);
            int kindResult = controller.SpelGetControllerType(out kind);
            int nameResult = controller.SpelGetControllerTypeName(out typeName);
            Console.WriteLine("MAC result=" + macResult + " value=" + actualMac);
            Console.WriteLine("TYPE result=" + kindResult + " value=" + kind);
            Console.WriteLine("TYPE_NAME result=" + nameResult + " value=" + typeName);
            string version;
            int result = controller.SpelGetControllerVer(out version);
            Console.WriteLine("GetControllerVer result=" + result + " version=" + version);
            return result == 0 && version == "RA SIMULATION 0.1" && macResult == 0 &&
                actualMac.TrimEnd('\0').Replace(":", "").Replace("-", "") == "020000000001" &&
                kindResult == 0 && kind == 6 && nameResult == 0 && typeName == "Virtual" ? 0 : 1;
        } catch (Exception error) {
            Console.Error.WriteLine(error.GetType().Name + ": " + error.Message);
            return 2;
        } finally {
            if (controller != null) {
                try { controller.SpelDisconnect(); } catch { }
            }
            if (instance != null && Marshal.IsComObject(instance)) Marshal.FinalReleaseComObject(instance);
        }
    }
}
