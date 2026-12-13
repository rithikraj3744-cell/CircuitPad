using System;
using System.Net;
using System.Net.Sockets;
using System.Threading;

namespace CircuitPad {
internal enum GameFeed : byte { Off=0, F1=1, Horizon5=2, Motorsport=3, Horizon6=4 }

internal sealed class GameSample {
    internal static readonly GameSample Empty=new GameSample(GameFeed.Off,0,-99,0,-1,0,0,0);
    internal readonly GameFeed Game;
    internal readonly int Speed,Gear,Rpm,Percent,Flags;
    internal readonly uint Frame;
    internal readonly ulong Session;
    internal GameSample(GameFeed game,int speed,int gear,int rpm,int pct,int flags,uint frame,ulong session){
        Game=game;Speed=speed;Gear=gear;Rpm=rpm;Percent=pct;Flags=flags;Frame=frame;Session=session;
    }
    internal bool Valid {get{return Game!=GameFeed.Off;}}
    internal string Name {get{return Game==GameFeed.F1?"F1 25":Game==GameFeed.Horizon5?"Forza Horizon 5":Game==GameFeed.Motorsport?"Forza Motorsport":Game==GameFeed.Horizon6?"Forza Horizon 6":"";}}
    internal static GameSample Decode(GameFeed wanted, byte[] b){
        if(wanted==GameFeed.F1){
            if(b.Length<29||b[6]!=6||b[5]!=1)return null;
            int format=BitConverter.ToUInt16(b,0);
            int stride=format==2025&&b.Length==1352?60:format==2026&&b.Length==1448?59:0;
            if(stride==0||b[27]>=(format==2025?22:24))return null;
            int p=29+b[27]*stride;
            int speed=BitConverter.ToUInt16(b,p),gear=unchecked((sbyte)b[p+15]),rpm=BitConverter.ToUInt16(b,p+16),pct=b[p+19];
            if(speed>800||gear < -1||gear>8||rpm>30000||pct>100)return null;
            return new GameSample(wanted,speed,gear,rpm,pct,b[p+18]==1&&format==2025?1:0,BitConverter.ToUInt32(b,23),BitConverter.ToUInt64(b,7));
        }
        int speedAt=0,gearAt=0;
        if(wanted==GameFeed.Motorsport&&b.Length==331){speedAt=244;gearAt=307;}
        else if((wanted==GameFeed.Horizon5||wanted==GameFeed.Horizon6)&&b.Length==324){speedAt=256;gearAt=319;}
        if(speedAt==0)return null;
        int race=BitConverter.ToInt32(b,0);
        if(race==0)return Empty;
        if(race!=1)return null;
        float v=BitConverter.ToSingle(b,speedAt),rpmActual=BitConverter.ToSingle(b,16),rpmMax=BitConverter.ToSingle(b,8);
        if(float.IsNaN(v)||float.IsInfinity(v)||v<0||v>222||float.IsNaN(rpmActual)||float.IsInfinity(rpmActual)||rpmActual<0||rpmActual>30000)return null;
        // The official Forza schema does not document codes for reverse or neutral.
        // Show conventional forward values and leave non-forward/sentinel values unknown.
        int gearForza=b[gearAt]>=1&&b[gearAt]<=12?b[gearAt]:-99;
        int percent=rpmMax>=500&&rpmMax<=30000?(int)Math.Round(Math.Min(100,rpmActual/rpmMax*100)):-1;
        return new GameSample(wanted,(int)Math.Round(v*3.6),gearForza,(int)Math.Round(rpmActual),percent,0,BitConverter.ToUInt32(b,4),0);
    }
    internal GameSample WithFlags(int flags){return new GameSample(Game,Speed,Gear,Rpm,Percent,flags,Frame,Session);}
    internal byte[] Reply(byte[] key,uint seq){
        var b=new byte[48];
        b[0]=65;b[1]=(byte)Game;b[2]=unchecked((byte)Gear);b[3]=(byte)Flags;
        Buffer.BlockCopy(BitConverter.GetBytes((ushort)Speed),0,b,4,2);
        Buffer.BlockCopy(BitConverter.GetBytes((ushort)Rpm),0,b,6,2);
        b[8]=unchecked((byte)Percent);b[9]=84;b[10]=76;b[11]=1;
        Buffer.BlockCopy(BitConverter.GetBytes(seq),0,b,12,4);
        Buffer.BlockCopy(Receiver.Mac(key,b,16),0,b,16,32);return b;
    }
}

internal sealed class GameTelemetry : IDisposable {
    internal const long Expire=875;
    readonly object gate=new object();
    UdpClient udp;
    int generation;
    long updated,extendedAt;int extendedFlags;ulong extendedSession;
    GameSample sample=GameSample.Empty;
    internal string Status {get;private set;}
    internal GameSample Current {
        get{lock(gate){long now=Receiver.Now;if(!sample.Valid||now-updated>=Expire)return GameSample.Empty;
            return sample.Game==GameFeed.F1&&sample.Session==extendedSession&&extendedAt!=0&&now-extendedAt<Expire?sample.WithFlags(sample.Flags|extendedFlags):sample;}}
    }
    internal void Listen(GameFeed game,int port){
        Stop();
        if(game==GameFeed.Off){Status="Telemetry off";return;}
        lock(gate){
            var next=new UdpClient(AddressFamily.InterNetwork);
            try{
                next.Client.ExclusiveAddressUse=true;
                next.Client.Bind(new IPEndPoint(IPAddress.Loopback,port));
            }catch{next.Close();throw;}
            udp=next;int id=++generation;
            Status="Listening on 127.0.0.1:"+Port(next);
            var worker=new Thread(()=>Loop(next,id,game)){IsBackground=true,Name="RaceDash telemetry"};worker.Start();
        }
    }
    static int Port(UdpClient u){return ((IPEndPoint)u.Client.LocalEndPoint).Port;}
    void Loop(UdpClient u,int id,GameFeed game){
        var remote=new IPEndPoint(IPAddress.Loopback,0);
        try{
            while(true){
                byte[] b=u.Receive(ref remote);
                var next=GameSample.Decode(game,b);
                if(next==null){
                    if(game==GameFeed.F1&&b.Length==269&&b[5]==1&&b[6]==16&&b[27]<24&&BitConverter.ToUInt16(b,0)==2026){
                        int baseAt=29+10*b[27];lock(gate){if(id!=generation)return;
                          extendedSession=BitConverter.ToUInt64(b,7);extendedAt=Receiver.Now;
                          extendedFlags=b[baseAt+8]==1?8|(b[baseAt]==1?2:0)|(b[baseAt+5]==1?4:0):0;
                        }
                    }
                    continue;
                }
                lock(gate){
                    if(id!=generation)return;
                    if(!next.Valid){sample=GameSample.Empty;updated=0;continue;}
                    long now=Receiver.Now;
                    if(sample.Valid&&now-updated<Expire&&next.Session==sample.Session&&unchecked((int)(next.Frame-sample.Frame))<=0)continue;
                    sample=next;updated=now;
                }
            }
        }catch(SocketException){}catch(ObjectDisposedException){}
    }
    internal void Stop(){
        lock(gate){
            generation++;sample=GameSample.Empty;updated=extendedAt=0;extendedFlags=0;
            if(udp!=null){udp.Close();udp=null;}
            Status="Telemetry off";
        }
    }
    public void Dispose(){Stop();}
}

}
