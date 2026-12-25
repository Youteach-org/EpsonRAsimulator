// Owned loopback only. Never selects a physical controller or opens a project.
using System;
using System.Runtime.InteropServices;
using WBProxy70Lib;
class LoopbackIoInventoryProbe {
 [STAThread] static int Main(string[] args) {
  if(args.Length<1 || args.Length>2 || args[0]!="--owned-loopback" ||
     (args.Length==2 && args[1]!="--verify-runtime")) return 64;
  bool verify=args.Length==2;
  object instance=null; IWBPController23 c=null;
  try {
   instance=Activator.CreateInstance(Type.GetTypeFromProgID("WBProxy70.WBPController"));
   c=(IWBPController23)instance; string name,mac;
   int result=c.SpelConnectETH3("","127.0.0.1",2,0,0,11101,0,out name,out mac);
   Console.WriteLine("connect="+result); if(result!=0)return 1;
   object data; int count;
   result=c.SpelGetHWOptions(out count,out data);
   Console.WriteLine("HW result="+result+" count="+count); Dump(data);
   if(verify) {
    int[] options=data as int[];
    if(result!=0 || count!=1 || options==null || options.Length!=1 || options[0]!=0)
     throw new Exception("Expected one virtual StandardIO bank");
   }
   foreach(int board in new[]{1,2}) foreach(int direction in new[]{0,1}) {
    result=c.SpelGetIoConfigration(0,board,direction,out data);
    Console.WriteLine("config option=0 board="+board+" direction="+direction+" result="+result); Dump(data);
    if(!verify)continue;
    if(board==2) {if(result!=4660)throw new Exception("Unexpected extra board");continue;}
    byte[] bytes=data as byte[];
    if(result!=0 || bytes==null || bytes.Length!=12 || BitConverter.ToInt32(bytes,0)!=0 ||
       BitConverter.ToInt32(bytes,4)!=4096 || BitConverter.ToInt32(bytes,8)!=0)
     throw new Exception("Incorrect canonical I/O descriptor");
   }
   return 0;
  } catch(Exception e) {Console.WriteLine(e.GetType().Name+": "+e.Message);return 2;}
  finally {if(c!=null)try{c.SpelDisconnect();}catch{}if(instance!=null&&Marshal.IsComObject(instance))Marshal.FinalReleaseComObject(instance);}
 }
 static void Dump(object data) {
  Console.WriteLine("data="+(data==null?"null":data.GetType().FullName));
  Array a=data as Array;
  if(a!=null){Console.Write("length="+a.Length+" values=");foreach(object v in a)Console.Write(v+",");Console.WriteLine();}
 }
}
