// Simulation only: localhost:11001 must be forwarded to the Android simulator.
// Never loads a user project. Compile x86 with installed Epson interop and Forms.
// Run with an external timeout. This proves only the explicit joint-command subset.
using System;
using System.Diagnostics;
using System.Runtime.InteropServices;
using System.Threading;
using System.Windows.Forms;
using WBProxy70Lib;

class LoopbackMotionProbe {
    [STAThread] static int Main() {
        object instance = null;
        IWBPController23 controller = null;
        try {
            instance = Activator.CreateInstance(Type.GetTypeFromProgID("WBProxy70.WBPController"));
            controller = (IWBPController23)instance;
            bool completed = false, success = false;
            ((_IWBPControllerEvents_Event)instance).EndAsyncCmdEvent += data => {
                Console.WriteLine("END " + data);
                var fields = data.Split(',');
                completed = true;
                success = fields.Length == 6 && fields[1].Trim() == "0" &&
                    fields[2].Trim() == "0" && fields[3].Trim() == "0" &&
                    fields[4].Trim() == "" && fields[5].Trim() == "0";
            };
            string name, mac;
            Console.WriteLine("CONNECT " + controller.SpelConnectETH3("", "127.0.0.1", 2, 0, 1538559, 11001, 0, out name, out mac));
            foreach (string command in new[] { "Go JA(5,-5,10,5,5,10)", "Go JA(10,-10,15,10,10,15)" }) {
                completed = false; success = false;
                var timer = Stopwatch.StartNew();
                int result = controller.SpelAsyncCmd3(1, command, 1);
                Console.WriteLine("COMMAND " + result + " " + command);
                while (!completed && timer.ElapsedMilliseconds < 6000) {
                    Application.DoEvents(); Thread.Sleep(10);
                }
                Console.WriteLine("elapsed_ms=" + timer.ElapsedMilliseconds);
                if (result != 0 || !completed || !success) return 1;
            }
            return 0;
        } catch (Exception error) {
            Console.Error.WriteLine(error.GetType().Name + ": " + error.Message);
            return 2;
        } finally {
            if (controller != null) try { controller.SpelDisconnect(); } catch { }
            if (instance != null && Marshal.IsComObject(instance)) Marshal.FinalReleaseComObject(instance);
        }
    }
}
