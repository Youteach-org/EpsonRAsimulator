using System;
using System.Globalization;
using System.IO;
using System.Net;
using System.Net.Sockets;
using System.Reflection;
using System.Runtime.CompilerServices;
using System.Text;
using System.Threading;
using System.Diagnostics;
using RCAPINet;

// Observational adapter only. Never opens the ESP32 port or commands robot movement.
internal static class LiveHost {
    static volatile bool stopping;
    static readonly object gate = new object();
    static string sample;
    static long sampledAt;
    static string error = "Starting RC+ API";
    static readonly Stopwatch clock = Stopwatch.StartNew();
    static readonly CultureInfo culture = CultureInfo.InvariantCulture;
    [STAThread] static int Main(string[] args) {
        AppDomain.CurrentDomain.AssemblyResolve += (s,e) => new AssemblyName(e.Name).Name == "RCAPINet"
            ? Assembly.LoadFrom(Path.Combine(Environment.GetEnvironmentVariable("EPSON_RC_ROOT") ?? @"C:\EpsonRC70", "exe", "RCAPINet.dll")) : null;
        try {
            if(args.Length==1 && args[0]=="--self-test") return SelfTest();
            if(args.Length!=2 || args[0]!="--serve" || !ValidToken(args[1])) {
                Console.Error.WriteLine("Usage: LiveHost --serve <32 hexadecimal characters>"); return 64;
            }
            Console.CancelKeyPress += (s,e) => {e.Cancel=true;stopping=true;};
            var listener=new TcpListener(IPAddress.Loopback,8765);
            listener.Start();
            var server=new Thread(()=>Serve(listener,args[1]));server.IsBackground=true;server.Start();
            try { RunNative(); } finally {stopping=true;listener.Stop();}
            return 0;
        } catch(Exception ex) {Console.Error.WriteLine(ex);return 1;}
    }
    static bool ValidToken(string token) {return token.Length==32 && System.Text.RegularExpressions.Regex.IsMatch(token,"\\A[0-9a-f]{32}\\z");}
    static string B64(string value) {return Uri.EscapeDataString(value??"");}
    static string Numbers(params double[] values) {
        return string.Join(",",Array.ConvertAll(values,v=> {
            if(double.IsNaN(v)||double.IsInfinity(v)) throw new InvalidDataException("Non-finite native value");
            return v.ToString("R",culture);
        }));
    }
    // Only this method loads Epson types. Self-tests and HTTP handling need no SDK activation.
    [MethodImpl(MethodImplOptions.NoInlining)] static void RunNative() {
        using(var spel=new Spel()) {
            spel.ServerInstance=10;
            Console.WriteLine("Initializing RC+ server 10...");
            spel.Initialize();
            int matches=0;
            foreach(var c in spel.GetConnectionInfo()) {
                if(c.ConnectionName=="C4 Sample") {
                    if(c.ConnectionType!=SpelConnectionType.Virtual) throw new InvalidDataException("C4 Sample is not virtual");
                    matches++;
                }
            }
            if(matches!=1) throw new InvalidDataException("Exactly one virtual C4 Sample is required");
            spel.Connect("C4 Sample");
            if(spel.GetCurrentConnectionInfo().ConnectionType!=SpelConnectionType.Virtual) throw new InvalidDataException("Not virtual");
            if(spel.GetRobotInfo(1).RobotModel!="C4-A601S") throw new InvalidDataException("Expected C4-A601S");
            Console.WriteLine("Connected virtual C4 Sample / C4-A601S. Read-only USB stream on port 8765.");
            string epoch=Guid.NewGuid().ToString("N");long sequence=0;
            while(!stopping) {
                try {
                    var connection=spel.GetCurrentConnectionInfo();
                    if(connection.ConnectionType!=SpelConnectionType.Virtual || connection.ConnectionName!="C4 Sample")
                        throw new InvalidDataException("Virtual target changed");
                    string project=spel.Project;
                    if(!string.Equals(Path.GetFileName(project),"PruebaEmotions.sprj",StringComparison.OrdinalIgnoreCase))
                        throw new InvalidDataException("Open PruebaEmotions in the C4 virtual controller first");
                    var q=spel.GetRobotPos(SpelRobotPosType.Joint,0,0,0);
                    string joints=Numbers(q[0],q[1],q[2],q[3],q[4],q[5]);
                    string board="-",boardError="";
                    try {
                        var properties=new[]{SpelSimProps.PositionX,SpelSimProps.PositionY,SpelSimProps.PositionZ,
                            SpelSimProps.RotationX,SpelSimProps.RotationY,SpelSimProps.RotationZ,
                            SpelSimProps.HalfSizeX,SpelSimProps.HalfSizeY,SpelSimProps.HalfSizeZ};
                        var values=new double[9];
                        for(int i=0;i<properties.Length;i++) spel.SimGet("Pizarron",properties[i],out values[i]);
                        board=Numbers(values);
                    } catch(Exception ex) {boardError=ex.Message;}
                    // Age is generated on each HTTP response so a stalled API cannot look live.
                    string packet="RA1|"+epoch+"|"+(++sequence).ToString(culture)+"|{AGE}|"+B64(Path.GetFileNameWithoutExtension(project))+"|C4-A601S|"+joints+"|"+board+"|"+B64(boardError);
                    lock(gate) {sample=packet;sampledAt=clock.ElapsedMilliseconds;error=null;}
                } catch(Exception ex) {lock(gate) {sample=null;error=ex.Message;}}
                Thread.Sleep(100);
            }
        }
    }
    static bool Authorized(string first,string authorization,string token) {
        return first=="GET /state HTTP/1.1" && authorization=="Bearer "+token;
    }
    static void Serve(TcpListener listener,string token) {
        while(!stopping) {
            try {using(var client=listener.AcceptTcpClient()) {
                client.ReceiveTimeout=1500;client.SendTimeout=1500;
                using(var stream=client.GetStream()) {
                    // Bounded header read, no unbounded ReadLine allocation.
                    var bytes=new MemoryStream(); int b;
                    while(bytes.Length<4096 && (b=stream.ReadByte())>=0) {
                        bytes.WriteByte((byte)b);
                        var a=bytes.GetBuffer();int n=(int)bytes.Length;
                        if(n>=4 && a[n-4]==13 && a[n-3]==10 && a[n-2]==13 && a[n-1]==10) break;
                    }
                    var header=Encoding.ASCII.GetString(bytes.ToArray());
                    var lines=header.Split(new[]{"\r\n"},StringSplitOptions.None);string auth=null;
                    foreach(var line in lines) if(line.StartsWith("Authorization:",StringComparison.OrdinalIgnoreCase)) auth=line.Substring(14).Trim();
                    int status;string body;
                    if(!header.EndsWith("\r\n\r\n") || !Authorized(lines[0],auth,token)) {status=401;body="Unauthorized";}
                    else lock(gate) {
                        status=sample==null?503:200;
                        body=sample==null?error:sample.Replace("{AGE}",(clock.ElapsedMilliseconds-sampledAt).ToString(culture));
                    }
                    var data=Encoding.UTF8.GetBytes(body??"Unavailable");
                    var response=Encoding.ASCII.GetBytes("HTTP/1.1 "+status+" "+(status==200?"OK":"Unavailable")+"\r\nContent-Type: text/plain; charset=utf-8\r\nCache-Control: no-store\r\nConnection: close\r\nContent-Length: "+data.Length+"\r\n\r\n");
                    stream.Write(response,0,response.Length);stream.Write(data,0,data.Length);
                }
            }} catch(IOException) {} catch(SocketException) {if(stopping)return;}
        }
    }
    static int SelfTest() {
        string token=new string('a',32);
        if(!ValidToken(token)||ValidToken("x")||ValidToken(new string('g',32)))throw new Exception("Token validation");
        if(!Authorized("GET /state HTTP/1.1","Bearer "+token,token)||Authorized("POST /state HTTP/1.1","Bearer "+token,token)||Authorized("GET /state HTTP/1.1",null,token))throw new Exception("Authorization");
        var previous=Thread.CurrentThread.CurrentCulture;
        Thread.CurrentThread.CurrentCulture=new CultureInfo("es-MX");
        if(Numbers(1.25,-2)!="1.25,-2")throw new Exception("Invariant numbers");
        Thread.CurrentThread.CurrentCulture=previous;
        bool rejected=false;try{Numbers(double.NaN);}catch(InvalidDataException){rejected=true;}
        if(!rejected)throw new Exception("Non-finite accepted");
        Console.WriteLine("PASS: token, read-only route, authorization, invariant and finite numbers");return 0;
    }
}
