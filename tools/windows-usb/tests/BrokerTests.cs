using System;
using System.Collections.Concurrent;
using System.IO;
using System.Net;
using System.Net.Sockets;
using System.Threading;
using System.Threading.Tasks;

sealed class MemoryBridge : IUsbBridge {
    public readonly ConcurrentQueue<byte[]> Out = new ConcurrentQueue<byte[]>();
    public readonly MemoryStream In = new MemoryStream();
    public int PushCalls;
    public bool AlwaysBusy;
    public bool InvalidPull;
    public bool TryPush(byte[] data,int count) {
        if(AlwaysBusy) return false;
        if(Interlocked.Increment(ref PushCalls)<3) return false;
        lock(In) In.Write(data,0,count); return true;
    }
    public int Pull(byte[] data) {
        if(InvalidPull) return data.Length+1;
        byte[] b; if(!Out.TryDequeue(out b)) return 0;
        Buffer.BlockCopy(b,0,data,0,b.Length); return b.Length;
    }
    public void Dispose() {}
}
class BrokerTests {
    static void Check(bool ok,string name) { if(!ok) throw new Exception(name); }
    public static int Main() {
        var listener=new TcpListener(IPAddress.Loopback,0); listener.Start();
        int port=((IPEndPoint)listener.LocalEndpoint).Port;
        var client=new TcpClient(); client.Connect(IPAddress.Loopback,port);
        var server=listener.AcceptTcpClient(); listener.Stop();
        var bridge=new MemoryBridge();
        byte[] sent=new byte[65536]; for(int i=0;i<sent.Length;i++) sent[i]=(byte)i;
        bridge.Out.Enqueue(sent);
        var stop=new CancellationTokenSource();
        var task=Task.Run(()=>Relay.Run(bridge,client,stop.Token));
        var stream=server.GetStream(); stream.ReadTimeout=3000;
        byte[] received=new byte[sent.Length]; int offset=0;
        while(offset<received.Length) {
            int n=stream.Read(received,offset,Math.Min(13,received.Length-offset));
            Check(n>0,"premature EOF"); offset+=n;
        }
        for(int i=0;i<sent.Length;i++) Check(sent[i]==received[i],"OUT bytes");
        for(int i=0;i<257;i++) stream.WriteByte((byte)i);
        var deadline=DateTime.UtcNow.AddSeconds(3);
        while(DateTime.UtcNow<deadline) { lock(bridge.In) if(bridge.In.Length==257) break; Thread.Sleep(5); }
        lock(bridge.In) {
            byte[] result=bridge.In.ToArray(); Check(result.Length==257,"IN length/backpressure");
            for(int i=0;i<result.Length;i++) Check(result[i]==(byte)i,"IN byte order");
        }
        server.Close();
        Check(task.Wait(3000),"EOF shutdown");
        Check(bridge.PushCalls>=3,"backpressure retried");
        // Cancellation must wake a blocked network read without a USB device.
        listener=new TcpListener(IPAddress.Loopback,0); listener.Start();
        client=new TcpClient(); client.Connect(IPAddress.Loopback,((IPEndPoint)listener.LocalEndpoint).Port);
        server=listener.AcceptTcpClient(); listener.Stop(); stop=new CancellationTokenSource();
        task=Task.Run(()=>Relay.Run(new MemoryBridge(),client,stop.Token));
        stop.Cancel(); Check(task.Wait(3000),"cancel shutdown"); server.Close();
        // A backend that stays full must fail, not hang or drop bytes silently.
        foreach(bool badLength in new[] {false,true}) {
            listener=new TcpListener(IPAddress.Loopback,0); listener.Start();
            client=new TcpClient(); client.Connect(IPAddress.Loopback,((IPEndPoint)listener.LocalEndpoint).Port);
            server=listener.AcceptTcpClient(); listener.Stop();
            var broken=new MemoryBridge {AlwaysBusy=!badLength,InvalidPull=badLength};
            task=Task.Run(()=>Relay.Run(broken,client,CancellationToken.None));
            if(!badLength) server.GetStream().WriteByte(42);
            bool failed=false;
            try { Check(task.Wait(4000),"failure deadline"); }
            catch(AggregateException e) { failed=e.GetBaseException() is IOException; }
            Check(failed,"expected explicit relay failure"); server.Close();
        }
        Console.WriteLine("PASS: full-duplex binary relay, fragmentation, backpressure, EOF, cancellation, timeout and invalid-length failure");
        return 0;
    }
}
