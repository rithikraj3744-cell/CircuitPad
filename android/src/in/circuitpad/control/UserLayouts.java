package in.circuitpad.control;

import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.text.InputFilter;
import android.widget.EditText;
import java.util.ArrayList;
import java.util.Collections;
import java.util.UUID;

final class UserLayouts {
    final PadView pad;
    final MainActivity app;
    UserLayouts(PadView pad){this.pad=pad;app=pad.app;}
    static String jsonKey(String base,String id){return id.isEmpty()?base:base+"_user_layout_json_"+id;}
    private static String prefix(String base){return base+"_user_layout_name_";}
    static String activeKey(String base){return base+"_user_layout_selected";}
    private String base(){return app.baseLayoutKey(app.profile);}
    private SharedPreferences prefs(){return app.prefs;}
    String active(String b){return active(prefs(),b);}
    static String active(SharedPreferences prefs,String b){
        migrate(prefs,b);
        String id=prefs.getString(activeKey(b),"");
        return prefs.contains(prefix(b)+id)?id:"";
    }
    String key(){String b=base();return jsonKey(b,active(b));}
    static void migrate(SharedPreferences prefs,String b){
        String mark=b+"_user_layout_migrated_v1";
        if(prefs.getBoolean(mark,false))return;
        SharedPreferences.Editor e=prefs.edit();
        int previous=prefs.getInt(b+"_template_selection",0);
        for(int i=1;i<=6;i++){
            String old=prefs.getString(b+"_template_"+i,"");
            if(old.isEmpty())continue;
            String id="old-"+i;
            e.putString(prefix(b)+id,"Recovered layout "+i).putString(jsonKey(b,id),old);
            if(i==previous)e.putString(activeKey(b),id);
        }
        e.putBoolean(mark,true).apply();
    }
    void reset(){prefs().edit().remove(key()).apply();app.clear();pad.load();pad.save();app.toast("Layout reset");}
    private void select(String b,String id){
        if(!b.equals(base()))return;
        app.clear();prefs().edit().putString(activeKey(b),id).apply();pad.load();
    }
    private void later(Runnable r){app.getWindow().getDecorView().post(r);}
    void choose(){
        String b=base(), current=active(b),prefix=prefix(b);
        ArrayList<String> ids=new ArrayList<>();
        for(String k:prefs().getAll().keySet())if(k.startsWith(prefix))ids.add(k.substring(prefix.length()));
        Collections.sort(ids,(a,c)->name(b,a).compareToIgnoreCase(name(b,c)));
        ids.add(0,"");
        String[] rows=new String[ids.size()+2];
        rows[0]="+ New layout from current";
        rows[1]="+ New from cockpit starter";
        for(int i=0;i<ids.size();i++){
            String id=ids.get(i); rows[i+2]=name(b,id)+(id.equals(current)?"  (active)":"");
        }
        app.show(new AlertDialog.Builder(app).setTitle("My layouts").setItems(rows,(d,i)->{
            if(i==0){later(()->ask(b,null,"",null));return;}
            if(i==1){later(()->ask(b,null,CockpitStyles.NAMES[app.cockpitIndex()]+" starter",null,true));return;}
            String id=ids.get(i-2);
            if(id.isEmpty()){later(()->select(b,id));return;}
            later(()->manage(b,id));
        }).setNegativeButton("Close",null).create());
    }
    private String name(String b,String id){return id.isEmpty()?"Default layout":prefs().getString(prefix(b)+id,"Saved layout");}
    private void manage(String b,String id){
        String n=name(b,id);
        app.show(new AlertDialog.Builder(app).setTitle(n)
            .setItems(new String[]{"Use layout","Rename","Duplicate","Delete"},(d,i)->later(()->{
                if(i==0)select(b,id);
                if(i==1)ask(b,id,n,null);
                if(i==2)ask(b,null,n+" copy",id);
                if(i==3)app.show(new AlertDialog.Builder(app).setTitle("Delete "+n+"?")
                    .setMessage("This removes only this saved layout.").setNegativeButton("Cancel",null)
                    .setPositiveButton("Delete",(dd,v)->{
                        String current=active(b);
                        SharedPreferences.Editor e=prefs().edit().remove(prefix(b)+id).remove(jsonKey(b,id));
                        if(id.equals(current))e.remove(activeKey(b));
                        e.apply();
                        if(id.equals(current)){app.clear();pad.load();}
                    }).create());
            })).setNegativeButton("Cancel",null).create());
    }
    private void ask(String b,String existing,String text,String duplicate){ask(b,existing,text,duplicate,false);}
    private void ask(String b,String existing,String text,String duplicate,boolean starter){
        EditText input=new EditText(app);input.setSingleLine(true);input.setHint("Layout name");
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(32)});input.setText(text);
        AlertDialog dlg=new AlertDialog.Builder(app).setTitle(existing==null?"Name your layout":"Rename layout")
            .setView(input).setPositiveButton("Save",null).setNegativeButton("Cancel",null).create();
        app.show(dlg);
        dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            String n=input.getText().toString().trim();
            if(n.isEmpty()){input.setError("Enter a layout name");return;}
            try{
                SharedPreferences.Editor e=prefs().edit();
                String id=existing==null?UUID.randomUUID().toString():existing;
                if(existing==null){
                    if(starter){if(!b.equals(base()))return;app.clear();pad.loadStarter();}
                    String data;
                    try{data=duplicate==null?pad.layout():prefs().getString(jsonKey(b,duplicate),"");}
                    finally{if(starter)pad.load();}
                    e.putString(jsonKey(b,id),data);
                }
                e.putString(prefix(b)+id,n).apply();
                dlg.dismiss();
                if(duplicate==null&&existing==null)select(b,id);else later(this::choose);
            }catch(org.json.JSONException err){app.toast("Could not save layout");}
        });
    }
}

