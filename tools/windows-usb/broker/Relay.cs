using System;
using System.IO;
using System.Net.Sockets;
using System.Threading;
using System.Threading.Tasks;

public interface IUsbBridge : IDisposable {
    int Pull(byte[] data);
    bool TryPush(byte[] data,int count);
}

public static class Relay {
    // Transport-neutral payload relay. Production wraps the USB bridge with
    // RobtBridge; no controller responses or execution occur here.
    public static void Run(IUsbBridge bridge,TcpClient client,CancellationToken cancellation) {
        using(client)
        using(var stop=CancellationTokenSource.CreateLinkedTokenSource(cancellation)) {
            client.SendTimeout=2000;
            var stream=client.GetStream();
            Exception senderFailure=null;
            using(stop.Token.Register(()=>client.Close())) {
                var sender=Task.Run(()=> {
                    try {
                        var bytes=new byte[65536];
                        while(!stop.IsCancellationRequested) {
                            int n=bridge.Pull(bytes);
                            if(n<0 || n>bytes.Length) throw new InvalidDataException("USB bridge returned invalid length");
                            if(n>0) stream.Write(bytes,0,n);
                            else stop.Token.WaitHandle.WaitOne(5);
                        }
                    } catch(Exception e) {
                        if(!stop.IsCancellationRequested) senderFailure=e;
                        stop.Cancel();
                    }
                });
                try {
                    var bytes=new byte[65528]; // Room for the USB envelope in a 64 KiB IOCTL.
                    while(!stop.IsCancellationRequested) {
                        int n=stream.Read(bytes,0,bytes.Length);
                        if(n==0) break;
                        var limit=System.Diagnostics.Stopwatch.StartNew();
                        while(!stop.IsCancellationRequested && !bridge.TryPush(bytes,n)) {
                            if(limit.ElapsedMilliseconds>=2000) throw new IOException("USB IN backpressure timeout");
                            stop.Token.WaitHandle.WaitOne(5);
                        }
                    }
                } catch(IOException) { if(!stop.IsCancellationRequested) throw; }
                  catch(ObjectDisposedException) { if(!stop.IsCancellationRequested) throw; }
                finally { stop.Cancel(); sender.GetAwaiter().GetResult(); }
                if(senderFailure!=null) throw new IOException("USB OUT relay failed",senderFailure);
            }
        }
    }
}
