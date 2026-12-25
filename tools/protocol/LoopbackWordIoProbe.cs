// Owned synthetic loopback fixture only; no USB, controller or project.
using System;
using System.Runtime.InteropServices;
using WBProxy70Lib;
class LoopbackWordIoProbe {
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
   int[] addresses=verify?new int[]{4,7,255,256}:new int[]{0,1,7};
   int[] counts=verify?new int[]{0,1,2,8,127,128}:new int[]{1,2,8};
   foreach(int address in addresses) foreach(int count in counts) {
    object data; int result=c.SpelGetIoINW(address,count,out data); Dump("IN",address,count,result,data);
    result=c.SpelGetIoOUTW(address,count,out data); Dump("OUT",address,count,result,data);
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
  if(!verify) return;
  int expectedResult=(count<1 || count>127)?1001:((address+count>256)?4660:0);
  if(result!=expectedResult) throw new Exception("Incorrect native result: expected "+expectedResult);
  if(result!=0) return;
  short[] words=data as short[];
  if(words==null || words.Length!=count) throw new Exception("Incorrect native word array");
  for(int i=0;i<count;i++) {
   int port=2*(address+i);
   int low=port<15?(method=="IN"?161:81)+port:0;
   int high=port+1<15?(method=="IN"?161:81)+port+1:0;
   if(words[i]!=unchecked((short)(low | (high<<8)))) throw new Exception("Incorrect word at "+i);
  }
 }
}
