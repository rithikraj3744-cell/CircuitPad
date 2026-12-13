package in.circuitpad.control;

import android.graphics.*;
import android.graphics.drawable.ColorDrawable;
import android.view.*;
import android.widget.*;

/** Small, non-modal inspector. Driving input stays neutral while the editor is active. */
final class StudioPopover {
    private final PadView pad;
    private final MainActivity app;
    private final PadView.Control button;
    private final PopupWindow popup;
    private final LinearLayout surface, content, tabs;
    private int tab=0, width, height;
    private final String[] tabNames={"Shape","Size","Position","Map"};

    StudioPopover(PadView view,PadView.Control control){
        pad=view;app=view.app;button=control;
        width=Math.min(app.dp(234),Math.max(app.dp(178),Math.round(view.getWidth()*.275f)));
        height=app.dp(117);
        surface=new LinearLayout(app); surface.setOrientation(LinearLayout.VERTICAL);
        surface.setPadding(app.dp(6),app.dp(5),app.dp(6),app.dp(10));
        surface.setBackground(tip);
        tabs=new LinearLayout(app); surface.addView(tabs,new LinearLayout.LayoutParams(-1,app.dp(30)));
        content=new LinearLayout(app);content.setOrientation(LinearLayout.VERTICAL);
        surface.addView(content,new LinearLayout.LayoutParams(-1,0,1));
        popup=new PopupWindow(surface,width,height,false);
        popup.setTouchable(true);popup.setOutsideTouchable(false);
        popup.setBackgroundDrawable(new ColorDrawable(android.graphics.Color.TRANSPARENT));
        popup.setElevation(app.dp(10));
        popup.setOnDismissListener(()->{if(pad.studio==this)pad.studio=null;});
        render();
    }
    boolean open(){
        if(!pad.isAttachedToWindow())return false;
        RectF at=new RectF(pad.bounds(button));
        int[] origin=new int[2];pad.getLocationInWindow(origin);
        Rect safe=new Rect();pad.getWindowVisibleDisplayFrame(safe);
        int edge=app.dp(5), gap=app.dp(8);
        int maxX=Math.max(edge,pad.getWidth()-width-edge);
        int y0=Math.max(edge,safe.top-origin[1]+edge), y1=Math.min(pad.getHeight()-edge,safe.bottom-origin[1]-edge);
        int maxY=Math.max(y0,y1-height);
        int cx=Math.max(edge,Math.min(maxX,Math.round(at.centerX()-width/2f)));
        int cy=Math.max(y0,Math.min(maxY,Math.round(at.centerY()-height/2f)));
        int[][] positions={{cx,Math.round(at.top-height-gap)},{cx,Math.round(at.bottom+gap)},
            {Math.round(at.left-width-gap),cy},{Math.round(at.right+gap),cy},
            {edge,y0},{maxX,y0},{edge,maxY},{maxX,maxY}};
        float best=Float.POSITIVE_INFINITY;int px=cx,py=cy;
        RectF candidate=new RectF(), other=new RectF();
        for(int[] pos:positions){
            int x=Math.max(edge,Math.min(maxX,pos[0])),y=Math.max(y0,Math.min(maxY,pos[1]));
            candidate.set(x,y,x+width,y+height);
            if(RectF.intersects(candidate,at))continue;
            float score=(float)Math.hypot(candidate.centerX()-at.centerX(),candidate.centerY()-at.centerY())*.17f;
            for(PadView.Control c:pad.controls){
                other.set(pad.bounds(c));
                if(other.intersect(candidate))score+=other.width()*other.height()*(c.bit<0?.18f:.075f);
            }
            if(score<best){best=score;px=x;py=y;}
        }
        tip.at=at.centerX()-px;tip.bottom=py+height<=at.top;tip.top=py>=at.bottom;surface.setPadding(app.dp(6),app.dp(tip.top?10:5),app.dp(6),app.dp(tip.bottom?10:5));
        try{popup.showAtLocation(pad,Gravity.TOP|Gravity.LEFT,origin[0]+px,origin[1]+py);return true;}
        catch(WindowManager.BadTokenException e){return false;}
    }
    void dismiss(){popup.dismiss();}
    private LinearLayout row(int h){
        LinearLayout r=new LinearLayout(app);r.setGravity(Gravity.CENTER_VERTICAL);
        content.addView(r,new LinearLayout.LayoutParams(-1,app.dp(h)));return r;
    }
    private void add(LinearLayout row,View v,float w){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-1,w);
        p.setMargins(app.dp(2),app.dp(2),app.dp(2),app.dp(2));row.addView(v,p);
    }
    private Button button(String title,View.OnClickListener click){
        Button b=app.button(title,click);b.setTextSize(9);b.setMinWidth(0);b.setMinHeight(0);b.setPadding(0,0,0,0);
        b.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);return b;
    }
    private TextView text(String title,int sp){
        TextView v=app.label(title,sp);v.setSingleLine();v.setGravity(Gravity.CENTER);v.setTypeface(Typeface.MONOSPACE);return v;
    }
    private interface Changed{boolean set(int n);}
    private void step(LinearLayout row,String label,int value,int step,String suffix,Changed setter){
        add(row,text(label,10),1.35f);
        Button minus=button("-",v->{if(setter.set(value-step))render();});
        minus.setContentDescription("Decrease "+label);add(row,minus,.65f);
        add(row,text(value+suffix,11),1f);
        Button plus=button("+",v->{if(setter.set(value+step))render();});
        plus.setContentDescription("Increase "+label);add(row,plus,.65f);
    }
    private void render(){
        tabs.removeAllViews();content.removeAllViews();
        for(int i=0;i<tabNames.length;i++){
            final int k=i;Button b=button(tabNames[i],v->{tab=k;render();});app.styleButton(b,tab==i);add(tabs,b,1f);
        }
        Button x=button("×",v->dismiss());x.setContentDescription("Close button editor");add(tabs,x,.55f);
        if(tab==0){
            LinearLayout styles=row(34);
            final String[] names={"Paddle","Hex","Pill","Rect"};
            final int[] ids={3,4,2,1};
            for(int i=0;i<ids.length;i++){final int shape=ids[i];ShapeTile t=new ShapeTile(app,shape,names[i],button.shape==shape);
                t.setOnClickListener(v->{button.shape=shape;pad.commit();render();});add(styles,t,1f);}
            LinearLayout angle=row(33);
            step(angle,"Angle",button.rotation,15,"°",n->pad.editGeometry(button,button.x,button.y,button.w,button.h,PadView.normAngle(n)));
            Button flip=button(button.flip?"Flip: on":"Flip",v->{button.flip=!button.flip;pad.commit();render();});add(angle,flip,1.1f);
        }else if(tab==1){
            step(row(34),"Width",Math.round(button.w*100),1,"%",n->pad.editGeometry(button,button.x,button.y,n/100f,button.h,button.rotation));
            step(row(34),"Height",Math.round(button.h*100),2,"%",n->pad.editGeometry(button,button.x,button.y,button.w,n/100f,button.rotation));
        }else if(tab==2){
            step(row(34),"X",Math.round(button.x*100),1,"%",n->pad.editGeometry(button,n/100f,button.y,button.w,button.h,button.rotation));
            step(row(34),"Y",Math.round(button.y*100),1,"%",n->pad.editGeometry(button,button.x,n/100f,button.w,button.h,button.rotation));
        }else{
            LinearLayout mapping=row(33);add(mapping,text(PadView.mappingName(button.bit),10),1.5f);
            add(mapping,button("Remap",v->{dismiss();pad.customize(button);}),1f);
            LinearLayout actions=row(33);
            add(actions,button("Rename",v->{dismiss();pad.customize(button);}),1f);
            if(button.bit>0)add(actions,button("Colour",v->{dismiss();ButtonColors.pick(app,pad,button);}),1f);
            add(actions,button("Done",v->dismiss()),1f);
        }
    }

    private final StudioFrame tip=new StudioFrame();
    final class StudioFrame extends android.graphics.drawable.Drawable{
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);final RectF bounds=new RectF();final Path body=new Path(),triangle=new Path();
        float at;boolean top,bottom;
        @Override public void draw(Canvas c){
            float d=app.getResources().getDisplayMetrics().density;
            bounds.set(getBounds());bounds.inset(d,d);
            float tail=d*6;if(top)bounds.top+=tail;if(bottom)bounds.bottom-=tail;
            float x=Math.max(bounds.left+d*17,Math.min(bounds.right-d*17,at));
            body.reset();body.addRoundRect(bounds,d*11,d*11,Path.Direction.CW);
            if(top||bottom){
                float y=top?bounds.top:bounds.bottom;
                triangle.reset();triangle.moveTo(x-d*8,y+(bottom?-d:d));triangle.lineTo(x+d*8,y+(bottom?-d:d));
                triangle.lineTo(x,y+(bottom?tail:-tail));triangle.close();body.op(triangle,Path.Op.UNION);
            }
            Neon.glass(c,p,body,bounds,Neon.ELECTRIC,true,d);
        }
        @Override public void setAlpha(int a){}
        @Override public void setColorFilter(ColorFilter f){}
        @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    }

    static final class ShapeTile extends View {
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);final Path path=new Path();final RectF box=new RectF();
        final MainActivity app;final int id;final String label;final boolean selected;
        ShapeTile(MainActivity a,int id,String name,boolean chosen){super(a);app=a;this.id=id;label=name;selected=chosen;
            setBackground(a.box(chosen?0xff12404b:0xff102630,6,chosen?MainActivity.CYAN:0xff2b5865));
            setContentDescription(name+" shape"+(chosen?", selected":""));setFocusable(true);
        }
        @Override protected void onDraw(Canvas c){
            super.onDraw(c);float w=getWidth(),h=getHeight();box.set(w*.32f,h*.15f,w*.68f,h*.49f);
            PadView.buildShape(path,box,id,false,app.dp(2));p.setColor(MainActivity.CYAN);p.setStrokeWidth(app.dp(1));p.setStyle(Paint.Style.STROKE);c.drawPath(path,p);
            p.setStyle(Paint.Style.FILL);p.setTextSize(app.dp(8));p.setTypeface(PadView.CAPTION);p.setTextAlign(Paint.Align.CENTER);p.setColor(MainActivity.TEXT);c.drawText(label,w/2,h*.82f,p);
        }
    }
}
