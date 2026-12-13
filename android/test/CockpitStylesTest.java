package in.circuitpad.control;
public final class CockpitStylesTest {
  private static void check(boolean ok,String reason){if(!ok)throw new AssertionError(reason);}
  public static void main(String...args){
    java.util.Set<String> keys=new java.util.HashSet<>(),layouts=new java.util.HashSet<>();
    for(int id=0;id<CockpitStyles.NAMES.length;id++){
      check(keys.add(CockpitStyles.prefix(id)),"unique cockpit storage "+id);
      final float[] p=CockpitStyles.panel(id);
      check(p[0]>=.28f&&p[1]>=.12f&&p[0]+p[2]<=.745f&&p[1]+p[3]<=.519f,"keep panel inside default clear area "+id);
      TelemetryItems widgets=new TelemetryItems();CockpitStyles.instrumentDefaults(id,widgets);
      if(id>=1)check(layouts.add(java.util.Arrays.deepToString(widgets.positions)),"distinct instrument geometry "+id);
      for(int k=0;k<widgets.positions.length;k++){
        float[] a=widgets.positions[k];check(a[0]>=0&&a[1]>=0&&a[0]+a[2]<=1&&a[1]+a[3]<=1,"widget inside panel");
        for(int j=k+1;j<widgets.positions.length;j++){
          float[] b=widgets.positions[j];check(!(a[0]<b[0]+b[2]&&b[0]<a[0]+a[2]&&a[1]<b[1]+b[3]&&b[1]<a[1]+a[3]),"overlap in style "+id+": "+k+" "+j);
        }
      }
    }
    check("carbon_".equals(CockpitStyles.prefix(1))&&CockpitStyles.prefix(0).isEmpty(),"preserve old theme keys");
    System.out.println("PASS: six independent cockpit scopes and five distinct cockpit instrument arrangements");
  }
}
