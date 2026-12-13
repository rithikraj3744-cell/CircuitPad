package in.circuitpad.control;

import android.graphics.*;
import android.view.View;

/** Game telemetry only; controller input and shift commands never synthesize readings. */
final class RaceCluster extends View {
    static final int AMBER=0xffffbb55, INK=0xffecf4ff, MUTE=0xff8394a9, COOL=0xff6cefff;
    final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    final Path frame=new Path();
    final Typeface condensed=Typeface.create("sans-serif-condensed",Typeface.BOLD);
    final Typeface mono=Typeface.create("monospace",Typeface.BOLD);
    Link.Telemetry t;
    final MainActivity owner;
    private boolean visible(int id){return TelemetryVisibility.visible(owner.neonTelemetryMask(),id);}
    String last="";
    int lastPercent=Integer.MIN_VALUE,lastFlags=Integer.MIN_VALUE;
    RaceCluster(MainActivity owner){super(owner);this.owner=owner;setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);}
    void update(Link.Telemetry next){
        t=next;
        String summary=visible(TelemetryVisibility.STATUS)?(next.valid?next.source:"Game telemetry waiting"):"";
        if(next.valid){
            if(visible(TelemetryItems.SPEED))summary+=" "+speed(next.speedKmh)+" kilometers per hour.";
            if(visible(TelemetryItems.GEAR))summary+=" Gear "+gear(next.gear)+".";
            if(visible(TelemetryItems.RPM))summary+=" RPM "+speed(next.rpm)+".";
        }
        summary=summary.trim();
        if(!summary.equals(last)||lastPercent!=next.rpmPercent||lastFlags!=next.flags){
            lastPercent=next.rpmPercent;lastFlags=next.flags;
            last=summary;invalidate();
        }

    }
    @Override public void onInitializeAccessibilityNodeInfo(android.view.accessibility.AccessibilityNodeInfo info){
        super.onInitializeAccessibilityNodeInfo(info);info.setContentDescription(last);
    }
    static String gear(int n){return n==-1?"R":n==0?"N":n>0?String.valueOf(n):"—";}
    static String speed(int n){return n<0?"—":String.valueOf(n);}
    int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    void rect(Canvas c,float l,float top,float right,float bot,int ink){
        p.setColor(ink);c.drawRect(l,top,right,bot,p);
    }
    void text(Canvas c,String s,float x,float y,float size,int ink,Typeface type){
        p.setTextAlign(Paint.Align.LEFT);p.setTypeface(type);p.setTextSize(dp(size));p.setColor(ink);c.drawText(s,x,y,p);
    }


    private final RectF tile=new RectF(), teamTile=new RectF();
    private final Path blade=new Path();
    private void plate(Canvas c,float x,float y,float w,float h,int index,boolean active){
        tile.set(x,y,x+w,y+h);float q=Math.min(w*.16f,h*.44f);
        frame.reset();
        frame.moveTo(index==0?x+q:x+q*.52f,y);
        frame.lineTo(index==2?x+w-q:x+w,y);
        if(index==2)frame.lineTo(x+w,y+h*.50f);
        frame.lineTo(index==2?x+w-q:x+w-q*.60f,y+h);
        frame.lineTo(index==0?x+q:x,y+h);
        if(index==0)frame.lineTo(x,y+h*.50f);
        frame.close();
        Neon.glass(c,p,frame,tile,Neon.ELECTRIC,active,getResources().getDisplayMetrics().density);
    }
    private void pair(Canvas c,String n,String unit,float center,float base,int size,int color,float scale){
        Typeface face=Neon.sport(true);float b=size*scale;
        p.setTypeface(face);p.setTextSize(b);p.setTextAlign(Paint.Align.LEFT);
        float nw=p.measureText(n);p.setTextSize(b*.47f);float uw=p.measureText(unit),gap=b*.22f;
        float x=center-(nw+uw+gap)/2;
        p.setTextSize(b);p.setColor(color);c.drawText(n,x,base,p);
        p.setTextSize(b*.47f);p.setColor(COOL);c.drawText(unit,x+nw+gap,base-b*.08f,p);
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);float w=getWidth(),h=getHeight();
        boolean live=t!=null&&t.valid;float plateY=h*.23f,plateH=h*.62f;
        float edge=w*.235f,p1=w*.207f,p2=w*.155f,p3=w*.205f;
        if(w<dp(715)){edge=w*.18f;p1=w*.225f;p2=w*.179f;p3=w*.225f;}
        if(visible(TelemetryItems.SPEED))plate(c,edge,plateY,p1,plateH,0,false);
        if(visible(TelemetryItems.GEAR))plate(c,edge+p1-dp(5),plateY,p2,plateH,1,true);
        if(visible(TelemetryItems.RPM))plate(c,edge+p1+p2-dp(10),plateY,p3,plateH,2,false);
        float base=plateY+plateH*.69f,scale=Math.min(getResources().getDisplayMetrics().density,plateH/31f);
        String rpm=live?String.format(java.util.Locale.US,"%,d",t.rpm):"\u2013";
        String gear=live&&t.gear>0?String.format(java.util.Locale.US,"%02d",t.gear):live?gear(t.gear):"\u2013";
        if(visible(TelemetryItems.SPEED))pair(c,live?speed(t.speedKmh):"\u2013","KM/H",edge+p1*.52f,base,25,INK,scale);
        if(visible(TelemetryItems.GEAR))pair(c,gear,"GEAR",edge+p1+p2*.50f-dp(4),base,31,COOL,scale);
        if(visible(TelemetryItems.RPM))pair(c,rpm,"RPM",edge+p1+p2+p3*.51f-dp(10),base,22,INK,scale);
        float left=w*.409f,top=h*.081f,height=h*.13f, step=w*.023f;
        if(w<dp(715))left=edge+p1*.90f;
        if(visible(TelemetryItems.REV))for(int i=0;i<12;i++){
            boolean lit=live&&t.rpmPercent>=0&&(((i+1)*100f/12f)<=t.rpmPercent);
            float x=left+step*i,q=height*.75f;
            blade.reset();blade.moveTo(x+q,top);blade.lineTo(x+step-dp(1),top);
            blade.lineTo(x+step-q-dp(1),top+height);blade.lineTo(x,top+height);blade.close();
            p.setColor(lit?(i>=10?0xfff7ff77:i>=7?0xffb6f92e:0xff5ff3ff):0xff25434c);
            c.drawPath(blade,p);
        }
        if(visible(TelemetryVisibility.STATUS)){
        String status=live?"GAME LIVE":"TELEMETRY";
        text(c,status,dp(13),h*.45f,9,live?0xffbaf355:MUTE,Neon.sport(false));
        String source=live?t.source:"WAITING";if(source.length()>18)source=source.substring(0,17)+"\u2026";
        text(c,source,dp(13),h*.71f,10,INK,Neon.sport(false));
        }
        boolean badge=visible(TelemetryItems.BADGE)&&owner.pad.carbon.hasTeamBadge();
        if(badge){
            teamTile.set(w*.853f,h*.10f,w*.976f,h*.58f);
            owner.pad.carbon.drawTeamTile(c,teamTile);
        }
        if(visible(TelemetryVisibility.FLAGS)&&live&&w>=dp(700)){
            String flag=(t.flags&4)!=0?"OVERTAKE":(t.flags&2)!=0?"AERO":(t.flags&1)!=0?"DRS":"";
            text(c,flag,w*.854f,h*(badge?.80f:.61f),10,0xffbaf355,Neon.sport(false));
        }
    }
}
