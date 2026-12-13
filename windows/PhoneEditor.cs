
using System;
using System.Collections;
using System.Collections.Generic;
using System.Drawing;
using System.Globalization;
using System.Text;
using System.Text.RegularExpressions;
using System.Threading.Tasks;
using System.Web.Script.Serialization;
using System.Windows.Forms;

namespace CircuitPad {
internal static class PhoneEditorWire {
    static readonly JavaScriptSerializer Codec=new JavaScriptSerializer {MaxJsonLength=65536,RecursionLimit=16};
    internal static string Pack(Dictionary<string,object> fields) {
        return Convert.ToBase64String(Encoding.UTF8.GetBytes(Codec.Serialize(fields))).TrimEnd('=').Replace('+','-').Replace('/','_');
    }
    internal static Dictionary<string,object> Unpack(string value) {
        if(value==null||value.Length>60000||!Regex.IsMatch(value,@"\A[A-Za-z0-9_-]+\z"))
            throw new InvalidOperationException("Invalid response from the phone.");
        var padded=value.Replace('-','+').Replace('_','/');
        padded=padded.PadRight((padded.Length+3)/4*4,'=');
        return Codec.Deserialize<Dictionary<string,object>>(Encoding.UTF8.GetString(Convert.FromBase64String(padded)));
    }
    internal static int Test(){
        var a=new Dictionary<string,object>{{"op","control"},{"name","DRS \u2191 \" test &"}};
        var safe=Pack(a);if(!Regex.IsMatch(safe,@"\A[A-Za-z0-9_-]+\z")||!Equals(Unpack(safe)["name"],a["name"]))return 1;
        try{Unpack("&&");return 2;}catch(InvalidOperationException){return 0;}
    }
}
internal sealed class PhoneEditor : Form {
    static readonly string[] Styles={"Neon Race Dash","Carbon Cockpit","Apex GT","Endurance","Retro GP","Night Sprint"};
    static readonly string[] Shapes={"Rounded","Rectangle","Pill","Angled paddle","Hexagon"};
    static readonly string[] Colours={"Cyan","Ice","Mint","Rose","Blue","Lime","Amber","Coral","Violet","Gold","Teal","White"};
    static readonly int[] Bits={1,2,4,8,16,32,64,128,256,512,1024,4096,8192,16384,32768,-1,-2,-3,-4,-5};
    static readonly string[] Maps={"D-pad up","D-pad down","D-pad left","D-pad right","Menu","View","L3","R3","LB","RB","Guide","A","B","X","Y","Steering / left stick","Right stick","Brake / LT","Throttle / RT","Combined lever"};
    readonly UsbBridge bridge;
    readonly Label status=new Label{Dock=DockStyle.Fill,TextAlign=ContentAlignment.MiddleLeft,AutoEllipsis=true};
    readonly FlowLayoutPanel tools=new FlowLayoutPanel{Dock=DockStyle.Fill,WrapContents=false};
    readonly Button refresh=ButtonFor("Refresh phone"),apply=ButtonFor("Apply on phone");
    readonly TabControl tabs=new TabControl{Dock=DockStyle.Fill};
    readonly ComboBox styles=Pick(Styles),shape=Pick(Shapes),colour=Pick(Colours),map=Pick(Maps);
    readonly ListBox controls=new ListBox{Dock=DockStyle.Fill},widgets=new ListBox{Dock=DockStyle.Fill};
    readonly TextBox label=new TextBox{MaxLength=20},widgetLabel=new TextBox{MaxLength=18},widgetColour=new TextBox{MaxLength=7};
    readonly CheckBox enabled=new CheckBox{Text="Show selected element",AutoSize=true},textVisible=new CheckBox{Text="Show its label",AutoSize=true},
        dash=new CheckBox{Text="Show live telemetry",AutoSize=true};
    readonly NumericUpDown[] xywh=Fields(),wr=Fields();
    readonly Preview preview;
    Dictionary<string,object> snapshot;
    ArrayList allControls=new ArrayList(),allWidgets=new ArrayList();
    bool loading,busy;
    public PhoneEditor(UsbBridge transport){
        bridge=transport;Text="CircuitPad | Phone Studio";Size=new Size(930,645);MinimumSize=new Size(790,560);
        StartPosition=FormStartPosition.CenterParent;Font=new Font("Segoe UI",10);BackColor=UI.Bg;ForeColor=UI.TextInk;
        var grid=new TableLayoutPanel{Dock=DockStyle.Fill,Padding=new Padding(14),ColumnCount=1,RowCount=3};
        grid.RowStyles.Add(new RowStyle(SizeType.Absolute,42));grid.RowStyles.Add(new RowStyle(SizeType.Percent,100));grid.RowStyles.Add(new RowStyle(SizeType.Absolute,32));
        Controls.Add(grid);tools.Controls.AddRange(new Control[]{refresh,apply});grid.Controls.Add(tools,0,0);grid.Controls.Add(tabs,0,1);grid.Controls.Add(status,0,2);
        var appear=Page("Appearance");
        var ac=Column();appear.Controls.Add(ac);
        ac.Controls.Add(Note("COCKPIT STYLE"));ac.Controls.Add(styles);ac.Controls.Add(Note("The selected style loads its own saved controls and telemetry.\r\nUse USB with CircuitPad open on the unlocked phone."));
        var layout=Page("Layout");
        var left=Split(layout,215);left.Panel1.Controls.Add(controls);
        var lr=Split(left.Panel2,205,Orientation.Horizontal);
        lr.FixedPanel=FixedPanel.Panel2;

        preview=new Preview(this);lr.Panel1.Controls.Add(preview);
        var lc=Column();lr.Panel2.Controls.Add(lc);
        lc.Controls.Add(Row("Label",label,"Mapping",map));
        lc.Controls.Add(Row("Shape",shape,"Colour",colour));
        lc.Controls.Add(RectRow(xywh,"Centre X","Centre Y"));
        lc.Controls.Add(Note("Select a control, drag it in the preview, or enter percentages. Changes stay local until Apply."));
        var telemetry=Page("Telemetry");
        var tr=Split(telemetry,224);tr.Panel1.Controls.Add(widgets);
        var tc=Column();tr.Panel2.Controls.Add(tc);
        var master=ButtonFor("Apply telemetry switch");master.Click+=async (s,e)=>await Push(Command("telemetry","show",dash.Checked));
        tc.Controls.Add(Row("",dash,"",master));tc.Controls.Add(enabled);tc.Controls.Add(textVisible);
        tc.Controls.Add(Row("Label",widgetLabel,"Hex colour",widgetColour));
        tc.Controls.Add(RectRow(wr,"Left","Top"));
        tc.Controls.Add(Note("Panel and widget geometry use percentages. Widget positions are relative to the panel.\r\nNeon elements use fixed positions; their visibility is editable."));
        foreach(var n in xywh)n.ValueChanged+=(s,e)=>preview.Invalidate();
        controls.SelectedIndexChanged+=(s,e)=>{if(!loading)ReadControl();};
        widgets.SelectedIndexChanged+=(s,e)=>{if(!loading)ReadWidget();};
        tabs.SelectedIndexChanged+=(s,e)=>RefreshEnabled();
        refresh.Click+=async (s,e)=>await LoadPhone();
        apply.Click+=async (s,e)=>{try{await Apply();}catch(Exception err){status.Text=err.Message;}};
        status.Text=bridge==null?"Preview fixture":"Connect an unlocked Android phone over USB.";
        if(bridge!=null)Shown+=async (s,e)=>await LoadPhone();
        RefreshEnabled();
    }
    static Button ButtonFor(string title){
        var b=new Button{Text=title,FlatStyle=FlatStyle.Flat,AutoSize=true,Height=33,BackColor=UI.Card,ForeColor=UI.Mint,UseVisualStyleBackColor=false,Margin=new Padding(0,2,9,2)};
        b.FlatAppearance.BorderColor=UI.Line;return b;
    }
    static ComboBox Pick(string[] options){
        var c=new ComboBox{DropDownStyle=ComboBoxStyle.DropDownList,Width=190};c.Items.AddRange(options);return c;
    }
    static Label Note(string s){return new Label{Text=s,AutoSize=true,ForeColor=UI.Muted,Margin=new Padding(0,8,7,4)};}
    TabPage Page(string name){var p=new TabPage(name){BackColor=UI.Card,ForeColor=UI.TextInk,Padding=new Padding(10)};tabs.TabPages.Add(p);return p;}
    static FlowLayoutPanel Column(){return new FlowLayoutPanel{Dock=DockStyle.Fill,FlowDirection=FlowDirection.TopDown,WrapContents=false,AutoScroll=true,Padding=new Padding(9)};}
    static FlowLayoutPanel Row(string l,Control a,string r,Control b){
        var p=new FlowLayoutPanel{AutoSize=true,WrapContents=false,Margin=new Padding(0,1,0,1)};
        if(l!="")p.Controls.Add(Note(l));p.Controls.Add(a);if(r!="")p.Controls.Add(Note(r));p.Controls.Add(b);return p;
    }
    static SplitContainer Split(Control parent,int size,Orientation dir=Orientation.Vertical){
        var s=new SplitContainer{Size=new Size(760,420),Orientation=dir,BackColor=UI.Card,Panel1MinSize=50,Panel2MinSize=50};
        s.SplitterDistance=dir==Orientation.Vertical?size:205;
        s.FixedPanel=dir==Orientation.Vertical?FixedPanel.Panel1:FixedPanel.Panel2;
        s.Dock=DockStyle.Fill;parent.Controls.Add(s);
        return s;
    }
    static FlowLayoutPanel RectRow(NumericUpDown[] values,string x,string y){
        var p=new FlowLayoutPanel{AutoSize=true,WrapContents=false,Margin=new Padding(0,1,0,1)};
        string[] labels={x,y,"Width","Height"};
        for(int i=0;i<4;i++){p.Controls.Add(Note(labels[i]+" %"));p.Controls.Add(values[i]);}
        return p;
    }
    static NumericUpDown[] Fields(){
        var a=new NumericUpDown[4];
        for(int i=0;i<4;i++)a[i]=new NumericUpDown{Minimum=0,Maximum=100,DecimalPlaces=2,Increment=.25m,Width=64};
        return a;
    }
    static Dictionary<string,object> D(object value){return (Dictionary<string,object>)value;}
    static string S(Dictionary<string,object> d,string k){return Convert.ToString(d[k],CultureInfo.InvariantCulture);}
    static int I(Dictionary<string,object> d,string k){return Convert.ToInt32(d[k],CultureInfo.InvariantCulture);}
    static double F(Dictionary<string,object> d,string k){return Convert.ToDouble(d[k],CultureInfo.InvariantCulture);}
    static bool B(Dictionary<string,object> d,string k){return Convert.ToBoolean(d[k],CultureInfo.InvariantCulture);}
    static readonly string[] XYWH={"x","y","w","h"};
    static void Numbers(NumericUpDown[] input,Dictionary<string,object> item){
        for(int i=0;i<4;i++)input[i].Value=(decimal)Math.Max(0,Math.Min(100,100*F(item,XYWH[i])));
    }
    static Dictionary<string,object> Geometry(NumericUpDown[] input){
        var d=new Dictionary<string,object>();for(int i=0;i<4;i++)d[XYWH[i]]=input[i].Value/100;return d;
    }
    static Dictionary<string,object> Command(string op,params object[] args){
        var d=new Dictionary<string,object>{{"op",op}};
        for(int i=0;i<args.Length;i+=2)d.Add((string)args[i],args[i+1]);return d;
    }
    async Task<Dictionary<string,object>> Request(Dictionary<string,object> command){
        string packed=PhoneEditorWire.Pack(command);
        var text=await Task.Run(()=>bridge.PhoneEdit(packed));
        var state=PhoneEditorWire.Unpack(text);
        if(state.ContainsKey("error"))throw new InvalidOperationException(S(state,"error"));
        return state;
    }
    async Task LoadPhone(){
        if(busy||bridge==null)return;
        busy=true;RefreshEnabled();status.Text="Reading phone settings over USB...";
        try{Render(await Request(Command("get")));status.Text="Phone connected  |  "+S(snapshot,"profile")+"  |  "+Styles[I(snapshot,"style")];}
        catch(Exception e){if(!IsDisposed){snapshot=null;RefreshEnabled();status.Text=e.Message;}}
        finally{busy=false;if(!IsDisposed)RefreshEnabled();}
    }
    async Task Push(Dictionary<string,object> command){
        if(snapshot==null||busy||bridge==null)return;
        command["stamp"]=S(snapshot,"stamp");busy=true;RefreshEnabled();status.Text="Applying over USB...";
        try{Render(await Request(command));status.Text="Applied on phone  |  "+Styles[I(snapshot,"style")];}
        catch(Exception e){if(!IsDisposed)status.Text=e.Message;}
        finally{busy=false;if(!IsDisposed)RefreshEnabled();}
    }
    async Task Apply(){
        if(snapshot==null||busy)return;
        if(tabs.SelectedIndex==0){await Push(Command("style","style",styles.SelectedIndex));return;}
        if(tabs.SelectedIndex==1){
            if(controls.SelectedIndex<0||map.SelectedIndex<0)return;
            var d=Command("control","id",controls.SelectedIndex,"name",label.Text,"bit",Bits[map.SelectedIndex],"shape",shape.SelectedIndex,"color",colour.SelectedIndex);
            foreach(var pair in Geometry(xywh))d.Add(pair.Key,pair.Value);
            await Push(d);return;
        }
        if(widgets.SelectedIndex<0)return;
        if(snapshot.ContainsKey("panel")&&widgets.SelectedIndex==allWidgets.Count){
            var d=Command("panel");foreach(var item in Geometry(wr))d.Add(item.Key,item.Value);await Push(d);return;
        }
        var widget=D(allWidgets[widgets.SelectedIndex]);
        var cmd=Command("widget","id",I(widget,"id"),"on",enabled.Checked);
        if(widget.ContainsKey("rect")){
            cmd["rect"]=Geometry(wr);cmd["label"]=widgetLabel.Text;cmd["labelOn"]=textVisible.Checked;cmd["color"]=widgetColour.Text.Trim();
        }
        await Push(cmd);
    }
    internal void Render(Dictionary<string,object> state){
        if(IsDisposed)return;int control=controls.SelectedIndex,widget=widgets.SelectedIndex;
        loading=true;
        try{
            snapshot=state;styles.SelectedIndex=I(state,"style");dash.Checked=B(state,"show");
            allControls=new ArrayList((ICollection)D(state["layout"])["controls"]);
            allWidgets=new ArrayList((ICollection)state["widgets"]);
            controls.Items.Clear();for(int i=0;i<allControls.Count;i++)controls.Items.Add((i+1)+". "+S(D(allControls[i]),"name"));
            widgets.Items.Clear();foreach(var x in allWidgets)widgets.Items.Add(S(D(x),"name"));
            if(state.ContainsKey("panel"))widgets.Items.Add("Panel geometry");
            if(controls.Items.Count>0)controls.SelectedIndex=Math.Max(0,Math.Min(control,controls.Items.Count-1));
            if(widgets.Items.Count>0)widgets.SelectedIndex=Math.Max(0,Math.Min(widget,widgets.Items.Count-1));
        }finally{loading=false;}
        ReadControl();ReadWidget();
    }
    void ReadControl(){
        if(controls.SelectedIndex<0)return;var c=D(allControls[controls.SelectedIndex]);
        label.Text=S(c,"name");map.SelectedIndex=Array.IndexOf(Bits,I(c,"bit"));
        shape.SelectedIndex=I(c,"shape");colour.SelectedIndex=I(c,"color");
        Numbers(xywh,c);preview.Invalidate();RefreshEnabled();
    }
    void ReadWidget(){
        if(widgets.SelectedIndex<0)return;
        bool panel=widgets.SelectedIndex==allWidgets.Count;
        var item=panel?null:D(allWidgets[widgets.SelectedIndex]);
        bool details=!panel&&item.ContainsKey("rect");
        enabled.Enabled=!panel;enabled.Checked=!panel&&B(item,"on");
        textVisible.Enabled=widgetLabel.Enabled=widgetColour.Enabled=details;
        textVisible.Checked=details&&B(item,"labelOn");widgetLabel.Text=details?S(item,"label"):"";
        widgetColour.Text=details?S(item,"color"):"";
        foreach(var f in wr)f.Enabled=panel||details;
        if(panel)Numbers(wr,D(snapshot["panel"]));else if(details)Numbers(wr,D(item["rect"]));
        RefreshEnabled();
    }
    void RefreshEnabled(){
        refresh.Enabled=bridge!=null&&!busy;tabs.Enabled=!busy&&snapshot!=null;
        apply.Enabled=bridge!=null&&!busy&&snapshot!=null&&(tabs.SelectedIndex==0||tabs.SelectedIndex==1&&controls.SelectedIndex>=0||tabs.SelectedIndex==2&&widgets.SelectedIndex>=0);
    }

