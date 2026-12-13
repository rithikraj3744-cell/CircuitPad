package in.circuitpad.control;
import android.app.AlertDialog;
import android.graphics.Color;
import android.widget.*;
final class ButtonColors {
    static final int[] VALUES={0xff6cefff,0xffa8cbff,0xff9eec7a,0xffff7889,0xff7cc5ff,0xffbaf355,
        0xffffba73,0xffff6b46,0xffc59aff,0xfff6e579,0xff68ead2,0xfff0f5fa};
    static final String[] NAMES={"Cyan","Ice","Mint","Rose","Blue","Lime","Amber","Coral","Violet","Gold","Teal","White"};
    static void pick(MainActivity app,PadView pad,PadView.Control control){
        final int[] selected={Math.max(0,Math.min(VALUES.length-1,control.color))};
        LinearLayout layout=new LinearLayout(app);layout.setOrientation(1);layout.setPadding(app.dp(13),app.dp(6),app.dp(13),0);
        GridLayout grid=new GridLayout(app);grid.setColumnCount(3);layout.addView(grid,new LinearLayout.LayoutParams(-1,-2));
        Button[] swatches=new Button[VALUES.length];
        AlertDialog dialog=new AlertDialog.Builder(app).setTitle("Button colour: "+control.name)
            .setView(layout).setPositiveButton("Save",(d,w)->{control.color=selected[0];pad.commit();}).setNegativeButton("Cancel",null).create();
        for(int j=0;j<VALUES.length;j++){
            final int k=j;Button chip=app.button(NAMES[j],v->{selected[0]=k;refresh(app,swatches,selected[0]);});
            chip.setMinWidth(0);chip.setPadding(0,0,0,0);chip.setTextSize(11);
            GridLayout.LayoutParams cell=new GridLayout.LayoutParams(GridLayout.spec(j/3),GridLayout.spec(j%3,1f));
            cell.width=0;cell.height=app.dp(36);cell.setMargins(app.dp(3),app.dp(3),app.dp(3),app.dp(3));
            grid.addView(chip,cell);swatches[j]=chip;
        }
        refresh(app,swatches,selected[0]);app.show(dialog);
    }
    private static void refresh(MainActivity app,Button[] buttons,int selected){
        for(int i=0;i<buttons.length;i++){
            Button b=buttons[i];int c=VALUES[i];
            b.setBackground(app.box(c,7,i==selected?0xff131a20:0));
            b.setTextColor(Color.BLACK);b.setText(i==selected?"✓ "+NAMES[i]:NAMES[i]);
            b.setContentDescription(NAMES[i]+(i==selected?", selected":""));
        }
    }
}
