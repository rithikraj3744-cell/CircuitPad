
package in.circuitpad.control;
import java.util.ArrayList;
final class CockpitControlsTest{
    private static final int[] BITS={32768,16384,4096,8192,1,2,4,8,-1,256,32,64,128,8192,1024,512,4,16,8,-2};
    private static void check(boolean ok,String error){if(!ok)throw new AssertionError(error);}
    private static boolean intersects(float x,float y,float w,float h,PadView.Control b){
        return Math.abs(x-b.x)<(w+b.w)/2-.001f && Math.abs(y-b.y)<(h+b.h)/2-.001f;
    }
    public static void main(String[] args){
        java.util.HashSet<String> layouts=new java.util.HashSet<>();
        for(int style=2;style<=5;style++){
            for(boolean split:new boolean[]{false,true}){
                ArrayList<PadView.Control> all=new ArrayList<>();
                for(int i=0;i<BITS.length;i++)all.add(new PadView.Control("BASE"+i,BITS[i],0,0,0,0,0));
                CockpitControls.apply(style,all);
                StringBuilder signature=new StringBuilder();
                for(int i=0;i<BITS.length;i++){
                    PadView.Control c=all.get(i);
                    check(c.bit==BITS[i],"mapping "+i);
                    signature.append(c.x).append('/').append(c.y).append(';');
                }
                if(!split)check(layouts.add(signature.toString()),"duplicate geometry");
                check(all.get(2).name.equals("+ SHIFT")&&all.get(1).name.equals("- SHIFT"),"shift labels");
                check(all.get(9).name.equals("BASE9")&&all.get(10).name.equals("BASE10"),"aux labels");
                PadView.Control[] pedals=CockpitControls.pedals(style,split);
                check(split?pedals.length==2&&pedals[0].bit==-3&&pedals[1].bit==-4:pedals.length==1&&pedals[0].bit==-5,"pedal maps");
                for(PadView.Control pedal:pedals)all.add(pedal);
                float[] panel=CockpitStyles.panel(style);
                for(int j=0;j<all.size();j++){
                    PadView.Control a=all.get(j);
                    String desc="style "+style+", "+(split?"split ":"lever ")+a.name;
                    check(a.x-a.w/2>=.005f&&a.x+a.w/2<=.995f&&a.y-a.h/2>=.005f&&a.y+a.h/2<=.995f,desc+" out of bounds");
                    check(!intersects(panel[0]+panel[2]/2,panel[1]+panel[3]/2,panel[2]+.008f,panel[3]+.015f,a),desc+" overlaps telemetry");
                    for(int k=0;k<j;k++)check(!intersects(a.x,a.y,a.w,a.h,all.get(k)),desc+" overlaps "+all.get(k).name);
                }
            }
        }
        System.out.println("PASS: distinct layouts without overlap, both pedal modes, original mappings");
    }
}

