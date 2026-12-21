// Native compatibility check against the owned JVM host at loopback:11001 only.
// No robot connection, remote mapping writes, or user program access.
using System;
using System.Runtime.InteropServices;
using WBProxy70Lib;
class LoopbackRemoteAssignmentsProbe {
    [STAThread] static int Main() {
        object instance=null; IWBPController23 controller=null;
        try {
            instance=Activator.CreateInstance(Type.GetTypeFromProgID("WBProxy70.WBPController"));
            controller=(IWBPController23)instance;
            string name,mac;
            if (controller.SpelConnectETH3("","127.0.0.1",2,0,1538559,11001,0,out name,out mac)!=0) return 1;
            object inputs,outputs;
            int a=controller.SpelGetRemoteIn(out inputs),b=controller.SpelGetRemoteOut(out outputs);
            int[] ins=inputs as int[],outs=outputs as int[];
            bool valid=a==0 && b==0 && ins!=null && outs!=null && ins.Length==0 && outs.Length==0;
            Console.WriteLine("REMOTE inputs="+a+" outputs="+b+" emptyArrays="+valid);
            return valid ? 0 : 1;
        } catch(Exception error) { Console.WriteLine(error.GetType().Name+": "+error.Message); return 2; }
        finally {
            if (controller!=null) try { controller.SpelDisconnect(); } catch { }
            if (instance!=null && Marshal.IsComObject(instance)) Marshal.FinalReleaseComObject(instance);
        }
    }
}
