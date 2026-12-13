package in.circuitpad.control;
final class TelemetryVisibilityTest {
    private static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args){
        for(int old=0;old<32;old++){
            int mask=TelemetryVisibility.migrateCarbon(old);
            check((mask&15)==(old&15));
            check(TelemetryVisibility.visible(mask,TelemetryItems.BRAKE)==((old&16)!=0));
            check(TelemetryVisibility.visible(mask,TelemetryItems.GAS)==((old&16)!=0));
            check(TelemetryVisibility.visible(mask,TelemetryItems.BADGE)&&TelemetryVisibility.visible(mask,TelemetryVisibility.STATUS));
        }
        for(int mode:new int[]{TelemetryVisibility.COCKPIT,TelemetryVisibility.NEON}){
            for(int i=0;i<TelemetryVisibility.NAMES.length;i++){
                int changed=mode&~(1<<i);
                check(!TelemetryVisibility.visible(changed,i));
                for(int k=0;k<TelemetryVisibility.NAMES.length;k++)
                    if(k!=i)check(TelemetryVisibility.visible(changed,k)==TelemetryVisibility.visible(mode,k));
            }
        }
        System.out.println("PASS telemetry visibility isolation and migration");
    }
}
