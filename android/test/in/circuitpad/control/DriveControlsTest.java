package in.circuitpad.control;
import java.nio.*;
final class DriveControlsTest {
    static void check(boolean ok,String n){if(!ok)throw new AssertionError(n);}
    static void packet(Input v,int lt,int rt,int mask)throws Exception{
        byte[] frame=Link.frame(new byte[32],1,2,v);
        ByteBuffer b=ByteBuffer.wrap(frame).order(ByteOrder.LITTLE_ENDIAN);
        check((frame[20]&255)==lt,"independent brake byte");
        check((frame[21]&255)==rt,"independent gas byte");
        check((b.getShort(22)&65535)==mask,"distinct shift bit");
    }
    public static void main(String[] args)throws Exception{
        for(float start:new float[]{10,50,90}){
            float exact=DriveLever.drag(start,start,0,100,.14f);
            check(exact==0,"no teleport on touchdown");
            check(DriveLever.drag(start,start+2,0,100,.14f)==0,"center deadzone");
            float gas=DriveLever.drag(start,start-35,0,100,.14f);
            float brake=DriveLever.drag(start,start+35,0,100,.14f);
            packet(new Input(0,0,0,0,0,Input.pedal(DriveLever.brake(gas)),Input.pedal(DriveLever.throttle(gas))),0,255,0);
            packet(new Input(0,0,0,0,0,Input.pedal(DriveLever.brake(brake)),Input.pedal(DriveLever.throttle(brake))),255,0,0);
        }
        for(float dz:new float[]{0,.14f,.30f}) for(float start:new float[]{10,12,20,50,90,98,100}){
            check(DriveLever.drag(start,start,0,110,dz)==0,"neutral for every grip");
            check(DriveLever.drag(start,0,0,110,dz)==1,"upper rail 100 percent");
            check(DriveLever.drag(start,110,0,110,dz)==-1,"lower rail 100 percent");
        }
        float ramp=DriveLever.drag(50,38,0,100,.14f);
        check(ramp>0&&ramp<1,"analog travel in the middle");
        packet(new Input(0,0,0,0,0,255,255),255,255,0);
        packet(new Input(4096,0,0,0,0,0,255),0,255,4096);
        packet(new Input(16384,0,0,0,0,255,0),255,0,16384);
        packet(Input.ZERO,0,0,0);
        check(DriveLever.minButtonUntil(1000L,true)==1095L,"paddle tap window");
        check(DriveLever.minButtonUntil(1000L,false)<1095L,"regular button window");
        System.out.println("PASS: lever, two trigger bytes, A/X bits, neutral, shift tap timing");
    }
}
