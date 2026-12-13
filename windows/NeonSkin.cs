using System;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Windows.Forms;

namespace CircuitPad {
internal static class NeonSkin {
    public static void Grid(Graphics g,Rectangle r,int step){
        using(var a=new Pen(Color.FromArgb(12,34,197,219)))
        using(var b=new Pen(Color.FromArgb(24,34,197,219))) {
            for(int x=r.Left;x<r.Right;x+=step)g.DrawLine((x-r.Left)%(step*5)==0?b:a,x,r.Top,x,r.Bottom);
            for(int y=r.Top;y<r.Bottom;y+=step)g.DrawLine((y-r.Top)%(step*5)==0?b:a,r.Left,y,r.Right,y);
        }
    }
    public static void Plate(Graphics g,RectangleF r,int slant,Color ink,bool lit,bool arrow=false){
        if(r.Width<3||r.Height<3)return;
        var l=r.Left;var t=r.Top;var rr=r.Right;var bb=r.Bottom;var my=r.Top+r.Height/2;
        PointF[] pts=arrow?new[]{new PointF(l,my),new PointF(l+slant,t),new PointF(rr-slant,t),new PointF(rr,my),new PointF(rr-slant,bb),new PointF(l+slant,bb)}
            :new[]{new PointF(l+slant,t),new PointF(rr,t),new PointF(rr-slant,bb),new PointF(l,bb)};
        using(var path=new GraphicsPath()){path.AddPolygon(pts);
            if(lit){for(int w=11;w>=3;w-=2)using(var neon=new Pen(Color.FromArgb(w>6?13:31,ink),w){LineJoin=LineJoin.Round})g.DrawPath(neon,path);}
            using(var shade=new LinearGradientBrush(r,Color.Black,UI.Card,90)){
                shade.InterpolationColors=new ColorBlend{Colors=new[]{Color.FromArgb(16,78,88),Color.FromArgb(5,26,34),Color.FromArgb(2,13,20),Color.FromArgb(11,57,67)},Positions=new[]{0f,.18f,.7f,1f}};
                g.FillPath(shade,path);
            }
            using(var edge=new Pen(Color.FromArgb(lit?255:122,ink),lit?1.7f:1f){LineJoin=LineJoin.Round})g.DrawPath(edge,path);
            using(var glint=new Pen(Color.FromArgb(lit?200:80,211,251,255),1))g.DrawLine(glint,l+slant+3,t+1,rr-slant-3,t+1);
        }
    }
    public static void Label(Graphics g,string value,Rectangle r,Color c,float size,bool left=false,bool italic=true){
        using(var f=new Font("Segoe UI",size,FontStyle.Bold|(italic?FontStyle.Italic:FontStyle.Regular)))
        using(var br=new SolidBrush(c))
        using(var sf=new StringFormat{Alignment=left?StringAlignment.Near:StringAlignment.Center,LineAlignment=StringAlignment.Center,Trimming=StringTrimming.EllipsisCharacter,FormatFlags=StringFormatFlags.NoWrap})
            g.DrawString(value,f,br,r,sf);
    }
}
internal sealed class NeonCard:Panel {
    public NeonCard(){DoubleBuffered=true;}
    protected override void OnPaint(PaintEventArgs e){
        base.OnPaint(e);var g=e.Graphics;g.SmoothingMode=SmoothingMode.AntiAlias;
        NeonSkin.Grid(g,ClientRectangle,16);
        using(var edge=new Pen(UI.Line))g.DrawRectangle(edge,0,0,Width-1,Height-1);
        using(var edge=new Pen(UI.Mint,2)){g.DrawLine(edge,1,1,36,1);g.DrawLine(edge,1,1,1,20);g.DrawLine(edge,Width-1,Height-2,Width-34,Height-2);}
    }
}
internal sealed class NeonHeader:Panel {
    string status="WAITING FOR USB";bool linked;
    public NeonHeader(){DoubleBuffered=true;BackColor=UI.Bg;AccessibleName="CircuitPad Race Control";}
    public void SetStatus(string value,bool active){ if(value==status&&active==linked)return;status=value;linked=active;Invalidate();}
    protected override void OnPaint(PaintEventArgs e){
        base.OnPaint(e); if(Width<50||Height<15)return;
        var g=e.Graphics;g.SmoothingMode=SmoothingMode.AntiAlias;
        NeonSkin.Plate(g,new RectangleF(5,5,Width-10,Height-10),16,UI.Mint,false);
        NeonSkin.Plate(g,new RectangleF(12,8,216,Height-16),13,UI.Mint,false);
        NeonSkin.Label(g,"CIRCUIT",new Rectangle(23,6,106,Height-12),UI.TextInk,18,true);
        NeonSkin.Label(g,"PAD",new Rectangle(121,6,80,Height-12),UI.Mint,18,true);
        int x=235,w=Math.Max(70,Width-458);
        NeonSkin.Plate(g,new RectangleF(x,6,w,Height-12),14,UI.Mint,true);
        NeonSkin.Label(g,"RACE CONTROL",new Rectangle(x+8,5,w-16,Height-10),UI.TextInk,Height>=43?21:17);
        Color lime=linked?Color.FromArgb(219,255,88):UI.Line;
        NeonSkin.Plate(g,new RectangleF(Width-207,9,195,Height-18),12,lime,linked);
        NeonSkin.Label(g,status,new Rectangle(Width-202,8,183,Height-16),linked?Color.FromArgb(225,248,163):UI.Muted,11);
    }
}
internal sealed class NeonButton:Button {
    readonly bool primary;bool hovered;
    public NeonButton(bool first){primary=first;SetStyle(ControlStyles.OptimizedDoubleBuffer|ControlStyles.UserPaint|ControlStyles.AllPaintingInWmPaint,true);}
    protected override void OnMouseEnter(EventArgs e){base.OnMouseEnter(e);hovered=true;Invalidate();}
    protected override void OnMouseLeave(EventArgs e){base.OnMouseLeave(e);hovered=false;Invalidate();}
    protected override void OnPaint(PaintEventArgs e){
        var g=e.Graphics;g.Clear(UI.Bg);g.SmoothingMode=SmoothingMode.AntiAlias;
        NeonSkin.Plate(g,new RectangleF(4,4,Width-8,Height-8),10,Enabled?UI.Mint:UI.Line,Enabled&&(primary||hovered));
        NeonSkin.Label(g,Text,ClientRectangle,Enabled?UI.TextInk:UI.Muted,10);
        if(Focused&&ShowFocusCues)ControlPaint.DrawFocusRectangle(g,new Rectangle(10,8,Width-20,Height-16));
    }
}
}
