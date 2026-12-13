package in.circuitpad.control;
final class TelemetryPlacement {
    static final float X=.28f,Y=.12f,W=.464f,H=.398f,MIN_W=.27f,MIN_H=.24f,MAX_W=.83f,MAX_H=.75f;
    float x,y,w,h;
    TelemetryPlacement(){set(X,Y,W,H);}
    void set(float x,float y,float w,float h){
        this.w=clamp(w,MIN_W,MAX_W,W); this.h=clamp(h,MIN_H,MAX_H,H);
        this.x=clamp(x,.012f,.988f-this.w,X); this.y=clamp(y,.012f,.988f-this.h,Y);
    }
    void drag(TelemetryPlacement a,float dx,float dy,boolean resize,boolean snap){
        if(resize){
            set(a.x,a.y,clamp(a.w+dx,MIN_W,Math.min(MAX_W,.988f-a.x),a.w),
                clamp(a.h+dy,MIN_H,Math.min(MAX_H,.988f-a.y),a.h));
        }else{
            float left=a.x+dx,top=a.y+dy;
            if(snap){left=Math.round(left*40)/40f;top=Math.round(top*40)/40f;}
            set(left,top,a.w,a.h);
        }
    }
    float originalX(float u){return X+(u-x)*W/w;}
    float originalY(float u){return Y+(u-y)*H/h;}
    static float clamp(float n,float lo,float hi,float backup){return Math.max(lo,Math.min(hi,Float.isFinite(n)?n:backup));}
}
