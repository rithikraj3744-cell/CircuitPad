package in.circuitpad.control;
public final class BadgeLatchTest {
    private static void check(boolean condition){if(!condition)throw new AssertionError();}
    public static void main(String[] args){
        BadgeLatch l=new BadgeLatch(false);
        check(!l.isLit());check(l.onInput(true,true)&&l.isLit());
        for(int i=0;i<120;i++)check(!l.onInput(true,true)&&l.isLit());
        check(!l.onInput(true,false)&&l.isLit());check(l.onInput(true,true)&&!l.isLit());
        check(!l.onInput(false,true)&&!l.isLit());check(!l.onInput(true,true)&&!l.isLit());
        check(!l.onInput(true,false));check(l.onInput(true,true)&&l.isLit());
        check(new BadgeLatch(true).isLit());
        System.out.println("PASS: Y rising edge toggles, holding and disabled input do not");
    }
}
