package in.circuitpad.control;

/** Signed lever travel: positive drives the right trigger, negative drives the left trigger. */
final class DriveLever {
    private DriveLever(){}
    static float power(float position,float deadzone){
        if(!Float.isFinite(position))return 0f;
        float p=Math.max(-1f,Math.min(1f,position));
        float d=Float.isFinite(deadzone)?Math.max(0f,Math.min(.30f,deadzone)):.14f;
        float mag=Math.abs(p);
        return mag<=d?0f:Math.copySign((mag-d)/(1f-d),p);
    }
    static float drag(float grabY,float y,float top,float bottom,float deadzone){
        if(!Float.isFinite(grabY)||!Float.isFinite(y)||!Float.isFinite(top)||!Float.isFinite(bottom)||bottom<=top)return 0;
        float delta=grabY-y, height=bottom-top;
        float touchSlop=Math.max(2.1f,height*.015f);
        if(Math.abs(delta)<=touchSlop)return 0f;
        if(delta>0&&y<=top)return 1f;
        if(delta<0&&y>=bottom)return -1f;
        float room=delta>=0?grabY-top:bottom-grabY;
        // Near either end, compress travel in that direction. Keep a small minimum stroke.
        float travel=Math.max(1f,Math.max(height*.07f,Math.min(height*.28f,room*.92f)));
        return power(Math.copySign((Math.abs(delta)-touchSlop)/Math.max(1f,travel-touchSlop),delta),deadzone);
    }
    static long minButtonUntil(long start,boolean paddle){return start+(paddle?95:45);}
    static float throttle(float power){return Math.max(0,power);}
    static float brake(float power){return Math.max(0,-power);}
}
