package in.circuitpad.control;

/** Hand-authored starter controls for each cockpit, in Carbon control order. */
final class CockpitControls {
    private static final float[][][] BUTTONS={
        {
            {0.810f,0.150f,0.092f,0.101f,4,6},
            {0.800f,0.680f,0.092f,0.101f,4,6},
            {0.800f,0.810f,0.092f,0.101f,4,6},
            {0.810f,0.310f,0.092f,0.101f,4,6},
            {0.142f,0.240f,0.066f,0.080f,1,7},
            {0.142f,0.430f,0.066f,0.080f,1,7},
            {0.084f,0.335f,0.066f,0.080f,1,7},
            {0.200f,0.335f,0.066f,0.080f,1,7},
            {0.145f,0.727f,0.220f,0.385f,0,6},
            {0.632f,0.594f,0.190f,0.100f,3,6},
            {0.384f,0.594f,0.190f,0.100f,3,6},
            {0.337f,0.750f,0.091f,0.100f,4,6},
            {0.457f,0.750f,0.091f,0.100f,4,6},
            {0.577f,0.750f,0.091f,0.100f,4,6},
            {0.697f,0.750f,0.091f,0.100f,4,6},
            {0.326f,0.916f,0.081f,0.096f,1,7},
            {0.428f,0.916f,0.081f,0.096f,1,7},
            {0.530f,0.916f,0.081f,0.096f,1,7},
            {0.632f,0.916f,0.081f,0.096f,1,7},
            {0.725f,0.917f,0.080f,0.111f,0,6}
        },{
            {0.808f,0.250f,0.075f,0.096f,1,1},
            {0.668f,0.605f,0.075f,0.096f,1,1},
            {0.831f,0.605f,0.075f,0.096f,1,1},
            {0.887f,0.250f,0.075f,0.096f,1,1},
            {0.158f,0.150f,0.055f,0.080f,2,10},
            {0.158f,0.348f,0.055f,0.080f,2,10},
            {0.102f,0.249f,0.055f,0.080f,2,10},
            {0.214f,0.249f,0.055f,0.080f,2,10},
            {0.211f,0.718f,0.155f,0.402f,0,1},
            {0.755f,0.758f,0.102f,0.168f,3,10},
            {0.381f,0.758f,0.102f,0.168f,3,10},
            {0.350f,0.588f,0.069f,0.095f,1,1},
            {0.447f,0.588f,0.069f,0.095f,1,1},
            {0.544f,0.588f,0.069f,0.095f,1,1},
            {0.755f,0.605f,0.069f,0.095f,1,1},
            {0.489f,0.912f,0.075f,0.092f,1,10},
            {0.583f,0.912f,0.075f,0.092f,1,10},
            {0.677f,0.926f,0.075f,0.092f,1,10},
            {0.784f,0.926f,0.075f,0.092f,1,10},
            {0.552f,0.774f,0.155f,0.150f,0,1}
        },{
            {0.143f,0.145f,0.079f,0.100f,2,9},
            {0.075f,0.267f,0.079f,0.100f,2,9},
            {0.143f,0.389f,0.079f,0.100f,2,9},
            {0.211f,0.267f,0.079f,0.100f,2,9},
            {0.850f,0.132f,0.065f,0.088f,2,5},
            {0.850f,0.370f,0.065f,0.088f,2,5},
            {0.784f,0.251f,0.065f,0.088f,2,5},
            {0.916f,0.251f,0.065f,0.088f,2,5},
            {0.145f,0.711f,0.235f,0.385f,0,9},
            {0.678f,0.596f,0.124f,0.108f,2,9},
            {0.351f,0.596f,0.124f,0.108f,2,9},
            {0.336f,0.772f,0.069f,0.102f,2,5},
            {0.448f,0.772f,0.069f,0.102f,2,5},
            {0.558f,0.772f,0.069f,0.102f,2,5},
            {0.668f,0.772f,0.069f,0.102f,2,5},
            {0.316f,0.919f,0.075f,0.095f,1,9},
            {0.416f,0.919f,0.075f,0.095f,1,9},
            {0.516f,0.919f,0.075f,0.095f,1,9},
            {0.616f,0.919f,0.075f,0.095f,1,9},
            {0.869f,0.557f,0.149f,0.190f,0,5}
        },{
            {0.678f,0.660f,0.101f,0.103f,4,8},
            {0.554f,0.660f,0.101f,0.103f,4,8},
            {0.554f,0.804f,0.101f,0.103f,4,8},
            {0.678f,0.804f,0.101f,0.103f,4,8},
            {0.114f,0.122f,0.059f,0.082f,4,4},
            {0.114f,0.327f,0.059f,0.082f,4,4},
            {0.057f,0.225f,0.059f,0.082f,4,4},
            {0.171f,0.225f,0.059f,0.082f,4,4},
            {0.155f,0.718f,0.248f,0.438f,0,8},
            {0.786f,0.350f,0.077f,0.265f,3,8},
            {0.245f,0.350f,0.077f,0.265f,3,8},
            {0.330f,0.630f,0.079f,0.098f,4,4},
            {0.438f,0.630f,0.079f,0.098f,4,4},
            {0.330f,0.767f,0.079f,0.098f,4,4},
            {0.438f,0.767f,0.079f,0.098f,4,4},
            {0.334f,0.917f,0.079f,0.088f,1,8},
            {0.438f,0.917f,0.079f,0.088f,1,8},
            {0.558f,0.945f,0.079f,0.088f,1,8},
            {0.685f,0.945f,0.079f,0.088f,1,8},
            {0.795f,0.742f,0.079f,0.245f,0,4}
        }
    };
    private static final float[][][] PEDALS={
        {
            {0.946f,0.720f,0.086f,0.490f},
            {0.894f,0.720f,0.084f,0.460f},
            {0.969f,0.720f,0.047f,0.460f}
        },{
            {0.934f,0.700f,0.102f,0.510f},
            {0.065f,0.690f,0.103f,0.500f},
            {0.934f,0.700f,0.102f,0.510f}
        },{
            {0.848f,0.812f,0.245f,0.220f},
            {0.800f,0.825f,0.092f,0.222f},
            {0.912f,0.825f,0.102f,0.222f}
        },{
            {0.924f,0.647f,0.114f,0.601f},
            {0.924f,0.491f,0.114f,0.268f},
            {0.924f,0.804f,0.114f,0.268f}
        }
    };
    static void apply(int style,java.util.List<PadView.Control> controls){
        if(style<2||style>5)return;
        float[][] rows=BUTTONS[style-2];
        if(controls.size()!=rows.length)throw new IllegalStateException("Cockpit base changed");
        for(int i=0;i<rows.length;i++){
            PadView.Control c=controls.get(i);float[] row=rows[i];
            c.x=row[0];c.y=row[1];c.w=row[2];c.h=row[3];c.shape=(int)row[4];c.color=(int)row[5];
            if(c.bit==4096){c.name="+ SHIFT";c.paddle=true;}
            if(c.bit==16384){c.name="- SHIFT";c.paddle=true;c.flip=true;}
        }
        // Place the existing A/X shift bindings at the new paddle positions.
        swapPose(controls.get(2),controls.get(9));
        swapPose(controls.get(1),controls.get(10));
    }
    private static void swapPose(PadView.Control a,PadView.Control b){
        float x=a.x,y=a.y,w=a.w,h=a.h;int s=a.shape,k=a.color;
        a.x=b.x;a.y=b.y;a.w=b.w;a.h=b.h;a.shape=b.shape;a.color=b.color;
        b.x=x;b.y=y;b.w=w;b.h=h;b.shape=s;b.color=k;
    }
    static PadView.Control[] pedals(int style,boolean split){
        if(style<2||style>5)return PadView.carbonPedals(split);
        float[][] a=PEDALS[style-2];
        return split?new PadView.Control[]{pedal("BRAKE",PadView.LT,a[1],3),pedal("GAS",PadView.RT,a[2],2)}
            :new PadView.Control[]{pedal("DRIVE",PadView.LEVER,a[0],0)};
    }
    private static PadView.Control pedal(String name,int bit,float[] a,int colour){
        return new PadView.Control(name,bit,a[0],a[1],a[2],a[3],colour);
    }
}
