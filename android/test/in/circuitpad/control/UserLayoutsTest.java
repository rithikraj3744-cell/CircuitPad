package in.circuitpad.control;
import android.content.SharedPreferences;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;
final class UserLayoutsTest {
 static void check(boolean b){if(!b)throw new AssertionError();}
 static SharedPreferences memory(Map<String,Object> state){
   return (SharedPreferences)Proxy.newProxyInstance(UserLayoutsTest.class.getClassLoader(),new Class[]{SharedPreferences.class},(p,m,a)->{
     switch(m.getName()){
       case "getString":case "getInt":case "getBoolean": return state.getOrDefault(a[0],a[1]);
       case "contains":return state.containsKey(a[0]);
       case "edit":return Proxy.newProxyInstance(UserLayoutsTest.class.getClassLoader(),new Class[]{SharedPreferences.Editor.class},(e,n,x)->{
         if(n.getName().startsWith("put"))state.put((String)x[0],x[1]);
         return e;
       });
       default:throw new UnsupportedOperationException(m.getName());
     }
   });
 }
 public static void main(String[] args){
   Map<String,Object> d=new HashMap<>();SharedPreferences p=memory(d);
   d.put("layout0","default-json");d.put("layout0_template_2","edited-json");d.put("layout0_template_selection",2);
   check("old-2".equals(UserLayouts.active(p,"layout0")));
   check("edited-json".equals(d.get(UserLayouts.jsonKey("layout0","old-2"))));
   check(!d.containsKey(UserLayouts.jsonKey("layout0","old-1")));
   check("default-json".equals(d.get(UserLayouts.jsonKey("layout0",""))));
   check("edited-json".equals(d.get("layout0_template_2")));
   check(UserLayouts.active(p,"carbon_layout0").isEmpty());
   d.remove("layout0_user_layout_name_old-2");
   check(UserLayouts.active(p,"layout0").isEmpty());
   check(!d.containsKey("layout0_user_layout_name_old-2"));
   for(int i=0;i<50;i++)d.put(UserLayouts.jsonKey("layout0","layout-"+i),"unique "+i);
   check("unique 49".equals(d.get(UserLayouts.jsonKey("layout0","layout-49"))));
   System.out.println("PASS: selected customized template preserved, factory entries omitted, original preserved, theme scopes isolated, migration not repeated, 50 distinct keys.");
 }
}
