package in.circuitpad.control;

import android.graphics.*;
import android.graphics.drawable.Drawable;

/** Draws the reference's layered, cyan-edged racing glass without using static screenshots. */
final class Neon extends Drawable {
    static final int CYAN=0xff67f0ff, ELECTRIC=0xff16e9fd, WHITE=0xffecfaff;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path=new Path();
    private final RectF work=new RectF();
    private final int tint;
    private final boolean active,skew;
    private final float density;
    Neon(float density,int tint,boolean active,boolean skew){
        this.density=density;this.tint=tint;this.active=active;this.skew=skew;
    }
    @Override public void draw(Canvas c){
        if(getBounds().isEmpty())return;
        work.set(getBounds());work.inset(density*1.2f,density*1.2f);
        if(skew){
            float q=Math.min(work.width()*.18f,work.height()*.27f);
            path.reset();path.moveTo(work.left+q,work.top);path.lineTo(work.right,work.top);
            path.lineTo(work.right-q,work.bottom);path.lineTo(work.left,work.bottom);path.close();
        }else{path.reset();path.addRoundRect(work,work.height()*.23f,work.height()*.23f,Path.Direction.CW);}
        p.setPathEffect(new CornerPathEffect(density*5));glass(c,p,path,work,tint,active,density);
        p.setPathEffect(null);
    }
    @Override public void setAlpha(int alpha){/* Opacity is managed by the native parent or ripple. */}
    @Override public void setColorFilter(ColorFilter filter){/* Theme colors stay fixed. */}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}

    static int color(int rgb,int alpha){return (rgb&0xffffff)|(alpha<<24);}
    static int mix(int a,int b,float amount){
        return Color.rgb(Math.round(Color.red(a)+(Color.red(b)-Color.red(a))*amount),
                         Math.round(Color.green(a)+(Color.green(b)-Color.green(a))*amount),
                         Math.round(Color.blue(a)+(Color.blue(b)-Color.blue(a))*amount));
    }
    /** Uses narrow glow strokes instead of software shadows, retaining hardware acceleration. */
    static void glass(Canvas c,Paint p,Path glass,RectF r,int tint,boolean active,float density){
        if(r.width()<=1||r.height()<=1)return;
        final int cool=tint|0xff000000;
        p.setStyle(Paint.Style.FILL);
        int[] glassColors={mix(0xff07171f,cool,active?.48f:.31f),mix(0xff08131a,cool,active?.24f:.11f),0xff031015,mix(0xff061417,cool,active?.34f:.17f)};
        p.setShader(new LinearGradient(r.left,r.top,r.right,r.bottom,glassColors,new float[]{0,.26f,.60f,1},Shader.TileMode.CLAMP));
        c.drawPath(glass,p);p.setShader(null);
        p.setStyle(Paint.Style.STROKE);p.setStrokeJoin(Paint.Join.ROUND);
        p.setColor(color(cool,active?22:13));p.setStrokeWidth(density*(active?8f:5f));c.drawPath(glass,p);
        p.setColor(color(cool,active?66:39));p.setStrokeWidth(density*(active?4f:2.6f));c.drawPath(glass,p);
        p.setShader(new LinearGradient(r.left,r.top,r.right,r.bottom,new int[]{mix(0xffe4ffff,cool,.42f),color(cool,active?212:164),color(0xff079db3,active?255:192),mix(0xffe2ffff,cool,.45f)},new float[]{0,.25f,.73f,1},Shader.TileMode.CLAMP));
        p.setStrokeWidth(density*(active?1.5f:.9f));c.drawPath(glass,p);p.setShader(null);
        p.setStyle(Paint.Style.FILL);
    }
    static Typeface sport(boolean wide){return Typeface.create(wide?"sans-serif-black":"sans-serif-condensed",Typeface.BOLD_ITALIC);}
}
