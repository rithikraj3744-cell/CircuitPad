using System;
using System.Drawing;
using System.Diagnostics;
using System.IO;
using System.Linq;
using System.Net;
using System.Net.NetworkInformation;
using System.Net.Sockets;
using System.Security.Cryptography;
using System.Text;
using System.Threading;
using System.Windows.Forms;
using Nefarius.ViGEm.Client;
using Nefarius.ViGEm.Client.Targets;
using Nefarius.ViGEm.Client.Targets.Xbox360;

namespace CircuitPad {
internal struct Pad {
    public short LX,LY,RX,RY;
    public byte LT,RT;
    public ushort Buttons;
    public static Pad Parse(byte[] a) {
        return new Pad { LX=BitConverter.ToInt16(a,12), LY=BitConverter.ToInt16(a,14), RX=BitConverter.ToInt16(a,16), RY=BitConverter.ToInt16(a,18),
            LT=a[20], RT=a[21], Buttons=(ushort)(BitConverter.ToUInt16(a,22)&0xf7ff) };
    }
    public bool Neutral { get { return LX==0 && LY==0 && RX==0 && RY==0 && LT==0 && RT==0 && Buttons==0; } }
    public override string ToString() {
        ushort mask=Buttons; string[] labels={"Up","Down","Left","Right","Menu","View","L3","R3","LB","RB","Guide","-","A","B","X","Y"};
        return string.Format("Steer  {0,5:P0}      LY {1,5:P0}     RX {2,5:P0}     RY {3,5:P0}\r\nBrake {4,5:P0}       Gas {5,5:P0}\r\nButtons: {6}",LX/32768.0,LY/32768.0,RX/32768.0,RY/32768.0,LT/255.0,RT/255.0,
            string.Join("  ",labels.Where((s,i)=>(mask&(1<<i))!=0)));
    }
}

internal interface IGameOut : IDisposable { void Write(Pad state); }
internal sealed class XboxOut : IGameOut {
    readonly ViGEmClient client;
    IXbox360Controller pad;
    public XboxOut() {
        client=new ViGEmClient();
        try {
            pad=client.CreateXbox360Controller();
            pad.AutoSubmitReport=false;
            pad.Connect();
            Write(new Pad());
            VerifyInitialCenter();
        } catch { Dispose(); throw; }
    }

    [System.Runtime.InteropServices.StructLayout(System.Runtime.InteropServices.LayoutKind.Sequential)]
    struct NativeState {
        public uint Packet; public ushort Buttons; public byte LT,RT; public short LX,LY,RX,RY;
        public bool Neutral { get {return Buttons==0 && LT==0 && RT==0 && LX==0 && LY==0 && RX==0 && RY==0;} }
    }
    [System.Runtime.InteropServices.DllImport("xinput1_4.dll")]
    static extern uint XInputGetState(uint slot,out NativeState state);
    void VerifyInitialCenter() {
        // XInput can initially expose stale data from a reused slot. Only probe this virtual device's own slot.
        int slot=-1;
        NativeState state=new NativeState();
        try{
            for(int i=0;i<18;i++){
                try{slot=pad.UserIndex;}catch(Exception){slot=-1;}
                if(slot>=0&&slot<4&&XInputGetState((uint)slot,out state)==0)break;
                slot=-1;Thread.Sleep(20);
            }
            if(slot<0||state.Neutral)return;
            for(int attempt=0;attempt<2;attempt++){
                // A single one-unit report (0.003% travel) invalidates the cached input; zero immediately follows.
                // No triggers or buttons are pressed. The driver is not advertised ready until exact zero is verified.
                try{Write(new Pad{LX=1});}finally{Write(new Pad());}
                for(int i=0;i<12;i++){
                    if(XInputGetState((uint)slot,out state)==0&&state.Neutral)return;
                    Thread.Sleep(15);
                }
            }
            throw new IOException("Virtual Xbox startup neutral could not be verified.");
        }catch(DllNotFoundException){}catch(EntryPointNotFoundException){}
    }

