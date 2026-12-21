// Native interoperability test against the owned JVM host, loopback:11001 only.
// Compile x86 with /link:<installed Interop.WBProxy70Lib.dll>; run with external timeout.
// Sets only the simulated controller clock, never Windows time or a real controller.
using System;
using System.Runtime.InteropServices;
using System.Threading;
using WBProxy70Lib;

class LoopbackClockProbe {
    [STAThread] static int Main() {
        object instance=null; IWBPController23 controller=null;
        try {
            instance=Activator.CreateInstance(Type.GetTypeFromProgID("WBProxy70.WBPController"));
            controller=(IWBPController23)instance;
            string name,mac;
            int connected=controller.SpelConnectETH3("","127.0.0.1",2,0,1538559,11001,0,out name,out mac);
            if (connected!=0) return 1;
            long expected=new DateTime(2026,12,20,12,0,0,DateTimeKind.Utc).ToFileTimeUtc();
            int set=controller.SpelSetDate(BitConverter.GetBytes(expected));
            object first,second;
            int get1=controller.SpelGetDate(out first);
            Thread.Sleep(150);
            int get2=controller.SpelGetDate(out second);
            byte[] a=first as byte[],b=second as byte[];
            bool valid=set==0 && get1==0 && get2==0 && a!=null && b!=null && a.Length==8 && b.Length==8;
            if (valid) {
                long t1=BitConverter.ToInt64(a,0),t2=BitConverter.ToInt64(b,0);
                valid=t1>=expected && t2>t1 && t2-expected<50000000;
            }
            Console.WriteLine("CLOCK set="+set+" get1="+get1+" get2="+get2+" advancingUtc="+valid);
            return valid ? 0 : 1;
        } catch(Exception error) { Console.WriteLine(error.GetType().Name+": "+error.Message); return 2; }
        finally {
            if (controller!=null) try { controller.SpelDisconnect(); } catch { }
            if (instance!=null && Marshal.IsComObject(instance)) Marshal.FinalReleaseComObject(instance);
        }
    }
}
