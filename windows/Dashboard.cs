using System;
using System.Diagnostics;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.IO;
using System.Linq;
using System.Net;
using System.Net.NetworkInformation;
using System.Net.Sockets;
using System.Windows.Forms;

namespace CircuitPad {
internal sealed class UI : Form {
    internal static readonly Color Bg=Color.FromArgb(3,18,24), Card=Color.FromArgb(4,25,32), Line=Color.FromArgb(16,78,87),
        TextInk=Color.FromArgb(239,246,253), Muted=Color.FromArgb(163,190,204), Mint=Color.FromArgb(36,237,251), Amber=Color.FromArgb(255,171,120);
    const string HelpUrl="https://developer.android.com/tools/releases/platform-tools";
    readonly TextBox pair=new TextBox {ReadOnly=true,Width=315,Visible=false};
    readonly Label ip=Note("USB uses a private cable connection. No network or pairing code.",10);
    readonly Label driver=Note("Controller driver not checked yet",10);
    readonly Label status=Note("WAITING FOR USB",11);
    readonly Label hint=Note("Plug in an unlocked Android phone and allow USB debugging.",10);
    readonly Label mode=Note("USB MODE",10);
    readonly CheckBox debug=new CheckBox{Text="Input monitor only",AutoSize=true,ForeColor=Muted,Margin=new Padding(0,10,12,0)};
    readonly Button usb=Action("USB Connect",true),wifi=Action("Wi-Fi",false),copy=Action("Copy code",false),adb=Action("ADB setup",false),stop=Action("Stop",false);
    readonly Telemetry telemetry=new Telemetry();
    readonly NeonHeader header=new NeonHeader();
    readonly GameTelemetry feed=new GameTelemetry();
    readonly RacePanel race=new RacePanel();
    readonly ComboBox game=new ComboBox{DropDownStyle=ComboBoxStyle.DropDownList,Width=208,AccessibleName="Game telemetry profile"};
    readonly NumericUpDown gamePort=new NumericUpDown{Minimum=1024,Maximum=65535,Value=20778,Width=76,AccessibleName="Game UDP port"};
    readonly Button applyFeed=Action("Listen",false);
    string gameError;
    bool loadingFeed;
    const int DefaultF1Port=20778;
    readonly string feedProfile=Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),"CircuitPad","FuturisticPreview","game-feed.txt");
    readonly int[] savedPorts={5300,DefaultF1Port,5300,5300,5300};
    void RestoreFeed(){
        loadingFeed=true;
        try{
            var values=File.Exists(feedProfile)?File.ReadAllLines(feedProfile):new string[0];
            for(int j=0;j<savedPorts.Length&&j+1<values.Length;j++){
                int port;if(Int32.TryParse(values[j+1],out port)&&port>=1024&&port<=65535)savedPorts[j]=port;
            }
            int choice;
            if(values.Length>0&&Int32.TryParse(values[0],out choice)&&choice>=0&&choice<savedPorts.Length)game.SelectedIndex=choice;
        }catch(IOException){}catch(UnauthorizedAccessException){}
        finally{loadingFeed=false;}
        gamePort.Value=savedPorts[Math.Max(0,game.SelectedIndex)];
    }
    void SaveFeed(){
        try{
            int idx=game.SelectedIndex;
            if(idx<0||idx>=savedPorts.Length)return;
            savedPorts[idx]=(int)gamePort.Value;
            Directory.CreateDirectory(Path.GetDirectoryName(feedProfile));
            File.WriteAllLines(feedProfile,new[]{idx.ToString()}.Concat(savedPorts.Select(p=>p.ToString())));
        }catch(IOException){}catch(UnauthorizedAccessException){}
    }
    readonly ComboBox output=new ComboBox{DropDownStyle=ComboBoxStyle.DropDownList,Width=170,Margin=new Padding(13,6,0,0),AccessibleName="Controller output type"};
    bool Dual {get{return output.SelectedIndex==1;}}
    readonly Timer timer=new Timer {Interval=60};
    Receiver server;
    UsbBridge bridge;
    string adbPath;
    bool wifiMode;
    public UI(bool preview=false){
        Text="CircuitPad";MinimumSize=new Size(820,660);ClientSize=new Size(960,710);
        try{Icon=Icon.ExtractAssociatedIcon(Application.ExecutablePath);}catch(ArgumentException){}
        StartPosition=FormStartPosition.CenterScreen;AutoScaleMode=AutoScaleMode.Font;Font=new Font("Segoe UI",10);BackColor=Bg;ForeColor=TextInk;
        var stack=new TableLayoutPanel{Dock=DockStyle.Fill,BackColor=Color.Transparent,Padding=new Padding(22,14,22,15),ColumnCount=1,RowCount=7};
        stack.RowStyles.Add(new RowStyle(SizeType.Absolute,62));stack.RowStyles.Add(new RowStyle(SizeType.Absolute,52));
        stack.RowStyles.Add(new RowStyle(SizeType.Absolute,120));stack.RowStyles.Add(new RowStyle(SizeType.Absolute,39));
        stack.RowStyles.Add(new RowStyle(SizeType.Absolute,115));stack.RowStyles.Add(new RowStyle(SizeType.Percent,100));stack.RowStyles.Add(new RowStyle(SizeType.Absolute,41));
        Controls.Add(stack);
        var hero=header; hero.Dock=DockStyle.Fill; hero.Margin=new Padding(0,0,0,9);
        stack.Controls.Add(hero,0,0);
        var toolbar=new FlowLayoutPanel{Dock=DockStyle.Fill,WrapContents=false,Margin=new Padding(0,0,0,5)};
        var studio=Action("Phone Studio",false);
        foreach(var btn in new[]{usb,wifi,adb,stop,studio})toolbar.Controls.Add(btn);
        studio.Click+=(s,e)=>{
            if(bridge==null||wifiMode){MessageBox.Show(this,"Connect the phone in USB mode first.","Phone Studio");return;}
            using(var f=new PhoneEditor(bridge))f.ShowDialog(this);
        };
        output.Items.AddRange(new object[]{"Xbox 360 / XInput","DualShock 4 / Preview"});output.SelectedIndex=0;ThemeCombo(output);toolbar.Controls.Add(output);
        stack.Controls.Add(toolbar,0,1);
        var card=new NeonCard{Dock=DockStyle.Fill,BackColor=Card,Padding=new Padding(15),Margin=new Padding(0,2,0,8)};
        mode.ForeColor=Mint;mode.Location=new Point(16,10);card.Controls.Add(mode);
        status.ForeColor=TextInk;status.Font=new Font("Segoe UI Semibold",11);status.Location=new Point(16,32);card.Controls.Add(status);
        hint.Location=new Point(16,57);card.Controls.Add(hint);
        ip.Location=new Point(16,77);card.Controls.Add(ip);
        pair.Location=new Point(17,93);pair.BackColor=Bg;pair.ForeColor=TextInk;pair.BorderStyle=BorderStyle.FixedSingle;pair.Font=new Font("Consolas",10);card.Controls.Add(pair);
        copy.Location=new Point(343,88);copy.Visible=false;card.Controls.Add(copy);
        stack.Controls.Add(card,0,2);
        var feedBar=new FlowLayoutPanel{Dock=DockStyle.Fill,WrapContents=false,Margin=new Padding(0)};
        var gameLabel=Note("GAME FEED",9);gameLabel.Margin=new Padding(0,8,7,0);feedBar.Controls.Add(gameLabel);
        game.Items.AddRange(new object[]{"Off","F1 25 / 2026 Season","Forza Horizon 5 (experimental)","Forza Motorsport","Forza Horizon 6"});game.SelectedIndex=1;
        ThemeCombo(game);game.Margin=new Padding(4,5,6,0);feedBar.Controls.Add(game);
        gamePort.Margin=new Padding(4,5,7,0);gamePort.BackColor=Card;gamePort.ForeColor=TextInk;feedBar.Controls.Add(gamePort);
        feedBar.Controls.Add(applyFeed);stack.Controls.Add(feedBar,0,3);
        race.Dock=DockStyle.Fill;race.Margin=new Padding(0,2,0,9);stack.Controls.Add(race,0,4);
        telemetry.Dock=DockStyle.Fill;telemetry.Margin=new Padding(0);stack.Controls.Add(telemetry,0,5);
        var footer=new FlowLayoutPanel{Dock=DockStyle.Fill,WrapContents=false,Margin=new Padding(0,4,0,0)};
        footer.Controls.Add(debug);driver.Margin=new Padding(5,10,0,0);footer.Controls.Add(driver);stack.Controls.Add(footer,0,6);
        usb.Click+=(s,e)=>StartUsb(true);wifi.Click+=(s,e)=>StartWifi();stop.Click+=(s,e)=>CloseReceiver(true);
        adb.Click+=(s,e)=>AdbSetup();copy.Click+=(s,e)=>{if(wifiMode&&pair.TextLength>0)Clipboard.SetText(pair.Text);};
        timer.Tick+=(s,e)=>{RefreshState();race.Set(feed.Current,gameError??feed.Status??"Choose a game feed");};
        game.SelectedIndexChanged+=(s,e)=>{if(loadingFeed)return;gamePort.Value=savedPorts[Math.Max(0,game.SelectedIndex)];StartFeed();};applyFeed.Click+=(s,e)=>StartFeed();
        if(!preview){Shown+=(s,e)=>{RestoreFeed();timer.Start();StartFeed();StartUsb(false);};FormClosing+=(s,e)=>{timer.Stop();CloseReceiver(false);feed.Dispose();};}
        else{header.SetStatus("USB LINKED",true);driver.Text="MONITOR ONLY  /  Virtual gamepad driver unavailable";status.Text="USB LINKED";hint.Text="Phone authorized / No pairing code needed";telemetry.Set(new Pad{LX=14600,LT=70,RT=198,Buttons=4352},true);race.Set(new GameSample(GameFeed.F1,251,6,11800,94,1,1,1),"Preview fixture");}
    }
    protected override void OnPaintBackground(PaintEventArgs e) {
        base.OnPaintBackground(e); NeonSkin.Grid(e.Graphics,ClientRectangle,16);
    }
    static void ThemeCombo(ComboBox c){
        c.ForeColor=TextInk;c.BackColor=Card;c.FlatStyle=FlatStyle.Flat;c.DrawMode=DrawMode.OwnerDrawFixed;
        c.DrawItem+=(sender,e)=>{
            bool selected=(e.State&DrawItemState.Selected)!=0;
            using(var bg=new SolidBrush(selected?Line:Card))e.Graphics.FillRectangle(bg,e.Bounds);
            if(e.Index>=0){var r=e.Bounds;r.Inflate(-4,0);TextRenderer.DrawText(e.Graphics,c.GetItemText(c.Items[e.Index]),e.Font,r,c.Enabled?TextInk:Muted,TextFormatFlags.VerticalCenter|TextFormatFlags.EndEllipsis|TextFormatFlags.SingleLine);}
            if((e.State&DrawItemState.Focus)!=0)e.DrawFocusRectangle();
        };
    }
    static Label Note(string text,int size){return new Label{Text=text,Font=new Font("Segoe UI",size),ForeColor=Muted,AutoSize=true};}
    static Button Action(string text,bool primary){
        var b=new NeonButton(primary){Text=text,FlatStyle=FlatStyle.Flat,AutoSize=true,MinimumSize=new Size(86,36),
          Padding=new Padding(9,0,9,0),Margin=new Padding(0,0,8,0),BackColor=primary?Mint:Card,ForeColor=primary?Bg:TextInk,
          Font=new Font("Segoe UI Semibold",10),UseVisualStyleBackColor=false,Cursor=Cursors.Hand};
        b.FlatAppearance.BorderColor=primary?Mint:Line;
        b.FlatAppearance.MouseOverBackColor=primary?Color.FromArgb(165,246,251):Line;
        return b;
    }
    void StartFeed(){
        gameError=null;try{var selection=(GameFeed)game.SelectedIndex;feed.Listen(selection,(int)gamePort.Value);SaveFeed();race.Set(GameSample.Empty,feed.Status);}
        catch(SocketException){gameError="UDP port busy. Choose a free port here and in the game.";}
    }
    void AdbSetup(){
        var found=UsbBridge.Find(adbPath);
        if(found==null){
            var r=MessageBox.Show(this,"CircuitPad uses Google’s Android Platform Tools. Download the Windows ZIP, extract platform-tools next to the receiver, then click USB Connect.\r\n\r\nYes: Open the official download page.\r\nNo: Choose an existing adb.exe.",
                "Set up Android USB debugging",MessageBoxButtons.YesNoCancel,MessageBoxIcon.Information);
            if(r==DialogResult.Yes){try{Process.Start(new ProcessStartInfo(HelpUrl){UseShellExecute=true});}catch{}return;}
            if(r!=DialogResult.No)return;
        }
        using(var ofd=new OpenFileDialog{Title="Choose adb.exe from Google Platform Tools",Filter="Android Debug Bridge|adb.exe",CheckFileExists=true}){
            if(found!=null)ofd.InitialDirectory=Path.GetDirectoryName(found);
            if(ofd.ShowDialog(this)==DialogResult.OK){adbPath=ofd.FileName;if(bridge!=null)bridge.Refresh(adbPath);}
        }
    }
    void StartUsb(bool retry){
        if(!wifiMode&&bridge!=null){if(retry)bridge.Refresh(adbPath);return;}
        CloseReceiver(false);wifiMode=false;
        try{server=new Receiver(false,debug.Checked,dualShock:Dual,dashboard:()=>feed.Current,listenPort:0);bridge=new UsbBridge(server,adbPath);}
        catch(SocketException e){hint.Text="Couldn’t open the receiver: "+e.SocketErrorCode;return;}
        mode.Text="USB MODE   /   AUTO-DETECT";ip.Text="Private cable link. No pairing code, Wi-Fi or tethering.";
        pair.Visible=copy.Visible=false;debug.Enabled=false;output.Enabled=false;stop.Enabled=true;RefreshState();
    }
    void StartWifi(){
        if(wifiMode&&server!=null)return;
        CloseReceiver(false);wifiMode=true;
        try{server=new Receiver(true,debug.Checked,dualShock:Dual,dashboard:()=>feed.Current);}
        catch(SocketException e){hint.Text="Couldn’t open the receiver: "+e.SocketErrorCode;return;}
        mode.Text="WI-FI MODE   /   PAIRING REQUIRED";
        ip.Text="PC  "+LocalIPs()+"   |   Enter the temporary code on your phone.";
        pair.Text=server.Code;pair.Visible=copy.Visible=true;debug.Enabled=false;output.Enabled=false;stop.Enabled=true;RefreshState();
    }
    void CloseReceiver(bool showText){
        var b=bridge;bridge=null;if(b!=null)b.Dispose();
        if(server!=null){server.Dispose();server=null;}
        if(!showText&&b!=null)b.Join(850);
        wifiMode=false;pair.Clear();pair.Visible=copy.Visible=false;stop.Enabled=false;debug.Enabled=true;output.Enabled=true;
        if(showText){header.SetStatus("STOPPED",false);mode.Text="STOPPED";status.Text="NO INPUT";hint.Text="Click USB Connect or Wi-Fi to start again.";ip.Text="All controller inputs are neutral.";driver.Text="Receiver stopped";}
        telemetry.Set(new Pad(),false);
    }
    void RefreshState(){
        if(server==null)return;
        var ready=server.Status=="Phone connected";
        status.Text=ready?(wifiMode?"WI-FI LINKED":"USB LINKED"):(wifiMode?"WAITING FOR WI-FI":"WAITING FOR USB");
        status.ForeColor=ready?Mint:TextInk;
        header.SetStatus(status.Text,ready);
        if(wifiMode)hint.Text=ready?"Phone connected. Live inputs below.":"Keep both devices on the same trusted private network.";
        else if(bridge!=null)hint.Text=bridge.Detail;
        bool active=server.Driver.IndexOf("controller ready",StringComparison.OrdinalIgnoreCase)>=0;
        driver.Text=active?(Dual?"DUALSHOCK OUTPUT READY":"XBOX OUTPUT READY"):debug.Checked?"INPUT MONITOR ONLY":"MONITOR ONLY  /  Virtual Xbox driver unavailable";
        driver.ForeColor=active?Mint:Amber;
        telemetry.Set(server.Last,ready);
    }
    static string LocalIPs(){
        return string.Join(" / ",NetworkInterface.GetAllNetworkInterfaces().Where(n=>n.OperationalStatus==OperationalStatus.Up)
           .SelectMany(n=>n.GetIPProperties().UnicastAddresses).Select(a=>a.Address)
           .Where(a=>a.AddressFamily==AddressFamily.InterNetwork&&!IPAddress.IsLoopback(a)&&!a.ToString().StartsWith("169.254."))
           .Select(a=>a.ToString()).Take(3));
    }
}

}


