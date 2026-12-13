package in.circuitpad.control;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.*;
import java.io.InputStream;
import java.util.Locale;

final class CarbonFace {

    private final TelemetryPlacement placement=new TelemetryPlacement(),editStart=new TelemetryPlacement();
    private final RectF outline=new RectF();
    private int fields=TelemetryVisibility.COCKPIT,editPointer=-1;
    private boolean panelSelected,resizing,changed;
    private float startX,startY;

    private final TelemetryItems items=new TelemetryItems();
    private final TelemetryAppearance appearance=new TelemetryAppearance();
    private boolean tapToStyle;
    private final RectF itemRect=new RectF();
    private CarbonBackground background;
    private final CockpitStyles style=new CockpitStyles();
    private int hiddenLabels;
    private String styleKey(String original){
        int id=context.cockpitIndex();return id<=1?original:CockpitStyles.prefix(id)+original;
    }
    void reloadCockpit(){
        clearEdit();int id=context.cockpitIndex();
        background=new CarbonBackground(context,id<=1?"carbon-background.jpg":"cockpit-"+id+"-background.jpg");
        loadPlacement();loadItems();loadAppearance();
    }
    private boolean labelHidden(int id){return (hiddenLabels&(1<<id))!=0;}
    private void rememberLabels(){pref.edit().putInt(styleKey("carbon_hidden_labels"),hiddenLabels).apply();}
    private final BadgeLatch badgeLatch;
    void sampleY(boolean enabled,boolean down){
        if(badgeLatch.onInput(enabled,down))pref.edit().putBoolean("carbon_badge_light_latched",badgeLatch.isLit()).apply();
    }
    Bitmap readBackground(android.net.Uri picked)throws java.io.IOException{return background.read(picked);}
    void saveBackground(Bitmap bmp)throws java.io.IOException{background.save(bmp);}
    void clearBackground(){background.clear();}
    private final float[] oldItem=new float[4];
    private int chosen=-1;
    private void itemBounds(int id,RectF panel,RectF dest){
        float[] v=items.positions[id];float w=panel.width(),h=panel.height();
        dest.set(panel.left+w*v[0],panel.top+h*v[1],panel.left+w*(v[0]+v[2]),panel.top+h*(v[1]+v[3]));
    }
    private void loadItems(){
        CockpitStyles.instrumentDefaults(context.cockpitIndex(),items);
        for(int k=0;k<TelemetryItems.LABEL.length;k++){
            float[] v=items.positions[k].clone();
            for(int j=0;j<4;j++)v[j]=pref.getFloat(styleKey("carbon_widget_"+k+"_"+j),v[j]);
            items.set(k,v);
        }
    }
    private void saveItems(){
        SharedPreferences.Editor writer=pref.edit();
        for(int k=0;k<TelemetryItems.LABEL.length;k++)
            for(int j=0;j<4;j++)writer.putFloat(styleKey("carbon_widget_"+k+"_"+j),items.positions[k][j]);
        writer.apply();
    }
    private void rollbackEdit(){
        if(chosen>=0)items.set(chosen,oldItem);
        else placement.set(editStart.x,editStart.y,editStart.w,editStart.h);
    }
    void clearEdit(){if(editPointer>=0)rollbackEdit();editPointer=-1;panelSelected=false;chosen=-1;}

