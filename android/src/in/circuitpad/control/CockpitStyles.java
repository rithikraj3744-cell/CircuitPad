package in.circuitpad.control;

import android.graphics.*;

/** Cosmetics and initial instrument geometry; controller mappings are not part of a cockpit. */
final class CockpitStyles {
    static final String[] NAMES={"Neon Race Dash","Carbon Cockpit","Apex GT","Endurance","Retro GP","Night Sprint"};
    static final String[] DETAILS={"Classic cyan racing dashboard","Original carbon wheel and telemetry","Amber hex buttons, wide paddles and right pedals","Ice-blue endurance panel with a low button strip","Classic round buttons and low pedals","Violet control banks and tall inner paddles"};
    private static final int[] BODY={0xff071720,0xff10151a,0xff221611,0xff10212c,0xff20251a,0xff1b142c};
    private static final int[] LIGHT={0xff6cefff,0xff64e7dc,0xffffac61,0xff72dcff,0xffb1ed86,0xffc19dff};
    private static final int[] LIGHT2={0xffbaf355,0xffffad78,0xffff6455,0xff74f1c5,0xffe2c985,0xff68e4fb};
    private static final float[][] PANEL={
        {.28f,.12f,.464f,.398f},{.28f,.12f,.464f,.398f},
        {.282f,.151f,.458f,.365f},{.295f,.122f,.438f,.395f},
        {.316f,.125f,.405f,.377f},{.301f,.135f,.436f,.376f}
    };
    static int valid(int id){return id>=0&&id<NAMES.length?id:0;}
    static int accent(int id){return LIGHT[valid(id)];}
    static int secondary(int id){return LIGHT2[valid(id)];}
    static int body(int id){return BODY[valid(id)];}
    static String prefix(int id){return id<=1?(id==1?"carbon_":""):"cockpit_"+valid(id)+"_";}
    static float[] panel(int id){return PANEL[valid(id)].clone();}
    static void instrumentDefaults(int id,TelemetryItems items){
        items.reset();
        if(id==2){
            items.set(TelemetryItems.RPM,new float[]{.095f,.36f,.26f,.30f});
            items.set(TelemetryItems.GEAR,new float[]{.369f,.32f,.262f,.40f});
            items.set(TelemetryItems.SPEED,new float[]{.650f,.36f,.253f,.30f});
            items.set(TelemetryItems.BADGE,new float[]{.35f,.76f,.30f,.17f});
        }else if(id==3){
            items.set(TelemetryItems.RPM,new float[]{.091f,.39f,.253f,.30f});
            items.set(TelemetryItems.SPEED,new float[]{.362f,.36f,.29f,.36f});
            items.set(TelemetryItems.GEAR,new float[]{.679f,.35f,.224f,.38f});
            items.set(TelemetryItems.BADGE,new float[]{.335f,.755f,.33f,.18f});
        }else if(id==4){
            items.set(TelemetryItems.REV,new float[]{.15f,.817f,.70f,.13f});
            items.set(TelemetryItems.GEAR,new float[]{.093f,.38f,.245f,.35f});
            items.set(TelemetryItems.SPEED,new float[]{.362f,.37f,.270f,.36f});
            items.set(TelemetryItems.RPM,new float[]{.65f,.38f,.25f,.34f});
            items.set(TelemetryItems.BADGE,new float[]{.34f,.067f,.32f,.145f});
        }else if(id==5){
            items.set(TelemetryItems.SPEED,new float[]{.10f,.35f,.235f,.34f});
            items.set(TelemetryItems.GEAR,new float[]{.355f,.335f,.285f,.41f});
            items.set(TelemetryItems.RPM,new float[]{.666f,.35f,.235f,.34f});
            items.set(TelemetryItems.BADGE,new float[]{.25f,.770f,.50f,.155f});
        }
    }
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect=new RectF();
    private final Path shell=new Path(),line=new Path();
    private static int alpha(int c,int a){return (c&0xffffff)|(a<<24);}
    private void set(int c){paint.setShader(null);paint.setStyle(Paint.Style.FILL);paint.setColor(c);}
    private void poly(Path p,float w,float h,float... v){p.reset();p.moveTo(w*v[0],h*v[1]);for(int i=2;i<v.length;i+=2)p.lineTo(w*v[i],h*v[i+1]);p.close();}
    void draw(Canvas c,float w,float h,int id){
        if(w<=0||h<=0)return;
        int ink=accent(id),secondary=secondary(id);
        set(body(id));c.drawRect(0,0,w,h,paint);
        paint.setShader(new LinearGradient(0,0,w,h,body(id),0xff06080b,Shader.TileMode.CLAMP));c.drawRect(0,0,w,h,paint);
        if(id==2)poly(shell,w,h,.026f,.19f,.155f,.042f,.845f,.042f,.974f,.19f,.991f,.82f,.91f,.959f,.09f,.959f,.009f,.82f);
        else if(id==3)poly(shell,w,h,.018f,.25f,.106f,.072f,.289f,.078f,.35f,.037f,.65f,.037f,.711f,.078f,.894f,.072f,.982f,.25f,.967f,.89f,.842f,.959f,.158f,.959f,.033f,.89f);
        else if(id==4){shell.reset();rect.set(w*.027f,h*.045f,w*.973f,h*.956f);shell.addRoundRect(rect,h*.124f,h*.124f,Path.Direction.CW);}
        else poly(shell,w,h,.018f,.31f,.104f,.08f,.288f,.074f,.5f,.121f,.712f,.074f,.896f,.08f,.982f,.31f,.969f,.89f,.775f,.955f,.5f,.926f,.225f,.955f,.031f,.89f);
        set(body(id));paint.setShader(new LinearGradient(0,h*.07f,0,h*.95f,new int[]{alpha(ink,49),body(id),0xff0b0d13},null,Shader.TileMode.CLAMP));c.drawPath(shell,paint);
        set(alpha(ink,126));paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(h*.004f);c.drawPath(shell,paint);
        c.save();c.clipPath(shell);
        if(id==2){
            set(alpha(secondary,48));paint.setStrokeWidth(h*.009f);
            for(int j=0;j<11;j++){float f=j*.018f;c.drawLine(w*f,h*.86f,w*(f+.15f),h*.08f,paint);c.drawLine(w*(1-f),h*.86f,w*(.85f-f),h*.08f,paint);}
        }else if(id==3){
            set(alpha(ink,36));paint.setStrokeWidth(h*.003f);
            for(int j=1;j<10;j++)c.drawLine(w*.055f,h*j*.09f,w*.945f,h*j*.09f,paint);
            rect.set(w*.07f,h*.76f,w*.93f,h*.86f);set(alpha(secondary,28));c.drawRoundRect(rect,h*.026f,h*.026f,paint);
        }else if(id==4){
            set(alpha(secondary,46));paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(h*.004f);
            for(int j=0;j<4;j++){float r=h*(.155f+j*.025f);c.drawCircle(w*.14f,h*.56f,r,paint);c.drawCircle(w*.86f,h*.56f,r,paint);}
        }else{
            set(alpha(ink,35));paint.setStrokeWidth(h*.003f);
            for(int j=0;j<9;j++){line.reset();float y=h*(.58f+.035f*j);line.moveTo(w*.04f,y);line.lineTo(w*.26f,y-h*.13f);line.lineTo(w*.74f,y-h*.13f);line.lineTo(w*.96f,y);c.drawPath(line,paint);}
        }
        c.restore();
    }
}
