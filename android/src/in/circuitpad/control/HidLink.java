package in.circuitpad.control;
import android.bluetooth.*;
import android.content.Context;
import android.os.*;
import java.nio.*;
import java.util.function.Consumer;

final class HidLink implements BluetoothProfile.ServiceListener {
    final Context ctx;final BluetoothAdapter adapter;final BluetoothDevice target;final Consumer<String> status;
    final Handler ui=new Handler(Looper.getMainLooper());
    BluetoothHidDevice hid; BluetoothDevice host; boolean active;
    byte[] last=report(Input.ZERO);
    static final byte[] DESC=hex("05 01 09 05 A1 01 85 01 09 30 09 31 09 33 09 34 16 01 80 26 FF 7F 75 10 95 04 81 02 09 32 09 35 15 00 26 FF 00 75 08 95 02 81 02 05 09 19 01 29 0B 15 00 25 01 75 01 95 0B 81 02 75 01 95 05 81 03 05 01 09 39 15 00 25 07 35 00 46 3B 01 65 14 75 04 95 01 81 42 65 00 75 04 95 01 81 03 C0");
    HidLink(Context ctx,BluetoothAdapter a,BluetoothDevice t,Consumer<String> s){this.ctx=ctx;adapter=a;target=t;status=s;}
    void start(){
        try{active=true;status.accept("Bluetooth • registering…");if(!adapter.getProfileProxy(ctx,this,BluetoothProfile.HID_DEVICE)){active=false;status.accept("Bluetooth HID unavailable on this phone");}}
        catch(SecurityException e){active=false;status.accept("Bluetooth permission required");}
    }
    public void onServiceConnected(int profile,BluetoothProfile proxy){
        if(profile!=BluetoothProfile.HID_DEVICE)return;
        if(!active){adapter.closeProfileProxy(profile,proxy);return;}
        hid=(BluetoothHidDevice)proxy;
        try{
            BluetoothHidDeviceAppSdpSettings spec=new BluetoothHidDeviceAppSdpSettings("CircuitPad","Phone gamepad","CircuitPad",BluetoothHidDevice.SUBCLASS2_GAMEPAD,DESC);
            if(!hid.registerApp(spec,null,null,r->ui.post(r),new BluetoothHidDevice.Callback(){
                public void onAppStatusChanged(BluetoothDevice plugged,boolean registered){
                    if(!active)return;
                    if(!registered){host=null;status.accept("Bluetooth HID registration stopped");return;}
                    if(hid!=null)try{if(!hid.connect(target))status.accept("Bluetooth • PC did not accept connection");else status.accept("Bluetooth • connecting…");}catch(SecurityException ignored){}
                }
                public void onConnectionStateChanged(BluetoothDevice d,int state){
                    if(!active||!target.equals(d))return;
                    if(state==BluetoothProfile.STATE_CONNECTED){host=d;send(Input.ZERO);status.accept("Bluetooth gamepad connected");}
                    if(state==BluetoothProfile.STATE_DISCONNECTED){host=null;status.accept("Bluetooth gamepad disconnected");}
                }
                public void onGetReport(BluetoothDevice d,byte type,byte id,int size){
                    if(hid!=null&&target.equals(d)&&id==1)try{hid.replyReport(d,type,id,last);}catch(SecurityException ignored){}
                }
            }))status.accept("Bluetooth HID registration declined");
        }catch(SecurityException e){status.accept("Bluetooth permission required");}
    }
    public void onServiceDisconnected(int p){hid=null;host=null;if(active)status.accept("Bluetooth HID service disconnected");}
    void send(Input s){if(hid==null||host==null)return;try{last=report(s);hid.sendReport(host,1,last);}catch(SecurityException e){host=null;}}
    void stop(){
        active=false;send(Input.ZERO);
        if(hid!=null)try{if(host!=null)hid.disconnect(host);hid.unregisterApp();adapter.closeProfileProxy(BluetoothProfile.HID_DEVICE,hid);}catch(SecurityException ignored){}
        host=null;hid=null;
    }
    static byte[] report(Input p){
        ByteBuffer b=ByteBuffer.allocate(13).order(ByteOrder.LITTLE_ENDIAN);
        b.putShort((short)p.lx).putShort((short)-p.ly).putShort((short)p.rx).putShort((short)-p.ry).put((byte)p.lt).put((byte)p.rt);
        int m=0,i=0;for(int bit:new int[]{4096,8192,16384,32768,256,512,32,16,64,128,1024}){if((p.buttons&bit)!=0)m|=1<<i;i++;}
        b.putShort((short)m);int v=p.buttons&15,x=(v&8)!=0?1:(v&4)!=0?-1:0,y=(v&1)!=0?-1:(v&2)!=0?1:0;
        b.put((byte)(x==0&&y==0?8:(int)Math.round((Math.atan2(x,-y)+Math.PI*2)/(Math.PI/4))%8));return b.array();
    }
    static byte[] hex(String s){String[] h=s.split(" ");byte[] b=new byte[h.length];for(int i=0;i<h.length;i++)b[i]=(byte)Integer.parseInt(h[i],16);return b;}
}
