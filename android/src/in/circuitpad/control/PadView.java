package in.circuitpad.control;
import android.app.*;
import android.graphics.*;
import android.os.SystemClock;
import android.util.SparseArray;
import android.view.*;
import android.widget.*;
import java.util.ArrayList;
import java.util.Arrays;
import org.json.*;

final class PadView extends View {
    static final String[] BUTTONS={"D-pad up","D-pad down","D-pad left","D-pad right","Menu","View","L3","R3","LB","RB","Guide","A","B","X","Y"};
    static final int LEFT=-1, RIGHT=-2, LT=-3, RT=-4, LEVER=-5;
    static final int MAX_CONTROLS=32;
    static final String[] AXES={"Left stick / wheel","Right stick","Left trigger / brake","Right trigger / throttle","Throttle / brake lever"};
    static final int[] BIT={1,2,4,8,16,32,64,128,256,512,1024,4096,8192,16384,32768};
    static final int[] COLOR=ButtonColors.VALUES;
    static final Typeface CAPTION=Neon.sport(false);
    static final Typeface MONO=Typeface.create("monospace",Typeface.NORMAL);
    final MainActivity app;
    final UserLayouts userLayouts;
    final CarbonFace carbon;
    final CockpitAxes cockpitAxes=new CockpitAxes();
    final CockpitPedals cockpitPedals=new CockpitPedals();

