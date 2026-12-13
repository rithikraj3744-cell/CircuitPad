package in.circuitpad.control;

/** Elements can be hidden without changing input, placement, labels or telemetry. */
final class TelemetryVisibility {
    static final int STATUS=7, FLAGS=8;
    static final int COCKPIT=(1<<8)-1;
    static final int NEON=(1<<TelemetryItems.REV)|(1<<TelemetryItems.RPM)|(1<<TelemetryItems.GEAR)|
        (1<<TelemetryItems.SPEED)|(1<<TelemetryItems.BADGE)|(1<<STATUS)|(1<<FLAGS);
    static final String[] NAMES={"Rev lights","Engine RPM","Gear","Speed","Brake meter","Throttle meter","Team logo","Game status","DRS / Aero / Overtake"};
    static boolean visible(int mask,int id){return (mask&(1<<id))!=0;}
    static int migrateCarbon(int legacy){
        // Old bits 0-3 already map to these widgets; bit 4 controlled both pedals.
        return (legacy&15)|((legacy&16)!=0?((1<<TelemetryItems.BRAKE)|(1<<TelemetryItems.GAS)):0)|
            (1<<TelemetryItems.BADGE)|(1<<STATUS);
    }
}
