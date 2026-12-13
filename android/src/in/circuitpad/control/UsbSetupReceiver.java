package in.circuitpad.control;
import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;

/** Receives one temporary credential from authorized Android debugging. */
public final class UsbSetupReceiver extends BroadcastReceiver {
    static final String ACTION="in.circuitpad.futuristic.USB_SETUP";
    private static MainActivity active;
    private static String pending;
    private static long receivedAt;
    static void attach(MainActivity activity){active=activity;deliver();}
    static void detach(MainActivity activity){if(active==activity)active=null;}
    private static void deliver(){
        if(active==null||pending==null)return;
        String key=pending;pending=null;
        if(SystemClock.elapsedRealtime()-receivedAt<=12500)active.acceptUsb(key);
    }
    @Override public void onReceive(Context context,Intent intent){
        if(intent==null)return;
        if(UsbPhoneEditor.ACTION.equals(intent.getAction())){
            try{
                setResultData(UsbPhoneEditor.transfer(UsbPhoneEditor.run(active,intent)));
                setResultCode(Activity.RESULT_OK);
            }catch(IllegalArgumentException e){
                setResultData(UsbPhoneEditor.error(e.getMessage()));setResultCode(Activity.RESULT_CANCELED);
            }catch(Exception e){
                setResultData(UsbPhoneEditor.error("Unable to read or save phone settings."));setResultCode(Activity.RESULT_CANCELED);
            }
            return;
        }
        if(!ACTION.equals(intent.getAction()))return;
        String key=intent.getStringExtra("session");
        if(key==null||!key.matches("[A-F0-9]{32}"))return;
        pending=key;receivedAt=SystemClock.elapsedRealtime();
        deliver();
        setResultCode(Activity.RESULT_OK);
    }
}