    final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);final RectF r=new RectF(),arc=new RectF();
    final RectF effectBox=new RectF(),face=new RectF();
    final Path flare=new Path(),rim=new Path();
    Matrix pathMatrix=new Matrix();
    CornerPathEffect corners;
    float density;
    Shader background;
    final SparseArray<Touch> touches=new SparseArray<>();
    final ArrayList<Control> controls=new ArrayList<>();
    final long[] shortPress=new long[16];
    boolean edit,dragged;
    private int editPointer=-1, gripX, gripY;
    float dx,dy,originalX,originalY,originalW,originalH,dragStartX,dragStartY;Control selected;
    StudioPopover studio;
    void closeStudio(){if(studio!=null){StudioPopover s=studio;studio=null;s.dismiss();}}
    void openStudio(Control c){closeStudio();studio=new StudioPopover(this,c);if(!studio.open()){studio=null;customize(c);}}
    void commit(){save();invalidate();}
    @Override protected void onDetachedFromWindow(){closeStudio();super.onDetachedFromWindow();}
    Input drawInput=Input.ZERO;
    PadView(MainActivity ctx){super(ctx);app=ctx;userLayouts=new UserLayouts(this);carbon=new CarbonFace(ctx,ctx.prefs);load();setContentDescription("CircuitPad steering, sequential shift paddles, adjustable triggers and gamepad buttons");}
    static float clamp(float x,float lo,float hi){return Float.isFinite(x)?Math.max(lo,Math.min(hi,x)):lo;}
    static final class Control {
        String name;int bit,color,shape,rotation;
        boolean flip,paddle;
        float x,y,w,h;
        Control(String n,int b,float x,float y,float w,float h,int c){name=n;bit=b;this.x=x;this.y=y;this.w=w;this.h=h;color=c;}
    }
    static final class Touch {
        final Control c; final long start=SystemClock.elapsedRealtime();
        float x,y,pedal,grabY;TouchSteering wheel;
        Touch(Control c){this.c=c;}
    }
    void add(String n,int b,float x,float y,float w,float h,int c){controls.add(new Control(n,b,x,y,w,h,c));}

    void load(){loadProfileControls(true);}
    void loadStarter(){loadProfileControls(false);}
    void chooseUserLayouts(){userLayouts.choose();}
    void resetCurrentLayout(){userLayouts.reset();}
    private void loadProfileControls(boolean saved){
        closeStudio();carbon.clearEdit();controls.clear(); selected=null; clear();
        if(app.carbon()){loadCarbon(saved);return;}
        boolean f=app.isDriving(), f1=app.standardProfile()==0;
        if(f){loadRace(saved);return;}
        add(f?"TOUCH WHEEL":"LEFT STICK",-1,.20f,f?.552f:.59f,.22f,f?.60f:.64f,0);
        add("RIGHT STICK",-2,.60f,.70f,.17f,.48f,0);
        if(!f){add("LT",LT,.073f,.145f,.123f,.215f,3);add("RT",RT,.927f,.145f,.123f,.215f,2);}
        add(f1?"Overtake · LB":"LB",256,.223f,.13f,.147f,.20f,1);add(f1?"Radio · RB":"RB",512,.771f,.13f,.147f,.20f,1);
        add("View",32,.414f,.13f,.081f,.17f,0); add("Menu",16,.515f,.13f,.081f,.17f,0); add("Guide",1024,.616f,.13f,.081f,.17f,0);
        add("↑",1,.405f,.37f,.058f,.16f,0);add("↓",2,.405f,.74f,.058f,.16f,0);
        add("←",4,.369f,.555f,.058f,.16f,0);add("→",8,.441f,.555f,.058f,.16f,0);
        add("L3",64,.353f,.904f,.069f,.14f,0);add("R3",128,.449f,.904f,.069f,.14f,0);
        add(f1?"DRS · Y":"Y",32768,.833f,.454f,.117f,.16f,5);add(f1?"− Shift · X":"X",16384,.752f,.628f,.131f,.16f,4);
        add(f1?"MFD · B":"B",8192,.919f,.628f,.131f,.16f,3);add(f1?"+ Shift · A":"A",4096,.833f,.824f,.136f,.18f,2);
        if(f)for(Control c:controls){
            if(c.bit==32768||c.bit==8192){c.x=.778f;c.w=.145f;c.y=c.bit==32768?.46f:.68f;}
        }
        if(app.standardProfile()==3){
            for(Control c:controls){if(c.bit==256)c.name="Handbrake";if(c.bit==512)c.name="Camera";
                if(c.bit==32768)c.name="Reset";if(c.bit==16384)c.name="Gear down";if(c.bit==4096)c.name="Gear up";}
        }
        if(app.standardProfile()==4){
            for(Control c:controls){if(c.bit==4096)c.name="Jump";if(c.bit==8192)c.name="Dash";
                if(c.bit==16384)c.name="Attack";if(c.bit==32768)c.name="Interact";}
        }
        String s=saved?app.prefs.getString(userLayouts.key(),""):"";
        if(app.standardProfile()==2){controls.removeIf(c->c.bit==-2||c.bit==64||c.bit==128);for(Control c:controls)if(c.bit==-1){c.x=.194f;c.w=.27f;c.y=.55f;c.h=.60f;}}
        if(f){
            controls.removeIf(c->c.bit==16384||c.bit==4096);
            appendPaddles();
            for(Control pedal:pedals(app.splitPedals()))controls.add(pedal);
        }
        if(!s.isEmpty())try{parse(s);}catch(Exception ignored){}
        invalidate();
    }


    void carbonCap(String label,int bit,float x,float y,float w,float h,int tint,int shape){
        add(label,bit,x,y,w,h,tint);controls.get(controls.size()-1).shape=shape;
    }
    void loadCarbon(boolean saved){
        carbonCap("Y",32768,.134f,.155f,.075f,.110f,5,2);
        carbonCap("X",16384,.191f,.375f,.075f,.110f,4,2);
        carbonCap("A",4096,.865f,.135f,.075f,.110f,2,2);
        carbonCap("B",8192,.850f,.337f,.075f,.110f,3,2);
        carbonCap("\u2191",1,.070f,.282f,.041f,.080f,0,1);
        carbonCap("\u2193",2,.070f,.450f,.041f,.080f,0,1);
        carbonCap("\u2190",4,.027f,.366f,.040f,.080f,0,1);
        carbonCap("\u2192",8,.114f,.366f,.040f,.080f,0,1);
        add("STEER",LEFT,.098f,.759f,.135f,.225f,0);
        carbonCap("US",256,.235f,.560f,.075f,.110f,5,2);
        carbonCap("DS",32,.248f,.766f,.075f,.110f,3,2);
        carbonCap("PT",64,.393f,.594f,.084f,.090f,1,1);
        carbonCap("NC",128,.522f,.605f,.075f,.110f,0,2);
        carbonCap("MFD",8192,.671f,.594f,.084f,.090f,4,1);
        carbonCap("PL",1024,.830f,.540f,.075f,.110f,5,2);
        carbonCap("R",512,.836f,.742f,.075f,.110f,2,2);
        carbonCap("PS",4,.293f,.930f,.081f,.085f,4,1);
        carbonCap("RP",16,.527f,.930f,.081f,.085f,1,1);
        carbonCap("NP",8,.750f,.930f,.081f,.085f,0,1);
        add("RIGHT STICK",RIGHT,.520f,.772f,.100f,.160f,0);
        CockpitControls.apply(app.cockpitIndex(),controls);
        for(Control c:CockpitControls.pedals(app.cockpitIndex(),app.splitPedals()))controls.add(c);
        String raw=saved?app.prefs.getString(userLayouts.key(),""):"";
        if(!raw.isEmpty())try{parse(raw);}catch(Exception ignored){}
        invalidate();
    }
    static Control[] carbonPedals(boolean split){
        return split?new Control[]{new Control("GAS",RT,.952f,.370f,.078f,.282f,2),new Control("BRAKE",LT,.952f,.725f,.078f,.282f,3)}
            :new Control[]{new Control("DRIVE",LEVER,.952f,.553f,.078f,.630f,0)};
    }
    void loadRace(boolean saved){
        int profile=app.standardProfile();
        add("TOUCH YOKE",LEFT,.183f,.468f,.313f,.575f,0);
        if(profile!=2)add("RIGHT STICK",RIGHT,.501f,.370f,.101f,.247f,0);
        add(profile==3?"HANDBRAKE":"LB",256,.324f,.059f,.075f,.081f,0);
        add("VIEW",32,.418f,.059f,.099f,.081f,0);
        add("MENU",16,.523f,.059f,.101f,.081f,0);
        add("GUIDE",1024,.634f,.059f,.106f,.081f,2);
        add(profile==3?"CAMERA":"RB",512,.742f,.059f,.076f,.081f,0);
        for(int i=profile==2?1:2;i<controls.size();i++)controls.get(i).shape=3;
        add("\u2191",1,.391f,.299f,.042f,.072f,0);
        add("\u2193",2,.391f,.455f,.042f,.072f,0);
        add("\u2190",4,.361f,.377f,.043f,.072f,0);
        add("\u2192",8,.421f,.377f,.043f,.072f,0);
        for(int i=controls.size()-4;i<controls.size();i++)controls.get(i).shape=4;
        if(profile!=2){
            add("L3",64,.386f,.602f,.083f,.080f,0);controls.get(controls.size()-1).shape=3;
            add("R3",128,.490f,.602f,.083f,.080f,0);controls.get(controls.size()-1).shape=3;
        }
        if(profile==0){
            add("RADIO",512,.391f,.748f,.090f,.105f,0);controls.get(controls.size()-1).shape=4;
            add("OVERTAKE",256,.701f,.861f,.134f,.084f,5);controls.get(controls.size()-1).shape=3;
        }
        add("MFD",8192,.489f,.748f,.105f,.100f,0);controls.get(controls.size()-1).shape=2;
        add(profile==3?"RESET":"DRS",32768,.700f,.615f,.108f,.252f,5);controls.get(controls.size()-1).shape=3;
        appendPaddles();
        for(Control pedal:pedals(app.splitPedals()))controls.add(pedal);
        String raw=saved?app.prefs.getString(userLayouts.key(),""):"";
        if(!raw.isEmpty())try{parse(raw);}catch(Exception ignored){}
        invalidate();
    }
    void appendPaddles(){
        add("\u2212 SHIFT",16384,.075f,.825f,.098f,.128f,0);
        Control down=controls.get(controls.size()-1);down.shape=3;down.flip=true;down.paddle=true;
        add("+ SHIFT",4096,.592f,.552f,.070f,.241f,0);
        Control up=controls.get(controls.size()-1);up.shape=3;up.paddle=true;
    }
    private static boolean pedalAxis(Control c){return c.bit==LT||c.bit==RT||c.bit==LEVER;}
    static Control[] pedals(boolean split){
        return split?new Control[]{
            new Control("BRAKE",LT,.865f,.332f,.125f,.295f,3),
            new Control("THROTTLE",RT,.865f,.675f,.125f,.295f,2)
        }:new Control[]{new Control("DRIVE",LEVER,.866f,.489f,.128f,.723f,0)};
    }
    static int normAngle(int a){return ((a%360)+540)%360-180;}
    static float halfX(Control c,float w,float h,int rot,float aspect){
        double a=Math.toRadians(rot);return (float)(Math.abs(Math.cos(a))*w/2+Math.abs(Math.sin(a))*h/2/aspect);
    }
    static float halfY(Control c,float w,float h,int rot,float aspect){
        double a=Math.toRadians(rot);return (float)(Math.abs(Math.cos(a))*h/2+Math.abs(Math.sin(a))*w/2*aspect);
    }
    float aspect(){return getWidth()>0&&getHeight()>0?getWidth()/(float)getHeight():2f;}
    boolean editGeometry(Control c,float x,float y,float w,float h,int rotation){
        w=clamp(w,.04f,.45f);h=clamp(h,.08f,.82f);
        float ox=c.x,oy=c.y,ow=c.w,oh=c.h;int old=c.rotation;
        if(c.bit<0)rotation=0;
        float hx=halfX(c,w,h,rotation,aspect()),hy=halfY(c,w,h,rotation,aspect());
        if(hx>.499f||hy>.499f){app.toast("That size does not fit");return false;}
        c.x=clamp(x,hx,1-hx);c.y=clamp(y,hy,1-hy);c.w=w;c.h=h;c.rotation=rotation;
        if(!fits(c,c)){c.x=ox;c.y=oy;c.w=ow;c.h=oh;c.rotation=old;app.toast("That change would overlap another control");return false;}
        commit();return true;
    }
    static String mappingName(int bit){
        if(bit<0&&-1-bit<AXES.length)return AXES[-1-bit];
        for(int i=0;i<BIT.length;i++)if(BIT[i]==bit)return BUTTONS[i];
        return "Unknown mapping";
    }
    static boolean overlaps(Control a,Control b){
        return Math.abs(a.x-b.x)<(a.w+b.w)/2-.001f && Math.abs(a.y-b.y)<(a.h+b.h)/2-.001f;
    }
    boolean fits(Control c,Control excluded){
        float a=aspect();
        for(Control b:controls)if(b!=excluded&&Math.abs(c.x-b.x)<halfX(c,c.w,c.h,c.rotation,a)+halfX(b,b.w,b.h,b.rotation,a)-.001f && Math.abs(c.y-b.y)<halfY(c,c.w,c.h,c.rotation,a)+halfY(b,b.w,b.h,b.rotation,a)-.001f)return false;
        return true;
    }
    boolean place(Control c){
        if(fits(c,null)){controls.add(c);return true;}
        float startX=c.x,startY=c.y,best=Float.POSITIVE_INFINITY,bx=0,by=0;
        for(int i=1;i<40;i++)for(int j=1;j<40;j++){
            c.x=i/40f;c.y=j/40f;
            if(c.x-c.w/2<.007f||c.x+c.w/2>.993f||c.y-c.h/2<.007f||c.y+c.h/2>.993f)continue;
            float cost=(c.x-startX)*(c.x-startX)+(c.y-startY)*(c.y-startY);
            if(cost<best&&fits(c,null)){best=cost;bx=c.x;by=c.y;}
        }
        if(!Float.isFinite(best))return false;
        c.x=bx;c.y=by;controls.add(c);return true;
    }
    boolean defaultPaddles(){
        ArrayList<Control> previous=new ArrayList<>(controls);
        closeStudio();controls.removeIf(c->c.paddle);
        if(controls.size()+2>MAX_CONTROLS){controls.clear();controls.addAll(previous);return false;}
        appendPaddles();
        Control up=controls.remove(controls.size()-1),down=controls.remove(controls.size()-1);
        if(!place(down)||!place(up)){controls.clear();controls.addAll(previous);return false;}
        clear();selected=null;save();invalidate();return true;
    }
    boolean hidden(Control c){return !edit&&c.bit==LEFT&&app.isDriving()&&app.wheelStyle()==2;}
    boolean setPedalMode(boolean split){
        clear();selected=null;
        String key=userLayouts.key();
        closeStudio();if(!app.prefs.contains(key)){load();return true;}
        ArrayList<Control> previous=new ArrayList<>(controls);
        controls.removeIf(PadView::pedalAxis);
        Control[] wanted=app.carbon()?CockpitControls.pedals(app.cockpitIndex(),split):pedals(split);
        boolean ok=controls.size()+wanted.length<=MAX_CONTROLS;
        if(ok)for(Control pedal:wanted)if(!place(pedal)){ok=false;break;}
        if(!ok){controls.clear();controls.addAll(previous);app.toast("Move or remove a control to make space for the pedals");return false;}
        save();invalidate();return true;
    }
    void clear(){touches.clear();Arrays.fill(shortPress,0);drawInput=Input.ZERO;invalidate();}
    Input input(long now,float lx,float ly,float rx,float ry,float lt,float rt,int bits){
        for(int i=0;i<shortPress.length;i++)if(now<shortPress[i])bits|=1<<i;
        for(int i=0;i<touches.size();i++){
            Touch t=touches.valueAt(i);int b=t.c.bit;
            if(b>0)bits|=b;
            else if(b==-1){lx=t.x;ly=app.isDriving()?0:t.y;}
            else if(b==-2){rx=t.x;ry=t.y;}
            else if(b==LT)lt=Math.max(lt,t.pedal);else if(b==RT)rt=Math.max(rt,t.pedal);
            else if(b==LEVER){
                rt=Math.max(rt,DriveLever.throttle(t.pedal));lt=Math.max(lt,DriveLever.brake(t.pedal));
            }
        }
        if((bits&3)==3)bits&=~3;if((bits&12)==12)bits&=~12;
        return new Input(bits,Input.axes(lx),Input.axes(ly),Input.axes(rx),Input.axes(ry),Input.pedal(lt),Input.pedal(rt));
    }
    RectF bounds(Control c){
        float w=getWidth(),h=getHeight();r.set((c.x-c.w/2)*w,(c.y-c.h/2)*h,(c.x+c.w/2)*w,(c.y+c.h/2)*h);return r;
    }

    @Override protected void onSizeChanged(int w,int h,int oldW,int oldH){
        super.onSizeChanged(w,h,oldW,oldH);
        density=getResources().getDisplayMetrics().density;corners=new CornerPathEffect(app.dp(5));
        background=w>0&&h>0?new RadialGradient(w*.52f,h*.47f,w*.68f,
            new int[]{0xff09222c,0xff04161e,0xff020a0f},new float[]{0,.57f,1},Shader.TileMode.CLAMP):null;
        closeStudio();
    }
    @Override public void onDraw(Canvas canvas){
        super.onDraw(canvas);
        if(app.carbon()){
            Link.Telemetry t=app.link==null?Link.Telemetry.EMPTY:app.link.telemetry();
            if(getWidth()>0&&getHeight()>0)carbon.draw(canvas,getWidth(),getHeight(),app.showCluster(),t.valid,RaceCluster.gear(t.gear),t.rpm,t.speedKmh,
                t.rpmPercent>=0?t.rpmPercent/100f:clamp(t.rpm/12000f,0,1),drawInput.rt/255f,drawInput.lt/255f);
            for(Control c:controls)if(!hidden(c))draw(canvas,c);
            if(edit)carbon.drawEdit(canvas,getWidth(),getHeight());
            return;
        }
        p.setStyle(Paint.Style.FILL);p.setColor(MainActivity.BG);p.setShader(background);
        canvas.drawRect(0,0,getWidth(),getHeight(),p);p.setShader(null);
        float w=getWidth(),h=getHeight();p.setStrokeWidth(Math.max(.7f,density*.57f));
        int step=Math.max(12,app.dp(12));
        if(app.isDriving()||edit){
            for(int i=0,i0=Math.round(w/2)%step;i<=w;i+=step){
                int x=i+i0;p.setColor(edit?0x52235e6c:0x30214958);
                if(i%(step*5)==0)p.setColor(edit?0x662d7486:0x402d6070);
                canvas.drawLine(x,0,x,h,p);
            }
            for(int y=0;y<=h;y+=step){
                p.setColor(y%(step*5)==0?0x43296676:0x30244f5b);canvas.drawLine(0,y,w,y,p);
            }
            p.setShader(new LinearGradient(0,0,0,h,new int[]{0x66000608,0x00000709,0x00000709,0xb000070a},
                new float[]{0,.15f,.77f,1},Shader.TileMode.CLAMP));canvas.drawRect(0,0,w,h,p);p.setShader(null);
            p.setShader(new LinearGradient(0,h*.19f,0,h*.88f,0x0018d2ee,0x5218d2ee,Shader.TileMode.MIRROR));
            p.setStrokeWidth(Math.max(1,density));canvas.drawLine(w*.329f,h*.20f,w*.329f,h*.91f,p);
            canvas.drawLine(w*.45f,h*.20f,w*.45f,h*.78f,p);canvas.drawLine(w*.540f,h*.20f,w*.540f,h*.88f,p);p.setShader(null);
        }
        for(Control c:controls)if(!hidden(c))draw(canvas,c);
    }
    private final Path controlPath=new Path(), wheelPath=new Path();
    static void buildShape(Path path,RectF b,int shape,boolean flip,float radius){
        path.reset();
        if(shape==3){
            float q=Math.min(b.width()*.38f,b.height()*.30f);
            if(flip){path.moveTo(b.left,b.top);path.lineTo(b.right-q,b.top);path.lineTo(b.right,b.bottom);path.lineTo(b.left+q,b.bottom);}
            else{path.moveTo(b.left+q,b.top);path.lineTo(b.right,b.top);path.lineTo(b.right-q,b.bottom);path.lineTo(b.left,b.bottom);}
            path.close();
        }else if(shape==4){
            float cut=Math.min(b.width()*.21f,b.height()*.35f);
            path.moveTo(b.left+cut,b.top);path.lineTo(b.right-cut,b.top);path.lineTo(b.right,b.centerY());
            path.lineTo(b.right-cut,b.bottom);path.lineTo(b.left+cut,b.bottom);path.lineTo(b.left,b.centerY());path.close();
        }else{
            float rad=shape==2?Math.min(b.width(),b.height())*.5f:shape==1?radius*.50f:radius;
            path.addRoundRect(b,rad,rad,Path.Direction.CW);
        }
    }

    int currentShapeTint(Control c){
        return c.bit==LT?MainActivity.ROSE:c.bit==RT?MainActivity.CYAN:COLOR[c.color];
    }
    void draw(Canvas cv,Control c){
        RectF b=bounds(c);float x=b.centerX(),y=b.centerY();
        boolean on=c.bit>0&&(drawInput.buttons&c.bit)!=0, highlight=edit&&selected==c;
        int tint=currentShapeTint(c);
        p.setStyle(Paint.Style.FILL);
        cv.save();if(c.bit>0&&c.rotation!=0)cv.rotate(c.rotation,x,y);
        int style=app.cockpitIndex();
        if(c.bit==LEVER&&style>=2)cockpitPedals.lever(cv,b,style,drawInput.rt/255f,drawInput.lt/255f);
        else if(c.bit==LEVER&&style==1)carbon.lever(cv,b,drawInput.rt/255f,drawInput.lt/255f);
        else if(c.bit==LEVER)drawLever(cv,b,c);
        else if(style>0&&(c.bit==RT||c.bit==LT))cockpitPedals.split(cv,b,style,c.bit==RT,
            (c.bit==RT?drawInput.rt:drawInput.lt)/255f,c.name);
        else if(c.bit==LEFT&&app.isDriving()){
            if(!app.carbon())drawWheel(cv,b,c);
            else cockpitAxes.wheel(cv,b,app.cockpitIndex(),clamp(drawInput.lx/32767f,-1,1),app.wheelStyle()==1&&!edit);
        }else if(app.carbon()&&(c.bit==LEFT||c.bit==RIGHT)){
            final boolean left=c.bit==LEFT;
            cockpitAxes.stick(cv,b,app.cockpitIndex(),
                clamp((left?drawInput.lx:drawInput.rx)/32767f,-1,1),clamp((left?drawInput.ly:drawInput.ry)/32767f,-1,1));
        }else if(c.bit==LEFT||c.bit==RIGHT){
            float d=Math.min(b.width(),b.height())*.39f;
            int ax=c.bit==LEFT?drawInput.lx:drawInput.rx,ay=c.bit==LEFT?drawInput.ly:drawInput.ry;
            face.set(x-d,y-d,x+d,y+d);
            p.setShader(new RadialGradient(x,y,d,new int[]{0xff162f37,0xff08212c,0xff51d6f1,0xff08202c},
                new float[]{0,.72f,.92f,1},Shader.TileMode.CLAMP));cv.drawCircle(x,y,d,p);p.setShader(null);
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(app.dp(1));p.setColor(0xff75dce6);cv.drawCircle(x,y,d,p);
            p.setColor(0xff295363);cv.drawCircle(x,y,d*.87f,p);p.setStyle(Paint.Style.FILL);
            float px=x+d*.34f*ax/32767f,py=y-d*.34f*ay/32767f;
            p.setShader(new RadialGradient(px-d*.24f,py-d*.29f,d*1.08f,new int[]{0xff3a5055,0xff142b33,0xff061015},
                new float[]{0,.51f,1},Shader.TileMode.CLAMP));cv.drawCircle(px,py,d*.67f,p);p.setShader(null);
            p.setColor(0xff08161d);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(app.dp(1));cv.drawCircle(px,py,d*.67f,p);p.setStyle(Paint.Style.FILL);
            p.setColor(0xff617681);float dot=d*.054f;cv.drawCircle(px,py-d*.48f,dot,p);cv.drawCircle(px,py+d*.48f,dot,p);
            cv.drawCircle(px+d*.48f,py,dot,p);cv.drawCircle(px-d*.48f,py,dot,p);
            if(!app.carbon())caption(cv,c.name,x,b.bottom-app.dp(1),0xffc4d7db,captionSize(c.name,b.width()),CAPTION);
        }else if(app.carbon()&&c.bit>0){
            face.set(b);face.inset(Math.max(1,density*.6f),Math.max(1,density*.6f));
            float corner=c.shape==2?Math.min(face.width(),face.height())*.5f:app.dp(5);
            buildShape(controlPath,face,c.shape,c.flip,corner);
            carbon.switchCap(cv,face,controlPath,corner,tint,on,c.name);
        }else{
            int level=c.bit==LT?drawInput.lt:c.bit==RT?drawInput.rt:0;
            face.set(b);face.inset(Math.max(1,density*.6f),Math.max(1,density*.6f));
            buildShape(controlPath,face,c.shape,c.flip,app.dp(9));
            p.setPathEffect(corners);
            Neon.glass(cv,p,controlPath,face,highlight?Neon.ELECTRIC:Neon.mix(Neon.ELECTRIC,tint,c.color==0?.14f:.62f),on||highlight,density);
            p.setPathEffect(null);
            if(level>0){
                cv.save();cv.clipRect(b.left,b.bottom-b.height()*level/255f,b.right,b.bottom);
                p.setColor(Neon.color(tint,114));cv.drawPath(controlPath,p);cv.restore();
            }
            float sz=Math.min(c.paddle?app.dp(17):app.dp(15),captionSize(c.name,b.width()*(c.shape==3?.79f:.95f)));
            boolean stacked=c.paddle&&b.height()>b.width()*1.04f;
            boolean lime=c.color==5&&b.height()>app.dp(25)&&app.isDriving();
            float textX=lime&&!highlight&&b.width()>b.height()*1.20f?x+b.width()*.085f:x;
            if(lime){
                float h=highlight?Math.min(b.height()*.20f,app.dp(17)):Math.min(b.height()*.64f,app.dp(15));
                float from=highlight?x-h*.34f:b.left+b.width()*.17f, at=highlight?y-b.height()*.22f:y;
                flare.reset();flare.moveTo(from,at+h*.5f);flare.lineTo(from+h*.44f,at-h*.5f);
                flare.lineTo(from+h*.63f,at-h*.5f);flare.lineTo(from+h*.19f,at+h*.5f);flare.close();
                p.setColor(0xffbafa1c);cv.drawPath(flare,p);
                cv.save();cv.translate(h*.30f,0);cv.drawPath(flare,p);cv.restore();
            }
            int ink=on||level>128?0xffefffff:MainActivity.TEXT;
            if(stacked){caption(cv,c.flip?"\u2212":"+",x,y-b.height()*.05f,ink,app.dp(25),CAPTION);
                caption(cv,"SHIFT",x,y+b.height()*.19f,ink,sz,CAPTION);}
            else caption(cv,c.name,textX,y+sz*.34f+(highlight&&lime?b.height()*.15f:0),ink,sz,CAPTION);
        }
        if(highlight){
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(app.dp(1.25f));p.setColor(Neon.ELECTRIC);
            p.setPathEffect(new DashPathEffect(new float[]{app.dp(4),app.dp(2)},0));cv.drawRect(b,p);p.setPathEffect(null);
            p.setStyle(Paint.Style.FILL);p.setColor(MainActivity.TEXT);
            float k=app.dp(3.0f);for(float xx:new float[]{b.left,x,b.right})for(float yy:new float[]{b.top,y,b.bottom})
                if(xx!=x||yy!=y){p.setColor(0xff0a2834);cv.drawRect(xx-k-1,yy-k-1,xx+k+1,yy+k+1,p);p.setColor(0xfff1fdff);cv.drawRect(xx-k,yy-k,xx+k,yy+k,p);}
        }
        cv.restore();
    }

    void drawWheel(Canvas cv,RectF b,Control c){
        float x=b.centerX(),y=b.centerY()-b.height()*.015f,d=Math.min(b.width()*.95f,b.height())*.455f;
        float value=clamp(drawInput.lx/32767f,-1,1),degrees=value*65f;
        if(app.wheelStyle()==1&&!edit){
            p.setStrokeWidth(app.dp(3));p.setColor(0xff355b67);
            cv.drawLine(x-b.width()*.40f,y,x+b.width()*.40f,y,p);p.setColor(MainActivity.CYAN);
            cv.drawCircle(x+b.width()*.40f*value,y,app.dp(5),p);
            return;
        }
        p.setShader(new RadialGradient(x,y,d*.92f,0xff041016,0x00040f15,Shader.TileMode.CLAMP));cv.drawCircle(x,y,d,p);p.setShader(null);
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(app.dp(1));p.setColor(0xffa1cbd2);
        effectBox.set(x-d*.71f,y-d*.71f,x+d*.71f,y+d*.71f);cv.drawArc(effectBox,207,126,false,p);
        p.setStyle(Paint.Style.FILL);
        for(int deg=-60;deg<=60;deg+=10){
            double th=Math.toRadians(deg);float sx=(float)Math.sin(th),sy=(float)-Math.cos(th);
            float f=deg%30==0?.76f:.735f;
            p.setStrokeWidth(app.dp(deg%30==0?1:.6f));p.setColor(deg==0?Neon.ELECTRIC:0xffa9c5c9);
            cv.drawLine(x+sx*d*.70f,y+sy*d*.70f,x+sx*d*f,y+sy*d*f,p);
            if(deg%30==0){
                p.setColor(deg==0?0x8855eaff:0x669dc3cf);cv.drawLine(x+sx*d*.19f,y+sy*d*.19f,x+sx*d*.69f,y+sy*d*.69f,p);
                if(deg!=0)caption(cv,deg>0?"+"+deg+"\u00b0":deg+"\u00b0",
                    x+sx*d*.91f,y+sy*d*.90f+(deg<0?-1:1)*density,MainActivity.TEXT,Math.min(app.dp(12),d*.125f),CAPTION);
            }
        }
        double th=Math.toRadians(degrees);p.setStrokeWidth(app.dp(1.8f));p.setColor(0xff72f3ff);
        cv.drawLine(x,y,x+(float)Math.sin(th)*d*.72f,y-(float)Math.cos(th)*d*.72f,p);
        int deg=Math.round(degrees);
        caption(cv,(deg>0?"+":"")+deg+"\u00b0",x,y-d*.89f,Neon.ELECTRIC,Math.min(app.dp(18),d*.17f),CAPTION);
        cv.save();cv.rotate(degrees,x,y);
        // Both solid yoke grips and bridge rotate; the dial and telemetry stay fixed.
        float outer=Math.min(1.15f,(b.width()*.48f)/d);
        wheelPath.reset();wheelPath.moveTo(x-d*.80f,y-d*.73f);
        wheelPath.cubicTo(x-outer*d,y-d*.69f,x-outer*d,y-d*.58f,x-d*.99f,y-d*.36f);
        wheelPath.lineTo(x-d*.96f,y-d*.24f);wheelPath.lineTo(x-d*.68f,y-d*.44f);
        wheelPath.lineTo(x-d*.63f,y-d*.65f);wheelPath.quadTo(x-d*.61f,y-d*.78f,x-d*.80f,y-d*.73f);wheelPath.close();
        effectBox.set(x-outer*d,y-d*.79f,x-d*.61f,y-d*.20f);
        Neon.glass(cv,p,wheelPath,effectBox,Neon.ELECTRIC,false,density);
        cv.save();cv.scale(-1,1,x,y);Neon.glass(cv,p,wheelPath,effectBox,Neon.ELECTRIC,false,density);cv.restore();
        wheelPath.reset();wheelPath.moveTo(x-d*.84f,y-d*.40f);
        wheelPath.cubicTo(x-d*.95f,y-d*.40f,x-outer*d,y-d*.12f,x-outer*d,y+d*.07f);
        wheelPath.cubicTo(x-outer*d,y+d*.25f,x-d*.91f,y+d*.68f,x-d*.60f,y+d*.86f);
        wheelPath.lineTo(x-d*.30f,y+d*.96f);wheelPath.lineTo(x+d*.31f,y+d*.96f);
        wheelPath.lineTo(x+d*.61f,y+d*.85f);
        wheelPath.cubicTo(x+d*.91f,y+d*.66f,x+outer*d,y+d*.23f,x+outer*d,y+d*.07f);
        wheelPath.cubicTo(x+outer*d,y-d*.11f,x+d*.94f,y-d*.39f,x+d*.84f,y-d*.40f);
        wheelPath.quadTo(x+d*.60f,y-d*.49f,x+d*.58f,y-d*.34f);
        wheelPath.cubicTo(x+d*.62f,y-d*.23f,x+d*.74f,y-d*.01f,x+d*.71f,y+d*.14f);
        wheelPath.cubicTo(x+d*.63f,y+d*.38f,x+d*.44f,y+d*.59f,x+d*.25f,y+d*.67f);
        wheelPath.lineTo(x-d*.25f,y+d*.67f);
        wheelPath.cubicTo(x-d*.46f,y+d*.59f,x-d*.65f,y+d*.38f,x-d*.71f,y+d*.13f);
        wheelPath.cubicTo(x-d*.74f,y-.03f*d,x-d*.63f,y-d*.24f,x-d*.58f,y-d*.34f);
        wheelPath.quadTo(x-d*.61f,y-d*.48f,x-d*.84f,y-d*.40f);wheelPath.close();
        effectBox.set(x-outer*d,y-d*.51f,x+outer*d,y+d*.98f);
        Neon.glass(cv,p,wheelPath,effectBox,Neon.ELECTRIC,Math.abs(value)>.03f,density);
        p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeWidth(app.dp(4.6f));p.setColor(0x4926edff);
        cv.drawLine(x-d*.89f,y+d*.12f,x-d*.73f,y+d*.39f,p);cv.drawLine(x+d*.89f,y+d*.12f,x+d*.73f,y+d*.39f,p);
        cv.drawLine(x-d*.24f,y+d*.85f,x+d*.24f,y+d*.85f,p);p.setStrokeWidth(app.dp(2.7f));p.setColor(0xff59f6ff);
        cv.drawLine(x-d*.89f,y+d*.12f,x-d*.73f,y+d*.39f,p);cv.drawLine(x+d*.89f,y+d*.12f,x+d*.73f,y+d*.39f,p);
        cv.drawLine(x-d*.24f,y+d*.85f,x+d*.24f,y+d*.85f,p);p.setStrokeCap(Paint.Cap.BUTT);cv.restore();
    }
    void drawLever(Canvas cv,RectF b,Control c){
        float x=b.centerX(),y=b.centerY(),w=b.width(),h=b.height();
        float travel=h*.30f,cursor=y+travel*(drawInput.lt-drawInput.rt)/255f;
        int tint=drawInput.lt>drawInput.rt?MainActivity.ROSE:Neon.ELECTRIC;
        face.set(b);face.inset(density,density);
        controlPath.reset();controlPath.addRoundRect(face,Math.min(w*.28f,app.dp(35)),Math.min(w*.28f,app.dp(35)),Path.Direction.CW);
        Neon.glass(cv,p,controlPath,face,Neon.ELECTRIC,true,density);
        float sz=Math.min(app.dp(13),captionSize("THROTTLE",w*.82f));
        p.setStrokeWidth(app.dp(2.0f));p.setColor(Neon.ELECTRIC);p.setStrokeCap(Paint.Cap.ROUND);
        cv.drawLine(x-w*.065f,b.top+h*.084f,x,b.top+h*.051f,p);cv.drawLine(x,b.top+h*.051f,x+w*.065f,b.top+h*.084f,p);
        p.setColor(MainActivity.ROSE);cv.drawLine(x-w*.065f,b.bottom-h*.085f,x,b.bottom-h*.051f,p);cv.drawLine(x,b.bottom-h*.051f,x+w*.065f,b.bottom-h*.085f,p);
        p.setStrokeCap(Paint.Cap.BUTT);
        caption(cv,"THROTTLE",x,b.top+h*.154f,Neon.ELECTRIC,sz,CAPTION);
        caption(cv,"BRAKE",x,b.bottom-h*.136f,MainActivity.ROSE,sz,CAPTION);
        for(int i=0;i<5;i++){
            float yy=b.top+h*(.199f+.050f*i);
            p.setColor(Neon.color(Neon.ELECTRIC,48+i*25+((5-i)*51<=drawInput.rt?68:0)));
            cv.drawRoundRect(x-w*.31f,yy,x+w*.31f,yy+h*.027f,app.dp(3),app.dp(3),p);
            yy=b.top+h*(.569f+.050f*i);
            p.setColor(Neon.color(MainActivity.ROSE,50+i*29+((i+1)*51<=drawInput.lt?59:0)));
            cv.drawRoundRect(x-w*.31f,yy,x+w*.31f,yy+h*.027f,app.dp(3),app.dp(3),p);
        }
        float halfH=Math.max(app.dp(6),h*.046f);
        effectBox.set(x-w*.34f,cursor-halfH,x+w*.34f,cursor+halfH);
        flare.reset();flare.addRoundRect(effectBox,halfH,halfH,Path.Direction.CW);
        Neon.glass(cv,p,flare,effectBox,tint,true,density);
        p.setStrokeWidth(app.dp(1));p.setColor(tint);
        for(int i=-1;i<=1;i++)cv.drawLine(x-w*.087f,cursor+i*app.dp(2.3f),x+w*.087f,cursor+i*app.dp(2.3f),p);
        if(drawInput.lt==0&&drawInput.rt==0){
            float tx=b.right+app.dp(5);p.setColor(0xffd9f9ff);p.setStrokeWidth(app.dp(1));cv.drawLine(b.right-app.dp(1),y,tx+app.dp(5),y,p);
            float labelW=getWidth()-tx-app.dp(3), labelSize=Math.min(app.dp(10),labelW*.23f);
            if(labelSize>=app.dp(6))caption(cv,"NEUTRAL",tx+labelW*.50f,y+labelSize*.34f,MainActivity.TEXT,labelSize,CAPTION);
        }
    }

    float captionSize(String name,float width){
        p.setTypeface(CAPTION);p.setTextSize(app.dp(13));
        float measured=p.measureText(name);return Math.max(app.dp(7),Math.min(app.dp(13),app.dp(13)*(width-app.dp(7))/Math.max(1,measured)));
    }
    static int mm(int a,int b,float amount){
        return Color.rgb(Math.round(Color.red(a)+(Color.red(b)-Color.red(a))*amount),
            Math.round(Color.green(a)+(Color.green(b)-Color.green(a))*amount),
            Math.round(Color.blue(a)+(Color.blue(b)-Color.blue(a))*amount));
    }
    void caption(Canvas c,String name,float x,float y,int ink,float size,Typeface type){
        p.setColor(ink);p.setTextSize(size);p.setTypeface(type);p.setTextAlign(Paint.Align.CENTER);
        c.drawText(name,x,y,p);
    }

    Control at(float x,float y){
        for(int i=controls.size()-1;i>=0;i--){
            Control c=controls.get(i);if(hidden(c))continue;RectF b=bounds(c);
            float px=x,py=y;
            if(c.bit>0&&c.rotation!=0){
                double angle=Math.toRadians(-c.rotation);float dx=x-b.centerX(),dy=y-b.centerY();
                px=b.centerX()+(float)(dx*Math.cos(angle)-dy*Math.sin(angle));
                py=b.centerY()+(float)(dx*Math.sin(angle)+dy*Math.cos(angle));
            }
            if(b.contains(px,py))return c;
        }
        return null;
    }
    boolean isMappedYHeld(){
        for(int i=0;i<touches.size();i++)if(touches.valueAt(i).c.bit==0x8000)return true;
        return false;
    }
    boolean heldAxis(int bit){for(int i=0;i<touches.size();i++)if(touches.valueAt(i).c.bit==bit)return true;return false;}
    void move(Touch t,float x,float y){
        RectF b=bounds(t.c);
        t.x=t.wheel!=null?t.wheel.update(x,y):clamp((x-b.centerX())/(b.width()*.45f),-1,1);
        t.y=clamp((b.centerY()-y)/(b.height()*.45f),-1,1);
        t.pedal=t.c.bit==LEVER?DriveLever.drag(t.grabY,y,b.top,b.bottom,app.leverDeadzone()) : pedalAxis(t.c)?1f:0f;
        if(Math.abs(t.x)<.04)t.x=0;if(Math.abs(t.y)<.04)t.y=0;
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        int k=e.getActionMasked(),i=e.getActionIndex(),id=e.getPointerId(i);
        if(edit){if(app.carbon()&&carbon.editPanel(e,this))return true;return editTouch(e,k,i);}
        if(app.dialog)return true;
        if(k==0||k==5){Control c=at(e.getX(i),e.getY(i));if(c!=null&&(c.bit>0||!heldAxis(c.bit))){
            Touch t=new Touch(c);t.grabY=e.getY(i);
            if(c.bit==LEFT&&app.isDriving()&&!app.carbon()&&app.wheelStyle()!=1){RectF b=bounds(c);t.wheel=new TouchSteering(e.getX(i),e.getY(i),b.centerX(),b.centerY(),b.width()*.44f,Math.min(b.width(),b.height())*.22f);}
            touches.put(id,t);move(t,e.getX(i),e.getY(i));}}
        if(k==2)for(int j=0;j<e.getPointerCount();j++){Touch t=touches.get(e.getPointerId(j));if(t!=null)move(t,e.getX(j),e.getY(j));}
        if(k==1||k==6){Touch t=touches.get(id);if(t!=null&&t.c.bit>0){int bit= Integer.numberOfTrailingZeros(t.c.bit);shortPress[bit]=Math.max(shortPress[bit],DriveLever.minButtonUntil(t.start,t.c.paddle));}touches.remove(id);}
        if(k==3)clear();
        app.tick();return true;
    }

    boolean leverHeld(){
        for(int i=0;i<touches.size();i++)if(touches.valueAt(i).c.bit==LEVER)return true;
        return false;
    }


    void gripAt(Control c,float x,float y){
        gripX=gripY=0;
        if(c==null)return;
        float[] pos=local(c,x,y);RectF b=bounds(c);int tolerance=app.dp(11);
        int xh=Math.abs(pos[0]-b.left)<=tolerance?-1:Math.abs(pos[0]-b.right)<=tolerance?1:0;
        int yh=Math.abs(pos[1]-b.top)<=tolerance?-1:Math.abs(pos[1]-b.bottom)<=tolerance?1:0;
        if(xh!=0&&yh!=0){gripX=xh;gripY=yh;}
        else if(xh!=0&&Math.abs(pos[1]-b.centerY())<=tolerance)gripX=xh;
        else if(yh!=0&&Math.abs(pos[0]-b.centerX())<=tolerance)gripY=yh;
    }
    float[] local(Control c,float x,float y){
        float px=c.x*getWidth(),py=c.y*getHeight();
        double a=Math.toRadians(-c.rotation);
        return new float[]{px+(float)((x-px)*Math.cos(a)-(y-py)*Math.sin(a)),py+(float)((x-px)*Math.sin(a)+(y-py)*Math.cos(a))};
    }
    void resetEditGeometry(){
        if(selected==null)return;
        selected.x=originalX;selected.y=originalY;selected.w=originalW;selected.h=originalH;
    }
    boolean editTouch(MotionEvent e,int kind,int i){
        if(kind==MotionEvent.ACTION_DOWN){
            closeStudio();float x=e.getX(i),y=e.getY(i);
            gripAt(selected,x,y);if(gripX==0&&gripY==0)selected=at(x,y);
            dragged=false;editPointer=e.getPointerId(i);
            if(selected!=null){
                originalX=selected.x;originalY=selected.y;originalW=selected.w;originalH=selected.h;
                dragStartX=x;dragStartY=y;dx=x-selected.x*getWidth();dy=y-selected.y*getHeight();
            }
        }else if(kind==MotionEvent.ACTION_MOVE&&selected!=null){
            int pointer=e.findPointerIndex(editPointer);
            if(pointer>=0&&getWidth()>0&&getHeight()>0){
                float px=e.getX(pointer),py=e.getY(pointer);
                if(Math.abs(px-dragStartX)>app.dp(3)||Math.abs(py-dragStartY)>app.dp(3))dragged=true;
                if(dragged){
                    if(gripX!=0||gripY!=0){
                        double a=Math.toRadians(-selected.rotation);float fx=px-dragStartX,fy=py-dragStartY;
                        float wx=(float)(fx*Math.cos(a)-fy*Math.sin(a)),wy=(float)(fx*Math.sin(a)+fy*Math.cos(a));
                        selected.w=clamp(originalW+2*gripX*wx/getWidth(),.04f,.45f);
                        selected.h=clamp(originalH+2*gripY*wy/getHeight(),.08f,.82f);
                    }
                    float x=(gripX!=0||gripY!=0)?originalX:(px-dx)/getWidth();
                    float y=(gripX!=0||gripY!=0)?originalY:(py-dy)/getHeight();
                    if(app.snapLayout()&&gripX==0&&gripY==0){x=Math.round(x*40)/40f;y=Math.round(y*40)/40f;}
                    float hx=halfX(selected,selected.w,selected.h,selected.rotation,aspect()),hy=halfY(selected,selected.w,selected.h,selected.rotation,aspect());
                    if(hx>=.5f||hy>=.5f)resetEditGeometry();
                    else {selected.x=clamp(x,hx,1-hx);selected.y=clamp(y,hy,1-hy);}
                }
            }
        }else if((kind==MotionEvent.ACTION_UP||kind==MotionEvent.ACTION_POINTER_UP)&&e.getPointerId(i)==editPointer){
            editPointer=-1;
            if(selected!=null){
                if(!dragged)performClick();
                else if(fits(selected,selected))commit();else{resetEditGeometry();app.toast("Controls need their own space");}
            }
        }else if(kind==MotionEvent.ACTION_CANCEL&&editPointer!=-1){
            if(selected!=null&&dragged)resetEditGeometry();
            editPointer=-1;closeStudio();
        }
        invalidate();return true;
    }

    @Override public boolean performClick(){super.performClick();if(edit&&selected!=null){openStudio(selected);return true;}return false;}
    void addButton(){
        if(controls.size()>=MAX_CONTROLS){app.toast("Control limit reached ("+MAX_CONTROLS+")");return;}
        app.show(new AlertDialog.Builder(app).setTitle("Add a control")
            .setItems(new String[]{"Mapped button","Left stick / wheel","Right stick","Left trigger","Right trigger","Throttle / brake lever","Shift down paddle","Shift up paddle"},(d,i)->{
                post(()->{
                    Control c=new Control(i==0?"New A":i==5?"DRIVE":i==6?"− SHIFT":i==7?"+ SHIFT":AXES[i-1],i==0||i==7?4096:i==6?16384:-i,.52f,.52f,
                        i==0?.11f:i==5?.09f:.14f,i==0||i>=6?.18f:i==5?.65f:.29f,i>=6?5:i==0||i>=4?2:0);
                    if(i>=6){c.shape=3;c.paddle=true;c.flip=i==6;}
                    customize(c,true);
                });
            }).setNegativeButton("Cancel",null).create());
    }
    void customize(Control c){customize(c,false);}
    void customize(Control original,boolean fresh){
        Control c=new Control(original.name,original.bit,original.x,original.y,original.w,original.h,original.color);
        c.shape=original.shape;c.rotation=original.rotation;c.flip=original.flip;c.paddle=original.paddle;
        ScrollView sc=new ScrollView(app);LinearLayout b=new LinearLayout(app);
        b.setPadding(app.dp(17),0,app.dp(17),app.dp(8));b.setOrientation(1);sc.addView(b);
        EditText label=new EditText(app);label.setSingleLine();label.setText(c.name);label.setHint("Control label");
        label.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(20)});b.addView(label);
        String[] maps=new String[BUTTONS.length+AXES.length];System.arraycopy(BUTTONS,0,maps,0,BUTTONS.length);System.arraycopy(AXES,0,maps,BUTTONS.length,AXES.length);
        Spinner options=new Spinner(app);options.setAdapter(new ArrayAdapter<>(app,android.R.layout.simple_spinner_dropdown_item,maps));
        if(c.bit<0)options.setSelection(BIT.length-c.bit-1);else for(int i=0;i<BIT.length;i++)if(BIT[i]==c.bit)options.setSelection(i);
        b.addView(options);
        app.slider(b,"Width (%)",4,45,Math.round(c.w*100),n->{c.w=n/100f;c.x=clamp(c.x,c.w/2,1-c.w/2);});
        app.slider(b,"Height (%)",8,82,Math.round(c.h*100),n->{c.h=n/100f;c.y=clamp(c.y,c.h/2,1-c.h/2);});
        Spinner color=new Spinner(app);color.setAdapter(new ArrayAdapter<>(app,android.R.layout.simple_spinner_dropdown_item,
            ButtonColors.NAMES));color.setSelection(c.color);b.addView(color);
        Spinner shape=new Spinner(app);shape.setAdapter(new ArrayAdapter<>(app,android.R.layout.simple_spinner_dropdown_item,
            new String[]{"Rounded button","Rectangle","Pill button","Angled paddle","Hexagon"}));shape.setSelection(c.shape);b.addView(shape);
        AlertDialog.Builder db=new AlertDialog.Builder(app).setTitle(fresh?"Add control":"Edit "+c.name).setView(sc)
            .setNegativeButton("Cancel",null)
            .setPositiveButton("Save",(d,w)->{
                String n=label.getText().toString().trim();if(!n.isEmpty())c.name=n;
                int map=options.getSelectedItemPosition();c.bit=map<BIT.length?BIT[map]:-(map-BIT.length+1);
                c.color=color.getSelectedItemPosition();c.shape=shape.getSelectedItemPosition();if(c.bit<0)c.rotation=0;
                if(fresh){if(!place(c)){app.toast("No room for this control");return;}}
                else {
                    if((c.w!=original.w||c.h!=original.h)&&!fits(c,original)){app.toast("Resize would overlap another control");return;}
                    controls.set(controls.indexOf(original),c);
                }
                selected=c;save();invalidate();
            });
        if(!fresh&&controls.size()>1)db.setNeutralButton("Remove",(d,w)->{controls.remove(original);selected=null;save();invalidate();});
        app.show(db.create());
    }
    String layout() throws JSONException{
        JSONObject o=new JSONObject();JSONArray a=new JSONArray();
        o.put("version",3);o.put("controls",a);
        for(Control c:controls){JSONObject x=new JSONObject();x.put("name",c.name);x.put("bit",c.bit);x.put("color",c.color);x.put("shape",c.shape);
            x.put("rotation",c.rotation);x.put("flip",c.flip);x.put("paddle",c.paddle);x.put("x",c.x);x.put("y",c.y);x.put("w",c.w);x.put("h",c.h);a.put(x);}
        return o.toString(2);
    }
    void parse(String raw)throws JSONException{
        JSONObject o=new JSONObject(raw);int version=o.getInt("version");if(version<1||version>3)throw new JSONException("Layout version");
        JSONArray a=o.getJSONArray("controls");if(a.length()<1||a.length()>MAX_CONTROLS)throw new JSONException("Control count");
        ArrayList<Control> list=new ArrayList<>();
        for(int i=0;i<a.length();i++){
            JSONObject o2=a.getJSONObject(i);String name=o2.getString("name");int bit=o2.getInt("bit"),color=o2.getInt("color");
            boolean valid=bit>=LEVER&&bit<=LEFT;for(int value:BIT)valid|=value==bit;
            if(!valid||name.length()<1||name.length()>20||color<0||color>=COLOR.length)throw new JSONException("Invalid control");
            float w=clamp((float)o2.getDouble("w"),.04f,.45f),h=clamp((float)o2.getDouble("h"),.08f,.82f);
            float x=clamp((float)o2.getDouble("x"),w/2,1-w/2),y=clamp((float)o2.getDouble("y"),h/2,1-h/2);
            Control c=new Control(name,bit,x,y,w,h,color);c.shape=Math.max(0,Math.min(4,o2.optInt("shape")));c.rotation=bit>0?normAngle(o2.optInt("rotation")):0;
            c.flip=o2.optBoolean("flip",false);c.paddle=o2.optBoolean("paddle",version<3&&c.shape==3&&name.toUpperCase(java.util.Locale.ROOT).contains("SHIFT"));list.add(c);
        }
        controls.clear();controls.addAll(list);selected=null;clear();
    }
    void save(){try{app.prefs.edit().putString(userLayouts.key(),layout()).apply();}catch(JSONException ignored){}}
}
