
package in.circuitpad.control;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

/** Cockpit-specific visual treatment only. PadView continues to own the touch regions and axes. */
final class CockpitAxes {
    private static final int WHITE=0xfff1f8fc, BLACK=0xff080c10;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r=new RectF();
    private final Path path=new Path();
    private void fill(int ink){p.setColor(ink);p.setStyle(Paint.Style.FILL);}
    private int alpha(int ink,int opacity){return (ink&0xffffff)|(opacity<<24);}
    private void line(Canvas c,float x,float y,float x2,float y2,float w,int ink){
        fill(ink);p.setStrokeWidth(w);p.setStrokeCap(Paint.Cap.ROUND);c.drawLine(x,y,x2,y2,p);p.setStrokeCap(Paint.Cap.BUTT);
    }
    private void circle(Canvas c,float x,float y,float rad,int ink){fill(ink);c.drawCircle(x,y,rad,p);}
    private void ring(Canvas c,float x,float y,float radius,float width,int ink){
        p.setStyle(Paint.Style.STROKE);p.setColor(ink);p.setStrokeWidth(width);c.drawCircle(x,y,radius,p);p.setStyle(Paint.Style.FILL);
    }
    private void round(Canvas c,float l,float t,float right,float b,float rad,int ink){
        r.set(l,t,right,b);fill(ink);c.drawRoundRect(r,rad,rad,p);
    }
    private void poly(Canvas c,int ink,float... v){
        path.reset();path.moveTo(v[0],v[1]);
        for(int i=2;i<v.length;i+=2)path.lineTo(v[i],v[i+1]);
        path.close();fill(ink);c.drawPath(path,p);
    }
    private void arc(Canvas c,float radius,float start,float sweep,float width,int ink){
        r.set(-radius,-radius,radius,radius);p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(width);p.setStrokeCap(Paint.Cap.ROUND);p.setColor(ink);c.drawArc(r,start,sweep,false,p);
        p.setStrokeCap(Paint.Cap.BUTT);p.setStyle(Paint.Style.FILL);
    }
    private boolean begin(Canvas c,RectF b){
        float d=Math.min(b.width(),b.height())*.46f;
        if(d<=0)return false;
        c.save();c.clipRect(b);c.translate(b.centerX(),b.centerY());c.scale(d,d);
        return true;
    }
    void wheel(Canvas c,RectF b,int style,float value,boolean minimal){
        int accent=CockpitStyles.accent(style),secondary=CockpitStyles.secondary(style);
        if(minimal){
            float x=b.centerX(),y=b.centerY(),span=b.width()*.40f,h=Math.min(b.width(),b.height());
            line(c,x-span,y,x+span,y,Math.max(1,h*.032f),alpha(accent,120));
            line(c,x,y-h*.075f,x,y+h*.075f,Math.max(1,h*.014f),WHITE);
            circle(c,x+value*span,y,h*.047f,accent);return;
        }
        if(!begin(c,b))return;
        // The outer guide is stationary. The physical-looking wheel turns with the transmitted axis.
        arc(c,.94f,225,90,.026f,alpha(accent,130));
        arc(c,.94f,264,12,.057f,accent);
        c.rotate(value*65);
        switch(style){
            case 1: // Flat-bottom carbon rim with a center bolt plate.
                arc(c,.78f,35,110,.20f,0xff343d42);
                arc(c,.78f,149,242,.20f,0xff464c50);
                line(c,-.48f,.58f,.48f,.58f,.19f,BLACK);
                line(c,-.60f,0,.60f,0,.16f,0xff29373e);
                line(c,0,.12f,0,.56f,.15f,0xff29373e);
                round(c,-.24f,-.15f,.24f,.19f,.07f,0xff101a1d);
                circle(c,0,.02f,.065f,accent);
                line(c,-.10f,-.77f,.10f,-.77f,.063f,accent);
                break;
            case 2: // GT yoke: amber shift stripe, cut shoulders and wrapped grips.
                poly(c,0xff3a281d,-.84f,-.40f,-.56f,-.60f,.56f,-.60f,.84f,-.40f,.84f,.39f,.56f,.59f,-.56f,.59f,-.84f,.39f);
                poly(c,BLACK,-.61f,-.24f,-.48f,-.40f,.48f,-.40f,.61f,-.24f,.49f,.04f,-.49f,.04f);
                round(c,-.82f,-.43f,-.58f,.39f,.09f,0xff1a1d22);
                round(c,.58f,-.43f,.82f,.39f,.09f,0xff1a1d22);
                for(int i=-2;i<=2;i++){
                    float y=i*.12f;line(c,-.80f,y,-.64f,y,.026f,0xff695346);line(c,.64f,y,.80f,y,.026f,0xff695346);
                }
                round(c,-.37f,.12f,.37f,.39f,.06f,0xff161719);
                line(c,-.23f,.26f,.23f,.26f,.05f,accent);
                line(c,-.11f,-.49f,.11f,-.49f,.05f,secondary);
                break;
            case 3: // Endurance: rounded handles, bridge, and illuminated switch lights.
                round(c,-.79f,-.56f,-.49f,.61f,.14f,0xff2b4a59);
                round(c,.49f,-.56f,.79f,.61f,.14f,0xff2b4a59);
                poly(c,0xff284653,-.58f,-.18f,-.28f,-.33f,.28f,-.33f,.58f,-.18f,.58f,.33f,-.58f,.33f);
                round(c,-.31f,-.18f,.31f,.16f,.06f,BLACK);
                for(int i=-1;i<=1;i++)circle(c,i*.15f,-.01f,.046f,i==0?secondary:accent);
                line(c,-.65f,-.38f,-.65f,.41f,.028f,accent);line(c,.65f,-.38f,.65f,.41f,.028f,accent);
                line(c,-.43f,.23f,.43f,.23f,.036f,0xffa1c7d6);
                break;
            case 4: // Retro GP: tan round rim, polished three-spoke boss and top seam.
                ring(c,0,0,.77f,.18f,0xff9f7141);ring(c,0,0,.78f,.062f,0xffdbb079);
                for(int i=0;i<3;i++){
                    c.save();c.rotate(i*120+60);line(c,0,0,0,-.69f,.125f,0xffc7cbc5);
                    line(c,0,-.33f,0,-.58f,.036f,0xff454941);c.restore();
                }
                circle(c,0,0,.22f,0xff383e32);ring(c,0,0,.19f,.036f,0xffd3c29d);
                circle(c,0,0,.068f,accent);line(c,-.07f,-.79f,.07f,-.79f,.075f,accent);
                break;
            case 5: // Night Sprint: split glowing forks and a compact floating hub.
                for(int side:new int[]{-1,1}){
                    c.save();c.scale(side,1);poly(c,0xff2e2048,.19f,-.30f,.51f,-.57f,.75f,-.48f,.86f,-.16f,.79f,.39f,.58f,.60f,.38f,.40f,.52f,.18f,.47f,-.15f,.23f,-.02f);
                    line(c,.53f,-.43f,.70f,-.37f,.047f,accent);
                    line(c,.72f,-.22f,.70f,.27f,.052f,secondary);c.restore();
                }
                poly(c,0xff231b32,-.35f,.08f,-.20f,-.15f,.20f,-.15f,.35f,.08f,.19f,.35f,-.19f,.35f);
                poly(c,accent,-.16f,.14f,0,-.02f,.16f,.14f,0,.27f);
                break;
        }
        c.restore();
    }
    void stick(Canvas c,RectF b,int style,float dx,float dy){
        if(!begin(c,b))return;
        float x=dx*.27f,y=-dy*.27f;
        int accent=CockpitStyles.accent(style),secondary=CockpitStyles.secondary(style);
        switch(style){
            case 1: // Rubber cap and dark machined ring.
                circle(c,0,0,.85f,0xff11191e);ring(c,0,0,.79f,.055f,0xff677577);
                circle(c,x,y,.48f,0xff343c3e);ring(c,x,y,.39f,.037f,0xff718284);
                for(int i=-1;i<=1;i++)for(int j=-1;j<=1;j++)circle(c,x+i*.13f,y+j*.13f,.028f,0xff7a8687);
                break;
            case 2: // Hexagonal gate and amber thumb cap.
                poly(c,0xff744628,-.85f,0,-.49f,-.72f,.49f,-.72f,.85f,0,.49f,.72f,-.49f,.72f);
                poly(c,0xff191415,-.72f,0,-.41f,-.60f,.41f,-.60f,.72f,0,.41f,.60f,-.41f,.60f);
                circle(c,x,y,.41f,0xff574031);ring(c,x,y,.345f,.054f,accent);
                line(c,x-.16f,y,x+.16f,y,.034f,secondary);break;
            case 3: // Square gate with crosshair and icy, pill-shaped cap.
                round(c,-.77f,-.77f,.77f,.77f,.24f,0xff284c5d);
                round(c,-.67f,-.67f,.67f,.67f,.21f,0xff0d1923);
                line(c,-.63f,0,.63f,0,.031f,0xff41697a);line(c,0,-.63f,0,.63f,.031f,0xff41697a);
                round(c,x-.42f,y-.32f,x+.42f,y+.32f,.19f,accent);
                round(c,x-.35f,y-.25f,x+.35f,y+.25f,.14f,0xff304c5a);
                line(c,x-.17f,y,x+.17f,y,.053f,WHITE);break;
            case 4: // Brass retaining ring around an ivory analog cap.
                circle(c,0,0,.83f,0xff4b4131);ring(c,0,0,.74f,.065f,0xffb99b63);
                circle(c,x,y,.44f,0xffe5cf9c);ring(c,x,y,.36f,.032f,0xff8d7854);
                circle(c,x,y,.125f,0xff2a3d25);circle(c,x,y,.058f,accent);break;
            case 5: // Diamond gate and faceted violet thumb actuator.
                poly(c,0xff624675,0,-.91f,.91f,0,0,.91f,-.91f,0);
                poly(c,0xff21192d,0,-.77f,.77f,0,0,.77f,-.77f,0);
                poly(c,accent,x,y-.42f,x+.42f,y,x,y+.42f,x-.42f,y);
                poly(c,0xff34224b,x,y-.30f,x+.30f,y,x,y+.30f,x-.30f,y);
                circle(c,x,y,.085f,secondary);break;
        }
        c.restore();
    }
}