    public void Write(Pad s) {
        pad.SetAxisValue(Xbox360Axis.LeftThumbX,s.LX);
        pad.SetAxisValue(Xbox360Axis.LeftThumbY,s.LY);
        pad.SetAxisValue(Xbox360Axis.RightThumbX,s.RX);
        pad.SetAxisValue(Xbox360Axis.RightThumbY,s.RY);
        pad.SetSliderValue(Xbox360Slider.LeftTrigger,s.LT);
        pad.SetSliderValue(Xbox360Slider.RightTrigger,s.RT);
        pad.SetButtonsFull(s.Buttons);
        pad.SubmitReport();
    }
    public void Dispose() {
        if(pad!=null) {
            try { Write(new Pad()); } catch {}
            try { pad.Disconnect(); } catch {}
            pad=null;
        }
        client.Dispose();
    }
}

internal sealed class Receiver : IDisposable {
    public const int Port=38474, DiscoveryPort=38476;
    public const int Stale=200;
    public readonly byte[] Key=Random(16);
    public string Code {get{return BitConverter.ToString(Key).Replace("-","");}}
    public Pad Last {get {lock(gate) return output;}}
    public string Status {get {lock(gate)return status;}}
    public string Driver {get; private set;}
    readonly object gate=new object();
    readonly TcpListener listener;
    internal int HostPort {get{return ((IPEndPoint)listener.LocalEndpoint).Port;}}
    readonly UdpClient discovery;
    readonly IGameOut xbox;
    bool outputNeedsSync=true;
    string readyDriver;
    readonly System.Threading.Timer watchdog;
    readonly Action<Pad> diagnostic;
    readonly Func<GameSample> dashboard;
    volatile bool disposed;
    TcpClient active;
    Pad output;
    long lastAccepted;
    string status="Waiting for phone";
    public static long Now {get{return Stopwatch.GetTimestamp()*1000L/Stopwatch.Frequency;}}
    public static byte[] Random(int n) {var bytes=new byte[n];using(var rng=RandomNumberGenerator.Create())rng.GetBytes(bytes);return bytes;}
    public static byte[] Mac(byte[] key,byte[] bytes,int count) {using(var h=new HMACSHA256(key))return h.ComputeHash(bytes,0,count);}
    public static bool Equal(byte[] a,int start,byte[] b) {if(a.Length-start<b.Length)return false;int j=0;for(int i=0;i<b.Length;i++)j|=a[i+start]^b[i];return j==0;}
    public static void Next(NetworkStream s,byte[] b) {for(int read=0;read<b.Length;){int n=s.Read(b,read,b.Length-read);if(n==0)throw new EndOfStreamException();read+=n;}}
    public Receiver(bool lan,bool monitor,Action<Pad> diagnostic=null,bool dualShock=false,Func<GameSample> dashboard=null, IGameOut testOutput=null, int listenPort=Port) {
        this.diagnostic=diagnostic;this.dashboard=dashboard;
        if(testOutput!=null) { xbox=testOutput; Driver="Test controller ready"; }
        else if(!monitor) {
            try{xbox=dualShock?(IGameOut)new DualOutput():new XboxOut();Driver=dualShock?"Virtual DualShock 4 controller ready":"Virtual Xbox 360 controller ready";}
            catch(Exception e){Driver="Monitor only — ViGEmBus unavailable: "+e.GetType().Name;}
        } else Driver="Monitor only — no game input";
        readyDriver=Driver;
        listener=new TcpListener(lan?IPAddress.Any:IPAddress.Loopback,listenPort);
        try { listener.Start(4); } catch { if(xbox!=null)xbox.Dispose(); throw; }
        if(lan) {
            try{ discovery=new UdpClient(DiscoveryPort); Worker(Discover); } catch(SocketException) {}
        }
        watchdog=new System.Threading.Timer(Watch,null,20,20);
        Worker(Accept);
    }
    static void Worker(ThreadStart a) {var t=new Thread(a);t.IsBackground=true;t.Start();}
    void Discover() {
        var remote=new IPEndPoint(IPAddress.Any,0);
        try{while(!disposed){
            var bytes=discovery.Receive(ref remote);
            if(bytes.Length!=11 || Encoding.ASCII.GetString(bytes)!="CIRCUITPAD?")
                continue;
            var ans=Encoding.ASCII.GetBytes("CIRCUITPAD/1");
            discovery.Send(ans,ans.Length,remote);
        }}catch(SocketException){}catch(ObjectDisposedException){}
    }
    void Accept() {
        try {while(!disposed){
            var c=listener.AcceptTcpClient();
            lock(gate){if(disposed){c.Close();break;}active=c;lastAccepted=0;}
            try { Exchange(c); } catch(IOException) {} catch(SocketException) {} catch(ObjectDisposedException) {}
            finally {
                c.Close();
                lock(gate){if(active==c){active=null;lastAccepted=0;if(!disposed)Publish(new Pad(),"Waiting for phone • neutral");}}
            }
        }} catch(SocketException){}catch(ObjectDisposedException){}
    }
    void Exchange(TcpClient c) {
        c.NoDelay=true;c.ReceiveTimeout=1000;c.SendTimeout=250;
        using(var stream=c.GetStream()){
            byte[] challenge=Random(16);
            var greeting=Encoding.ASCII.GetBytes("CPP2").Concat(challenge).ToArray();
            stream.Write(greeting,0,greeting.Length);
            byte[] auth=new byte[32];Next(stream,auth);
            var session=Mac(Key,challenge,challenge.Length);
            if(!Equal(auth,0,Mac(session,new byte[]{67},1)))return;
            var ack=Mac(session,new byte[]{83},1);stream.Write(ack,0,ack.Length);
            c.ReceiveTimeout=500;
            uint last=0;
            long offset=long.MaxValue,lastRemote=-1;
            bool got=false, armed=false;
            var buf=new byte[56];
            while(!disposed){
                Next(stream,buf);
                if(!Equal(buf,24,Mac(session,buf,24)))return;
                uint seq=BitConverter.ToUInt32(buf,0);
                long remote=BitConverter.ToInt64(buf,4),now=Now;
                if(remote<0||remote>1000000000000L||lastRemote>remote||(got&&seq<=last))return;
                lastRemote=remote;last=seq;got=true;
                long observed=now-remote;if(observed<offset)offset=observed;
                if(observed-offset>Stale){lock(gate){armed=false;Publish(new Pad(),"Delayed frames • neutral");}continue;}
                var next=Pad.Parse(buf);
                lock(gate){
                    if(disposed)return;
                    if(lastAccepted!=0 && now-lastAccepted>=Stale)armed=false;
                    // Re-arm after reconnect only after the sender's explicit neutral sync frame.
                    if(!armed && !next.Neutral)continue;
                    armed=true;lastAccepted=now;Publish(next,"Phone connected");
                }
                var readings=(dashboard==null?GameSample.Empty:dashboard());
                var reply=readings.Reply(session,seq);stream.Write(reply,0,reply.Length);
            }
        }
    }
    void Publish(Pad s,string message) { // gate held
        bool changed=outputNeedsSync||!s.Neutral||!output.Neutral;
        output=s;status=message;
        try{if(xbox!=null&&changed){xbox.Write(s);outputNeedsSync=false;Driver=readyDriver;}}catch(Exception e){
            outputNeedsSync=true;
            Driver="Virtual controller output failed: "+e.GetType().Name;
            var c=active;if(c!=null)c.Close();
        }
        if(diagnostic!=null)diagnostic(s);
    }
    void Watch(object _) {
        lock(gate) {
            if(disposed)return;
            if(lastAccepted!=0&&Now-lastAccepted>=Stale){
                lastAccepted=0;Publish(new Pad(),"Input timed out • neutral");
                // Drop this TCP session; queued steering can never resume on it.
                if(active!=null)active.Close();
            } else if(outputNeedsSync && xbox!=null && !output.Neutral) {
                Publish(new Pad(),"Recovering controller output");
            } else if(outputNeedsSync && xbox!=null && lastAccepted==0) {
                Publish(new Pad(),status);
            }
        }
    }

