package in.circuitpad.control;

final class TelemetryAppearanceTest {
    static void check(boolean ok,String label){if(!ok)throw new AssertionError(label);}
    public static void main(String[] args){
        check(TelemetryAppearance.resolveLabel("", "", false).isEmpty(),"blank rename keeps a default label");
        check("MY RPM".equals(TelemetryAppearance.resolveLabel("MY RPM","  ",false)),"color-only edit keeps saved label");
        check("SPEED".equals(TelemetryAppearance.resolveLabel("OLD"," SPEED ",false)),"new text becomes label");
        check(TelemetryAppearance.resolveLabel("OLD","NEW",true).isEmpty(),"explicit default clears custom label");
        TelemetryAppearance style=new TelemetryAppearance();
        check("ENGINE RPM".equals(style.label(TelemetryItems.RPM)),"default RPM label");
        check(style.color(TelemetryItems.RPM,0xffff906d)==0xffff906d,"default color");
        style.set(TelemetryItems.RPM,"  ENGINE REVS  ",TelemetryAppearance.parse("5dFFed"));
        check("ENGINE REVS".equals(style.label(TelemetryItems.RPM)),"trim and display");
        check(style.color(TelemetryItems.RPM,0)==0xff5dffed,"opaque custom RGB");
        check(style.color(TelemetryItems.GEAR,0xffffffff)==0xffffffff,"distinct widgets");
        check(style.label(TelemetryItems.SPEED).equals("KM/H"),"metric units default");
        check(TelemetryAppearance.parse("#000000")==0xff000000,"black isn't unset");
        check(TelemetryAppearance.parse("  ")==0,"blank resets");
        check(TelemetryAppearance.format(0xffa897ff).equals("#A897FF"),"render color input");
        try{TelemetryAppearance.parse("#AABB");throw new AssertionError("bad hex accepted");}catch(IllegalArgumentException ok){}
        String formatted=TelemetryAppearance.clean("ABCDEFGH IJKLMNOPQRST\n🟧");
        check(formatted.codePointCount(0,formatted.length())==TelemetryAppearance.MAX_LABEL,"bounded labels");
        style.reset(TelemetryItems.RPM);
        check("ENGINE RPM".equals(style.label(TelemetryItems.RPM))&&style.color(TelemetryItems.RPM,0)==0,"per-widget reset");
        System.out.println("PASS: isolated widget labels and colors, defaults, six-digit validation, black, Unicode length and per-item reset.");
    }
}

