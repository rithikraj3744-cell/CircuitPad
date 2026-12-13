using System;
using System.IO;
using System.Linq;
using System.Net;
using System.Net.Sockets;
using System.Runtime.InteropServices;
using System.Threading;

namespace CircuitPad {
internal static class Tests {
    static void Check(bool val,string why){if(!val)throw new Exception(why);}
    static void Wait(Func<bool> f,string why){for(int i=0;i<40;i++){if(f())return;Thread.Sleep(20);}throw new Exception(why);}
    static byte[] Join(byte[] a,byte[] b){byte[] r=new byte[a.Length+b.Length];Buffer.BlockCopy(a,0,r,0,a.Length);Buffer.BlockCopy(b,0,r,a.Length,b.Length);return r;}
    static void Put(byte[] a,int off,byte[] b){Buffer.BlockCopy(b,0,a,off,b.Length);}
    internal static byte[] Frame(byte[] k,uint seq,Pad p,long t){
        byte[] a=new byte[24];Put(a,0,BitConverter.GetBytes(seq));Put(a,4,BitConverter.GetBytes(t));
        Put(a,12,BitConverter.GetBytes(p.LX));Put(a,14,BitConverter.GetBytes(p.LY));Put(a,16,BitConverter.GetBytes(p.RX));Put(a,18,BitConverter.GetBytes(p.RY));
        a[20]=p.LT;a[21]=p.RT;Put(a,22,BitConverter.GetBytes(p.Buttons));return Join(a,Receiver.Mac(k,a,a.Length));
    }
    static TcpClient Connect(Receiver r,bool auth,out byte[] key){
        var c=new TcpClient("127.0.0.1",r.HostPort);c.ReceiveTimeout=1000;c.NoDelay=true;
        var s=c.GetStream();byte[] g=new byte[20];Receiver.Next(s,g);
        Check(g[0]=='C'&&g[3]=='2',"greeting");key=Receiver.Mac(r.Key,g.Skip(4).ToArray(),16);
        var proof=Receiver.Mac(key,new byte[]{67},1);if(!auth)proof[0]^=0xff;
        s.Write(proof,0,proof.Length);
        if(auth){byte[] ack=new byte[32];Receiver.Next(s,ack);Check(Receiver.Equal(ack,0,Receiver.Mac(key,new byte[]{83},1)),"server proof");}
        else Check(s.ReadByte()==-1,"wrong code rejected");
        return c;
    }
    static void Send(NetworkStream s,byte[] k,uint n,Pad p){byte[] f=Frame(k,n,p,Receiver.Now);s.Write(f,0,f.Length);var response=new byte[48];Receiver.Next(s,response);Check(response[0]==65&&response[9]==84&&response[10]==76&&BitConverter.ToUInt32(response,12)==n&&Receiver.Equal(response,16,Receiver.Mac(k,response,16)),"signed sequence-bound ACK");}
    public static int Run(){
        try{
            Check(UsbBridge.SupportsPreviewVersion("    versionCode=1 minSdk=26 targetSdk=34"),"installed Futuristic launch APK must link");
            Check(UsbBridge.SupportsPreviewVersion("    versionCode=2 minSdk=26"),"incremented APK must link");
            Check(!UsbBridge.SupportsPreviewVersion("Unable to find package")&&!UsbBridge.SupportsPreviewVersion("    versionCode=0 minSdk=26"),"reject missing or invalid APK");
            GameTests.Verify();
            Check(DualOutput.Axis(0)==128&&DualOutput.Axis(-32768)==0&&DualOutput.Axis(32768)==255,"DS4 axis centering");
            Check(DualOutput.Direction(9)==Nefarius.ViGEm.Client.Targets.DualShock4.DualShock4DPadDirection.Northeast&&DualOutput.Direction(3)==Nefarius.ViGEm.Client.Targets.DualShock4.DualShock4DPadDirection.None,"DS4 D-pad mapping");
            using(var server=new Receiver(false,true,listenPort:0)){
                byte[] key;
                using(var denied=Connect(server,false,out key))Check(server.Last.Neutral,"unauthenticated input");
                using(var c=Connect(server,true,out key)){
                    var s=c.GetStream();uint n=0;Send(s,key,n++,new Pad());var all=new ushort[]{1,2,4,8,16,32,64,128,256,512,1024,4096,8192,16384,32768};
                    foreach(ushort mask in all){Send(s,key,n++,new Pad{Buttons=mask});Check(server.Last.Buttons==mask,"button "+mask);Send(s,key,n++,new Pad());Check(server.Last.Neutral,"release "+mask);}
                    Send(s,key,n++,new Pad{LX=25500,LY=-6000,RX=-8000,RY=9200,LT=120,RT=254,Buttons=0x1100});
                    var p=server.Last;Check(p.LX==25500&&p.LY==-6000&&p.RX==-8000&&p.RY==9200&&p.LT==120&&p.RT==254&&p.Buttons==0x1100,"axis, triggers, simultaneous buttons");
                    Thread.Sleep(260);Check(server.Last.Neutral,"watchdog releases held right steer");
                    Check(s.ReadByte()==-1,"timed-out connection is dropped");
                }
                using(var c=Connect(server,true,out key)){
                    var s=c.GetStream();Send(s,key,0,new Pad());Send(s,key,1,new Pad{LX=-32767,RT=255,Buttons=0x4000});
                    var stale=Frame(key,2,new Pad{LX=25000},Receiver.Now-350);s.Write(stale,0,stale.Length);
                    Wait(()=>server.Last.Neutral,"stale or non-monotonic frame releases held left steer");
                }
                using(var c=Connect(server,true,out key)){
                    var s=c.GetStream();Send(s,key,0,new Pad());Send(s,key,1,new Pad{LX=-22000});var tampered=Frame(key,2,new Pad(),Receiver.Now);tampered[26]^=1;s.Write(tampered,0,tampered.Length);
                    Wait(()=>server.Last.Neutral,"invalid MAC closes and clears state");
                }
                using(var c=Connect(server,true,out key)){var s=c.GetStream();Send(s,key,0,new Pad());Send(s,key,1,new Pad{LX=-32767});}
                Wait(()=>server.Last.Neutral,"disconnect clears");
            }
            File.WriteAllText("self-test.txt","PASS: pairing proofs and invalid MAC, all 15 input flags and releases, four axes, two triggers, simultaneous inputs, stale steering, disconnect and reconnect. F1 / Forza format, flags, expiry, and telemetry signing.");
            return 0;
        }catch(Exception e){File.WriteAllText("self-test.txt",e.ToString());return 1;}
    }

