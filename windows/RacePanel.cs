using System;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Windows.Forms;

namespace CircuitPad {
internal sealed class RacePanel:Panel {
    readonly Color lime=Color.FromArgb(208,252,65);
    GameSample previous=GameSample.Empty;string old;
    public RacePanel(){DoubleBuffered=true;BackColor=UI.Bg;AccessibleName="Live game speed, gear and RPM";Set(GameSample.Empty,"Choose a game feed");}
    public void Set(GameSample v,string note){
        if(object.ReferenceEquals(v,previous)&&old==note)return;previous=v;old=note;
        AccessibleDescription=v.Valid?string.Format("{0}: {1} kilometers per hour, gear {2}, {3} RPM",v.Name,v.Speed,v.Gear,v.Rpm):note;
        Invalidate();
    }
    protected override void OnPaint(PaintEventArgs e){
        base.OnPaint(e);var g=e.Graphics;g.SmoothingMode=SmoothingMode.AntiAlias;
        var v=previous;int w=Width;if(w<240||Height<90)return;
        NeonSkin.Grid(g,ClientRectangle,16);
        var flags=((v.Flags&1)!=0?"DRS  ":"")+((v.Flags&2)!=0?"AERO  ":"")+((v.Flags&4)!=0?"OVERTAKE":"");
        NeonSkin.Label(g,v.Valid?"GAME LIVE  /  "+v.Name.ToUpperInvariant():old??"",new Rectangle(8,0,w/2,22),v.Valid?lime:UI.Muted,9,true);
        var tag=v.Valid?(flags.Length==0?"LIVE UDP":flags):"WAITING FOR GAME";
        NeonSkin.Label(g,tag,new Rectangle(w-168,0,165,22),v.Valid?lime:UI.Muted,9);
        int count=14, segment=Math.Min(33,(w-240)/count), x0=(w-count*segment)/2, h=Height-46;
        for(int i=0;i<count&&segment>4;i++){
            int x=x0+i*segment,r=x+segment-3;
            var active=v.Valid&&v.Percent>=0&&(i+1)*100<=v.Percent*count;
            using(var b=new SolidBrush(active?(i>=8?lime:UI.Mint):UI.Line))g.FillPolygon(b,new[]{new Point(x,38),new Point(x+8,27),new Point(r+8,27),new Point(r,38)});
        }
        int wing=(w-24)*35/100, mid=w-24-2*wing;
        int[] bounds={12,12+wing,12+wing+mid,12+2*wing+mid};
        for(int i=0;i<3;i++)NeonSkin.Plate(g,new RectangleF(bounds[i],43,bounds[i+1]-bounds[i],h),14,UI.Mint,i==1,i!=1);
        var gear=!v.Valid||v.Gear==-99?"--":v.Gear<0?"R":v.Gear==0?"N":v.Gear.ToString("00");
        string[] values={v.Valid?v.Speed.ToString():"--",gear,v.Valid?v.Rpm.ToString("N0"):"--"};
        string[] units={"KM/H","GEAR","RPM"};
        for(int i=0;i<3;i++){
            int split=(bounds[i+1]-bounds[i])/2;
            NeonSkin.Label(g,values[i],new Rectangle(bounds[i]+11,42,split+30,h),i==1?UI.Mint:UI.TextInk,i==1?27:25);
            NeonSkin.Label(g,units[i],new Rectangle(bounds[i]+split+32,45,Math.Max(40,split-34),h-4),UI.Mint,11);
        }
    }
}
}
