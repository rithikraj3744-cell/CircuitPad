package in.circuitpad.control;

import java.util.Locale;

/** Optional overrides, separate from a widget's actual data source or saved geometry. */
final class TelemetryAppearance {
    static final int MAX_LABEL=18;
    static final String[] DEFAULT_LABEL={"REV LIGHTS","ENGINE RPM","GEAR","KM/H","BRAKE","THROTTLE","TEAM LOGO"};
    final String[] labels=new String[DEFAULT_LABEL.length];
    final int[] colors=new int[DEFAULT_LABEL.length];
    TelemetryAppearance(){reset();}
    void reset(){for(int k=0;k<labels.length;k++)reset(k);}
    void reset(int k){labels[k]="";colors[k]=0;}
    void set(int id,String name,int color){
        labels[id]=clean(name);colors[id]=color==0?0:(0xff000000|color);
    }
    String label(int id){return labels[id].isEmpty()?DEFAULT_LABEL[id]:labels[id];}
    int color(int id,int fallback){return colors[id]==0?fallback:colors[id];}
    static String resolveLabel(String existing,String entry,boolean defaultLabel){
        if(defaultLabel)return "";
        String typed=clean(entry);
        return typed.isEmpty()?clean(existing):typed;
    }
    static String clean(String name){
        if(name==null)return "";
        StringBuilder b=new StringBuilder();
        name.codePoints().filter(x->!Character.isISOControl(x)).limit(MAX_LABEL).forEach(b::appendCodePoint);
        return b.toString().trim();
    }
    static int parse(String token){
        String v=token.trim();
        if(v.isEmpty())return 0;
        if(v.startsWith("#"))v=v.substring(1);
        if(!v.matches("[0-9a-fA-F]{6}"))throw new IllegalArgumentException("Use six digits, e.g. #5DFFED");
        return 0xff000000|Integer.parseInt(v,16);
    }
    static String format(int c){return c==0?"":String.format(Locale.ROOT,"#%06X",c&0xffffff);}
}

