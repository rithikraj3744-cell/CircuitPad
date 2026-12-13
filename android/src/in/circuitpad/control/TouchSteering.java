package in.circuitpad.control;

/** Pointer-relative steering. Baseline is captured on touch; crossing the angle seam is continuous. */
final class TouchSteering {
    private final float centerX,centerY,span,minimumRadius2;
    private final boolean angular;
    private final float startX;
    private float previous,total,output; private boolean suspended;
    TouchSteering(float x,float y,float cx,float cy,float span,float radius){
        centerX=cx;centerY=cy;this.span=Math.max(1,span);
        minimumRadius2=radius*radius;startX=x;
        angular=distanceSquared(x,y)>=minimumRadius2;
        previous=heading(x,y);
    }
    private float distanceSquared(float x,float y){float dx=x-centerX,dy=y-centerY;return dx*dx+dy*dy;}
    private float heading(float x,float y){return (float)Math.toDegrees(Math.atan2(y-centerY,x-centerX));}
    float update(float x,float y){
        if(angular){
            if(distanceSquared(x,y)<minimumRadius2*.38f){suspended=true;return output;}
            if(suspended){previous=heading(x,y);suspended=false;return output;}
            float at=heading(x,y),delta=at-previous;
            if(delta>180)delta-=360;else if(delta< -180)delta+=360;
            total=Math.max(-65,Math.min(65,total+delta));previous=at;
            output=total/65f;
        }else output=Math.max(-1,Math.min(1,(x-startX)/span));
        return Math.abs(output)<.025f?0:output;
    }
}
