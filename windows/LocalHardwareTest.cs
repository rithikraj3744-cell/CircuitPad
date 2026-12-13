
using System;
using System.Linq;
using System.Threading;
using System.Runtime.InteropServices;
using System.Diagnostics;
namespace CircuitPad {
 internal static class LocalHardwareTest {
  [StructLayout(LayoutKind.Sequential)] struct XState { public uint seq; public ushort keys; public byte lt,rt; public short x,y,rx,ry; }
  [DllImport("xinput1_4.dll")] static extern uint XInputGetState(uint n,out XState s);
  [DllImport("user32.dll")] static extern IntPtr GetForegroundWindow();
  [DllImport("user32.dll")] static extern uint GetWindowThreadProcessId(IntPtr w,out uint pid);
  static bool GameForeground() {uint pid;GetWindowThreadProcessId(GetForegroundWindow(),out pid);try{return Process.GetProcessById((int)pid).ProcessName.StartsWith("F1_",StringComparison.OrdinalIgnoreCase);}catch{return false;} }
  static int FindNew(bool[] old){for(int k=0;k<50;k++){for(uint i=0;i<4;i++){XState v;if(!old[i]&&XInputGetState(i,out v)==0)return (int)i;}Thread.Sleep(20);}return -1;}
  static bool Read(uint i,Func<XState,bool> test){for(int k=0;k<55;k++){XState s;if(XInputGetState(i,out s)==0&&test(s))return true;Thread.Sleep(15);}return false;}
  static void Dump(string label) {for(uint i=0;i<4;i++){XState a;var rc=XInputGetState(i,out a);if(rc==0)Console.WriteLine("{0} slot={1} seq={2} lx={3} ly={4} rx={5} ry={6} lt={7} rt={8} buttons={9}",label,i,a.seq,a.x,a.y,a.rx,a.ry,a.lt,a.rt,a.keys);}}
  public static int Run() {
   if(GameForeground())return 20;
   var old=new bool[4];for(uint i=0;i<4;i++){XState v;old[i]=XInputGetState(i,out v)==0;}
   Dump("before"); using(var x=new XboxOut()){
    int id=FindNew(old);if(id<0)return 21;uint slot=(uint)id;
    if(!Read(slot,v=>v.x==0&&v.y==0&&v.rx==0&&v.ry==0&&v.lt==0&&v.rt==0&&v.keys==0)){Dump("STARTUP_FAIL");return 22;} Dump("STARTUP_NEUTRAL");
    if(GameForeground())return 20;
    x.Write(new Pad{LX=23000,RT=255,Buttons=0x1000});
    if(!Read(slot,v=>v.x==23000&&v.rt==255&&(v.keys&0x1000)!=0))return 23; Dump("RIGHT_RT_A");
    x.Write(new Pad{LX=-22000,LT=255,Buttons=0x4000});
    if(!Read(slot,v=>v.x==-22000&&v.lt==255&&(v.keys&0x4000)!=0))return 24; Dump("LEFT_LT_X");
    x.Write(new Pad());
    if(!Read(slot,v=>v.x==0&&v.y==0&&v.rx==0&&v.ry==0&&v.lt==0&&v.rt==0&&v.keys==0)){Dump("RELEASE_FAIL");return 25;} Dump("RELEASE_NEUTRAL");
   }
   return 0;
  }
 }
}
