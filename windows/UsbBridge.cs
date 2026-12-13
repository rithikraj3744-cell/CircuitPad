using System;
using System.Diagnostics;
using System.IO;
using System.Linq;
using System.Text.RegularExpressions;
using System.Threading;

namespace CircuitPad {
internal sealed class UsbBridge : IDisposable {
    const int PhonePort=38476;
    const string Package="in.circuitpad.futuristic";
    const string Component=Package+"/in.circuitpad.control.UsbSetupReceiver";
    static readonly object mappingGate=new object();
    static UsbBridge mappingOwner;
    readonly Thread thread;
    readonly AutoResetEvent wake=new AutoResetEvent(false);
    readonly Receiver server;
    volatile string adbPath;
    volatile bool stopped;
    volatile string detail="Looking for an authorized USB phone…";
    public string Detail {get {return detail;}}
    string device, mapped, mappedAdb, mappedTarget;
    volatile string linked;
    volatile bool sent;
    public UsbBridge(Receiver server, string customPath) {
        this.server=server;adbPath=customPath;
        thread=new Thread(Run){IsBackground=true,Name="CircuitPad Auto USB"};thread.Start();
    }
    public void Refresh(string customPath) {adbPath=customPath;linked=null;sent=false;wake.Set();}
    public static string Find(string customPath) {
        var root=AppDomain.CurrentDomain.BaseDirectory;
        var local=Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData);
        var home=Environment.GetFolderPath(Environment.SpecialFolder.UserProfile);
        string[] candidates={customPath,Path.Combine(root,"platform-tools","adb.exe"),
            Path.Combine(root,"..","platform-tools","adb.exe"),
            Path.Combine(local,"Android","Sdk","platform-tools","adb.exe"),
            Path.Combine(home,"Downloads","platform-tools","adb.exe")};
        foreach(var p in candidates)if(!string.IsNullOrEmpty(p)&&File.Exists(p))return Path.GetFullPath(p);
        foreach(var k in new[]{"ANDROID_HOME","ANDROID_SDK_ROOT"}){
            var sdk=Environment.GetEnvironmentVariable(k);
            if(!string.IsNullOrWhiteSpace(sdk)){var p=Path.Combine(sdk,"platform-tools","adb.exe");if(File.Exists(p))return Path.GetFullPath(p);}
        }
        foreach(string d in (Environment.GetEnvironmentVariable("PATH")??"").Split(';')){
            if(string.IsNullOrWhiteSpace(d))continue;
            try{var p=Path.Combine(d.Trim('"'),"adb.exe");if(File.Exists(p))return Path.GetFullPath(p);}catch(ArgumentException){}
        }
        return null;
    }
    struct Result {public int Code;public string Out;public string Error;}
    static Result Adb(string exe,string args) {
        using(var proc=new Process()){
            proc.StartInfo=new ProcessStartInfo(exe,args){CreateNoWindow=true,UseShellExecute=false,RedirectStandardOutput=true,RedirectStandardError=true};
            try{
                proc.Start();var o=proc.StandardOutput.ReadToEndAsync();var e=proc.StandardError.ReadToEndAsync();
                if(!proc.WaitForExit(5200)){try{proc.Kill();}catch{}return new Result{Code=-1,Out="",Error="timed out"};}
                return new Result{Code=proc.ExitCode,Out=o.GetAwaiter().GetResult(),Error=e.GetAwaiter().GetResult()};
            }catch(Exception ex){return new Result{Code=-1,Out="",Error=ex.GetType().Name};}
        }
    }
    internal string PhoneEdit(string payload){
        string serial=linked,adb=Find(adbPath);
        if(stopped||!sent||server.Status!="Phone connected"||adb==null||serial==null||
            !Regex.IsMatch(serial,@"\A[A-Za-z0-9._-]{1,96}\z"))
            throw new InvalidOperationException("Use USB Connect with CircuitPad open on your unlocked phone.");
        if(payload==null||payload.Length>2048||!Regex.IsMatch(payload,@"\A[A-Za-z0-9_-]+\z"))
            throw new InvalidOperationException("Invalid editor request.");
        var result=Adb(adb,Prefix(serial)+"shell am broadcast -a "+Package+".USB_EDITOR -n "+Component+
            " --es session "+server.Code+" --es payload "+payload);
        if(result.Code!=0)throw new InvalidOperationException("USB editor did not respond. Check the cable and reopen CircuitPad.");
        var m=Regex.Match(result.Out,"\\bdata=\"([A-Za-z0-9_-]+)\"");
        if(!m.Success)throw new InvalidOperationException("Install Android CircuitPad 0.5.14 or newer, then open it on your phone.");
        return m.Groups[1].Value;
    }
    static string Prefix(string serial){return "-s "+serial+" ";}
    static string Problem(string line) {
        string s=(line??"").ToLowerInvariant();
        if(s.Contains("unauthorized"))return "Unlock your phone and tap Allow USB debugging.";
        if(s.Contains("more than one"))return "Keep just one Android phone connected over USB.";
        if(s.Contains("offline"))return "Phone is offline. Unlock it or reconnect the cable.";
        if(s.Contains("timed out"))return "ADB didn’t answer. Reconnect the cable.";
        return "Plug in an Android phone with USB debugging enabled.";
    }
    void Run(){
        try{
            while(!stopped){
                try{Cycle();}catch(Exception){detail="USB check failed. Try reconnecting the phone.";}
                wake.WaitOne(1300);
            }
        }finally{Release();}
    }
    long nextSetupAttempt;
    void Cycle(){
        string adb=Find(adbPath);
        if(adb==null){detail="ADB not found. Use ADB setup to select Google’s adb.exe.";return;}
        var result=Adb(adb,"-d get-serialno");if(stopped)return;
        string serial=result.Out.Trim();
        if(result.Code!=0||!Regex.IsMatch(serial,@"\A[A-Za-z0-9._-]{1,96}\z")){
            if(device!=null){device=null;linked=null;Release();}
            detail=Problem(result.Error+" "+result.Out);return;
        }
        var state=Adb(adb,Prefix(serial)+"get-state");
        if(stopped)return;
        if(state.Code!=0||state.Out.Trim()!="device"){
            if(device!=null){device=null;linked=null;Release();}
            detail=Problem(state.Error+" "+state.Out);return;
        }
        if(device!=serial){linked=null;Release();device=serial;}
        if(linked==serial){
            if(sent){
                long now=Receiver.Now;
                if(server.Status=="Phone connected")nextSetupAttempt=now+3500;
                else if(now>=nextSetupAttempt){
                    nextSetupAttempt=now+3500;
                    var retryPrefix=Prefix(serial);
                    Adb(adb,retryPrefix+"shell am broadcast -a "+Package+".USB_SETUP -n "+Component+" --es session "+server.Code);
                }
            }
            if(sent)detail=server.Status=="Phone connected"?"USB linked. No pairing code needed.":"Phone authorized. Open CircuitPad or click USB Connect again.";
            return;
        }
        detail="Preparing the private USB connection…";
        string prefix=Prefix(serial);
        // Check the version before changing the cable mapping or opening the app.
        var version=Adb(adb,prefix+"shell dumpsys package "+Package);
        if(stopped)return;
        if(version.Code!=0||!SupportsPreviewVersion(version.Out)){
            detail="Install the matching CircuitPad APK.";return;
        }
        lock(mappingGate){
            if(stopped)return;
            string target="tcp:"+server.HostPort;
            var reversed=Adb(adb,prefix+"reverse --no-rebind tcp:"+PhonePort+" "+target);
            if(reversed.Code!=0){
                // Only adopt a mapping already pointing at our own loopback listener.
                // Never replace another app's ADB mapping.
                var listing=Adb(adb,prefix+"reverse --list");
                if(!HasMapping(listing,target)){
                    detail="CircuitPad USB port already mapped. Unplug/replug the phone and retry.";return;
                }
            }
            mapped=serial;mappedAdb=adb;mappedTarget=target;mappingOwner=this;
        }
        if(stopped)return;
        var launched=Adb(adb,prefix+"shell am start -n "+Package+"/in.circuitpad.control.MainActivity");
        if(stopped)return;
        if(launched.Code!=0||launched.Out.Contains("Error")||launched.Error.Contains("Error")){linked=serial;detail="Couldn’t open CircuitPad. Unlock the phone and try again.";return;}
        var setup=Adb(adb,prefix+"shell am broadcast -a "+Package+".USB_SETUP -n "+Component+" --es session "+server.Code);
        if(stopped)return;
        if(setup.Code!=0||!Regex.IsMatch(setup.Out,@"result=-1(?:\b|$)")){linked=serial;detail="USB setup wasn’t accepted. Update the APK and unlock the phone.";return;}
        sent=true;nextSetupAttempt=Receiver.Now+3500;linked=serial;detail="USB authorized. Waiting for the app…";
    }
    internal static bool SupportsPreviewVersion(string packageDump){
        var m=Regex.Match(packageDump??"", @"(?m)^\s*versionCode=([0-9]+)(?:\s|$)");
        int code; return m.Success && int.TryParse(m.Groups[1].Value,out code) && code>=1;
    }
    static bool HasMapping(Result listing,string target){
        return listing.Code==0&&listing.Out.Split('\n').Any(row=>Regex.IsMatch(row.TrimEnd(),@"(?:^|\s)tcp:"+PhonePort+@"\s+"+Regex.Escape(target)+@"$"));
    }
    void Release(){
        lock(mappingGate){
            if(mappingOwner==this&&mapped!=null){
                var current=Adb(mappedAdb,Prefix(mapped)+"reverse --list");
                if(HasMapping(current,mappedTarget))Adb(mappedAdb,Prefix(mapped)+"reverse --remove tcp:"+PhonePort);
                mappingOwner=null;
            }
            mapped=mappedAdb=mappedTarget=null;
        }
    }
    public void Dispose(){stopped=true;wake.Set();}
    public bool Join(int ms){return thread.Join(ms);}
}
}
