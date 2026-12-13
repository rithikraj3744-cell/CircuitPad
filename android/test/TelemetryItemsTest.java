package in.circuitpad.control;
public final class TelemetryItemsTest {
  static void check(boolean ok){if(!ok)throw new AssertionError();}
  static void near(float a,float b){check(Math.abs(a-b)<.0001);}
  public static void main(String... args){
    TelemetryItems t=new TelemetryItems();int i=TelemetryItems.SPEED;
    float[] old=t.positions[i].clone(),gear=t.positions[TelemetryItems.GEAR].clone();
    for(int a=0;a<t.positions.length;a++)for(int b=a+1;b<t.positions.length;b++){
      float[] p=t.positions[a],q=t.positions[b];
      check(!(p[0]<q[0]+q[2]&&q[0]<p[0]+p[2]&&p[1]<q[1]+q[3]&&q[1]<p[1]+p[3]));
    }
    t.drag(i,old,-.23f,.12f,false);near(t.positions[i][0],old[0]-.23f);near(t.positions[i][1],old[1]+.12f);
    near(t.positions[i][2],old[2]);near(t.positions[i][3],old[3]);check(java.util.Arrays.equals(gear,t.positions[TelemetryItems.GEAR]));
    t.drag(i,old,.06f,.15f,true);near(t.positions[i][0],old[0]);near(t.positions[i][1],old[1]);near(t.positions[i][2],old[2]+.06f);
    near(t.positions[i][3],old[3]+.15f);
    t.drag(i,old,10f,10f,true);near(t.positions[i][0]+t.positions[i][2],.99f);near(t.positions[i][1]+t.positions[i][3],.99f);
    t.drag(i,old,-5f,-5f,true);near(t.positions[i][2],.055f);near(t.positions[i][3],.08f);
    float[] saved=t.positions[i].clone();TelemetryItems fromSaved=new TelemetryItems();fromSaved.set(i,saved);check(java.util.Arrays.equals(saved,fromSaved.positions[i]));
    t.reset();check(java.util.Arrays.equals(old,t.positions[i]));
    System.out.println("PASS: individual move/resize, defaults, isolation, limits and restore");
  }
}
