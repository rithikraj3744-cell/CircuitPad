package in.circuitpad.control;
final class TelemetryItems {
    static final int REV=0,RPM=1,GEAR=2,SPEED=3,BRAKE=4,GAS=5,BADGE=6;
    static final String[] LABEL={"REV LIGHTS","RPM","GEAR","SPEED","BRAKE","THROTTLE","TEAM LOGO"};
    private static final float[][] DEFAULTS={
        {.12f,.073f,.76f,.15f},{.095f,.36f,.245f,.34f},{.367f,.36f,.266f,.34f},
        {.664f,.36f,.24f,.34f},{.018f,.27f,.055f,.45f},{.927f,.27f,.055f,.45f},
        {.32f,.756f,.36f,.194f}
    };
    final float[][] positions=new float[LABEL.length][4];
    TelemetryItems(){reset();}
    void reset(){for(int i=0;i<LABEL.length;i++)set(i,DEFAULTS[i]);}
    void set(int id,float[] values){
        float[] dst=positions[id],d=DEFAULTS[id];
        dst[2]=clamp(values[2],.055f,.97f,d[2]);dst[3]=clamp(values[3],.08f,.96f,d[3]);
        dst[0]=clamp(values[0],.01f,.99f-dst[2],d[0]);dst[1]=clamp(values[1],.01f,.99f-dst[3],d[1]);
    }
    void drag(int id,float[] old,float dx,float dy,boolean resize){
        if(resize){set(id,new float[]{old[0],old[1],clamp(old[2]+dx,.055f,.99f-old[0],old[2]),clamp(old[3]+dy,.08f,.99f-old[1],old[3])});}
        else set(id,new float[]{old[0]+dx,old[1]+dy,old[2],old[3]});
    }
    private static float clamp(float v,float min,float max,float backup){return Math.max(min,Math.min(max,Float.isFinite(v)?v:backup));}
}