    public static int AutoUsb() {
        Receiver server=null;UsbBridge usb=null;
        try{
            server=new Receiver(false,true,listenPort:0);
            usb=new UsbBridge(server,null);
            File.WriteAllText("usb-test.txt","Waiting for authenticated USB link\r\n");
            string lastState="";var end=Receiver.Now+30000L;bool verified=false;Pad previous=new Pad();
            while(Receiver.Now<end&&!File.Exists("stop-usb-test.flag")){
                string state=usb.Detail+" | "+server.Status;
                if(state!=lastState){
                    File.AppendAllText("usb-test.txt",state+"\r\n");lastState=state;
                }
                if(server.Status=="Phone connected"&&!verified){
                    File.AppendAllText("usb-test.txt","PASS: no manual pairing code, app handshake authenticated through USB.\r\n");
                    verified=true;end=Receiver.Now+60000L;
                }
                var pad=server.Last;
                if(!pad.Equals(previous)){File.AppendAllText("usb-test.txt",pad.ToString()+"\r\n");previous=pad;}
                Thread.Sleep(36);
            }
            return verified?0:1;
        }catch(Exception e){File.AppendAllText("usb-test.txt",e.ToString());return 1;}
        finally{if(usb!=null)usb.Dispose();if(server!=null)server.Dispose();if(usb!=null)usb.Join(10000);}
    }
    public static int Device(bool lan){
        try{
            using(var r=new Receiver(lan,false)){
                File.WriteAllText("device-test.txt",r.Code+Environment.NewLine+r.Driver+Environment.NewLine);
                Pad prev=new Pad();var end=Receiver.Now+125000;
                while(Receiver.Now<end&&!File.Exists("stop-test.flag")){
                    var p=r.Last;
                    if(prev.ToString()!=p.ToString()){
                        File.AppendAllText("device-test.txt",Receiver.Now+" "+r.Status+Environment.NewLine+p+Environment.NewLine);
                        prev=p;
                    }
                    Thread.Sleep(20);
                }
            }
            return 0;
        }catch(Exception e){File.AppendAllText("device-test.txt",e.ToString());return 1;}
    }
}
}