    internal void PreviewFixture(){
        Render(new JavaScriptSerializer().Deserialize<Dictionary<string,object>>(@"{""style"":2,""profile"":""F1 Racing"",""aspect"":2.35,""show"":true,""stamp"":""preview-only"",""panel"":{""x"":0.28,""y"":0.15,""w"":0.46,""h"":0.365},""layout"":{""version"":3,""controls"":[{""name"":""STEER"",""bit"":-1,""color"":6,""shape"":0,""x"":0.15,""y"":0.63,""w"":0.22,""h"":0.34},{""name"":""+ SHIFT"",""bit"":4096,""color"":7,""shape"":3,""x"":0.62,""y"":0.605,""w"":0.19,""h"":0.1},{""name"":""Drive"",""bit"":-5,""color"":6,""shape"":2,""x"":0.93,""y"":0.67,""w"":0.092,""h"":0.46}]},""widgets"":[{""id"":2,""name"":""Gear"",""on"":true,""labelOn"":false,""label"":"""",""color"":"""",""rect"":{""x"":0.37,""y"":0.3,""w"":0.26,""h"":0.4}},{""id"":7,""name"":""Game status"",""on"":true}]}"));
        tabs.SelectedIndex=1;
        if(controls.Items.Count!=3||widgets.Items.Count!=3||label.Text!="STEER")throw new InvalidOperationException("Phone fixture failed");
        controls.SelectedIndex=1;
        if(label.Text!="+ SHIFT"||map.SelectedIndex!=11)throw new InvalidOperationException("Control editor binding failed");
        widgets.SelectedIndex=0;
        if(!widgetLabel.Enabled||textVisible.Checked)throw new InvalidOperationException("Telemetry editor binding failed");
        widgets.SelectedIndex=2;
        if(enabled.Enabled||!wr[0].Enabled)throw new InvalidOperationException("Panel editor binding failed");
        status.Text="Preview only | USB connection required to apply";
    }
    sealed class Preview : Panel {
        readonly PhoneEditor p;bool move;
        public Preview(PhoneEditor p){this.p=p;Dock=DockStyle.Fill;BackColor=UI.Bg;DoubleBuffered=true;AccessibleName="Phone layout preview";}
        RectangleF Area(){
            float a=p.snapshot==null?2:Math.Max(1,Math.Min(4,(float)F(p.snapshot,"aspect")));
            float w=Math.Max(2,Math.Min(Width-20,(Height-20)*a)),h=w/a;return new RectangleF((Width-w)/2,(Height-h)/2,w,h);
        }
        RectangleF Box(RectangleF r,Dictionary<string,object> item){
            float w=(float)F(item,"w")*r.Width,h=(float)F(item,"h")*r.Height;
            return new RectangleF(r.X+(float)F(item,"x")*r.Width-w/2,r.Y+(float)F(item,"y")*r.Height-h/2,w,h);
        }
        protected override void OnPaint(PaintEventArgs e){
            base.OnPaint(e);RectangleF r=Area();
            using(var edge=new Pen(UI.Line))e.Graphics.DrawRectangle(edge,r.X,r.Y,r.Width,r.Height);
            if(p.snapshot!=null&&p.snapshot.ContainsKey("panel")){
                var d=D(p.snapshot["panel"]);var b=new RectangleF(r.X+r.Width*(float)F(d,"x"),r.Y+r.Height*(float)F(d,"y"),
                    r.Width*(float)F(d,"w"),r.Height*(float)F(d,"h"));
                using(var fill=new SolidBrush(Color.FromArgb(30,UI.Mint)))e.Graphics.FillRectangle(fill,b);
                TextRenderer.DrawText(e.Graphics,"TELEMETRY",Font,Rectangle.Round(b),UI.Muted,TextFormatFlags.HorizontalCenter|TextFormatFlags.VerticalCenter);
            }
            for(int i=0;i<p.allControls.Count;i++){
                var c=D(p.allControls[i]);var b=Box(r,i==p.controls.SelectedIndex?Geometry(p.xywh):c);
                bool on=i==p.controls.SelectedIndex;
                using(var fill=new SolidBrush(on?Color.FromArgb(86,UI.Mint):UI.Card))
                using(var pen=new Pen(on?UI.Mint:UI.Line,on?2:1)){
                    e.Graphics.FillRectangle(fill,b);e.Graphics.DrawRectangle(pen,b.X,b.Y,b.Width,b.Height);
                }
                TextRenderer.DrawText(e.Graphics,S(c,"name"),Font,Rectangle.Round(b),UI.TextInk,
                    TextFormatFlags.SingleLine|TextFormatFlags.EndEllipsis|TextFormatFlags.HorizontalCenter|TextFormatFlags.VerticalCenter|TextFormatFlags.NoPadding);
            }
        }
        protected override void OnMouseDown(MouseEventArgs e){
            base.OnMouseDown(e);if(e.Button!=MouseButtons.Left||p.busy)return;var r=Area();
            for(int i=p.allControls.Count-1;i>=0;i--){
                if(Box(r,i==p.controls.SelectedIndex?Geometry(p.xywh):D(p.allControls[i])).Contains(e.Location)){
                    p.controls.SelectedIndex=i;move=true;Capture=true;return;
                }
            }
        }
        protected override void OnMouseMove(MouseEventArgs e){
            base.OnMouseMove(e);if(!move)return;var r=Area();
            p.xywh[0].Value=(decimal)Math.Max(0,Math.Min(100,(e.X-r.X)*100/r.Width));
            p.xywh[1].Value=(decimal)Math.Max(0,Math.Min(100,(e.Y-r.Y)*100/r.Height));
        }
        protected override void OnMouseUp(MouseEventArgs e){base.OnMouseUp(e);move=false;Capture=false;}
        protected override void OnMouseCaptureChanged(EventArgs e){base.OnMouseCaptureChanged(e);if(!Capture)move=false;}
    }
}
}

