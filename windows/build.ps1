$ErrorActionPreference='Stop'
$p=Split-Path $PSScriptRoot;$fw="$env:WINDIR\Microsoft.NET\Framework64\v4.0.30319";$bin="$p\dist\Windows";$dll="$p\vendor\Nefarius.ViGEm.Client.dll";$out="$bin\CircuitPadFuturisticReceiver.exe";Set-Location $PSScriptRoot
New-Item -ItemType Directory -Force $bin | Out-Null
New-Item -ItemType Directory -Force $bin | Out-Null
& "$fw\csc.exe" /nologo /target:winexe /platform:x64 /optimize+ /utf8output /win32icon:RaceDash.ico /r:"$dll" /r:"$fw\netstandard.dll" /r:System.Windows.Forms.dll /r:System.Drawing.dll /r:System.Web.Extensions.dll /out:"$out" Receiver.cs Tests.cs UsbBridge.cs Dashboard.cs Telemetry.cs DualOutput.cs GameTelemetry.cs GameTests.cs RacePanel.cs NeonSkin.cs PhoneEditor.cs Branding.cs
if($LASTEXITCODE){throw 'Windows build failed'}
Copy-Item -LiteralPath $dll -Destination $bin -Force
foreach($test in '--self-test','--output-recovery-test','--preview','--phone-editor-test','--phone-editor-preview'){
  $t=Start-Process -FilePath $out -ArgumentList $test -WorkingDirectory $bin -WindowStyle Hidden -PassThru -Wait
  "$test exit $($t.ExitCode)";if($t.ExitCode){throw "Failed $test"}
}
Get-ChildItem $bin | select Name,Length
