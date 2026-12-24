// Original compatibility probe: only the owned fixture at loopback:11101.
// Compile x86 /link:<installed Interop.WBProxy70Lib.dll>; runner bounds execution.
// Never selects USB, a physical controller, or an RC+ project.
using System;
using System.Runtime.InteropServices;
using WBProxy70Lib;
class LoopbackIoProbe {
 static void Require(bool value, string message) { if(!value) throw new Exception(message); }
 [STAThread] static int Main() {
  object instance=null; IWBPController23 c=null;
  try {
   instance=Activator.CreateInstance(Type.GetTypeFromProgID("WBProxy70.WBPController"));
   c=(IWBPController23)instance;
   string name,mac; int value;
   Require(c.SpelConnectETH3("","127.0.0.1",2,0,0,11101,0,out name,out mac)==0,"connect");
   foreach(int bit in new int[]{0,7,8}) {
    Require(c.SpelGetIoBit(bit,out value)==0 && value==0,"initial input");
    Require(c.SpelGetIoOPort(bit,out value)==0 && value==0,"initial output");
    Require(c.SpelSetIoBit(bit,1)==0,"set output on");
    Require(c.SpelGetIoOPort(bit,out value)==0 && value==1,"read output on");
    Require(c.SpelGetIoBit(bit,out value)==0 && value==0,"input isolated");
    Require(c.SpelSetIoSW(bit,1)==0,"set input on");
    Require(c.SpelGetIoBit(bit,out value)==0 && value==1,"read input on");
    Require(c.SpelSetIoBit(bit,0)==0,"set output off");
    Require(c.SpelGetIoOPort(bit,out value)==0 && value==0,"read output off");
    Require(c.SpelSetIoSW(bit,0)==0,"set input off");
    Require(c.SpelGetIoBit(bit,out value)==0 && value==0,"read input off");
   }
   Console.WriteLine("PASS: native single-bit reads/writes, namespaces and 0/1 values");
   return 0;
  } catch(Exception e) {Console.WriteLine(e.GetType().Name+": "+e.Message);return 2;}
  finally {if(c!=null)try{c.SpelDisconnect();}catch{} if(instance!=null&&Marshal.IsComObject(instance))Marshal.FinalReleaseComObject(instance);}
 }
}
