package in.circuitpad.control;
final class SteerTest {
    static float[] q(float d){double t=Math.toRadians(d)/2;return new float[]{(float)Math.cos(t),0,0,(float)Math.sin(t)};}
    static void near(String n,float v,float want){if(Math.abs(want-v)>.01)throw new AssertionError(n+" "+v+" expected "+want);}
    public static void main(String[] args){
        Steer s=new Steer();
        near("center",Steer.angle(q(30),q(30)),0);near("positive",Steer.angle(q(30),q(65)),35);
        near("negative",Steer.angle(q(25),q(-35)),-60);near("wrap",Steer.angle(q(176),q(-176)),8);
        near("positive lock",s.sample(60,40,60,.05f,0,false),1);
        near("exact neutral after lock",s.sample(1,40,60,.05f,.7f,false),0);
        near("negative lock",s.sample(-40,40,60,.05f,0,false),-1);
        near("neutral from other side",s.sample(-1,40,60,.05f,.7f,false),0);
        near("invert",s.sample(40,40,60,.05f,0,true),-1);
        for(int i=0;i<16;i++)near("deadzone jitter",s.sample(i%2==0?2.5f:1.7f,40,40,.05f,.55f,false),0);
        float pos=s.sample(12,40,40,.05f,.88f,false);if(pos<=0)throw new AssertionError("left deadzone at high smoothing");
        near("loss of sensor data",s.sample(Float.NaN,40,40,.05f,.55f,false),0);
        near("maximum steering",s.sample(135,135,135,.30f,0,false),1);
        System.out.println("PASS: centered angle, both directions, wrap, both locks, immediate neutral, inverted steering.");
    }
}