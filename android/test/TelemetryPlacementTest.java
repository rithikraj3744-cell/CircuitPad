package in.circuitpad.control;
public final class TelemetryPlacementTest {
    static void near(float a,float b){if(Math.abs(a-b)>.00002f)throw new AssertionError(a+" != "+b);}
    static void ok(boolean b){if(!b)throw new AssertionError("Bounds failed");}
    static void bounds(TelemetryPlacement t){ok(t.x>=.0119f&&t.y>=.0119f&&t.x+t.w<=.9881f&&t.y+t.h<=.9881f);}
    public static void main(String[] args){
        TelemetryPlacement before=new TelemetryPlacement(), panel=new TelemetryPlacement();
        near(panel.originalX(.510f),.510f);near(panel.originalY(.468f),.468f);
        panel.drag(before,.03f,.06f,false,false);near(panel.x,.31f);near(panel.y,.18f);near(panel.w,before.w);
        near(panel.originalX(.540f),.510f);near(panel.originalY(.528f),.468f);
        panel.drag(before,.15f,.2f,true,false);near(panel.x,before.x);near(panel.y,before.y);near(panel.w,before.w+.15f);near(panel.h,before.h+.2f);
        near(panel.originalX(panel.x+(.510f-before.x)*panel.w/before.w),.510f);
        near(panel.originalY(panel.y+(.468f-before.y)*panel.h/before.h),.468f);
        panel.drag(before,-5f,-5f,true,false);near(panel.w,TelemetryPlacement.MIN_W);near(panel.h,TelemetryPlacement.MIN_H);bounds(panel);
        panel.drag(before,5f,5f,false,false);bounds(panel);
        panel.drag(panel,5f,5f,true,false);bounds(panel);
        panel.set(Float.NaN,Float.NaN,Float.POSITIVE_INFINITY,Float.NaN);near(panel.w,before.w);near(panel.x,before.x);bounds(panel);
        System.out.println("PASS: drag, resize, bounds, and inverse badge target");
    }
}
