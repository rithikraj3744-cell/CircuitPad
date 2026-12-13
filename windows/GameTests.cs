using System;
using System.IO;
using System.Net;
using System.Net.Sockets;
using System.Threading;

namespace CircuitPad {
internal static class GameTests {
    static void Check(bool v,string message){if(!v)throw new Exception(message);}
    static void Put(byte[] b,int at,byte[] v){Buffer.BlockCopy(v,0,b,at,v.Length);}
    internal static byte[] F1(int version,int player,uint frame,int speed,int gear,int rpm,int percent){
        bool is26=version==2026;
        var b=new byte[is26?1448:1352];Put(b,0,BitConverter.GetBytes((ushort)version));b[2]=(byte)(version%100);b[5]=1;b[6]=6;
        Put(b,7,BitConverter.GetBytes(30UL));Put(b,23,BitConverter.GetBytes(frame)); b[27]=(byte)player;
        int i=29+player*(is26?59:60);
        if(i+19>=b.Length)return b;
        Put(b,i,BitConverter.GetBytes((ushort)speed));b[i+15]=(byte)gear;Put(b,i+16,BitConverter.GetBytes((ushort)rpm));b[i+18]=1;b[i+19]=(byte)percent;
        return b;
    }
    internal static byte[] Forza(GameFeed game,uint frame,bool active,float speed,int gear,float rpm){
        bool mot=game==GameFeed.Motorsport;
        var b=new byte[mot?331:324];Put(b,0,BitConverter.GetBytes(active?1:0));Put(b,4,BitConverter.GetBytes(frame));
        Put(b,8,BitConverter.GetBytes(8000f));Put(b,16,BitConverter.GetBytes(rpm));Put(b,mot?244:256,BitConverter.GetBytes(speed));b[mot?307:319]=(byte)gear;return b;
    }
    internal static void Verify(){
        var f=F1(2025,5,91,251,6,11800,94);
        var a=GameSample.Decode(GameFeed.F1,f);
        Check(a!=null&&a.Speed==251&&a.Gear==6&&a.Rpm==11800&&a.Percent==94&&a.Flags==1,"2025 player speed and gear");
        a=GameSample.Decode(GameFeed.F1,F1(2026,23,94,4,-1,2500,15));
        Check(a!=null&&a.Speed==4&&a.Gear==-1,"2026 player stride/reverse");
        f[27]=255;Check(GameSample.Decode(GameFeed.F1,f)==null,"Invalid F1 player index");
        var wrong=F1(2025,0,2,60,1,4100,40);wrong[5]=2;Check(GameSample.Decode(GameFeed.F1,wrong)==null,"Reject unrecognized F1 version");
        wrong=F1(2025,0,2,60,1,4100,40);wrong[6]=1;Check(GameSample.Decode(GameFeed.F1,wrong)==null,"Reject other F1 packet types");
        foreach(var s in new[]{GameFeed.Motorsport,GameFeed.Horizon6,GameFeed.Horizon5}){
            a=GameSample.Decode(s,Forza(s,65,true,40f,4,6000f));
            Check(a!=null&&a.Speed==144&&a.Gear==4&&a.Rpm==6000&&a.Percent==75,"Forza Dash decode: "+s);
            Check(!GameSample.Decode(s,Forza(s,66,false,0f,0,0)).Valid,"Forza idle");
            Check(GameSample.Decode(s,Forza(s,66,true,float.NaN,0,2000))==null,"Forza NaN");
            Check(GameSample.Decode(s,new byte[232])==null,"Do not pretend Sled contains gear");
            Check(GameSample.Decode(s,Forza(s,66,true,1f,0,1200)).Gear==-99,"Unknown Forza special gear is not guessed");
        }
        using(var t=new GameTelemetry()){
            // Bind a free loopback UDP port, then send a verified-format synthetic fixture.
            int port;using(var claim=new UdpClient(0)){port=((IPEndPoint)claim.Client.LocalEndPoint).Port;}
            t.Listen(GameFeed.F1,port);
            using(var send=new UdpClient()){var ep=new IPEndPoint(IPAddress.Loopback,port);var bytes=F1(2025,1,10,201,5,10311,89);send.Send(bytes,bytes.Length,ep);
                for(int i=0;i<40&&!t.Current.Valid;i++)Thread.Sleep(15);
                Check(t.Current.Speed==201&&t.Current.Gear==5,"Live local receiver");
                bytes=F1(2025,1,9,70,2,2000,12);send.Send(bytes,bytes.Length,ep);Thread.Sleep(35);
                Check(t.Current.Speed==201,"Old frame rejected");
                Thread.Sleep((int)GameTelemetry.Expire+30);
                Check(!t.Current.Valid,"Missing feed clears all dash data");
            }
        }
    }
    internal static int Bench(){
        Receiver r=null;UsbBridge bridge=null;
        try{
            using(var feed=new GameTelemetry()){
                const int port1=21777,port2=25300;
                feed.Listen(GameFeed.F1,port1);
                r=new Receiver(false,true,dashboard:()=>feed.Current,listenPort:0);bridge=new UsbBridge(r,null);
                File.WriteAllText("race-bench.txt","Waiting for authorized USB link; synthetic telemetry only.\r\n");
                var e=Receiver.Now+22000;
                while(Receiver.Now<e&&r.Status!="Phone connected")Thread.Sleep(65);
                Check(r.Status=="Phone connected","USB link: "+bridge.Detail);
                using(var udp=new UdpClient()){
                    for(int phase=0;phase<3;phase++){
                        int ms=phase==1?3500:13500;
                        if(phase==2)feed.Listen(GameFeed.Motorsport,port2);
                        File.AppendAllText("race-bench.txt",new[]{"Phase F1 fixture 251 km/h, g6, 11800 RPM","Phase no data; display must clear","Phase Motorsport fixture 144 km/h, g4, 6000 RPM"}[phase]+"\r\n");
                        e=Receiver.Now+ms;uint frame=1;Pad last=new Pad();
                        while(Receiver.Now<e&&!File.Exists("stop-race-bench.flag")){
                            if(phase!=1){
                                var b=phase==0?F1(2025,5,frame++,251,6,11800,94):Forza(GameFeed.Motorsport,frame++,true,40f,4,6000f);
                                udp.Send(b,b.Length,new IPEndPoint(IPAddress.Loopback,phase==0?port1:port2));
                            }
                            var s=r.Last;
                            if(s.Buttons!=last.Buttons)File.AppendAllText("race-bench.txt","Input "+s.Buttons+"\r\n");
                            last=s;
                            Thread.Sleep(45);
                        }
                    }
                }
                File.AppendAllText("race-bench.txt","Completed.\r\n");
                return 0;
            }
        }catch(Exception e){File.AppendAllText("race-bench.txt",e.ToString());return 1;}
        finally{if(bridge!=null)bridge.Dispose();if(r!=null)r.Dispose();if(bridge!=null)bridge.Join(8000);}
    }
}
}
