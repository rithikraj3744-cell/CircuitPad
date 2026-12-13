package in.circuitpad.control;

import android.animation.ValueAnimator;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.view.View;
import android.view.Window;
import android.view.animation.DecelerateInterpolator;

final class PitSettings {
    final MainActivity app;
    final int accent,second,low,outer;
    private final boolean carbon;

    PitSettings(MainActivity app,boolean carbon){
        this.app=app;this.carbon=carbon;
        accent=CockpitStyles.accent(app.cockpitIndex());
        second=CockpitStyles.secondary(app.cockpitIndex());
        low=CockpitStyles.body(app.cockpitIndex());
        outer=carbon?0xff141b21:0xff0b2530;
    }
    void decorate(Window window){
        if(window==null)return;
        final GradientDrawable shell=app.box(low,18,tint(accent,.40f));
        window.setBackgroundDrawable(new InsetDrawable(shell,app.dp(8)));
        window.setDimAmount(.62f);
    }
    Drawable backdrop(){return new Surface();}
    View header(){return new PitHeader();}

    private static int tint(int color,float factor){return ((int)(255*factor)<<24)|(color&0xffffff);}
    private final class Surface extends Drawable{
        private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        private Shader tone;
        @Override protected void onBoundsChange(Rect b){
            super.onBoundsChange(b);
            if(b.height()>0)tone=new LinearGradient(b.left,b.top,b.right,b.bottom,outer,low,Shader.TileMode.CLAMP);
        }
        @Override public void draw(Canvas c){
            final Rect b=getBounds();int d=Math.max(8,app.dp(18));
            p.setStyle(Paint.Style.FILL);p.setShader(tone);c.drawRect(b,p);p.setShader(null);
            p.setColor(tint(accent,.055f));p.setStrokeWidth(app.dp(1));
            for(int x=b.left;x<b.right;x+=d)c.drawLine(x,b.top,x,b.bottom,p);
            for(int y=b.top;y<b.bottom;y+=d)c.drawLine(b.left,y,b.right,y,p);
            p.setColor(tint(second,.15f));int edge=app.dp(4);
            for(int y=b.top;y<b.bottom;y+=d*2){c.drawRect(b.left,y,b.left+edge,Math.min(y+d,b.bottom),p);c.drawRect(b.right-edge,y,b.right,Math.min(y+d,b.bottom),p);}
        }
        @Override public void setAlpha(int alpha){}
        @Override public void setColorFilter(ColorFilter filter){}
        @Override public int getOpacity(){return PixelFormat.OPAQUE;}
    }
    private final class PitHeader extends View{
        private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect=new RectF();
        private final Path track=new Path(),led=new Path();
        private final Typeface heading=Neon.sport(true),tag=Typeface.create("sans-serif-condensed",Typeface.BOLD);
        private float phase;
        private ValueAnimator reveal;
        PitHeader(){super(app);setContentDescription("Race setup. "+(carbon?"Carbon Cockpit":"Neon Race Dash"));setFocusable(false);}
        @Override protected void onAttachedToWindow(){
            super.onAttachedToWindow();
            if(!ValueAnimator.areAnimatorsEnabled()){phase=1;return;}
            reveal=ValueAnimator.ofFloat(0,1);reveal.setDuration(1100L);reveal.setInterpolator(new DecelerateInterpolator());
            reveal.addUpdateListener(a->{phase=(float)a.getAnimatedValue();invalidate();});reveal.start();
        }
        @Override protected void onDetachedFromWindow(){if(reveal!=null){reveal.cancel();reveal=null;}super.onDetachedFromWindow();}
        @Override protected void onDraw(Canvas c){
            super.onDraw(c);float w=getWidth(),h=getHeight();if(w<=0||h<=0)return;
            p.setStyle(Paint.Style.FILL);p.setColor(0xf009131a);p.setShader(null);
            rect.set(1,1,w-1,h-1);float radius=app.dp(10);c.drawRoundRect(rect,radius,radius,p);
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(Math.max(1,app.dp(1)));p.setColor(tint(accent,.46f));c.drawRoundRect(rect,radius,radius,p);
            c.save();c.clipRect(app.dp(5),app.dp(5),w-app.dp(5),h-app.dp(16));
            track.reset();track.moveTo(w*.64f,h*.61f);track.lineTo(w*.70f,h*.69f);track.lineTo(w*.83f,h*.64f);
            track.cubicTo(w*.91f,h*.58f,w*.96f,h*.28f,w*.86f,h*.24f);
            track.cubicTo(w*.78f,h*.20f,w*.79f,h*.55f,w*.72f,h*.46f);
            track.lineTo(w*.68f,h*.34f);track.quadTo(w*.65f,h*.28f,w*.61f,h*.35f);
            track.quadTo(w*.57f,h*.44f,w*.64f,h*.61f);track.close();
            p.setStrokeJoin(Paint.Join.ROUND);p.setStrokeWidth(app.dp(6));p.setColor(tint(accent,.12f));c.drawPath(track,p);
            p.setStrokeWidth(app.dp(2));p.setColor(tint(accent,.65f));c.drawPath(track,p);
            p.setStrokeWidth(app.dp(1));p.setColor(tint(second,.82f));p.setPathEffect(new DashPathEffect(new float[]{app.dp(4),app.dp(4)},phase*app.dp(8)));c.drawPath(track,p);p.setPathEffect(null);
            c.restore();
            p.setStyle(Paint.Style.FILL);p.setTextAlign(Paint.Align.LEFT);p.setTypeface(tag);p.setTextSize(app.dp(10));p.setColor(second);
            c.drawText(carbon?"CARBON COCKPIT":"NEON RACE DASH",app.dp(12),h*.27f,p);
            p.setTypeface(heading);p.setColor(0xfff1f9ff);p.setTextSize(Math.min(app.dp(26),w*.116f));
            c.drawText("RACE SETUP",app.dp(11),h*.61f,p);
            final int count=12;float step=(w-app.dp(24))/count, top=h-app.dp(13),bottom=h-app.dp(7);
            for(int i=0;i<count;i++){
                float l=app.dp(12)+step*i,r=l+step-app.dp(3);
                led.reset();led.moveTo(l,top);led.lineTo(r,top);led.lineTo(r-app.dp(3),bottom);led.lineTo(l-app.dp(3),bottom);led.close();
                p.setColor((i+1f)/count<=phase?tint(i<8?accent:second,.78f):0xff25313a);c.drawPath(led,p);
            }
        }
    }
}
