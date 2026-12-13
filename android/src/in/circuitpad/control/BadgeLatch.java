package in.circuitpad.control;
final class BadgeLatch {
    private boolean lit,wasDown;
    BadgeLatch(boolean initiallyLit){lit=initiallyLit;}
    boolean onInput(boolean enabled,boolean yDown){
        if(!enabled){wasDown=yDown;return false;}
        boolean toggle=yDown&&!wasDown;wasDown=yDown;
        if(toggle)lit=!lit;
        return toggle;
    }
    boolean isLit(){return lit;}
}