    sealed class FailOnceOut : IGameOut {
        internal int NeutralAttempts; internal short AppliedLX; internal bool FailNeutral;
    
    public void Write(Pad s) {
            if(s.Neutral) { NeutralAttempts++; if(FailNeutral){FailNeutral=false;throw new IOException("Simulated dropped neutral report");} }
            AppliedLX=s.LX;
        }
        public void Dispose() {}
    }
    public static int OutputRecoveryTest() {
        var fake=new FailOnceOut();
        using(var r=new Receiver(false,true,testOutput:fake,listenPort:0)) {
            lock(r.gate) {
                r.Publish(new Pad{LX=-3356},"test moving");
                if(fake.AppliedLX!=-3356)return 10;
                fake.FailNeutral=true;
                r.Publish(new Pad(),"test release");
                if(fake.AppliedLX!=-3356 || !r.outputNeedsSync || r.Driver==r.readyDriver)return 11;
                r.Watch(null);
                if(fake.AppliedLX!=0 || r.outputNeedsSync || r.Driver!=r.readyDriver || fake.NeutralAttempts<2)return 12;
            }
        }
        return 0;
    }
    public void Dispose() {
        lock(gate){
            if(disposed)return;
            disposed=true;
            watchdog.Dispose();
            if(active!=null)active.Close();
            listener.Stop();if(discovery!=null)discovery.Close();
            Publish(new Pad(),"Stopped • neutral");
            if(xbox!=null)xbox.Dispose();
        }
    }
}

internal static class Program {
    [STAThread] public static int Main(string[] args) {
        if(args.Length>0 && args[0]=="--output-recovery-test")return Receiver.OutputRecoveryTest();
        if(args.Length>0 && args[0]=="--race-bench")return GameTests.Bench();
        if(args.Length>0 && args[0]=="--phone-editor-test")return PhoneEditorWire.Test();
        if(args.Length>0 && args[0]=="--phone-editor-preview"){
            try {using(var f=new PhoneEditor(null)){
                f.StartPosition=FormStartPosition.Manual;f.Location=new Point(-24000,-24000);
                f.ShowInTaskbar=false;f.Show();f.PreviewFixture();Application.DoEvents();
                using(var b=new Bitmap(f.Width,f.Height)){
                    f.DrawToBitmap(b,new Rectangle(0,0,b.Width,b.Height));b.Save("PhoneStudio-preview.png");
                }
            }}
            catch(Exception e){System.IO.File.WriteAllText("phone-editor-preview-error.txt",e.ToString());return 8;}
            return 0;
        }
        if(args.Length>0 && args[0]=="--self-test")return Tests.Run();
        if(args.Length>0 && args[0]=="--device-test")return Tests.Device(args.Length>1&&args[1]=="--lan");
        Application.EnableVisualStyles();Application.SetCompatibleTextRenderingDefault(false);
        if(args.Length>0&&args[0]=="--preview"){using(var f=new UI(true)){f.StartPosition=FormStartPosition.Manual;f.Location=new Point(-24000,-24000);f.ShowInTaskbar=false;f.Show();Application.DoEvents();using(var b=new Bitmap(f.Width,f.Height)){f.DrawToBitmap(b,new Rectangle(0,0,b.Width,b.Height));b.Save("Dashboard-preview.png");}}return 0;}
        if(args.Length>0&&args[0]=="--usb-test")return Tests.AutoUsb();
        Application.Run(new UI());return 0;
    }
}
}
