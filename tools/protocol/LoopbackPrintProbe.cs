// Diagnostic client: loopback:11001 only, Print 123 only. Run with external total timeout.
// Does not load a project or issue motion. Requires installed vendor interop, x86, System.Windows.Forms.
using System; using System.Diagnostics; using System.Runtime.InteropServices; using System.Threading; using System.Windows.Forms; using WBProxy70Lib;
class CommandEventProbe {
 [STAThread] static int Main(){object instance=null;IWBPController23 c=null;try{
  instance=Activator.CreateInstance(Type.GetTypeFromProgID("WBProxy70.WBPController"));c=(IWBPController23)instance;
  bool completed=false;
  var events=(_IWBPControllerEvents_Event)instance;
  events.DisplayEvent += (id,task,param)=>Console.WriteLine("DISPLAY "+id+" task="+task+" data="+param.Replace("\r","\\r").Replace("\n","\\n"));
  events.EndAsyncCmdEvent += param=>{Console.WriteLine("END "+param); completed=param.Contains("123");};
  events.SystemEvent += (id,param)=>Console.WriteLine("SYSTEM "+id+" data="+param);
  string name,mac;Console.WriteLine("CONNECT "+c.SpelConnectETH3("","127.0.0.1",2,0,1538559,11001,0,out name,out mac));
  Console.WriteLine("COMMAND "+c.SpelAsyncCmd3(1,"Print 123",1));
  var watch=Stopwatch.StartNew();while(watch.ElapsedMilliseconds<1800){Application.DoEvents();Thread.Sleep(10);}
  return completed ? 0 : 1;
 }catch(Exception e){Console.WriteLine(e.GetType().Name+": "+e.Message);return 2;}
 finally{if(c!=null)try{c.SpelDisconnect();}catch{}if(instance!=null&&Marshal.IsComObject(instance))Marshal.FinalReleaseComObject(instance);}}
}
