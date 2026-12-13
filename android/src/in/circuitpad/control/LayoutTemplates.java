package in.circuitpad.control;
final class LayoutTemplates {
    static final String[] NAMES={"Original / saved layout","Left-hand mirror","Compact","Lower reach","Upper reach","Wide centre gap","Larger touch targets"};
    static final String[] DETAIL={"Return to the existing profile layout","Swap both sides; same button mappings","Keep controls in a smaller central area","Bring controls toward the bottom edge","Move controls toward the top edge","Give the centre more space","Grow controls where there is room"};
    private LayoutTemplates(){}
    static int valid(int id){return id>0&&id<NAMES.length?id:0;}
    static float centre(float v,float size){return Math.max(size*.5f,Math.min(1-size*.5f,v));}
}
