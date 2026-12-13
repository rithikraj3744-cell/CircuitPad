package in.circuitpad.control;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import android.os.SystemClock;
import java.io.*;
import java.net.*;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicReference;

final class Input {
    final int buttons,lx,ly,rx,ry,lt,rt;
    static final Input ZERO=new Input(0,0,0,0,0,0,0);
    Input(int buttons,int lx,int ly,int rx,int ry,int lt,int rt){
        this.buttons=buttons;this.lx=lx;this.ly=ly;this.rx=rx;this.ry=ry;this.lt=lt;this.rt=rt;
    }
    static int axes(float f){return Math.round(Math.max(-1f,Math.min(1f,f))*32767);}
    static int pedal(float f){return Math.round(Math.max(0f,Math.min(1f,f))*255);}
}

final class Link {
    static final class Telemetry {
        static final Telemetry EMPTY=new Telemetry(false,"",0,-99,0,-1,0);
        public final boolean valid;public final String source;public final int speedKmh,gear,rpm,rpmPercent,flags;
        Telemetry(boolean v,String s,int speed,int g,int r,int pct,int flags){valid=v;source=s;speedKmh=speed;gear=g;rpm=r;rpmPercent=pct;this.flags=flags;}
    }
    private volatile Telemetry dash=Telemetry.EMPTY;
    private volatile long dashAt;
    Telemetry telemetry(){Telemetry v=dash;return live&&android.os.SystemClock.elapsedRealtime()-dashAt<1000?v:Telemetry.EMPTY;}
    interface Status {void changed(String message, boolean live);}
    static final int PORT=38474, DISCOVERY=38476;
    final AtomicReference<Input> state=new AtomicReference<>(Input.ZERO);
    final Status callback;
    volatile boolean running,live;volatile int rtt=-1;
    volatile long generation;
    volatile Socket socket;
    volatile String host, address;
    byte[] pairing;
    Link(Status status){callback=status;}
    void send(Input s){state.set(s);}
    synchronized void start(String host, String code) { start(host,code,PORT); }
    synchronized void start(String host, String code,int port) {
        byte[] test=decode(code);if(test==null)throw new IllegalArgumentException("Enter the 32-character PC pairing code.");
        stop();
        running=true;this.host=host.trim();pairing=test;final long id=++generation;
        Thread t=new Thread(()->loop(id,test,this.host,port),"CircuitPad link");t.setDaemon(true);t.start();
    }
    synchronized void stop(){
        running=false;++generation;live=false;rtt=-1;dash=Telemetry.EMPTY;dashAt=0;state.set(Input.ZERO);
        Socket s=socket;socket=null;
        if(s!=null)try{s.close();}catch(IOException ignored){}
    }
    boolean current(long id){return running&&generation==id;}
    synchronized void publish(long id,String message, boolean ok){
        if(!current(id))return;
        live=ok;callback.changed(message,ok);
    }
    void loop(long id,byte[] key,String destination,int port){
        String selected=destination;
        while(current(id)){
            Socket con=null;
            try{
                if(selected.isEmpty()){
                    publish(id,"Finding the PC…",false);
                    selected=find();
                    if(selected==null){selected="";throw new IOException("PC not found");}
                }
                publish(id,"Pairing with "+selected+"…",false);
                con=new Socket();
                synchronized(this){
                    if(!current(id)){con.close();return;}
                    socket=con;
                }
                con.setTcpNoDelay(true);con.setSoTimeout(900);
                con.connect(new InetSocketAddress(selected,port),1100);
                InputStream in=con.getInputStream();OutputStream out=con.getOutputStream();
                byte[] greet=new byte[20];exact(in,greet);
                if(greet[0]!='C'||greet[1]!='P'||greet[2]!='P'||(greet[3]!='1'&&greet[3]!='2'))throw new IOException("Not a CircuitPad receiver");
                boolean dashboard=greet[3]=='2';
                byte[] session=mac(key,Arrays.copyOfRange(greet,4,20),16);
                out.write(mac(session,new byte[]{67},1));
                byte[] response=new byte[32];exact(in,response);
                if(!java.security.MessageDigest.isEqual(response,mac(session,new byte[]{83},1)))throw new IOException("Wrong pairing code");
                con.setSoTimeout(195);long seq=0;
                out.write(frame(session,seq,SystemClock.elapsedRealtime(),Input.ZERO));
                readAck(in,session,seq++,dashboard,id);
                address=selected;publish(id,"Connected • "+selected,true);
                while(current(id)){
                    long then=SystemClock.elapsedRealtime();
                    out.write(frame(session,seq,then,state.get()));
                    readAck(in,session,seq++,dashboard,id);
                    rtt=(int)(SystemClock.elapsedRealtime()-then);
                    long wait=16-rtt;
                    if(wait>0)Thread.sleep(wait);
                }
            }catch(Exception e){
                if(current(id)){rtt=-1;dash=Telemetry.EMPTY;dashAt=0;state.set(Input.ZERO);publish(id,"Retrying • "+label(e),false);}
                if(destination.isEmpty())selected="";
                try{Thread.sleep(450);}catch(InterruptedException ignored){}
            }finally{
                if(con!=null)try{con.close();}catch(IOException ignored){}
                synchronized(this){if(socket==con)socket=null;}
            }
        }
    }
    void readAck(InputStream in,byte[] key,long seq,boolean dashboard,long id) throws Exception {
        if(!dashboard){if(in.read()!=65)throw new IOException("No receiver acknowledgement");return;}
        byte[] buf=new byte[48];exact(in,buf);
        java.nio.ByteBuffer bb=java.nio.ByteBuffer.wrap(buf).order(java.nio.ByteOrder.LITTLE_ENDIAN);
        if(buf[0]!=65||buf[9]!=84||buf[10]!=76||buf[11]!=1||bb.getInt(12)!=(int)seq||!java.security.MessageDigest.isEqual(Arrays.copyOfRange(buf,16,48),mac(key,buf,16)))throw new IOException("Invalid receiver acknowledgement");
        int format=buf[1]&255;String source=format==1?"F1 25":format==2?"Forza Horizon 5":format==3?"Forza Motorsport":format==4?"Forza Horizon 6":"";
        if(!current(id))return;
        dashAt=android.os.SystemClock.elapsedRealtime();
        dash=source.isEmpty()?Telemetry.EMPTY:new Telemetry(true,source,bb.getShort(4)&65535,buf[2],bb.getShort(6)&65535,buf[8],buf[3]&255);
    }
    private static String label(Exception e){
        if(e instanceof EOFException)return "connection closed; check pairing code";
        if(e instanceof SocketTimeoutException)return "connection timed out";
        return e.getMessage()==null?"connection interrupted":e.getMessage();
    }
    private static String find() throws IOException {
        byte[] query="CIRCUITPAD?".getBytes("US-ASCII");
        try(DatagramSocket udp=new DatagramSocket()){
            udp.setBroadcast(true);udp.setSoTimeout(550);
            udp.send(new DatagramPacket(query,query.length,InetAddress.getByName("255.255.255.255"),DISCOVERY));
            byte[] b=new byte[32];DatagramPacket p=new DatagramPacket(b,b.length);
            udp.receive(p);
            if("CIRCUITPAD/1".equals(new String(b,0,p.getLength(),"US-ASCII")))return p.getAddress().getHostAddress();
            return null;
        }
    }
    static void exact(InputStream in,byte[] b) throws IOException {
        for(int offset=0;offset<b.length;){int n=in.read(b,offset,b.length-offset);if(n<0)throw new EOFException();offset+=n;}
    }
    static byte[] decode(String raw){
        String s=raw.replaceAll("[\\s-]","");if(s.length()!=32)return null;
        byte[] b=new byte[16];for(int i=0;i<16;i++){
            int x=Character.digit(s.charAt(i*2),16),y=Character.digit(s.charAt(i*2+1),16);
            if(x<0||y<0)return null;b[i]=(byte)((x<<4)|y);
        }return b;
    }
    static byte[] mac(byte[] key,byte[] body,int n) throws Exception{
        Mac m=Mac.getInstance("HmacSHA256");m.init(new SecretKeySpec(key,"HmacSHA256"));m.update(body,0,n);return m.doFinal();
    }
    static byte[] frame(byte[] key,long seq,long time,Input s) throws Exception{
        byte[] b=new byte[56];
        java.nio.ByteBuffer x=java.nio.ByteBuffer.wrap(b).order(java.nio.ByteOrder.LITTLE_ENDIAN);
        x.putInt((int)seq).putLong(time).putShort((short)s.lx).putShort((short)s.ly).putShort((short)s.rx)
          .putShort((short)s.ry).put((byte)s.lt).put((byte)s.rt).putShort((short)s.buttons);
        System.arraycopy(mac(key,b,24),0,b,24,32);return b;
    }
}
