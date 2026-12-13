using System;
using Nefarius.ViGEm.Client;
using Nefarius.ViGEm.Client.Targets;
using Nefarius.ViGEm.Client.Targets.DualShock4;

namespace CircuitPad {
internal sealed class DualOutput : IGameOut {
    readonly ViGEmClient client;
    IDualShock4Controller pad;
    public DualOutput(){
        client=new ViGEmClient();
        try{pad=client.CreateDualShock4Controller();pad.AutoSubmitReport=false;pad.Connect();Write(new Pad());}
        catch{Dispose();throw;}
    }
    static readonly DualShock4Button[] Keys={
        DualShock4Button.Options,DualShock4Button.Share,DualShock4Button.ThumbLeft,DualShock4Button.ThumbRight,
        DualShock4Button.ShoulderLeft,DualShock4Button.ShoulderRight,DualShock4Button.Cross,DualShock4Button.Circle,
        DualShock4Button.Square,DualShock4Button.Triangle
    };
    static readonly int[] Masks={16,32,64,128,256,512,4096,8192,16384,32768};
    internal static byte Axis(int v){return (byte)((Math.Max(-32768,Math.Min(32767,v))+32768)/256);}
    internal static DualShock4DPadDirection Direction(int buttons){
        int d=buttons&15;
        if((d&3)==3)d&=~3;if((d&12)==12)d&=~12;
        switch(d){
            case 1:return DualShock4DPadDirection.North;case 9:return DualShock4DPadDirection.Northeast;
            case 8:return DualShock4DPadDirection.East;case 10:return DualShock4DPadDirection.Southeast;
            case 2:return DualShock4DPadDirection.South;case 6:return DualShock4DPadDirection.Southwest;
            case 4:return DualShock4DPadDirection.West;case 5:return DualShock4DPadDirection.Northwest;
            default:return DualShock4DPadDirection.None;
        }
    }
    public void Write(Pad s){
        for(int i=0;i<Keys.Length;i++)pad.SetButtonState(Keys[i],(s.Buttons&Masks[i])!=0);
        pad.SetButtonState(DualShock4Button.TriggerLeft,s.LT>24);
        pad.SetButtonState(DualShock4Button.TriggerRight,s.RT>24);
        pad.SetSpecialButtonsFull((byte)((s.Buttons&1024)!=0?1:0));
        pad.SetDPadDirection(Direction(s.Buttons));
        pad.SetAxisValue(DualShock4Axis.LeftThumbX,Axis(s.LX));
        pad.SetAxisValue(DualShock4Axis.LeftThumbY,Axis(-s.LY));
        pad.SetAxisValue(DualShock4Axis.RightThumbX,Axis(s.RX));
        pad.SetAxisValue(DualShock4Axis.RightThumbY,Axis(-s.RY));
        pad.SetSliderValue(DualShock4Slider.LeftTrigger,s.LT);
        pad.SetSliderValue(DualShock4Slider.RightTrigger,s.RT);
        pad.SubmitReport();
    }
    public void Dispose(){if(pad!=null){try{Write(new Pad());}catch{}try{pad.Disconnect();}catch{}pad=null;}client.Dispose();}
}
}