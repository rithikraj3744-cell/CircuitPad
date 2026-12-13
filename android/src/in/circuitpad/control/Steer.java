package in.circuitpad.control;
final class Steer {
    float[] center;
    float output;
    int direction;
    void center(float[] q){center=q==null?null:q.clone();reset();}
    void reset(){output=0;direction=0;}
    static float angle(float[] p,float[] q){
        if(p==null||q==null)return 0;
        float w=p[0]*q[0]+p[1]*q[1]+p[2]*q[2]+p[3]*q[3];
        float z=p[0]*q[3]-p[3]*q[0]-p[1]*q[2]+p[2]*q[1];
        if(Math.abs(w)+Math.abs(z)<.00001f)return 0;
        return ((float)Math.toDegrees(2*Math.atan2(z,w))+540)%360-180;
    }
    float sample(float angle,float left,float right,float dead,float smoothing,boolean invert){
        if(invert)angle=-angle;
        left=bounded(left,15f,135f,48f);right=bounded(right,15f,135f,48f);
        dead=bounded(dead,0f,.30f,.045f);smoothing=bounded(smoothing,0f,.88f,.55f);
        if(!Float.isFinite(angle)){reset();return 0;}
        float x=angle/(angle<0?left:right),m=Math.abs(x);
        int sign=x<0?-1:1;
        if(m<=dead){reset();return 0;}
        if(direction!=sign&&m<dead+.014f){reset();return 0;}
        direction=sign;

        float dest=Math.copySign(Math.min(1,(m-dead)/(1-dead)),x);
        if(output*dest<0)output=0;
        output+=Math.max(.12f,1-smoothing)*(dest-output);
        return output;
    }
    static float bounded(float x,float lo,float hi,float fallback){return Float.isFinite(x)?Math.max(lo,Math.min(hi,x)):fallback;}
}
