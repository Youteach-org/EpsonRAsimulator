// Owned synthetic/JVM loopback only; no USB or controller project.
using System;
using System.Runtime.InteropServices;
using WBProxy70Lib;
class LoopbackAllIoProbe {
 [STAThread] static int Main(string[] args) {
  if(args.Length<1 || args.Length>2 || args[0]!="--owned-loopback" || (args.Length==2 && args[1]!="--verify-runtime"))return 64;
  bool verify=args.Length==2;
  object instance=null;IWBPController23 c=null;
  try {
   instance=Activator.CreateInstance(Type.GetTypeFromProgID("WBProxy70.WBPController"));c=(IWBPController23)instance;
   string name,mac;int result=c.SpelConnectETH3("","127.0.0.1",2,0,0,11101,0,out name,out mac);
   Console.WriteLine("connect="+result);if(result!=0)return 1;
   object input,output;result=c.SpelGetAllIo(out input,out output);
   Console.WriteLine("GetAllIo result="+result);Dump("IN",input);Dump("OUT",output);if(verify){Check(input,result,161);Check(output,result,81);}
   object memory;result=c.SpelGetAllMemio(out memory);Console.WriteLine("GetAllMemio result="+result);Dump("MEM",memory);if(verify && (result!=0 || !(memory is int[]) || ((int[])memory).Length!=0))throw new Exception("Memory inventory must be empty");return 0;
  }catch(Exception e){Console.WriteLine(e.GetType().Name+": "+e.Message);return 2;}
  finally{if(c!=null)try{c.SpelDisconnect();}catch{}if(instance!=null&&Marshal.IsComObject(instance))Marshal.FinalReleaseComObject(instance);}
 }
 static void Dump(string label,object value){
  Console.Write(label+" type="+(value==null?"null":value.GetType().FullName));Array a=value as Array;
  if(a!=null){Console.Write(" rank="+a.Rank+" lower="+a.GetLowerBound(0)+" length="+a.Length+" values=");int n=0;foreach(object item in a){if(n++>=64)break;Console.Write(item+",");}}
  Console.WriteLine();
 }
 static void Check(object value,int result,int first) {
  int[] words=value as int[];
  if(result!=0 || words==null || words.Length!=128)throw new Exception("Expected 128 canonical I/O DWORDs");
  byte[] bytes=new byte[512];Buffer.BlockCopy(words,0,bytes,0,bytes.Length);
  for(int i=0;i<bytes.Length;i++)if(bytes[i]!=(byte)(i<15?first+i:0))throw new Exception("Incorrect I/O byte "+i);
 }

}
