// Isolated simulator only. The launcher must verify that the only present Epson
// USB controller is the owned USB/IP device. Never use with physical controllers.
// Compile x86 with /link:<Interop.WBProxy70Lib.dll>; run with an external timeout.
using System;
using System.Runtime.InteropServices;
using WBProxy70Lib;

class UsbSourceProgramProbe {
    static int sourceSlot;
    static int State(IWBPController23 controller) {
        object value;
        if (controller.SpelGetAllTaskStates2(out value) != 0) return -1;
        byte[] bytes=value as byte[];
        if (bytes == null || bytes.Length != 59*87) return -1;
        for (int i=0;i<59;i++) {
            string name=System.Text.Encoding.ASCII.GetString(bytes,i*87,65).TrimEnd('\0');
            if (name == "main") {
                sourceSlot=BitConverter.ToInt32(bytes,i*87+69);
                return bytes[i*87+73];
            }
        }
        return -1;
    }
    [STAThread] static int Main(string[] args) {
        if (args.Length != 1 || args[0] != "--isolated-usb-lab") return 2;
        object instance=null;
        IWBPController23 controller=null;
        try {
            instance=Activator.CreateInstance(Type.GetTypeFromProgID("WBProxy70.WBPController"));
            controller=(IWBPController23)instance;
            string name,mac;
            int result=controller.SpelConnectUSB2(2,0,1538559,0,out name,out mac);
            Console.WriteLine("USB_CONNECT="+result);
            if (result != 0) return 1;
            string model,robotName,serial;
            int family,robotType; object joints; bool extra;
            if (controller.SpelGetManipulator3(1,out model,out robotName,out serial,
                out family,out robotType,out joints,out extra) != 0 ||
                model != "C4-A601S" || serial != "RA-SIM-0001") return 1;
            // Only this owned fixture is transferred; no project files are read.
            string path=System.IO.Path.GetFullPath(@".work\UsbProgramProbe.prg");
            System.IO.File.WriteAllText(path,
                "Function main\r\n On 73\r\n Wait 1\r\n Off 73\r\n Go JA(10,-10,15,10,10,15)\r\nFend\r\n",
                System.Text.Encoding.ASCII);
            bool changed;
            result=controller.SpelImportFile(path,@"\Mounted Volume\Project\UsbProgramProbe.prg",out changed);
            Console.WriteLine("USB_UPLOAD="+result);
            if (result != 0) return 1;
            result=controller.SpelOpenProject();
            Console.WriteLine("USB_OPEN="+result);
            if (result != 0) return 1;
            bool open;
            if (controller.SpelIsProjectOpened(out open) != 0 || !open) return 1;
            if (controller.SpelStartTask("main") != 0 || State(controller) != 10) return 1;
            Console.WriteLine("USB_SOURCE_SLOT="+sourceSlot);
            if (controller.SpelHaltTask(sourceSlot) != 0 || State(controller) != 5) return 1;
            if (controller.SpelResumeTask(sourceSlot) != 0) return 1;
            DateTime deadline=DateTime.UtcNow.AddSeconds(8);
            int state;
            do {
                state=State(controller);
                if (state == 3 || state < 0) break;
                System.Threading.Thread.Sleep(40);
            } while (DateTime.UtcNow < deadline);
            Console.WriteLine("USB_PROGRAM_FINISHED="+(state == 3));
            if (state != 3) return 1;
            bool aborted=controller.SpelStartTask("main") == 0 &&
                controller.SpelAbortTask(sourceSlot) == 0 && State(controller) == 2;
            Console.WriteLine("USB_PROGRAM_ABORTED="+aborted);
            return aborted ? 0 : 1;
        } catch (Exception error) {
            Console.Error.WriteLine(error.GetType().Name+": "+error.Message);
            return 2;
        } finally {
            if (controller != null) try { controller.SpelDisconnect(); } catch { }
            if (instance != null && Marshal.IsComObject(instance)) Marshal.FinalReleaseComObject(instance);
        }
    }
}
