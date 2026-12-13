package in.circuitpad.control;
import android.graphics.*;
/** Original CircuitPad artwork, rendered locally. */
final class CockpitBadges {
    static final String[] NAMES={"Apex Chevron","Grid Flag","Pulse Trace","Orbit Ring","Night Arc","Triple Shift"};
    static final int[] COLORS={0xff5dffed,0xffd2fa59,0xffff7488,0xffb9a6ff,0xff71b6ff,0xffffb96f};
    static Bitmap create(int n){
        if(n<0||n>=NAMES.length)return null;
        Bitmap badge=Bitmap.createBitmap(160,120,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(badge);Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        Path rim=path(18,21,133,21,149,46,130,98,27,98,11,72);rim.close();
        p.setColor(0xff10212b);c.drawPath(rim,p);
        p.setColor(COLORS[n]);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(5);
        p.setStrokeJoin(Paint.Join.ROUND);p.setStrokeCap(Paint.Cap.ROUND);c.drawPath(rim,p);p.setStrokeWidth(8);
        switch(n){
            case 0:c.drawPath(path(46,76,80,43,114,76),p);c.drawPath(path(62,76,80,57,98,76),p);break;
            case 1:p.setStyle(Paint.Style.FILL);for(int y=0;y<3;y++)for(int x=0;x<4;x++)if((x+y)%2==0)
                c.drawRect(50+x*15+y*3,39+y*14,64+x*15+y*3,52+y*14,p);break;
            case 2:c.drawPath(path(42,64,62,64,73,43,85,79,98,58,118,58),p);break;
            case 3:c.drawOval(52,43,108,78,p);c.drawLine(45,76,115,45,p);break;
            case 4:c.drawArc(52,42,108,83,199,142,false,p);c.drawPath(path(63,73,79,56,95,73),p);break;
            default:for(int x=52;x<=88;x+=18)c.drawLine(x,76,x+19,45,p);
        }
        return badge;
    }
    private static Path path(float... v){Path p=new Path();p.moveTo(v[0],v[1]);for(int i=2;i<v.length;i+=2)p.lineTo(v[i],v[i+1]);return p;}
}