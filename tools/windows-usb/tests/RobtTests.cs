using System;
using System.Collections.Generic;
using System.IO;

sealed class TestUsbWire : IUsbBridge {
    public readonly Queue<byte[]> Reads=new Queue<byte[]>();
    public byte[] LastWrite; public bool Busy;
    public int Pull(byte[] b) { if(Reads.Count==0) return 0; var r=Reads.Dequeue(); Buffer.BlockCopy(r,0,b,0,r.Length); return r.Length; }
    public bool TryPush(byte[] b,int n) { if(Busy) return false; LastWrite=new byte[n]; Buffer.BlockCopy(b,0,LastWrite,0,n); return true; }
    public void Dispose() {}
}
class RobtTests {
    static void Check(bool b,string message) { if(!b) throw new Exception(message); }
    static void MustReject(Action action) { try { action(); } catch(InvalidDataException) { return; } throw new Exception("Expected invalid-data rejection"); }
    static byte[] Frame(byte[] p) { var r=new byte[p.Length+8]; r[0]=82;r[1]=79;r[2]=66;r[3]=84; Buffer.BlockCopy(BitConverter.GetBytes(p.Length),0,r,4,4); Buffer.BlockCopy(p,0,r,8,p.Length);return r; }
    public static int Main() {
        foreach(int fragment in new[]{1,7,8,11,65536}) {
            var wire=new TestUsbWire(); var bridge=new RobtBridge(wire);
            byte[] p=new byte[100000]; for(int i=0;i<p.Length;i++) p[i]=(byte)(i*31);
            byte[] frame=Frame(p);
            for(int i=0;i<frame.Length;i+=fragment) { var part=new byte[Math.Min(fragment,frame.Length-i)];Buffer.BlockCopy(frame,i,part,0,part.Length);wire.Reads.Enqueue(part); }
            var output=new MemoryStream(); var bytes=new byte[127];
            for(int loops=0;output.Length<p.Length && loops<200000;loops++) { int n=bridge.Pull(bytes);output.Write(bytes,0,n); }
            var actual=output.ToArray(); Check(actual.Length==p.Length,"fragmented length");
            for(int i=0;i<p.Length;i++) Check(p[i]==actual[i],"fragmented data");
            Check(bridge.Pull(bytes)==0,"no trailing data");
        }
        var w=new TestUsbWire(); var b=new RobtBridge(w); var dst=new byte[65536];
        w.Reads.Enqueue(Frame(new byte[0])); w.Reads.Enqueue(Frame(new byte[]{4,5}));
        int total=0;for(int i=0;i<4;i++) total+=b.Pull(dst);Check(total==2,"zero envelope");
        w=new TestUsbWire();b=new RobtBridge(w);w.Reads.Enqueue(new byte[]{0,79,66,84,1,0,0,0});MustReject(()=>b.Pull(dst));
        w=new TestUsbWire();b=new RobtBridge(w);w.Reads.Enqueue(new byte[]{82,79,66,84,161,134,1,0});MustReject(()=>b.Pull(dst));
        w=new TestUsbWire();b=new RobtBridge(w);var max=new byte[65528];max[65527]=99;
        w.Busy=true;Check(!b.TryPush(max,max.Length),"busy preserved");w.Busy=false;
        Check(b.TryPush(max,max.Length),"push accepted");Check(w.LastWrite.Length==65536 && w.LastWrite[65535]==99,"bounded envelope");
        Check(w.LastWrite[0]==82 && BitConverter.ToInt32(w.LastWrite,4)==65528,"ROBT length");
        MustReject(()=>b.TryPush(dst,65529));
        Console.WriteLine("PASS: ROBT framing, 100000-byte decode, arbitrary fragmentation, malformed header, length bounds, backpressure");
        return 0;
    }
}
