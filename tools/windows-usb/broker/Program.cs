using System;
using System.ComponentModel;
using System.IO;
using System.Net;
using System.Net.Sockets;
using System.Runtime.InteropServices;
using System.Threading;
using Microsoft.Win32.SafeHandles;

sealed class NativeBridge : IUsbBridge {
    const uint Attach=0x22e000, Read=0x22e004, Write=0x22e008;
    readonly SafeFileHandle handle;
    [DllImport("kernel32.dll",CharSet=CharSet.Unicode,SetLastError=true)]
    static extern SafeFileHandle CreateFile(string name,uint access,uint share,IntPtr security,uint creation,uint flags,IntPtr template);
    [DllImport("kernel32.dll",SetLastError=true)]
    static extern bool DeviceIoControl(SafeFileHandle h,uint code,byte[] input,int inputSize,byte[] output,int outputSize,out int returned,IntPtr overlapped);
    public NativeBridge(byte[] profile) {
        if(profile.Length!=50) throw new InvalidDataException("Expected 18-byte device and 32-byte configuration descriptors");
        handle=CreateFile(@"\\.\RASimUde",0xc0000000,3,IntPtr.Zero,3,0,IntPtr.Zero);
        if(handle.IsInvalid) { int error=Marshal.GetLastWin32Error(); handle.Dispose(); throw new Win32Exception(error); }
        int n;
        if(!DeviceIoControl(handle,Attach,profile,profile.Length,null,0,out n,IntPtr.Zero)) {
            int error=Marshal.GetLastWin32Error(); handle.Dispose(); throw new Win32Exception(error);
        }
    }
    public int Pull(byte[] bytes) {
        int n;
        if(!DeviceIoControl(handle,Read,null,0,bytes,bytes.Length,out n,IntPtr.Zero)) throw new Win32Exception(Marshal.GetLastWin32Error());
        return n;
    }
    public bool TryPush(byte[] bytes,int count) {
        int n;
        if(DeviceIoControl(handle,Write,bytes,count,null,0,out n,IntPtr.Zero)) return true;
        int error=Marshal.GetLastWin32Error();
        if(error==170) return false; // ERROR_BUSY: bounded kernel ring is full.
        throw new Win32Exception(error);
    }
    public void Dispose() { handle.Dispose(); }
}

class Program {
    static int Main(string[] args) {
        if(args.Length!=2 || args[0]!="--descriptor-profile") {
            Console.Error.WriteLine("Usage: RASimUsbBroker --descriptor-profile <50-byte-profile.bin>"); return 2;
        }
        try {
            var file=new FileInfo(args[1]);
            if(file.Length!=50) throw new InvalidDataException("Descriptor profile must be exactly 50 bytes");
            byte[] profile=File.ReadAllBytes(file.FullName);
            using(var stop=new CancellationTokenSource())
            using(var client=new TcpClient()) {
                ConsoleCancelEventHandler handler=(s,e)=> { e.Cancel=true; stop.Cancel(); };
                Console.CancelKeyPress+=handler;
                try {
                    // No configurable remote address: no physical controller target.
                    var connection=client.ConnectAsync(IPAddress.Loopback,11002);
                    if(!connection.Wait(3000)) throw new TimeoutException("Simulator loopback endpoint unavailable");
                    connection.GetAwaiter().GetResult();
                    using(var bridge=new RobtBridge(new NativeBridge(profile))) {
                        Console.WriteLine("Development USB relay attached; RC+ compatibility is NOT verified.");
                        Relay.Run(bridge,client,stop.Token);
                    }
                } finally { Console.CancelKeyPress-=handler; }
            }
            return 0;
        } catch(Exception e) { Console.Error.WriteLine(e.GetType().Name+": "+e.Message); return 1; }
    }
}
