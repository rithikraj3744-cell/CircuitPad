
package in.circuitpad.control;

import android.app.Activity;
import android.util.Base64;
import android.content.Intent;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.json.*;

/** Local USB editor protocol. Only the authorized USB receiver and a foreground app participate. */
final class UsbPhoneEditor {
    static final String ACTION="in.circuitpad.futuristic.USB_EDITOR";
    static final int LIMIT=2048;
    static boolean authorized(MainActivity a,String session){
        if(a==null||!a.playing||!a.focus||a.dialog||a.pad.edit||!a.transport.equals("USB")||
            a.link==null||!a.link.live||session==null||!session.matches("[A-F0-9]{32}"))return false;
        byte[] other=Link.decode(session);
        return a.link.pairing!=null&&MessageDigest.isEqual(other,a.link.pairing);
    }
    static JSONObject run(MainActivity a,Intent request)throws Exception{
        if(!authorized(a,request.getStringExtra("session")))
            throw new IllegalArgumentException("Open CircuitPad on the unlocked phone, finish phone editing and use USB Connect.");
        String payload=request.getStringExtra("payload");
        if(payload==null||payload.length()>LIMIT||!payload.matches("[A-Za-z0-9_-]+"))
            throw new IllegalArgumentException("Invalid editor request.");
        JSONObject command=new JSONObject(new String(Base64.decode(payload,Base64.URL_SAFE|Base64.NO_WRAP|Base64.NO_PADDING),StandardCharsets.UTF_8));
        JSONObject prior=state(a);
        String op=command.getString("op");
        if(op.equals("get"))return prior;
        if(!prior.getString("stamp").equals(command.optString("stamp")))
            throw new IllegalArgumentException("Phone settings changed. Click Refresh before applying.");
        switch(op){
            case "style":
                a.switchCockpit(number(command,"style",0,CockpitStyles.NAMES.length-1));break;
            case "control":
                control(a,command);break;
            case "telemetry":
                a.prefs.edit().putBoolean(a.dashKey(a.profile),command.getBoolean("show")).apply();
                a.showDash();break;
            case "widget":
                if(a.carbon())a.pad.carbon.applyEditorWidget(command);
                else {
                    int id=number(command,"id",0,TelemetryVisibility.NAMES.length-1),mode=TelemetryVisibility.NEON,bit=1<<id;
                    if((mode&bit)==0)throw new IllegalArgumentException("Widget is unavailable in Neon.");
                    int mask=command.getBoolean("on")?a.neonTelemetryMask()|bit:a.neonTelemetryMask()&~bit;
                    a.prefs.edit().putInt("neon_telemetry_elements",mask).apply();
                    a.cluster.update(a.link.telemetry());a.cluster.invalidate();
                }
                break;
            case "panel":
                if(!a.carbon())throw new IllegalArgumentException("Neon uses a fixed panel.");
                a.pad.carbon.applyEditorPanel(command);break;
            default: throw new IllegalArgumentException("Unknown editor request.");
        }
        a.clear();a.pad.invalidate();
        return state(a);
    }
    static int number(JSONObject o,String key,int min,int max)throws JSONException{
        int n=o.getInt(key);
        if(n<min||n>max)throw new IllegalArgumentException("Invalid "+key+".");
        return n;
    }
    static float fraction(JSONObject o,String key)throws JSONException{
        double n=o.getDouble(key);
        if(!Double.isFinite(n)||n<0||n>1)throw new IllegalArgumentException("Invalid "+key+".");
        return (float)n;
    }
    static JSONObject geometry(float x,float y,float w,float h)throws JSONException{
        return new JSONObject().put("x",x).put("y",y).put("w",w).put("h",h);
    }
    static String transfer(JSONObject value){
        return Base64.encodeToString(value.toString().getBytes(StandardCharsets.UTF_8),Base64.URL_SAFE|Base64.NO_WRAP|Base64.NO_PADDING);
    }
    static String error(String reason){
        try{return transfer(new JSONObject().put("error",reason));}catch(JSONException e){return "";}
    }
    private static JSONObject state(MainActivity a)throws Exception{
        JSONObject result=new JSONObject().put("style",a.cockpitIndex()).put("profile",a.profileName())
            .put("show",a.showCluster()).put("layout",new JSONObject(a.pad.layout())).put("aspect",a.pad.aspect());
        if(a.carbon())a.pad.carbon.readEditor(result);
        else {
            JSONArray widgets=new JSONArray();
            for(int i=0;i<TelemetryVisibility.NAMES.length;i++){
                if(TelemetryVisibility.visible(TelemetryVisibility.NEON,i))
                    widgets.put(new JSONObject().put("id",i).put("name",TelemetryVisibility.NAMES[i])
                        .put("on",TelemetryVisibility.visible(a.neonTelemetryMask(),i)));
            }
            result.put("widgets",widgets);
        }
        byte[] hash=MessageDigest.getInstance("SHA-256").digest((a.pad.userLayouts.key()+"\n"+result.toString()).getBytes(StandardCharsets.UTF_8));
        return result.put("stamp",Base64.encodeToString(hash,Base64.URL_SAFE|Base64.NO_WRAP|Base64.NO_PADDING));
    }
    private static void control(MainActivity a,JSONObject patch)throws JSONException{
        int id=number(patch,"id",0,a.pad.controls.size()-1);
        PadView.Control old=a.pad.controls.get(id);
        float x=fraction(patch,"x"),y=fraction(patch,"y"),w=fraction(patch,"w"),h=fraction(patch,"h");
        int bit=patch.getInt("bit");boolean valid=bit>=PadView.LEVER&&bit<=PadView.LEFT;
        for(int b:PadView.BIT)valid|=b==bit;
        if(!valid)throw new IllegalArgumentException("Invalid controller mapping.");
        String name=patch.getString("name").trim();
        if(name.isEmpty()||name.length()>20||name.codePoints().anyMatch(Character::isISOControl))
            throw new IllegalArgumentException("Use a label from 1 to 20 characters.");
        int colour=number(patch,"color",0,PadView.COLOR.length-1);
        PadView.Control next=new PadView.Control(name,bit,x,y,w,h,colour);
        next.rotation=bit>0?old.rotation:0;
        next.shape=number(patch,"shape",0,4);next.flip=old.flip;next.paddle=old.paddle&&bit>0;
        boolean moved=Math.abs(x-old.x)+Math.abs(y-old.y)+Math.abs(w-old.w)+Math.abs(h-old.h)>.00008f;
        if(moved){
            float hx=PadView.halfX(next,w,h,next.rotation,a.pad.aspect()),hy=PadView.halfY(next,w,h,next.rotation,a.pad.aspect());
            if(w<.04f||w>.45f||h<.08f||h>.82f||x-hx<-.0001f||x+hx>1.0001f||y-hy<-.0001f||y+hy>1.0001f)
                throw new IllegalArgumentException("This control would go outside the phone screen.");
            if(!a.pad.fits(next,old))throw new IllegalArgumentException("This position overlaps another control.");
        }
        a.clear();a.pad.controls.set(id,next);a.pad.commit();
    }
}

