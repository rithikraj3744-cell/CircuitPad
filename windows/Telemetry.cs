using System;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Windows.Forms;

namespace CircuitPad {
internal sealed class Telemetry:Panel {
    Pad pad;bool live;
    static readonly Color Brake=Color.FromArgb(255,128,120),Gas=UI.Mint,Lime=Color.FromArgb(208,252,78);
    static readonly string[] Keys={"UP","DN","LEFT","RIGHT","MENU","VIEW","L3","R3","LB","RB","GUIDE","","A","B","X","Y"};
    public Telemetry(){DoubleBuffered=true;BackColor=UI.Bg;AccessibleName="Live steering, accelerator, brake and controller buttons";}
    public void Set(Pad p,bool fresh){if(pad.Equals(p)&&live==fresh)return;pad=p;live=fresh;Invalidate();}
    protected override void OnPaint(PaintEventArgs args){
        base.OnPaint(args);var g=args.Graphics;g.SmoothingMode=SmoothingMode.AntiAlias;
        NeonSkin.Grid(g,ClientRectangle,14);
        int w=Width,h=Height;if(w<360||h<96)return;
        int left=w*30/100,right=w*77/100;
        NeonSkin.Label(g,"STEERING",new Rectangle(13,1,left-22,25),UI.Mint,10,true);
        NeonSkin.Label(g,live?"CONTROLLER INPUT / LIVE":"CONTROLLER INPUT / STANDBY",new Rectangle(left+13,1,right-left-26,25),live?Lime:UI.Muted,10);
        NeonSkin.Label(g,"PEDAL INPUT",new Rectangle(right+8,1,w-right-16,25),UI.Mint,10);
        using(var p=new Pen(UI.Line)){g.DrawLine(p,left,30,left,h-8);g.DrawLine(p,right,30,right,h-8);}
        float steering=pad.LX<0?pad.LX/32768f:pad.LX/32767f;
        Yoke(g,left,h,steering);
        int nx=right-left-22;int gap=4;int cell=(nx-gap*4)/5;int row=Math.Min(34,Math.Max(18,(h-37)/3));
        int k=0;
        for(int i=0;i<Keys.Length;i++){
            if(Keys[i]=="")continue;
            int x=left+11+(k%5)*(cell+gap), y=32+(k/5)*row;
            bool active=(pad.Buttons&(1<<i))!=0;
            NeonSkin.Plate(g,new RectangleF(x+3,y,cell-6,row-5),6,active?Lime:UI.Mint,active);
            NeonSkin.Label(g,Keys[i],new Rectangle(x,y,cell,row-5),active?Lime:UI.Muted,8);
            ++k;
        }
        int meterX=right+15,meterW=w-right-30;
        int mid=28+(h-32)/2, line=Math.Max(3,Math.Min(7,(h-90)/9));
        Lever(g,meterX,meterW,mid,line);
    }
    void Lever(Graphics g,int x,int w,int mid,int step){
        int markH=6,start=x+27,amount=w-54;
        if(amount<25)return;
        using(var path=new GraphicsPath()){
            int h=10*step+62,left=x+6,right=x+w-6,top=mid-h/2,bottom=mid+h/2,d=24;
            path.AddArc(left,top,d,d,180,90);path.AddArc(right-d,top,d,d,270,90);path.AddArc(right-d,bottom-d,d,d,0,90);path.AddArc(left,bottom-d,d,d,90,90);path.CloseFigure();
            using(var fill=new LinearGradientBrush(new Rectangle(left,top,right-left,bottom-top),Color.FromArgb(7,50,59),UI.Bg,90))g.FillPath(fill,path);
            for(int j=9;j>=3;j-=2)using(var halo=new Pen(Color.FromArgb(13,UI.Mint),j))g.DrawPath(halo,path);
            using(var outline=new Pen(Color.FromArgb(160,248,255),1.25f))g.DrawPath(outline,path);
        }
        NeonSkin.Label(g,"THROTTLE  "+Math.Round(pad.RT*100f/255)+"%",new Rectangle(x,mid-5*step-26,w,19),pad.RT>0?Gas:UI.Muted,9);
        NeonSkin.Label(g,"BRAKE  "+Math.Round(pad.LT*100f/255)+"%",new Rectangle(x,mid+5*step+8,w,19),pad.LT>0?Brake:UI.Muted,9);
        for(int i=1;i<=5;i++){
            int threshold=(i-1)*51;
            using(var top=new Pen(pad.RT>threshold?Gas:Color.FromArgb(30,76,85),Math.Min(markH,step-1)){StartCap=LineCap.Round,EndCap=LineCap.Round})
            using(var bottom=new Pen(pad.LT>threshold?Brake:Color.FromArgb(77,47,50),Math.Min(markH,step-1)){StartCap=LineCap.Round,EndCap=LineCap.Round}){
                g.DrawLine(top,start,mid-6-i*step,start+amount,mid-6-i*step);
                g.DrawLine(bottom,start,mid+6+i*step,start+amount,mid+6+i*step);
            }
        }
        int y=mid+(int)Math.Round((pad.LT-pad.RT)*step*4/255f);
        NeonSkin.Plate(g,new RectangleF(x+12,y-5,w-24,10),5,pad.LT>pad.RT?Brake:Gas,true);
    }
    void Yoke(Graphics g,int w,int h,float steering){
        var original=g.Save();g.TranslateTransform(w*.49f,(h+25)*.5f);
        float sc=Math.Min(w/210f,(h-47)/108f);g.ScaleTransform(sc,sc);
        using(var ticks=new Pen(Color.FromArgb(150,160,229,231),1)){
            g.DrawArc(ticks,-31,-31,62,62,210,120);
            for(int i=-6;i<=6;i++){double a=(i*10-90)*Math.PI/180;g.DrawLine(ticks,(float)(Math.Cos(a)*31),(float)(Math.Sin(a)*31),(float)(Math.Cos(a)*(i%3==0?38:34)),(float)(Math.Sin(a)*(i%3==0?38:34)));}
        }
        g.RotateTransform(steering*65);
        var pts=new[]{ new PointF(-48,-50),new PointF(-29,-43),new PointF(-53,-13),new PointF(-57,5),new PointF(-37,36),new PointF(-24,43),new PointF(24,43),new PointF(37,36),new PointF(57,5),new PointF(53,-13),new PointF(29,-43),new PointF(48,-50),new PointF(72,-18),new PointF(78,4),new PointF(55,48),new PointF(41,60),new PointF(-41,60),new PointF(-55,48),new PointF(-78,4),new PointF(-72,-18) };
        using(var p=new GraphicsPath()){p.AddPolygon(pts);
            for(int i=11;i>=3;i-=2)using(var e=new Pen(Color.FromArgb(i>5?15:37,UI.Mint),i){LineJoin=LineJoin.Round})g.DrawPath(e,p);
            using(var b=new LinearGradientBrush(new Rectangle(-82,-56,164,122),Color.FromArgb(12,117,134),Color.FromArgb(3,27,35),85))g.FillPath(b,p);
            using(var e=new Pen(Color.FromArgb(153,252,255),1.65f){LineJoin=LineJoin.Round})g.DrawPath(e,p);
            using(var e=new Pen(UI.Mint,5)){g.DrawLine(e,-55,10,-42,32);g.DrawLine(e,55,10,42,32);g.DrawLine(e,-15,51,15,51);}
        }
        g.Restore(original);
        NeonSkin.Label(g,Math.Round(steering*100).ToString("+0;-0;0")+"%",new Rectangle(w-88,1,78,25),UI.TextInk,10);
    }
}
}
