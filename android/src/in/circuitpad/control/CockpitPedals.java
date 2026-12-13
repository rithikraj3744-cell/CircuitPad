
package in.circuitpad.control;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;

/** Pedal artwork reads input; it never changes mapping, travel or neutral behavior. */
final class CockpitPedals {
    private static final int GAS=0xff8ff4ae, BRAKE=0xffff948b, DARK=0xff101419;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r=new RectF();
    private final Path path=new Path();
    private final Typeface type=Typeface.create("sans-serif-condensed",Typeface.BOLD);
    private static float unit(float f){return Math.max(0,Math.min(1,f));}
    private int alpha(int color,int a){return (color&0xffffff)|(a<<24);}
    private void color(int ink){p.setColor(ink);p.setStyle(Paint.Style.FILL);}
    private void box(Canvas cv,float x,float y,float w,float h,float radius,int ink){
        r.set(x,y,x+w,y+h);color(ink);cv.drawRoundRect(r,radius,radius,p);
    }
    private void polygon(Canvas cv,int ink,float... points){
        path.reset();path.moveTo(points[0],points[1]);
        for(int i=2;i<points.length;i+=2)path.lineTo(points[i],points[i+1]);
        path.close();color(ink);cv.drawPath(path,p);
    }
    private void shell(Canvas cv,RectF b,int style,int ink){
        float l=b.left,t=b.top,w=b.width(),h=b.height(),s=Math.min(w,h);
        if(style==2){
            polygon(cv,ink,l+w*.15f,t,l+w*.85f,t,l+w,t+h*.14f,l+w,t+h*.86f,l+w*.85f,t+h,l+w*.15f,t+h,l,t+h*.86f,l,t+h*.14f);
        }else if(style==5){
            polygon(cv,ink,l+w*.17f,t,l+w,t,l+w,t+h*.82f,l+w*.82f,t+h,l,t+h,l,t+h*.18f);
        }else{
            box(cv,l,t,w,h,s*(style==4?.45f:style==3?.09f:.20f),ink);
        }
    }
    private void label(Canvas cv,String text,float x,float y,float maxW,float preferred,int ink){
        color(ink);p.setTypeface(type);p.setTextSize(preferred);p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(Math.min(preferred,preferred*maxW/Math.max(1,p.measureText(text))));
        cv.drawText(text,x,y-(p.ascent()+p.descent())/2,p);
    }
    private void hole(Canvas cv,float x,float y,float radius,int ink){
        color(ink);cv.drawCircle(x,y,radius,p);
    }
    void split(Canvas cv,RectF b,int style,boolean throttle,float level,String name){
        if(b.isEmpty())return;
        float x=b.centerX(),w=b.width(),h=b.height(),top=b.top,s=Math.min(w,h), v=unit(level);
        int edge=CockpitStyles.accent(style),active=throttle?GAS:BRAKE;
        cv.save();cv.clipRect(b);
        shell(cv,b,style,alpha(edge,222));
        RectF inside=new RectF(b);inside.inset(s*.048f,s*.048f);
        shell(cv,inside,style,0xff14191f);
        if(v>0){
            box(cv,b.left+w*.12f,top+h*(.85f-.64f*v),w*.76f,h*.64f*v,s*.07f,alpha(active,100));
        }
        for(int i=0;i<5;i++){
            float y=top+h*(.29f+i*.104f);
            int ink=v>=(5-i)*.20f?active:alpha(edge,108);
            if(style==2){hole(cv,x-w*.19f,y,s*.048f,ink);hole(cv,x+w*.19f,y,s*.048f,ink);}
            else if(style==3){box(cv,x-w*.34f,y,w*.13f,h*.047f,s*.025f,ink);box(cv,x+w*.21f,y,w*.13f,h*.047f,s*.025f,ink);}
            else if(style==4){box(cv,x-w*.26f,y,w*.52f,h*.040f,s*.055f,ink);}
            else if(style==5){polygon(cv,ink,x-w*.26f,y+h*.045f,x+w*.13f,y,x+w*.27f,y+h*.03f,x-w*.12f,y+h*.074f);}
            else{box(cv,x-w*.23f,y,w*.46f,h*.026f,s*.02f,ink);}
        }
        label(cv,name,x,top+h*.17f,w*.79f,s*.24f,v>0?active:0xffeff8fb);
        cv.restore();
    }
    void lever(Canvas cv,RectF b,int style,float throttle,float brake){
        if(b.isEmpty())return;
        float w=b.width(),h=b.height(),x=b.centerX(),y=b.centerY(),s=Math.min(w,h);
        float gas=unit(throttle),stop=unit(brake);
        int edge=CockpitStyles.accent(style),secondary=CockpitStyles.secondary(style);
        cv.save();cv.clipRect(b);
        shell(cv,b,style,edge);
        RectF inside=new RectF(b);inside.inset(s*.038f,s*.038f);
        shell(cv,inside,style,0xff171b20);
        float railW=w*(style==3?.10f:style==5?.22f:.16f);
        box(cv,x-railW*.5f,b.top+h*.20f,railW,h*.60f,s*.055f,DARK);
        if(style==3){
            box(cv,x-w*.20f,b.top+h*.21f,w*.045f,h*.58f,s*.022f,alpha(edge,132));
            box(cv,x+w*.155f,b.top+h*.21f,w*.045f,h*.58f,s*.022f,alpha(edge,132));
        }
        for(int i=1;i<=5;i++){
            float d=h*i*.045f;
            int a=gas*5>=i?GAS:alpha(edge,95), k=stop*5>=i?BRAKE:alpha(secondary,95);
            if(style==4){hole(cv,x-w*.27f,y-d,s*.028f,a);hole(cv,x+w*.27f,y+d,s*.028f,k);}
            else {
                float span=w*(style==2?.15f:style==5?.24f:.11f);
                box(cv,x-w*.37f,y-d,span,s*.030f,s*.022f,a);
                box(cv,x+w*.37f-span,y+d,span,s*.030f,s*.022f,k);
            }
        }
        float pos=y+(stop-gas)*h*.252f;
        float kw=Math.min(w*.65f,h*(style==4?.43f:.57f)),kh=h*(style==5?.109f:.118f);
        int ink=gas>stop?GAS:stop>gas?BRAKE:(style==4?0xffecce9e:edge);
        if(style==2||style==5){
            polygon(cv,ink,x-kw*.50f,pos,x-kw*.35f,pos-kh*.5f,x+kw*.50f,pos-kh*.5f,x+kw*.50f,pos,
                x+kw*.35f,pos+kh*.5f,x-kw*.50f,pos+kh*.5f);
        }else box(cv,x-kw*.5f,pos-kh*.5f,kw,kh,s*(style==4?.075f:.036f),ink);
        box(cv,x-kw*.22f,pos-s*.013f,kw*.44f,s*.026f,s*.014f,0xff28302e);
        label(cv,"GAS",x,b.top+h*.126f,w*.75f,s*.23f,GAS);
        label(cv,"BRAKE",x,b.bottom-h*.126f,w*.75f,s*.23f,BRAKE);
        cv.restore();
    }
}

