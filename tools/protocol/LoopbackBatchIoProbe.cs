// Owned synthetic loopback fixture only; no USB, reference controller or project.
using System;
using System.Runtime.InteropServices;
using WBProxy70Lib;
class LoopbackBatchIoProbe {
 static bool verify;
 [STAThread] static int Main(string[] args) {
  if(args.Length<1 || args.Length>2 || args[0]!="--owned-loopback" || (args.Length==2 && args[1]!="--verify-runtime")) return 64;
  verify=args.Length==2;
  object instance=null; IWBPController23 c=null;
  try {
   instance=Activator.CreateInstance(Type.GetTypeFromProgID("WBProxy70.WBPController"));
   c=(IWBPController23)instance; string name,mac;
   int connected=c.SpelConnectETH3("","127.0.0.1",2,0,0,11101,0,out name,out mac);
   Console.WriteLine("connect="+connected); if(connected!=0) return 1;
   foreach(int address in new int[]{0,1,7}) foreach(int count in new int[]{1,2,8}) {
    object data; int result=c.SpelGetIoIN(address,count,out data); Dump("IN",address,count,result,data);
    result=c.SpelGetIoOUT(address,count,out data); Dump("OUT",address,count,result,data);
   }
   return 0;
  } catch(Exception e) { Console.WriteLine(e.GetType().Name+": "+e.Message);return 2; }
  finally {if(c!=null)try{c.SpelDisconnect();}catch{} if(instance!=null&&Marshal.IsComObject(instance))Marshal.FinalReleaseComObject(instance);}
 }
 static void Dump(string method,int address,int count,int result,object data) {
  Console.Write("method="+method+" address="+address+" count="+count+" result="+result+" type="+(data==null?"null":data.GetType().FullName));
  Array a=data as Array;
  if(a!=null){Console.Write(" rank="+a.Rank+" lower="+a.GetLowerBound(0)+" length="+a.Length+" values="); foreach(object value in a) Console.Write(value+",");}
  Console.WriteLine();
  if(verify) {
   byte[] bytes=data as byte[];
   if(result!=0 || bytes==null || bytes.Length!=count) throw new Exception("Incorrect native batch result");
   for(int i=0;i<count;i++) if(bytes[i]!=(byte)((method=="IN"?161:81)+address+i)) throw new Exception("Incorrect byte at "+i);
  }
 }
}