    void loadPlacement(){
        fields=pref.getInt(styleKey("carbon_telemetry_elements"),
            TelemetryVisibility.migrateCarbon(pref.getInt(styleKey("carbon_telemetry_fields"),31)))&TelemetryVisibility.COCKPIT;
        hiddenLabels=pref.getInt(styleKey("carbon_hidden_labels"),0);
        float[] b=CockpitStyles.panel(context.cockpitIndex());
        placement.set(pref.getFloat(styleKey("carbon_telemetry_x"),b[0]),pref.getFloat(styleKey("carbon_telemetry_y"),b[1]),
            pref.getFloat(styleKey("carbon_telemetry_width"),b[2]),pref.getFloat(styleKey("carbon_telemetry_height"),b[3]));
    }
    private void rememberPanel(){
        pref.edit().putFloat(styleKey("carbon_telemetry_x"),placement.x).putFloat(styleKey("carbon_telemetry_y"),placement.y)
            .putFloat(styleKey("carbon_telemetry_width"),placement.w).putFloat(styleKey("carbon_telemetry_height"),placement.h)
            .apply();
    }
    void customizeTelemetryItem(final Runnable redraw){
        String[] labels=new String[TelemetryItems.LABEL.length];
        for(int k=0;k<labels.length;k++)labels[k]=TelemetryItems.LABEL[k]+
            (appearance.labels[k].isEmpty()?"":"  /  "+appearance.labels[k]);
        context.show(new AlertDialog.Builder(context).setTitle("Customize telemetry item")
            .setItems(labels,(d,k)->context.getWindow().getDecorView().post(()->editItemAppearance(k,redraw)))
            .setNegativeButton("Cancel",null).create());
    }
    private void loadAppearance(){
        for(int k=0;k<TelemetryItems.LABEL.length;k++)appearance.set(k,pref.getString(styleKey("carbon_widget_name_"+k),""),pref.getInt(styleKey("carbon_widget_ink_"+k),0));
    }
    private void saveAppearance(int k){
        pref.edit().putString(styleKey("carbon_widget_name_"+k),appearance.labels[k])
            .putInt(styleKey("carbon_widget_ink_"+k),appearance.colors[k]).apply();
    }
    private void editItemAppearance(final int id,final Runnable redraw){
        android.widget.LinearLayout box=new android.widget.LinearLayout(context);
        box.setOrientation(android.widget.LinearLayout.VERTICAL);
        box.setPadding(context.dp(20),context.dp(6),context.dp(20),0);
        android.widget.EditText label=new android.widget.EditText(context),hex=new android.widget.EditText(context);
        android.widget.TextView labelTitle=context.label("Display label",12);box.addView(labelTitle);
        label.setSingleLine(true);label.setHint("Enter a new label");
        final String existingName=appearance.labels[id];
        android.widget.CheckBox defaultLabel=new android.widget.CheckBox(context);
        defaultLabel.setText("Use default label");
        defaultLabel.setOnCheckedChangeListener((b,checked)->label.setEnabled(!checked));
        label.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(24)});box.addView(label);
        if(!existingName.isEmpty())box.addView(context.label("Current: "+existingName,12));
        box.addView(defaultLabel);
        final android.widget.CheckBox hideLabel=new android.widget.CheckBox(context);
        hideLabel.setText("Hide label (keep value)");hideLabel.setChecked(labelHidden(id));
        box.addView(hideLabel);
        box.addView(context.label("Choose a color, or enter #RRGGBB below",12));
        final String[] names={"Choose a preset","Default","White","Cyan","Lime","Gold","Coral","Pink","Violet","Ice blue"};
        final String[] colors={"","","#EFF9FF","#5DFFED","#A6FF5F","#F7C64A","#FF7750","#FF75BB","#A897FF","#69AEFF"};
        android.widget.Spinner swatches=new android.widget.Spinner(context);
        swatches.setAdapter(new android.widget.ArrayAdapter<>(context,android.R.layout.simple_spinner_dropdown_item,names));
        box.addView(swatches);
        hex.setSingleLine(true);hex.setText(TelemetryAppearance.format(appearance.colors[id]));
        hex.setHint("Default color");hex.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(7)});
        hex.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        box.addView(hex);
        swatches.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){
            public void onNothingSelected(android.widget.AdapterView<?> parent){}
            public void onItemSelected(android.widget.AdapterView<?> parent,android.view.View view,int value,long row){
                if(value>0)hex.setText(colors[value]);
            }
        });
        box.addView(context.label(id==TelemetryItems.BADGE?"Color affects only the logo backlight.":"Leave the name blank to keep it. Clear the color to use the default.",12));
        AlertDialog dialog=new AlertDialog.Builder(context).setTitle(TelemetryItems.LABEL[id]+" style").setView(box)
            .setPositiveButton("Save",null).setNegativeButton("Cancel",null)
            .setNeutralButton("Reset style",(d,i)->{appearance.reset(id);hiddenLabels&=~(1<<id);rememberLabels();saveAppearance(id);redraw.run();}).create();
        context.show(dialog);
        dialog.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            try{
                int color=TelemetryAppearance.parse(hex.getText().toString());

                String name=TelemetryAppearance.resolveLabel(existingName,label.getText().toString(),defaultLabel.isChecked());
                appearance.set(id,name,color);saveAppearance(id);if(hideLabel.isChecked())hiddenLabels|=1<<id;else hiddenLabels&=~(1<<id);rememberLabels();redraw.run();dialog.dismiss();
            }catch(IllegalArgumentException e){hex.setError(e.getMessage());}
        });
    }
    void customizeElements(final Runnable redraw){
        context.chooseTelemetryVisibility(TelemetryVisibility.COCKPIT,fields,mask->{
            fields=mask;
            pref.edit().putInt(styleKey("carbon_telemetry_elements"),fields).apply();
            redraw.run();
        });
    }
    private boolean visible(int id){return TelemetryVisibility.visible(fields,id);}
    void customizePanel(final Runnable redraw){
        final int[] ids={TelemetryItems.RPM,TelemetryItems.GEAR,TelemetryItems.SPEED};
        final boolean[] checked={!labelHidden(ids[0]),!labelHidden(ids[1]),!labelHidden(ids[2])};
        context.show(new AlertDialog.Builder(context).setTitle("Telemetry labels")
            .setMultiChoiceItems(new String[]{"RPM label","Gear label","Speed label (KM/H)"},checked,(dialog,index,value)->checked[index]=value)
            .setPositiveButton("Save",(d,i)->{
                for(int k=0;k<ids.length;k++){
                    int bit=1<<ids[k]; if(checked[k])hiddenLabels&=~bit;else hiddenLabels|=bit;
                }
                rememberLabels();redraw.run();
            }).setNeutralButton("Reset panel",(d,i)->{
                float[] box=CockpitStyles.panel(context.cockpitIndex());placement.set(box[0],box[1],box[2],box[3]);
                fields=TelemetryVisibility.COCKPIT;
                pref.edit().putInt(styleKey("carbon_telemetry_elements"),fields).apply();
                hiddenLabels=0;rememberLabels();CockpitStyles.instrumentDefaults(context.cockpitIndex(),items);
                chosen=-1;panelSelected=false;saveItems();rememberPanel();redraw.run();
            }).setNegativeButton("Cancel",null).create());
    }

    void readEditor(org.json.JSONObject out)throws org.json.JSONException{
        org.json.JSONArray widgets=new org.json.JSONArray();
        for(int id=0;id<TelemetryVisibility.NAMES.length;id++){
            if(!TelemetryVisibility.visible(TelemetryVisibility.COCKPIT,id))continue;
            org.json.JSONObject row=new org.json.JSONObject().put("id",id).put("name",TelemetryVisibility.NAMES[id]).put("on",visible(id));
            if(id<TelemetryItems.LABEL.length){
                float[] r=items.positions[id];
                row.put("rect",UsbPhoneEditor.geometry(r[0],r[1],r[2],r[3]))
                    .put("label",appearance.labels[id]).put("color",TelemetryAppearance.format(appearance.colors[id]))
                    .put("labelOn",!labelHidden(id));
            }
            widgets.put(row);
        }
        out.put("widgets",widgets).put("panel",UsbPhoneEditor.geometry(placement.x,placement.y,placement.w,placement.h));
    }
    void applyEditorWidget(org.json.JSONObject patch)throws org.json.JSONException{
        int id=UsbPhoneEditor.number(patch,"id",0,TelemetryVisibility.STATUS);
        int newFields=patch.getBoolean("on")?fields|(1<<id):fields&~(1<<id);
        if(id<TelemetryItems.LABEL.length){
            org.json.JSONObject rect=patch.getJSONObject("rect");
            float[] coords=new float[]{UsbPhoneEditor.fraction(rect,"x"),UsbPhoneEditor.fraction(rect,"y"),UsbPhoneEditor.fraction(rect,"w"),UsbPhoneEditor.fraction(rect,"h")};
            String label=patch.getString("label");
            int tint=TelemetryAppearance.parse(patch.getString("color"));
            boolean labelOn=patch.getBoolean("labelOn");
            items.set(id,coords);appearance.set(id,label,tint);
            hiddenLabels=labelOn?hiddenLabels&~(1<<id):hiddenLabels|(1<<id);
            saveItems();saveAppearance(id);rememberLabels();
        }
        fields=newFields;
        pref.edit().putInt(styleKey("carbon_telemetry_elements"),fields).apply();
    }
    void applyEditorPanel(org.json.JSONObject rect)throws org.json.JSONException{
        placement.set(UsbPhoneEditor.fraction(rect,"x"),UsbPhoneEditor.fraction(rect,"y"),
            UsbPhoneEditor.fraction(rect,"w"),UsbPhoneEditor.fraction(rect,"h"));
        rememberPanel();
    }
    private void outline(float w,float h){outline.set(placement.x*w,placement.y*h,(placement.x+placement.w)*w,(placement.y+placement.h)*h);}

    boolean editPanel(android.view.MotionEvent e,PadView view){
        final int kind=e.getActionMasked(),idx=e.getActionIndex();
        final float w=view.getWidth(),h=view.getHeight();final int id=e.getPointerId(idx);
        if(w<=0||h<=0)return false;
        if(kind==android.view.MotionEvent.ACTION_DOWN){
            final float x=e.getX(idx),y=e.getY(idx),tol=context.dp(14);
            outline(w,h);
            RectF target=outline;
            if(chosen>=0){itemBounds(chosen,outline,itemRect);target=itemRect;}
            final boolean handle=panelSelected&&Math.abs(x-target.right)<=tol&&Math.abs(y-target.bottom)<=tol;
            if(!handle&&(!outline.contains(x,y)||view.at(x,y)!=null)){
                panelSelected=false;chosen=-1;return false;
            }
            final int before=chosen;
            if(!handle){
                chosen=-1;
                for(int k=TelemetryItems.LABEL.length-1;k>=0;k--){
                    itemBounds(k,outline,itemRect);if(itemRect.contains(x,y)){chosen=k;break;}
                }
            }
            tapToStyle=panelSelected&&before==chosen&&chosen>=0&&!handle;
            panelSelected=true;resizing=handle;changed=false;editPointer=id;
            startX=x;startY=y;editStart.set(placement.x,placement.y,placement.w,placement.h);
            if(chosen>=0)System.arraycopy(items.positions[chosen],0,oldItem,0,4);
            view.selected=null;view.closeStudio();
        }else if(editPointer<0)return false;
        else if(kind==android.view.MotionEvent.ACTION_MOVE){
            final int k=e.findPointerIndex(editPointer);
            if(k>=0){
                float dx=e.getX(k)-startX,dy=e.getY(k)-startY;
                if(changed||Math.abs(dx)>=context.dp(4)||Math.abs(dy)>=context.dp(4)){
                    changed=true;
                    if(chosen>=0)items.drag(chosen,oldItem,dx/(w*placement.w),dy/(h*placement.h),resizing);
                    else placement.drag(editStart,dx/w,dy/h,resizing,context.snapLayout());
                }
            }
        }else if(kind==android.view.MotionEvent.ACTION_CANCEL){
            rollbackEdit();editPointer=-1;
        }else if((kind==android.view.MotionEvent.ACTION_UP||kind==android.view.MotionEvent.ACTION_POINTER_UP)&&id==editPointer){
            editPointer=-1;
            if(changed){if(chosen>=0)saveItems();else rememberPanel();}
            else if(chosen<0&&!resizing)customizePanel(view::invalidate);
            else if(tapToStyle){int item=chosen;view.post(()->editItemAppearance(item,view::invalidate));}
        }
        view.invalidate();return true;
    }
    void drawEdit(Canvas c,float w,float h){
        outline(w,h);
        color(0xa15df3ff);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(context.dp(1));
        p.setPathEffect(new DashPathEffect(new float[]{context.dp(5),context.dp(3)},0));c.drawRect(outline,p);p.setPathEffect(null);
        for(int k=0;k<TelemetryItems.LABEL.length;k++){
            itemBounds(k,outline,itemRect);
            color(k==chosen?0xff75faff:0x6766eaff);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(context.dp(k==chosen?2:1));c.drawRect(itemRect,p);
        }
        if(panelSelected){
            RectF target=outline;
            if(chosen>=0){itemBounds(chosen,outline,itemRect);target=itemRect;}
            float r=context.dp(5);
            round(c,target.right-r,target.bottom-r,target.right+r,target.bottom+r,r*.3f,0xffe9faff);
            txt(c,chosen>=0?appearance.label(chosen):"TELEMETRY",target.centerX(),
                Math.max(context.dp(12),target.top-context.dp(4)),context.dp(9),TEAL,false);
        }
    }

    private static final int MUTE=0xff92a6b1, INK=0xffeff9ff, TEAL=0xff57eef2;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF temp=new RectF(), screen=new RectF();
    private final Path path=new Path();
    private final BitmapShader weave;
    private final SharedPreferences pref;
    private final MainActivity context;
    private Bitmap badge;
    private final Typeface normal=Typeface.create("sans-serif-condensed",Typeface.BOLD);
    private final Typeface display=Typeface.create("monospace",Typeface.BOLD);
    static final float BADGE_X=.510f, BADGE_Y=.468f;


    CarbonFace(MainActivity context, SharedPreferences pref) {
        this.context=context; this.pref=pref;

        badgeLatch=new BadgeLatch(pref.getBoolean("carbon_badge_light_latched",false));
        Bitmap tex=Bitmap.createBitmap(16,16,Bitmap.Config.ARGB_8888);
        for(int y=0;y<16;y++) for(int x=0;x<16;x++){
            int shift=(y/4)%2*4;
            int cell=(x+shift)%8;
            int g=(cell<4?40:28)+(y%4==0?7:0)+(cell%4==0?6:0);
            tex.setPixel(x,y,Color.rgb(g,g+2,g+3));
        }
        weave=new BitmapShader(tex,Shader.TileMode.REPEAT,Shader.TileMode.REPEAT);
        reloadCockpit();
        setBadge(pref.getInt("cockpit_badge",pref.getString("carbonLogoTeam","").isEmpty()?-1:0),false);
    }
    void chooseTeam(final Runnable redraw){
        final int count=CockpitBadges.NAMES.length;
        String[] labels=new String[count+(badge==null?1:2)];
        labels[0]="None";
        System.arraycopy(CockpitBadges.NAMES,0,labels,1,count);
        if(badge!=null)labels[count+1]="Show selected badge";
        context.show(new AlertDialog.Builder(context).setTitle("Cockpit badge")
            .setItems(labels,(d,i)->{
                if(i==count+1)revealBadge();else setBadge(i-1,true);
                redraw.run();
            }).setNegativeButton("Cancel",null).create());
    }
    private void setBadge(int index,boolean write){
        badge=CockpitBadges.create(index);
        if(write){
            pref.edit().putInt("cockpit_badge",index).apply();
            if(badge!=null)revealBadge();
        }
    }
    private void revealBadge(){
        if(!context.carbon()){
            pref.edit().putInt("neon_telemetry_elements",context.neonTelemetryMask()|1<<TelemetryItems.BADGE).apply();
            return;
        }
        fields|=1<<TelemetryItems.BADGE;
        pref.edit().putInt(styleKey("carbon_telemetry_elements"),fields).apply();
    }
    private void color(int c){p.setShader(null);p.setStyle(Paint.Style.FILL);p.setColor(c);}
    private void round(Canvas c,float l,float t,float r,float b,float rad,int color) {
        temp.set(l,t,r,b);color(color);c.drawRoundRect(temp,rad,rad,p);
    }
    private void txt(Canvas c,String value,float x,float baseline,float size,int col,boolean mono){
        color(col);p.setTextAlign(Paint.Align.CENTER);p.setTypeface(mono?display:normal);p.setTextSize(size);c.drawText(value,x,baseline,p);
    }
    private void dot(Canvas c,float x,float y,float r,int col){color(col);c.drawCircle(x,y,r,p);}
    private void rim(Canvas c,float w,float h){
        path.reset();
        path.moveTo(w*.012f,h*.32f);
        path.cubicTo(w*.027f,h*.07f,w*.09f,h*.015f,w*.23f,h*.061f);
        path.cubicTo(w*.38f,h*.103f,w*.63f,h*.103f,w*.77f,h*.056f);
        path.cubicTo(w*.91f,h*.011f,w*.979f,h*.085f,w*.990f,h*.326f);
        path.lineTo(w*.994f,h*.84f);path.quadTo(w*.983f,h*.969f,w*.915f,h*.955f);
        path.lineTo(w*.84f,h*.878f);path.quadTo(w*.78f,h*.849f,w*.75f,h*.953f);
        path.quadTo(w*.50f,h*.997f,w*.25f,h*.953f);path.quadTo(w*.215f,h*.849f,w*.153f,h*.878f);
        path.lineTo(w*.084f,h*.955f);path.quadTo(w*.015f,h*.972f,w*.006f,h*.84f);path.close();
        color(Color.WHITE);p.setShader(weave);c.drawPath(path,p);
        p.setShader(new LinearGradient(0,0,0,h,new int[]{0x226ea8b8,0x0a000000,0xaa000000},null,Shader.TileMode.CLAMP));c.drawPath(path,p);
        color(0xff4e5960);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(h*.004f);c.drawPath(path,p);
        for(int side=0;side<2;side++){
            float x=w*(side==0?.046f:.954f);
            round(c,x-h*.055f,h*.37f,x+h*.055f,h*.882f,h*.045f,0xff111518);
            for(int i=0;i<13;i++){
                float y=h*(.42f+.032f*i);color(0xff21292d);p.setStrokeWidth(h*.004f);
                c.drawLine(x-h*.032f,y,x+h*.032f,y-h*.009f,p);
            }
        }
        float r=h*.014f;
        for(float x:new float[]{.269f,.764f})for(float y:new float[]{.103f,.591f}){
            dot(c,w*x,h*y,r,0xff5d676c);dot(c,w*x,h*y,r*.74f,0xff24292d);dot(c,w*x,h*y,r*.36f,0xff0d0f11);
        }
    }

    private void startItem(Canvas c,int id){
        itemBounds(id,screen,itemRect);
        c.save();c.clipRect(itemRect);
        c.translate(itemRect.left,itemRect.top);c.scale(itemRect.width()/100f,itemRect.height()/100f);
    }
    void draw(Canvas c,float w,float h,boolean show,boolean live,String gear,int rpm,int speed,float revFraction,float throttle,float brake){
        c.drawColor(0xff080c10);
        int cockpit=context.cockpitIndex();
        if(!background.draw(c,w,h)){if(cockpit<=1)rim(c,w,h);else style.draw(c,w,h,cockpit);}
        outline(w,h);screen.set(outline);
        round(c,screen.left-3,screen.top-3,screen.right+3,screen.bottom+3,h*.029f,cockpit<=1?0xff5a6064:CockpitStyles.accent(cockpit));
        round(c,screen.left,screen.top,screen.right,screen.bottom,h*.026f,0xff060a0e);
        c.save();c.clipRect(screen);
        if(visible(TelemetryItems.REV)){
            startItem(c,TelemetryItems.REV);
            for(int i=0;i<12;i++){
                float x=4+i*92f/11;
                int shade=appearance.color(TelemetryItems.REV,i<4?0xff66f598:i<8?0xffff7750:0xffa897ff);
                boolean on=live&&revFraction*12>=i+1;
                if(on)round(c,x-3.6f,22,x+3.6f,73,3.5f,(shade&0xffffff)|0x44000000);
                round(c,x-2.6f,31,x+2.6f,(labelHidden(TelemetryItems.REV)||appearance.labels[TelemetryItems.REV].isEmpty())?64:59,2.5f,on?shade:0xff242b30);
            }
            if(!labelHidden(TelemetryItems.REV)&&!appearance.labels[TelemetryItems.REV].isEmpty())itemLabel(c,appearance.label(TelemetryItems.REV),50,93,18,93,appearance.color(TelemetryItems.REV,MUTE));
            c.restore();
        }
        if(show){
            if(visible(TelemetryItems.RPM))metric(c,TelemetryItems.RPM,live?Integer.toString(rpm):"-",0xffff906d,false);
            if(visible(TelemetryItems.GEAR))metric(c,TelemetryItems.GEAR,live?(gear==null?"-":gear):"-",INK,true);
            if(visible(TelemetryItems.SPEED))metric(c,TelemetryItems.SPEED,live?Integer.toString(speed):"-",TEAL,false);
            if(visible(TelemetryItems.BRAKE))meter(c,TelemetryItems.BRAKE,brake,0xffff645e);
            if(visible(TelemetryItems.GAS))meter(c,TelemetryItems.GAS,throttle,0xff70ef96);
            if(visible(TelemetryVisibility.STATUS))txt(c,live?"LIVE TELEMETRY":"WAITING FOR GAME",screen.centerX(),screen.top+screen.height()*.291f,
                Math.min(screen.width()*.043f,screen.height()*.078f),live?TEAL:MUTE,false);
        }else txt(c,context.cockpitName(),screen.centerX(),screen.centerY(),Math.min(screen.width()*.08f,screen.height()*.14f),INK,false);
        if(visible(TelemetryItems.BADGE)&&badge!=null){
            itemBounds(TelemetryItems.BADGE,screen,itemRect);
            drawTeamTile(c,itemRect);
        }
        c.restore();
    }
    boolean hasTeamBadge(){return badge!=null;}
    void drawTeamTile(Canvas c,RectF itemRect){
        if(badge==null||itemRect.isEmpty())return;
        final float l=itemRect.left,t=itemRect.top,r=itemRect.right,b=itemRect.bottom,x=itemRect.centerX(),y=itemRect.centerY();
        final float radius=Math.max(1,Math.min(itemRect.width(),itemRect.height())*.18f);
        round(c,l,t,r,b,radius,0xff101921);
        if(badgeLatch.isLit()){
            int light=appearance.color(TelemetryItems.BADGE,0xff5dffed);
            int soft=appearance.color(TelemetryItems.BADGE,0xff34b8d8)&0xffffff;
            color(Color.WHITE);
            p.setShader(new RadialGradient(x,y,Math.max(1,(r-l)*.60f),
                new int[]{(light&0xffffff)|0xe6000000,soft|0x88000000,soft},null,Shader.TileMode.CLAMP));
            c.drawRoundRect(itemRect,radius,radius,p);
            color(appearance.color(TelemetryItems.BADGE,0xff73fff1));p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(Math.max(1,(b-t)*.04f));
            c.drawRoundRect(itemRect,radius,radius,p);
        }
        boolean named=!labelHidden(TelemetryItems.BADGE)&&!appearance.labels[TelemetryItems.BADGE].isEmpty();
        float scale=Math.min((r-l)*.85f/badge.getWidth(),(b-t)*(named?.55f:.82f)/badge.getHeight());
        float bw=badge.getWidth()*scale,bh=badge.getHeight()*scale;
        float badgeY=named?y-(b-t)*.14f:y;
        temp.set(x-bw/2,badgeY-bh/2,x+bw/2,badgeY+bh/2);color(Color.WHITE);c.drawBitmap(badge,null,temp,p);
        if(named)itemLabel(c,appearance.label(TelemetryItems.BADGE),x,b-(b-t)*.08f,(b-t)*.22f,(r-l)*.88f,INK);
    }
    private void itemLabel(Canvas c,String label,float x,float y,float sz,float width,int ink){
        p.setTypeface(normal);p.setTextSize(sz);
        sz*=Math.min(1,width/Math.max(1,p.measureText(label)));txt(c,label,x,y,sz,ink,false);
    }
    private void metric(Canvas c,int id,String value,int ink,boolean large){
        startItem(c,id);
        boolean hide=labelHidden(id);
        txt(c,value,50,hide?(large?77:68):(large?63:57),large?80:Math.min(49,140f/Math.max(1,value.length())),appearance.color(id,ink),true);
        String label=appearance.label(id);if(!hide)itemLabel(c,label,50,89,label.length()>6?14:20,94,appearance.color(id,MUTE));
        c.restore();
    }
    private void meter(Canvas c,int id,float value,int ink){
        startItem(c,id);
        boolean named=!labelHidden(id)&&!appearance.labels[id].isEmpty();
        for(int i=0;i<13;i++){float y=4+(12-i)*(named?5.7f:7);round(c,20,y,80,y+5,2,value*13>i?appearance.color(id,ink):0xff232b31);}
        if(named)itemLabel(c,appearance.label(id),50,94,17,94,appearance.color(id,MUTE));
        c.restore();
    }

    void switchCap(Canvas c,RectF rect,Path shape,float corner,int accent,boolean pressed,String label){
        final float u=Math.min(rect.width(),rect.height());
        final float depth=Math.max(2,u*.095f);
        RectF face=new RectF(rect.left+depth,rect.top+depth,rect.right-depth,rect.bottom-depth);
        // Black inset and circular/slotted ABS cap. Existing touch geometry stays unchanged.
        int style=context.cockpitIndex();
        color(0xff090d10);c.drawPath(shape,p);
        c.save();c.clipPath(shape);
        if(style>=2){
            int edge=CockpitStyles.accent(style);
            color((edge&0xffffff)|(pressed?0xd6000000:0x82000000));p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(2,u*(style==4?.17f:.10f)));c.drawPath(shape,p);
        }
        temp.set(face);
        p.setStyle(Paint.Style.FILL);p.setColor(Color.WHITE);
        int low=Color.rgb(Color.red(accent)/2,Color.green(accent)/2,Color.blue(accent)/2);
        int top=pressed?0xffffffff:accent,mid=accent,bottom=low;
        if(style==2){top=pressed?0xffffffff:Neon.mix(accent,0xffffe7ba,.32f);bottom=Neon.mix(low,0xff542415,.50f);}
        else if(style==3){top=pressed?0xffffffff:Neon.mix(accent,0xffefffff,.47f);bottom=Neon.mix(low,0xff1a4c60,.40f);}
        else if(style==4){top=pressed?0xffffffff:Neon.mix(accent,0xffe8dcb4,.40f);mid=Neon.mix(accent,0xffb7ad83,.28f);}
        else if(style==5){top=pressed?0xffffffff:Neon.mix(accent,0xffebdfff,.26f);bottom=Neon.mix(low,0xff332154,.45f);}
        p.setShader(new LinearGradient(0,face.top,0,face.bottom,new int[]{top,mid,bottom},null,Shader.TileMode.CLAMP));
        c.drawRoundRect(temp,Math.max(1,corner-depth),Math.max(1,corner-depth),p);
        color(pressed?0xfff5fbff:0x5cffffff);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(Math.max(1,u*.035f));
        c.drawRoundRect(temp,Math.max(1,corner-depth),Math.max(1,corner-depth),p);
        float sz=Math.min(u*.46f,face.width()/Math.max(1,label.length())*1.37f);
        txt(c,label,rect.centerX(),rect.centerY()+sz*.34f,sz,0xff070d10,false);c.restore();
    }
    void lever(Canvas cv,RectF b,float gas,float brake){
        final float x=b.centerX(),w=b.width(),h=b.height(),center=b.centerY();
        round(cv,b.left,b.top,b.right,b.bottom,w*.24f,0xff646d71);
        round(cv,b.left+w*.045f,b.top+h*.008f,b.right-w*.045f,b.bottom-h*.008f,w*.22f,0xff13191d);
        round(cv,x-w*.11f,b.top+h*.135f,x+w*.11f,b.bottom-h*.135f,w*.106f,0xff040709);
        for(int i=1;i<=7;i++){
            float d=h*(.046f*i);
            round(cv,x-w*.33f,center-d,x-w*.17f,center-d+h*.009f,w*.032f,gas*7>=i?0xff74f89b:0xff344e43);
            round(cv,x+w*.17f,center+d,x+w*.33f,center+d+h*.009f,w*.032f,brake*7>=i?0xffff746a:0xff634143);
        }
        float y=center+(brake-gas)*h*.305f;
        color(0xff080b0d);temp.set(x-w*.39f,y-h*.049f,x+w*.39f,y+h*.049f);cv.drawOval(temp,p);
        temp.inset(w*.048f,h*.007f);color(0xffe0e8ec);p.setShader(new LinearGradient(x,y-h*.039f,x,y+h*.039f,
            new int[]{0xffe9f1f5,0xff7f909a,0xff303940},null,Shader.TileMode.CLAMP));cv.drawOval(temp,p);
        txt(cv,"GAS",x,b.top+h*.072f,Math.min(w*.28f,h*.044f),0xff89f6a4,false);
        txt(cv,"BRAKE",x,b.bottom-h*.035f,Math.min(w*.247f,h*.044f),0xffff897f,false);
    }
    private void bar(Canvas c,float x,float y,float h,float value,int col){
        float unit=h*.012f;
        for(int i=0;i<13;i++){
            float yy=y+(12-i)*unit*1.16f;
            round(c,x,yy,x+h*.009f,yy+unit,h*.002f,value*13>i?col:0xff232b31);
        }
    }
}

