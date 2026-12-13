package in.circuitpad.control;
final class FutureSteeringTest {
    static void near(String name,float on,float ideal){
        if(Float.isNaN(on)||Math.abs(on-ideal)>.025f)throw new AssertionError(name+" got "+on+" expected "+ideal);
    }
    static float at(TouchSteering t,float degrees){
        double a=Math.toRadians(degrees);return t.update(100+(float)Math.cos(a)*70,100+(float)Math.sin(a)*70);
    }
    public static void main(String[] args){
        TouchSteering t=new TouchSteering(170,100,100,100,85,24);
        near("touch down neutral",at(t,0),0);
        near("clockwise normalized",at(t,32),32/65f);
        near("right lock",at(t,65),1);
        near("returns exactly neutral",at(t,0),0);
        near("left lock",at(t,-65),-1);
        float held=t.update(100,100);near("hold near pivot",held,-1);
        near("leaving pivot radius does not jump",at(t,55),-1);
        double a=Math.toRadians(179);
        TouchSteering seam=new TouchSteering(100+(float)Math.cos(a)*70,100+(float)Math.sin(a)*70,100,100,85,24);
        near("angle wrap moves right 10 degrees",at(seam,-171),10/65f);
        near("unwrap to origin remains neutral",at(seam,179),0);
        TouchSteering center=new TouchSteering(100,100,100,100,80,24);
        near("center drag begins in neutral",center.update(100,100),0);
        near("center drag follows horizontal motion",center.update(140,100),.5f);
        near("center drag reaches left lock",center.update(20,100),-1);
        TouchSteering restart=new TouchSteering(30,100,100,100,85,24);
        near("new pointer resets angular steering",restart.update(30,100),0);
        System.out.println("PASS: touch yoke clockwise and counterclockwise, both locks, exact center, angle wrap, center fallback, pointer reset.");
    }
}
