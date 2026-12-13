package in.circuitpad.control;
import android.app.*;
import android.bluetooth.*;
import android.content.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.hardware.*;
import android.hardware.input.InputManager;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;

public final class MainActivity extends Activity implements SensorEventListener, InputManager.InputDeviceListener {
    static final int BG=0xff050f16, PANEL=0xff0b1f28, LINE=0xff25505e, TEXT=0xffecfaff, SUB=0xff9fc0cb, MINT=0xffbaf355, CYAN=0xff6cefff, ROSE=0xffff7889, AMBER=0xffffc476;
    static final int CUSTOM_SLOTS=3;
    static final String[] PROFILES={"F1 Racing","Xbox Pad","Wheel","Arcade Rally","Action / Platform"};
    static final String[] PROFILE_HELP={"F1 wheel, shift and DRS labels","Twin sticks, D-pad and independent triggers","Tilt or touch wheel with a larger steering area","Rally wheel with handbrake and camera labels","Twin sticks with jump, dash and action labels"};
    final Handler h=new Handler(Looper.getMainLooper());
    final Steer steer=new Steer();
    Link link;HidLink hid;PadView pad;RaceCluster cluster;TextView status,mode,steering,brake,gas,latency,hub;View signal;Button edit,connectLabel,auxLabel;
    android.content.SharedPreferences prefs;
    SensorManager sensors; Sensor sensor;InputManager manager;
    float[] q; long sampleAt,motionAt,metricAt,sensorStart;float angle,gx,left=48,right=48,dead=.045f,filter=.55f;
    float lx,ly,rx,ry,lt,rt; int hat,keys,device=-1,profile,quiet=-1;
    boolean gyro=true,invert,playing,focus,dialog,connected;
    String addr="",code="",transport="IDLE";
    int usbFingerprint; long usbAt;
    final Runnable ticker=new Runnable(){public void run(){tick();h.postDelayed(this,16);}};
    @Override public void onCreate(Bundle b){
        super.onCreate(b);getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        prefs=getSharedPreferences("circuitpad",0);boolean firstLaunch=prefs.getAll().isEmpty();load();
        sensors=(SensorManager)getSystemService(SENSOR_SERVICE);manager=(InputManager)getSystemService(INPUT_SERVICE);
        sensor=sensors.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR);
        if(sensor==null)sensor=sensors.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(BG);
        LinearLayout bar=new LinearLayout(this);bar.setGravity(Gravity.CENTER_VERTICAL);bar.setPadding(dp(12),0,dp(10),0);
        bar.setBackground(new Neon(getResources().getDisplayMetrics().density,Neon.ELECTRIC,false,false));
        LinearLayout brand=new LinearLayout(this);boolean wide=getResources().getConfiguration().screenWidthDp>=780;
        brand.setOrientation(wide?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);brand.setGravity(Gravity.CENTER_VERTICAL);
        TextView word=label("",wide?18:14);word.setTypeface(Neon.sport(true));
        android.text.SpannableString title=new android.text.SpannableString("CIRCUITPAD");
        title.setSpan(new android.text.style.ForegroundColorSpan(CYAN),7,10,0);
        word.setText(title);word.setTextColor(TEXT);word.setLetterSpacing(-.023f);word.setSingleLine();
        brand.addView(word,new LinearLayout.LayoutParams(-2,-2));
        LinearLayout session=new LinearLayout(this);session.setGravity(Gravity.CENTER_VERTICAL);
        signal=new View(this);signal.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams mark=new LinearLayout.LayoutParams(dp(6),dp(6));mark.rightMargin=dp(5);session.addView(signal,mark);
        status=label("",10);status.setTextColor(SUB);status.setSingleLine();status.setEllipsize(android.text.TextUtils.TruncateAt.END);
        status.setTypeface(Neon.sport(false));
        session.addView(status,new LinearLayout.LayoutParams(wide?-2:0,-2,wide?0:1));
        if(wide){
            session.setBackground(box(0xff102321,20,0xff91bd40));session.setPadding(dp(7),0,dp(7),0);
            LinearLayout.LayoutParams capsule=new LinearLayout.LayoutParams(-2,dp(23));capsule.leftMargin=dp(8);brand.addView(session,capsule);
        }else brand.addView(session,new LinearLayout.LayoutParams(-1,-2));
        bar.addView(brand,new LinearLayout.LayoutParams(wide?-2:0,-1,wide?0:1));
        hub=label(cockpitName(),wide?16:10);hub.setGravity(Gravity.CENTER);hub.setSingleLine(true);
        hub.setTypeface(Neon.sport(true));hub.setTextColor(CYAN);
        hub.setBackground(new Neon(getResources().getDisplayMetrics().density,Neon.ELECTRIC,true,true));
        LinearLayout.LayoutParams cockpit=new LinearLayout.LayoutParams(0,dp(36),1);cockpit.leftMargin=dp(10);cockpit.rightMargin=dp(7);
        if(wide)bar.addView(hub,cockpit);
        auxLabel=button("Center",v->{
            if(pad.edit){pad.addButton();return;}
            if(q!=null){steer.center(q);toast("Steering centered");}else toast("No sensor sample yet");
        });
        addTool(bar,auxLabel);
        edit=button("Done",v->setEditLayout(false));styleButton(edit,true);edit.setVisibility(View.GONE);addTool(bar,edit);
        ImageButton gear=new ImageButton(this);
        gear.setImageResource(getResources().getIdentifier("cp_settings_gear","drawable",getPackageName()));
        gear.setContentDescription("Settings");gear.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        gear.setPadding(dp(8),dp(8),dp(8),dp(8));
        gear.setBackground(new RippleDrawable(ColorStateList.valueOf(0x426cefff),
            new Neon(getResources().getDisplayMetrics().density,Neon.ELECTRIC,false,false),null));
        gear.setOnClickListener(v->settings());
        LinearLayout.LayoutParams gearSlot=new LinearLayout.LayoutParams(dp(44),dp(40));gearSlot.leftMargin=dp(5);bar.addView(gear,gearSlot);
        connectLabel=button("Connect",v->connect());styleButton(connectLabel,true);addTool(bar,connectLabel);
        root.addView(bar,new LinearLayout.LayoutParams(-1,dp(46)));
        cluster=new RaceCluster(this);
        root.addView(cluster,new LinearLayout.LayoutParams(-1,dp(57)));
        showDash();
        pad=new PadView(this);root.addView(pad,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout footer=new LinearLayout(this);footer.setGravity(Gravity.CENTER_VERTICAL);footer.setPadding(dp(8),0,dp(8),0);
        footer.setBackground(box(PANEL,0,LINE));
        mode=metric(footer,SUB);steering=metric(footer,CYAN);brake=metric(footer,ROSE);gas=metric(footer,MINT);latency=metric(footer,SUB);
        root.addView(footer,new LinearLayout.LayoutParams(-1,dp(22)));
        link=new Link((message,live)->h.post(()->{
            if(!playing||!transport.equals("USB")&&!transport.equals("WI-FI"))return;
            if(!live||!connected)clear();connected=live;
            connectionStatus(live?"LINKED  /  "+transport:message,live);
        }));
        connectionStatus("OFFLINE  /  READY",false);
        setContentView(root);full();
        if(firstLaunch)root.post(()->{
            if(!isFinishing()&&!isDestroyed()&&!dialog&&!prefs.getBoolean("pc_setup_seen",false))welcomePcSetup();
        });
    }
    private void setEditLayout(boolean editing){
        if(pad.edit==editing)return;
        clear();pad.closeStudio();pad.carbon.clearEdit();pad.edit=editing;
        edit.setVisibility(editing?View.VISIBLE:View.GONE);
        hub.setText(editing?(carbon()?"EDIT COCKPIT":"BUTTON STYLE"):cockpitName());
        auxLabel.setText(editing?"+ Add":"Center");
        if(editing)toast(carbon()?"Tap a telemetry item twice to style it. Drag to move, or drag its handle to resize.":"Tap a button to customize, or drag it to move.");
        else{pad.selected=null;pad.save();}
        pad.invalidate();
    }
    private void chooseButtonColour(){
        final ArrayList<PadView.Control> buttons=new ArrayList<>();
        final ArrayList<String> names=new ArrayList<>();
        for(PadView.Control c:pad.controls)if(c.bit>0){
            buttons.add(c);names.add(buttons.size()+". "+c.name+"  /  "+PadView.mappingName(c.bit));
        }
        if(buttons.isEmpty()){toast("No buttons to colour in this layout");return;}
        show(new AlertDialog.Builder(this).setTitle("Choose a button")
            .setItems(names.toArray(new String[0]),(d,i)->h.post(()->ButtonColors.pick(this,pad,buttons.get(i))))
            .setNegativeButton("Cancel",null).create());
    }
    String profileName(){return profileName(profile);}
    String profileName(int i){return i<PROFILES.length?PROFILES[i]:prefs.getString("race_name_"+i,"Custom "+(i-PROFILES.length+1));}
    int standardProfile(){return profile<PROFILES.length?profile:Math.max(0,Math.min(PROFILES.length-1,prefs.getInt("race_base_"+profile,0)));}
    int cockpitIndex(){return CockpitStyles.valid(prefs.getInt("cockpit_style_059",prefs.getBoolean("carbon_theme_053",false)?1:0));}
    String cockpitPrefix(){return CockpitStyles.prefix(cockpitIndex());}
    String baseLayoutKey(int slot){return cockpitPrefix()+"layout"+slot;}
    String layoutKey(int slot){return baseLayoutKey(slot);}
    boolean carbon(){return cockpitIndex()!=0;}
    String pedalKey(){return cockpitPrefix()+"split_pedals"+profile;}
    int neonTelemetryMask(){return prefs.getInt("neon_telemetry_elements",TelemetryVisibility.NEON)&TelemetryVisibility.NEON;}
    void chooseTelemetryVisibility(int mode,int active,java.util.function.IntConsumer save){
        String[] names=new String[Integer.bitCount(mode)];
        int[] ids=new int[names.length];boolean[] checked=new boolean[names.length];
        for(int id=0,k=0;id<TelemetryVisibility.NAMES.length;id++){
            if(!TelemetryVisibility.visible(mode,id))continue;
            ids[k]=id;names[k]=TelemetryVisibility.NAMES[id];checked[k]=TelemetryVisibility.visible(active,id);k++;
        }
        show(new AlertDialog.Builder(this).setTitle("Visible telemetry elements")
            .setMultiChoiceItems(names,checked,(dialog,index,value)->checked[index]=value)
            .setPositiveButton("Save",(d,i)->{
                int mask=0;for(int k=0;k<ids.length;k++)if(checked[k])mask|=1<<ids[k];
                save.accept(mask);
            }).setNeutralButton("Show all",(d,i)->save.accept(mode))
            .setNegativeButton("Cancel",null).create());
    }
    void showDash(){cluster.setVisibility(!carbon()&&showCluster()?View.VISIBLE:View.GONE);}
    String cockpitName(){return CockpitStyles.NAMES[cockpitIndex()].toUpperCase(java.util.Locale.ROOT);}
    void chooseCockpit(){
        String[] rows=new String[CockpitStyles.NAMES.length];
        for(int k=0;k<rows.length;k++)rows[k]=CockpitStyles.NAMES[k]+"  /  "+CockpitStyles.DETAILS[k];
        show(new AlertDialog.Builder(this).setTitle("Cockpit style")
            .setSingleChoiceItems(rows,cockpitIndex(),(d,k)->{d.dismiss();switchCockpit(k);})
            .setNegativeButton("Cancel",null).create());
    }
    void switchCockpit(int id){
        if(cockpitIndex()==id)return;
        backgroundPickGeneration++;clear();pad.closeStudio();pad.carbon.clearEdit();
        prefs.edit().putInt("cockpit_style_059",id).apply();
        pad.carbon.reloadCockpit();pad.load();showDash();
        hub.setText(pad.edit?(carbon()?"EDIT COCKPIT":"BUTTON STYLE"):cockpitName());clear();
    }
    boolean isDriving(){int i=standardProfile();return i==0||i==2||i==3;}
    String dashKey(int slot){return cockpitPrefix()+"race_dash_"+slot;}
    boolean showCluster(){return prefs.getBoolean(dashKey(profile),carbon()||isDriving());}
    String wheelKey(int slot){return cockpitPrefix()+"race_wheel_"+slot;}
    int wheelStyle(){return Math.max(0,Math.min(2,prefs.getInt(wheelKey(profile),0)));}
    boolean splitPedals(){return prefs.getBoolean(pedalKey(),false);}
    boolean snapLayout(){return prefs.getBoolean("snap_layout",true);}
    float leverDeadzone(){return prefs.getFloat("lever_deadzone",.14f);}
    void chooseProfile(){
        ArrayList<String> rows=new ArrayList<>(); ArrayList<Integer> ids=new ArrayList<>();
        int checked=0;
        for(int i=0;i<PROFILES.length+CUSTOM_SLOTS;i++){
            if(i>=PROFILES.length&&!prefs.contains("race_name_"+i))continue;
            if(i==profile)checked=rows.size();
            rows.add(profileName(i)+"  ·  "+(i<PROFILES.length?PROFILE_HELP[i]:"Saved custom layout"));ids.add(i);
        }
        show(new AlertDialog.Builder(this).setTitle("Controller layout")
            .setSingleChoiceItems(rows.toArray(new String[0]),checked,(d,i)->{selectProfile(ids.get(i));d.dismiss();})
            .setNegativeButton("Cancel",null).create());
    }
    void selectProfile(int i){
        if(i==profile)return;
        if(pad.edit)pad.save();
        clear();profile=i;pad.load();
        showDash();save();
    }
    void saveCustomProfile(){
        LinearLayout b=new LinearLayout(this);b.setOrientation(LinearLayout.VERTICAL);b.setPadding(dp(18),0,dp(18),0);
        EditText name=new EditText(this);name.setSingleLine(true);name.setHint("Custom preset name");
        name.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(26)});
        b.addView(name);
        String[] rows=new String[CUSTOM_SLOTS];int available=0; boolean found=false;
        for(int i=0;i<CUSTOM_SLOTS;i++){
            boolean occupied=prefs.contains("race_name_"+(i+PROFILES.length));
            rows[i]="Slot "+(i+1)+(occupied?" · Replace "+profileName(i+PROFILES.length):" · Empty");
            if(!found&&!occupied){available=i;found=true;}
        }
        Spinner slot=new Spinner(this);slot.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,rows));slot.setSelection(available);b.addView(slot);
        AlertDialog d=new AlertDialog.Builder(this).setTitle("Save current layout as a custom preset").setView(b)
            .setPositiveButton("Save to slot",null).setNegativeButton("Cancel",null).create();
        show(d);
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            String title=name.getText().toString().trim();
            if(title.isEmpty()){name.setError("Enter a name");return;}
            int next=PROFILES.length+slot.getSelectedItemPosition();
            try{
                String layout=pad.layout();
                prefs.edit().putString(baseLayoutKey(next),layout).putString("race_name_"+next,title)
                    .putInt("race_base_"+next,standardProfile()).putInt(wheelKey(next),wheelStyle())
                    .putBoolean(cockpitPrefix()+"split_pedals"+next,splitPedals()).putBoolean(dashKey(next),showCluster()).apply();
                if(next==profile){clear();pad.load();}else selectProfile(next);d.dismiss();
                toast("Custom preset saved");
            }catch(org.json.JSONException e){toast("Could not save this layout");}
        });
    }
    int dp(float d){return Math.round(d*getResources().getDisplayMetrics().density);}
    TextView label(String v,int n){TextView t=new TextView(this);t.setText(v);t.setTextSize(n);t.setTextColor(TEXT);return t;}
    GradientDrawable box(int fill,float radius,int outline){
        GradientDrawable panel=new GradientDrawable();panel.setColor(fill);panel.setCornerRadius(dp(radius));
        if(outline!=0)panel.setStroke(dp(1),outline);return panel;
    }
    void styleButton(Button b,boolean featured){
        b.setTextColor(TEXT);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(featured?0x326cefff:0x2e6cefff),
            new Neon(getResources().getDisplayMetrics().density,Neon.ELECTRIC,featured,true),null));
    }
    Button button(String v,View.OnClickListener fn){
        Button b=new Button(this);b.setText(v);b.setTextSize(11);b.setAllCaps(true);b.setSingleLine(true);
        b.setTypeface(Neon.sport(false));b.setMinimumWidth(0);b.setMinWidth(0);
        b.setMinHeight(dp(38));b.setPadding(dp(10),0,dp(10),0);styleButton(b,false);b.setOnClickListener(fn);return b;
    }
    void addTool(LinearLayout bar,Button button){
        LinearLayout.LayoutParams item=new LinearLayout.LayoutParams(-2,dp(40));item.leftMargin=dp(5);bar.addView(button,item);
    }
    TextView metric(LinearLayout row,int tint){
        TextView t=label("",10);t.setTypeface(Typeface.MONOSPACE);t.setTextColor(tint);t.setGravity(Gravity.CENTER);
        t.setSingleLine();row.addView(t,new LinearLayout.LayoutParams(0,-1,1));return t;
    }
    void connectionStatus(String text,boolean live){
        status.setText(text);status.setTextColor(live?MINT:SUB);
        signal.setBackground(box(live?MINT:transport.equals("IDLE")?0xff6b7d9a:CYAN,8,0));
        connectLabel.setText(live?"Link":"Connect");styleButton(connectLabel,!live);
    }
    void disconnect(){
        transport="IDLE";usbAt=0;clear();link.stop();stopHid();connected=false;
        connectionStatus("OFFLINE  /  READY",false);
    }
    void acceptUsb(String key){
        if(!playing||key==null||!key.matches("[A-Fa-f0-9]{32}"))return;
        long now=SystemClock.elapsedRealtime();int fingerprint=key.hashCode();
        if(transport.equals("USB")&&usbFingerprint==fingerprint&&(connected||now-usbAt<1800))return;
        clear();stopHid();connected=false;transport="USB";usbFingerprint=fingerprint;usbAt=now;
        connectionStatus("CONNECTING  /  USB",false);
        try{link.start("127.0.0.1",key,38476);}
        catch(IllegalArgumentException e){transport="IDLE";usbAt=0;connectionStatus("USB link unavailable",false);}
    }
    void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    void full(){getWindow().getDecorView().setSystemUiVisibility(5894);}
    @Override public void onWindowFocusChanged(boolean f){super.onWindowFocusChanged(f);focus=f;if(f)full();else clear();}
    @Override public void onResume(){super.onResume();playing=true;if(sensor!=null)sensors.registerListener(this,sensor,SensorManager.SENSOR_DELAY_GAME);manager.registerInputDeviceListener(this,h);UsbSetupReceiver.attach(this);h.post(ticker);}
    @Override public void onPause(){
        UsbSetupReceiver.detach(this);if(pad!=null)pad.closeStudio();playing=false;h.removeCallbacks(ticker);sensors.unregisterListener(this);
        manager.unregisterInputDeviceListener(this);q=null;sampleAt=0;disconnect();restoreQuiet();super.onPause();
    }
    @Override public void onSensorChanged(SensorEvent e){if(q==null)q=new float[4];SensorManager.getQuaternionFromVector(q,e.values);sampleAt=SystemClock.elapsedRealtime();if(sensorStart==0)sensorStart=sampleAt;if(steer.center==null&&sampleAt-sensorStart>=200)steer.center(q);}
    @Override public void onAccuracyChanged(Sensor s,int a){}
    @Override public void onInputDeviceAdded(int id){}
    @Override public void onInputDeviceChanged(int id){if(id==device)clearHardware();}
    @Override public void onInputDeviceRemoved(int id){if(id==device){clearHardware();device=-1;}}
    void clearHardware(){lx=ly=rx=ry=lt=rt=0;keys=hat=0;motionAt=0;}
    void clear(){clearHardware();steer.reset();gx=0;if(pad!=null)pad.clear();if(link!=null)link.send(Input.ZERO);if(hid!=null)hid.send(Input.ZERO);}
    void tick(){
        long now=SystemClock.elapsedRealtime();
        boolean enabled=playing&&focus&&!dialog&&!pad.edit;
        if(enabled&&isDriving()&&gyro&&q!=null&&now-sampleAt<220){angle=Steer.angle(steer.center,q);gx=steer.sample(angle,left,right,dead,filter,invert);}
        else {angle=gx=0;steer.reset();}
        boolean fresh=now-motionAt<350;
        float sx=fresh&&Math.abs(lx)>.04f?lx:gx;
        Input v=enabled?pad.input(now,sx,fresh?ly:0,fresh?rx:0,fresh?ry:0,
          (keys&65536)!=0?1:fresh?lt:0,(keys&131072)!=0?1:fresh?rt:0,(keys&65535)|(fresh?hat:0)):Input.ZERO;
        // Read Y before tap-stretching in the transmitted report so two quick taps each toggle once.
        pad.carbon.sampleY(enabled&&carbon(),pad.isMappedYHeld()||(keys&0x8000)!=0);
        link.send(v);if(hid!=null)hid.send(v);pad.drawInput=v;pad.invalidate();
        if(now-metricAt<100)return;metricAt=now;
        if(cluster.getVisibility()==View.VISIBLE)cluster.update(link.telemetry());
        mode.setText(pad.edit?"LAYOUT EDIT":isDriving()&&gyro&&sensor!=null?"GYRO  "+Math.round(angle)+"°":"TOUCH");
        steering.setText(String.format(Locale.US,"STEER %+d%%",Math.round(100f*v.lx/32767f)));
        brake.setText("BRAKE "+Math.round(100f*v.lt/255f)+"%");
        gas.setText("GAS "+Math.round(100f*v.rt/255f)+"%");
        latency.setText(connected&&!transport.equals("BT")&&link.rtt>=0?"RTT "+link.rtt+" ms":
            connected?"BT LINK":transport.equals("IDLE")?"NO LINK":"LINKING");
    }
    static int mask(int x){
        switch(x){
          case 96:return 4096;case 97:return 8192;case 99:return 16384;case 100:return 32768;
          case 102:return 256;case 103:return 512;case 104:return 65536;case 105:return 131072;
          case 106:return 64;case 107:return 128;case 108:return 16;case 109:return 32;case 110:return 1024;
          case 19:return 1;case 20:return 2;case 21:return 4;case 22:return 8;
        }return 0;
    }
    void source(int d){if(device!=d){clearHardware();device=d;}}
    @Override public boolean dispatchKeyEvent(KeyEvent e){
        int m=mask(e.getKeyCode());
        if(!playing||dialog||pad.edit||m==0||!e.isFromSource(InputDevice.SOURCE_GAMEPAD)&&!e.isFromSource(InputDevice.SOURCE_DPAD))return super.dispatchKeyEvent(e);
        source(e.getDeviceId());if(e.getAction()==0)keys|=m;else if(e.getAction()==1)keys&=~m;tick();return true;
    }
    float value(MotionEvent e,int a){
        InputDevice.MotionRange r=e.getDevice().getMotionRange(a,e.getSource());if(r==null)return 0;
        float f=e.getAxisValue(a);return Math.abs(f)<Math.max(.03f,r.getFlat())?0:PadView.clamp(f,-1,1);
    }
    @Override public boolean dispatchGenericMotionEvent(MotionEvent e){
        if(!playing||dialog||pad.edit||!e.isFromSource(InputDevice.SOURCE_JOYSTICK)||e.getDevice()==null||e.getAction()!=2)return super.dispatchGenericMotionEvent(e);
        source(e.getDeviceId());lx=value(e,0);ly=-value(e,1);
        boolean z=e.getDevice().getMotionRange(MotionEvent.AXIS_Z,e.getSource())!=null&&e.getDevice().getMotionRange(MotionEvent.AXIS_RZ,e.getSource())!=null;
        rx=value(e,z?11:12);ry=-value(e,z?14:13);
        lt=Math.max(value(e,17),value(e,23));rt=Math.max(value(e,18),value(e,22));
        float x=value(e,15),y=value(e,16);hat=(x<-.5?4:x>.5?8:0)|(y<-.5?1:y>.5?2:0);
        motionAt=SystemClock.elapsedRealtime();tick();return true;
    }

    void show(AlertDialog d){show(d,()->{});}
    void show(AlertDialog d,Runnable after){
        if(pad!=null)pad.closeStudio();dialog=true;clear();d.setOnDismissListener(x->{dialog=false;clear();full();after.run();});d.show();
        for(int id:new int[]{AlertDialog.BUTTON_POSITIVE,AlertDialog.BUTTON_NEGATIVE,AlertDialog.BUTTON_NEUTRAL}){
            Button b=d.getButton(id);if(b!=null)b.setTextColor(id==AlertDialog.BUTTON_POSITIVE?MINT:SUB);
        }
    }
    private static final String PC_DOWNLOAD_URL="https://circuitpad-rithikraj.vercel.app/#download";
    private void openPcDownload(){
        try{startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse(PC_DOWNLOAD_URL)));}
        catch(ActivityNotFoundException e){copyPcDownload();}
    }
    private void copyPcDownload(){
        android.content.ClipboardManager clip=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
        if(clip!=null){clip.setPrimaryClip(ClipData.newPlainText("CircuitPad Windows download",PC_DOWNLOAD_URL));toast("PC download link copied");}
        else toast(PC_DOWNLOAD_URL);
    }
    private void welcomePcSetup(){
        show(new AlertDialog.Builder(this).setTitle("Set up CircuitPad on your PC")
            .setMessage("Install the Windows receiver on your gaming PC. Open the download page or copy the link to send it to your PC. You can find it again under Connect.")
            .setPositiveButton("PC download page",(d,w)->openPcDownload())
            .setNeutralButton("Copy link",(d,w)->copyPcDownload())
            .setNegativeButton("Later",null).create(),
            ()->prefs.edit().putBoolean("pc_setup_seen",true).apply());
    }
    void connect(){
        LinearLayout b=new LinearLayout(this);b.setOrientation(LinearLayout.VERTICAL);b.setPadding(dp(20),dp(7),dp(20),0);
        TextView usb=label("USB  /  NO CODE",11);usb.setTextColor(MINT);usb.setLetterSpacing(.12f);b.addView(usb);
        TextView help=label("Leave CircuitPad open on Windows, plug in USB, and allow USB debugging. It connects automatically.",13);
        help.setTextColor(SUB);help.setPadding(0,dp(4),0,dp(12));b.addView(help);
        LinearLayout downloads=new LinearLayout(this);downloads.setOrientation(LinearLayout.HORIZONTAL);
        downloads.addView(button("PC download page",v->openPcDownload()),new LinearLayout.LayoutParams(0,-2,1));
        downloads.addView(button("Copy PC link",v->copyPcDownload()),new LinearLayout.LayoutParams(0,-2,1));
        b.addView(downloads);
        TextView title=label("WI-FI  /  MANUAL",11);title.setTextColor(CYAN);title.setLetterSpacing(.12f);b.addView(title);
        EditText ip=new EditText(this);ip.setSingleLine(true);ip.setText(addr);ip.setHint("PC IP (blank finds receiver)");
        EditText key=new EditText(this);key.setSingleLine(true);key.setHint("32-character pairing code");key.setText(code);
        b.addView(ip);b.addView(key);
        ScrollView scroll=new ScrollView(this);scroll.addView(b);
        AlertDialog d=new AlertDialog.Builder(this).setTitle("Connect to PC").setView(scroll)
          .setNegativeButton("Cancel",null).setNeutralButton("Disconnect",(x,w)->disconnect()).setPositiveButton("Wi-Fi Connect",null).create();
        b.addView(button("Bluetooth HID (experimental)",v->{d.dismiss();bluetooth();}));
        show(d);
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            try{String host=ip.getText().toString().trim(),k=key.getText().toString().trim();
                if(!host.isEmpty()&&!local(host))throw new IllegalArgumentException("Use the PC's private IPv4 address, or leave it blank.");
                if(!k.matches("[A-Fa-f0-9]{32}"))throw new IllegalArgumentException("Enter the 32-character code shown on the PC.");
                clear();stopHid();connected=false;transport="WI-FI";usbAt=0;connectionStatus("CONNECTING  /  WI-FI",false);
                link.start(host,k);addr=host;code=k;save();d.dismiss();
            }catch(IllegalArgumentException e){key.setError(e.getMessage());}
        });
    }
    void stopHid(){if(hid!=null){hid.stop();hid=null;}}
    void bluetooth(){
        if(Build.VERSION.SDK_INT<28){toast("Bluetooth HID needs Android 9 or later");return;}
        if(Build.VERSION.SDK_INT>=31&&checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT)!=android.content.pm.PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{android.Manifest.permission.BLUETOOTH_CONNECT},71);return;}
        BluetoothManager bm=(BluetoothManager)getSystemService(BLUETOOTH_SERVICE);BluetoothAdapter a=bm==null?null:bm.getAdapter();
        if(a==null||!a.isEnabled()){toast("Turn on Bluetooth and pair your PC in Settings first");return;}
        ArrayList<BluetoothDevice> all=new ArrayList<>(a.getBondedDevices());
        if(all.isEmpty()){toast("Pair a PC in Bluetooth Settings first");return;}
        String[] names=new String[all.size()];for(int i=0;i<names.length;i++){String n=all.get(i).getName();names[i]=n==null?"Unnamed Bluetooth device":n;}
        show(new AlertDialog.Builder(this).setTitle("Choose a paired PC • generic HID").setItems(names,(d,i)->{
            clear();transport="BT";usbAt=0;link.stop();stopHid();connected=false;connectionStatus("CONNECTING  /  BT",false);
            hid=new HidLink(this,a,all.get(i),msg->{if(!playing||!transport.equals("BT"))return;
                connected=msg.equals("Bluetooth gamepad connected");if(!connected)clear();
                connectionStatus(connected?"LINKED  /  BT":msg,connected);});hid.start();
        }).setNegativeButton("Cancel",null).create());
    }
    @Override public void onRequestPermissionsResult(int req,String[] p,int[] result){super.onRequestPermissionsResult(req,p,result);if(req==71&&result.length>0&&result[0]==0)bluetooth();}
    boolean local(String host){
        if(!host.matches("(?:[0-9]{1,3}\\.){3}[0-9]{1,3}"))return false;
        String[] p=host.split("\\.");int[] n=new int[4];
        for(int i=0;i<4;i++){n[i]=Integer.parseInt(p[i]);if(n[i]>255)return false;}
        return n[0]==10||n[0]==127||n[0]==192&&n[1]==168||n[0]==172&&n[1]>=16&&n[1]<=31||n[0]==169&&n[1]==254;
    }
    void load(){profile=Math.max(0,Math.min(PROFILES.length+CUSTOM_SLOTS-1,prefs.getInt("profile",0)));gyro=prefs.getBoolean("gyro",true);invert=prefs.getBoolean("invert",false);
        left=prefs.getFloat("left",48);right=prefs.getFloat("right",48);dead=prefs.getFloat("dead",.045f);filter=prefs.getFloat("filter",.55f);addr=prefs.getString("addr","");}
    void save(){prefs.edit().putInt("profile",profile).putBoolean("gyro",gyro).putBoolean("invert",invert).putFloat("left",left).putFloat("right",right)
        .putFloat("dead",dead).putFloat("filter",filter).putString("addr",addr).apply();}
    interface Tune{void set(int n);}
    void slider(LinearLayout b,String k,int low,int high,int val,Tune f){
        TextView l=label(k+"  "+val,12);b.addView(l);
        SeekBar bar=new SeekBar(this);bar.setMax(high-low);bar.setProgress(val-low);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}
            public void onProgressChanged(SeekBar s,int n,boolean user){l.setText(k+"  "+(n+low));f.set(n+low);}
        });b.addView(bar);
    }

    private static final String[] SETTING_SECTIONS={"Layouts","Telemetry","Controls","Appearance","Tools"};
    private static final String[] SETTING_DESC={"My layouts, profiles and the layout editor",
        "Live data, labels, numbers and display styling","Steering, pedals, wheel and shifters",
        "Cockpit styles, cockpit badges, background and button colours","Import, export and Do Not Disturb"};
    void settings(){settingsPage(-1);}
    private Button settingAction(String text,AlertDialog current,Runnable action){
        return button(text,v->{current.dismiss();h.post(action);});
    }
    private void settingsPage(int section){
        final PitSettings pit=new PitSettings(this,carbon());
        ScrollView sc=new ScrollView(this);sc.setBackground(pit.backdrop());sc.setFillViewport(true);
        LinearLayout b=new LinearLayout(this);b.setOrientation(1);b.setPadding(dp(15),dp(10),dp(15),dp(8));sc.addView(b);
        AlertDialog.Builder builder=new AlertDialog.Builder(this).setTitle(section<0?"Settings":SETTING_SECTIONS[section])
            .setView(sc).setPositiveButton("Done",null);
        if(section>=0)builder.setNegativeButton("All settings",(dialog,which)->h.post(this::settings));
        final AlertDialog d=builder.create();
        if(section<0){
            LinearLayout.LayoutParams intro=new LinearLayout.LayoutParams(-1,dp(87));intro.bottomMargin=dp(9);b.addView(pit.header(),intro);
            for(int i=0;i<SETTING_SECTIONS.length;i+=2){
                final LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.HORIZONTAL);
                for(int j=i;j<Math.min(i+2,SETTING_SECTIONS.length);j++){
                    final int index=j;
                    LinearLayout card=new LinearLayout(this);card.setOrientation(1);card.setPadding(dp(11),dp(7),dp(11),dp(8));
                    card.setBackground(new RippleDrawable(ColorStateList.valueOf(0x356cefff),box(0xff101e26,9,0xff335662),null));
                    card.setFocusable(true);card.setContentDescription(SETTING_SECTIONS[j]+". "+SETTING_DESC[j]);
                    TextView title=label(SETTING_SECTIONS[j],15);title.setTypeface(Typeface.DEFAULT,Typeface.BOLD);title.setTextColor(pit.accent);card.addView(title);
                    TextView subtitle=label(SETTING_DESC[j],11);subtitle.setTextColor(SUB);subtitle.setMaxLines(2);card.addView(subtitle);
                    card.setOnClickListener(v->{d.dismiss();h.post(()->settingsPage(index));});
                    LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(0,-1,1);cp.setMargins(dp(4),dp(4),dp(4),dp(4));row.addView(card,cp);
                }
                b.addView(row,new LinearLayout.LayoutParams(-1,dp(70)));
            }
        }else if(section==0){
            b.addView(settingAction("Controller profile: "+profileName(),d,this::chooseProfile));
            b.addView(label("Editing "+CockpitStyles.NAMES[cockpitIndex()]+" only",12));
            b.addView(settingAction("My layouts",d,pad::chooseUserLayouts));
            b.addView(settingAction(pad.edit?"Finish editing layout":"Edit layout",d,()->setEditLayout(!pad.edit)));
            b.addView(settingAction("Add a control",d,()->{if(!pad.edit)setEditLayout(true);pad.addButton();}));
            Switch snap=new Switch(this);snap.setText("Snap control positions to the grid");snap.setChecked(snapLayout());
            snap.setOnCheckedChangeListener((x,v)->prefs.edit().putBoolean("snap_layout",v).apply());b.addView(snap);
            b.addView(button("Reset this layout",v->pad.resetCurrentLayout()));
        }else if(section==1){
            Switch instruments=new Switch(this);instruments.setText("Show live speed, gear and RPM");instruments.setChecked(showCluster());
            instruments.setOnCheckedChangeListener((x,v)->{
                prefs.edit().putBoolean(dashKey(profile),v).apply();showDash();clear();
            });b.addView(instruments);
            b.addView(settingAction("Show / hide telemetry elements",d,()->{
                if(carbon())pad.carbon.customizeElements(pad::invalidate);
                else chooseTelemetryVisibility(TelemetryVisibility.NEON,neonTelemetryMask(),mask->{
                    prefs.edit().putInt("neon_telemetry_elements",mask).apply();
                    cluster.update(link.telemetry());cluster.invalidate();
                });
            }));
            if(carbon()){
                b.addView(settingAction("Show / hide metric labels",d,()->pad.carbon.customizePanel(pad::invalidate)));
                b.addView(settingAction("Telemetry item name and colour",d,()->pad.carbon.customizeTelemetryItem(pad::invalidate)));
            }
        }else if(section==2){
            if(isDriving()||carbon()){
                b.addView(label("Pedal layout",13));
                RadioGroup modes=new RadioGroup(this);
                RadioButton separate=new RadioButton(this),lever=new RadioButton(this);
                separate.setId(View.generateViewId());lever.setId(View.generateViewId());
                separate.setText("Separate Accelerator (RT) and Brake (LT)");
                lever.setText("Combined lever: slide up to gas, down to brake");
                modes.addView(separate);modes.addView(lever);modes.check(splitPedals()?separate.getId():lever.getId());
                modes.setOnCheckedChangeListener((group,id)->{
                    boolean v=id==separate.getId();String key=pedalKey();
                    if(v==splitPedals())return;
                    prefs.edit().putBoolean(key,v).apply();
                    if(!pad.setPedalMode(v)){prefs.edit().putBoolean(key,!v).apply();group.check(!v?separate.getId():lever.getId());}
                });
                b.addView(modes);
                b.addView(button("Restore pedal positions",v->{if(pad.setPedalMode(splitPedals()))toast("Pedal positions restored");}));
                slider(b,"Lever center deadzone (%)",0,30,Math.round(leverDeadzone()*100),n->prefs.edit().putFloat("lever_deadzone",n/100f).apply());
            }
            Switch g=new Switch(this);g.setText(sensor==null?"Gyro unavailable; use touch wheel":"Gyro steering");g.setChecked(gyro&&sensor!=null);
            g.setEnabled(sensor!=null);g.setOnCheckedChangeListener((x,v)->{gyro=v;save();});b.addView(g);
            Switch inv=new Switch(this);inv.setText("Invert gyro direction");inv.setChecked(invert);inv.setOnCheckedChangeListener((x,v)->{invert=v;save();});b.addView(inv);
            b.addView(label("Steering tuning affects tilt only.",12));
            slider(b,"Left lock (degrees)",15,135,Math.round(left),n->left=n);
            slider(b,"Right lock (degrees)",15,135,Math.round(right),n->right=n);
            slider(b,"Center deadzone (%)",0,30,Math.round(dead*100),n->dead=n/100f);
            slider(b,"Smoothing (%)",0,88,Math.round(filter*100),n->filter=n/100f);
            b.addView(button("Restore steering defaults",v->{left=right=48f;dead=.045f;filter=.55f;invert=false;gyro=sensor!=null;if(q!=null)steer.center(q);d.dismiss();h.post(()->settingsPage(2));}));
            if(isDriving()){
                b.addView(label("Steering wheel display",13));
                Spinner wheel=new Spinner(this);wheel.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,
                    carbon()?new String[]{"Visible touch stick","Visible touch stick (minimal)","Hidden (gyro / external controller only)"}:
                    new String[]{"Wheel with touch steering","Minimal touch steering","Hidden (gyro / external controller only)"}));
                wheel.setSelection(wheelStyle());b.addView(wheel);
                wheel.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){
                    public void onNothingSelected(AdapterView<?> parent){}
                    public void onItemSelected(AdapterView<?> parent,View view,int i,long id){if(i!=wheelStyle()){prefs.edit().putInt(wheelKey(profile),i).apply();clear();}}
                });
                b.addView(button("Restore separate shift paddles (X / A)",v->{
                    if(!pad.defaultPaddles()){toast("Move or remove controls to make room for the paddles");return;}
                    toast("Shift down: X  /  Shift up: A");
                }));
                b.addView(label("In the game, use Manual shifting and match your gear bindings. Windows must show Xbox output, not Monitor Only.",12));
            }
        }else if(section==3){
            b.addView(settingAction("Cockpit style: "+CockpitStyles.NAMES[cockpitIndex()],d,this::chooseCockpit));
            b.addView(settingAction("Button colours",d,this::chooseButtonColour));
            b.addView(settingAction("Choose cockpit badge",d,()->pad.carbon.chooseTeam(()->{pad.invalidate();cluster.invalidate();})));
            if(carbon()){
                b.addView(settingAction("Choose background image",d,this::pickCarbonBackground));
                b.addView(button("Restore original cockpit background",v->{backgroundPickGeneration++;pad.carbon.clearBackground();pad.invalidate();toast("Cockpit background restored");}));
            }
        }else if(section==4){
            b.addView(settingAction("Export layout",d,()->{Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.setType("application/json");i.putExtra(Intent.EXTRA_TITLE,"CircuitPad-layout.json");startActivityForResult(i,51);}));
            b.addView(settingAction("Import layout",d,()->{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("application/json");startActivityForResult(i,52);}));
            b.addView(settingAction("Toggle Do Not Disturb",d,this::toggleQuiet));
        }
        show(d,this::save);pit.decorate(d.getWindow());d.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(pit.second);
    }

    void toggleQuiet(){
        NotificationManager n=(NotificationManager)getSystemService(NOTIFICATION_SERVICE);
        if(quiet!=-1){restoreQuiet();toast("Do Not Disturb restored");return;}
        if(!n.isNotificationPolicyAccessGranted()){
            startActivity(new Intent(android.provider.Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS));return;
        }
        try{quiet=n.getCurrentInterruptionFilter();n.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY);toast("Priority calls only while CircuitPad is open");}catch(SecurityException e){quiet=-1;}
    }
    void restoreQuiet(){
        if(quiet==-1)return;
        try{NotificationManager n=(NotificationManager)getSystemService(NOTIFICATION_SERVICE);if(n.isNotificationPolicyAccessGranted())n.setInterruptionFilter(quiet);}catch(SecurityException ignored){}finally{quiet=-1;}
    }
    private static final int PICK_CARBON_BACKGROUND=54;
    private int backgroundPickGeneration;
    private void pickCarbonBackground(){
        Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT);
        pick.addCategory(Intent.CATEGORY_OPENABLE);pick.setType("image/*");
        try{startActivityForResult(pick,PICK_CARBON_BACKGROUND);}
        catch(android.content.ActivityNotFoundException e){toast("No image picker available");}
    }
    private void applyCarbonBackground(android.net.Uri picked){
        final int generation=++backgroundPickGeneration;
        final CarbonFace target=pad.carbon;
        new Thread(()->{
            try{
                final android.graphics.Bitmap image=target.readBackground(picked);
                h.post(()->{
                    if(isDestroyed()||generation!=backgroundPickGeneration)return;
                    try{target.saveBackground(image);pad.invalidate();toast("Cockpit background updated");}
                    catch(java.io.IOException|RuntimeException ex){toast("Couldn't save this image");}
                });
            }catch(java.io.IOException|RuntimeException ex){
                h.post(()->{if(!isDestroyed()&&generation==backgroundPickGeneration)toast("Couldn't open this image");});
            }
        },"CircuitPad background picker").start();
    }
    @Override protected void onActivityResult(int req,int result,Intent data){
        super.onActivityResult(req,result,data);if(result!=RESULT_OK||data==null||data.getData()==null)return;
        if(req==PICK_CARBON_BACKGROUND){applyCarbonBackground(data.getData());return;}
        try{
            if(req==51)try(OutputStream o=getContentResolver().openOutputStream(data.getData())){o.write(pad.layout().getBytes("UTF-8"));}
            if(req==52)try(InputStream in=getContentResolver().openInputStream(data.getData())){
                ByteArrayOutputStream b=new ByteArrayOutputStream();byte[] buf=new byte[2048];int n;
                while((n=in.read(buf))!=-1){if(b.size()+n>32768)throw new IOException("Layout too large");b.write(buf,0,n);}
                pad.parse(b.toString("UTF-8"));pad.save();clear();
            }
            toast(req==51?"Layout exported":"Layout imported");
        }catch(Exception e){toast("Could not read or write this layout");}
    }
}
