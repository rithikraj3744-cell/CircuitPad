$ErrorActionPreference='Stop'
Set-Location $PSScriptRoot
$root=Split-Path $PSScriptRoot
$dist=Join-Path $root 'dist'
$bin=Join-Path $dist 'Windows'
$out=Join-Path $PSScriptRoot 'out'
New-Item -ItemType Directory -Force $out|Out-Null
$msi=Join-Path $dist 'CircuitPad-Setup-0.5.4.msi'
if(Test-Path -LiteralPath $msi){Remove-Item -LiteralPath $msi}
$files=@(
    @{Id='ReceiverExe'; Name='CircuitPadFuturisticReceiver.exe'; Path=(Join-Path $bin 'CircuitPadFuturisticReceiver.exe')},
    @{Id='ViGEmDll'; Name='Nefarius.ViGEm.Client.dll'; Path=(Join-Path $bin 'Nefarius.ViGEm.Client.dll')},
    @{Id='StartHere'; Name='START-HERE.md'; Path=(Join-Path $root 'docs\START-HERE.md')},
    @{Id='NetMit'; Name='ViGEm.NET-MIT.txt'; Path=(Join-Path $root 'docs\ViGEm.NET-MIT.txt')},
    @{Id='ClientMit'; Name='ViGEmClient-MIT.txt'; Path=(Join-Path $root 'docs\ViGEmClient-MIT.txt')}
)
$cab=Join-Path $out 'payload.cab'
$ddf=Join-Path $out 'payload.ddf'
$parts=@('.OPTION EXPLICIT','.Set CabinetNameTemplate=payload.cab',('.Set DiskDirectoryTemplate="'+$out+'"'),'.Set DiskDirectory1=','.Set MaxDiskSize=0','.Set Cabinet=on','.Set Compress=on','.Set CompressionType=MSZIP')
# DiskDirectoryTemplate is absolute; do not override it with DiskDirectory1.
$parts=$parts|Where-Object {$_ -ne '.Set DiskDirectory1='}
foreach($f in $files){if(!(Test-Path -LiteralPath $f.Path)){throw "Missing $($f.Name)"};$parts+=('"'+$f.Path+'" '+$f.Id)}
$parts|Set-Content -LiteralPath $ddf -Encoding Ascii
Push-Location $out
try{ & "$env:WINDIR\System32\makecab.exe" /F $ddf | Out-Null; if($LASTEXITCODE){throw 'Cabinet failed'} }
finally{Pop-Location}
if(!(Test-Path -LiteralPath $cab)){throw 'Installer cabinet missing'}

Add-Type -Path (Join-Path $PSScriptRoot 'CircuitMsi.cs')
$db=[CircuitMsi]::new($msi)
function Run-Sql([string]$S){$db.Sql($S)}
function New-Row([string]$Table,[string[]]$Columns,[object[]]$Values){
    $b=[string][char]96
    $cols=($Columns|ForEach-Object {$b+$_+$b}) -join ','
    $qs=($Values|ForEach-Object {'?'}) -join ','
    $db.Insert(('INSERT INTO '+$b+$Table+$b+' ('+$cols+') VALUES ('+$qs+')'),$Values)
}
$ddl=@(
'CREATE TABLE <Icon> (<Name> CHAR(72) NOT NULL, <Data> OBJECT NOT NULL PRIMARY KEY <Name>)',
'CREATE TABLE <Upgrade> (<UpgradeCode> CHAR(38) NOT NULL, <VersionMin> CHAR(20), <VersionMax> CHAR(20), <Language> CHAR(255), <Attributes> LONG NOT NULL, <Remove> CHAR(255), <ActionProperty> CHAR(72) NOT NULL PRIMARY KEY <UpgradeCode>, <VersionMin>, <VersionMax>, <Language>, <Attributes>)',
'CREATE TABLE <Property> (<Property> CHAR(72) NOT NULL, <Value> CHAR(0) NOT NULL LOCALIZABLE PRIMARY KEY <Property>)',
'CREATE TABLE <Directory> (<Directory> CHAR(72) NOT NULL, <Directory_Parent> CHAR(72), <DefaultDir> CHAR(255) NOT NULL LOCALIZABLE PRIMARY KEY <Directory>)',
'CREATE TABLE <Component> (<Component> CHAR(72) NOT NULL, <ComponentId> CHAR(38), <Directory_> CHAR(72) NOT NULL, <Attributes> SHORT NOT NULL, <Condition> CHAR(255), <KeyPath> CHAR(72) PRIMARY KEY <Component>)',
'CREATE TABLE <Feature> (<Feature> CHAR(38) NOT NULL, <Feature_Parent> CHAR(38), <Title> CHAR(64) LOCALIZABLE, <Description> CHAR(255) LOCALIZABLE, <Display> SHORT, <Level> SHORT NOT NULL, <Directory_> CHAR(72), <Attributes> SHORT NOT NULL PRIMARY KEY <Feature>)',
'CREATE TABLE <FeatureComponents> (<Feature_> CHAR(38) NOT NULL, <Component_> CHAR(72) NOT NULL PRIMARY KEY <Feature_>, <Component_>)',
'CREATE TABLE <File> (<File> CHAR(72) NOT NULL, <Component_> CHAR(72) NOT NULL, <FileName> CHAR(255) NOT NULL LOCALIZABLE, <FileSize> LONG NOT NULL, <Version> CHAR(72), <Language> CHAR(20), <Attributes> SHORT, <Sequence> SHORT NOT NULL PRIMARY KEY <File>)',
'CREATE TABLE <Media> (<DiskId> SHORT NOT NULL, <LastSequence> LONG NOT NULL, <DiskPrompt> CHAR(64) LOCALIZABLE, <Cabinet> CHAR(255), <VolumeLabel> CHAR(32), <Source> CHAR(72) PRIMARY KEY <DiskId>)',
'CREATE TABLE <Registry> (<Registry> CHAR(72) NOT NULL, <Root> SHORT NOT NULL, <Key> CHAR(255) NOT NULL LOCALIZABLE, <Name> CHAR(255) LOCALIZABLE, <Value> CHAR(0) LOCALIZABLE, <Component_> CHAR(72) NOT NULL PRIMARY KEY <Registry>)',
'CREATE TABLE <RemoveFile> (<FileKey> CHAR(72) NOT NULL, <Component_> CHAR(72) NOT NULL, <FileName> CHAR(255) LOCALIZABLE, <DirProperty> CHAR(72) NOT NULL, <InstallMode> SHORT NOT NULL PRIMARY KEY <FileKey>)',
'CREATE TABLE <Shortcut> (<Shortcut> CHAR(72) NOT NULL, <Directory_> CHAR(72) NOT NULL, <Name> CHAR(128) NOT NULL LOCALIZABLE, <Component_> CHAR(72) NOT NULL, <Target> CHAR(72) NOT NULL, <Arguments> CHAR(255), <Description> CHAR(255) LOCALIZABLE, <Hotkey> SHORT, <Icon_> CHAR(72), <IconIndex> SHORT, <ShowCmd> SHORT, <WkDir> CHAR(72), <DisplayResourceDLL> CHAR(255), <DisplayResourceId> LONG, <DescriptionResourceDLL> CHAR(255), <DescriptionResourceId> LONG PRIMARY KEY <Shortcut>)'
)
foreach($s in $ddl){Run-Sql ($s.Replace('<',([string][char]96)).Replace('>',([string][char]96)))}
foreach($t in 'InstallExecuteSequence','InstallUISequence','AdminExecuteSequence','AdminUISequence'){
    Run-Sql ("CREATE TABLE <$t> (<Action> CHAR(72) NOT NULL, <Condition> CHAR(255), <Sequence> SHORT PRIMARY KEY <Action>)".Replace('<',([string][char]96)).Replace('>',([string][char]96)))
}
$p=@{ProductName='CircuitPad';Manufacturer='Rithikraj';ProductVersion='0.5.4';ProductLanguage='1033';ProductCode='{63D605DD-5BEC-4566-97C9-030008EA154D}';UpgradeCode='{EDD9E83F-CBA1-4BFD-A327-4E663E9EF933}';INSTALLLEVEL='1';SecureCustomProperties='OLD_RACE_DASH';ARPPRODUCTICON='RaceDash.ico';ARPNOMODIFY='1';MSIRESTARTMANAGERCONTROL='DisableShutdown';ARPCOMMENTS='Separate preview. Does not replace Race Dash or CircuitPad 0.2.0.'}
foreach($key in $p.Keys){New-Row Property @('Property','Value') @($key,$p[$key])}
New-Row Directory @('Directory','Directory_Parent','DefaultDir') @('TARGETDIR',$null,'SourceDir')
New-Row Directory @('Directory','Directory_Parent','DefaultDir') @('LocalAppDataFolder','TARGETDIR','.')
New-Row Directory @('Directory','Directory_Parent','DefaultDir') @('ProgramsFolder','LocalAppDataFolder','Programs')
New-Row Directory @('Directory','Directory_Parent','DefaultDir') @('INSTALLFOLDER','ProgramsFolder','CPFUTUR|CircuitPad Futuristic Preview')
New-Row Directory @('Directory','Directory_Parent','DefaultDir') @('ProgramMenuFolder','TARGETDIR','.')
New-Row Directory @('Directory','Directory_Parent','DefaultDir') @('PreviewMenu','ProgramMenuFolder','CIRCPAD|CircuitPad')
New-Row Component @('Component','ComponentId','Directory_','Attributes','KeyPath') @('PreviewFiles','{6CFD7FF6-7967-4775-B8FD-4F3AABC52AC4}','INSTALLFOLDER',260,'PreviewFilesKey')
New-Row Component @('Component','ComponentId','Directory_','Attributes','KeyPath') @('MenuShortcuts','{4FE8D9EE-28C0-44D2-B24C-4D473E85D42B}','PreviewMenu',260,'PreviewMenuKey')
New-Row Feature @('Feature','Title','Description','Display','Level','Directory_','Attributes') @('PreviewFeature','CircuitPad','Android gamepad receiver.',1,1,'INSTALLFOLDER',0)
foreach($c in 'PreviewFiles','MenuShortcuts'){New-Row FeatureComponents @('Feature_','Component_') @('PreviewFeature',$c)}
$regKey='Software\CircuitPad\FuturisticPreview'
New-Row Registry @('Registry','Root','Key','Name','Value','Component_') @('PreviewFilesKey',1,$regKey,'Installed','#1','PreviewFiles')
New-Row Registry @('Registry','Root','Key','Name','Value','Component_') @('PreviewMenuKey',1,$regKey,'Shortcut','#1','MenuShortcuts')
New-Row RemoveFile @('FileKey','Component_','DirProperty','InstallMode') @('RemovePreviewDir','PreviewFiles','INSTALLFOLDER',2)
New-Row RemoveFile @('FileKey','Component_','DirProperty','InstallMode') @('RemoveMenuDir','MenuShortcuts','PreviewMenu',2)
New-Row Upgrade @('UpgradeCode','VersionMax','Attributes','ActionProperty') @($p.UpgradeCode,'0.5.4',0,'OLD_RACE_DASH')
$db.AddIcon((Join-Path $root 'brand\RaceDash.ico'))
New-Row Shortcut @('Shortcut','Directory_','Name','Component_','Target','Description','Icon_','IconIndex','ShowCmd','WkDir') @('PreviewLink','PreviewMenu','CIRCPAD|CircuitPad','MenuShortcuts','[#ReceiverExe]','CircuitPad receiver','RaceDash.ico',0,1,'INSTALLFOLDER')
$sequence=0
foreach($f in $files){
    $sequence++
    New-Row File @('File','Component_','FileName','FileSize','Attributes','Sequence') @($f.Id,'PreviewFiles',$f.Name,[int](Get-Item -LiteralPath $f.Path).Length,16896,[int]$sequence)
}
New-Row Media @('DiskId','LastSequence','Cabinet') @(1,[int]$sequence,'#payload.cab')
$db.AddCabinet($cab)
$common=[ordered]@{CostInitialize=800;FileCost=900;CostFinalize=1000}
$exec=[ordered]@{FindRelatedProducts=200;InstallValidate=1400;InstallInitialize=1500;RemoveExistingProducts=1525;ProcessComponents=1600;UnpublishFeatures=1800;RemoveRegistryValues=2600;RemoveShortcuts=3200;RemoveFiles=3500;RemoveFolders=3600;CreateFolders=3700;InstallFiles=4000;CreateShortcuts=4500;WriteRegistryValues=5000;RegisterUser=6000;RegisterProduct=6100;PublishFeatures=6300;PublishProduct=6400;InstallFinalize=6600}
$admin=[ordered]@{InstallValidate=1400;InstallInitialize=1500;InstallAdminPackage=3900;InstallFiles=4000;InstallFinalize=6600}
function Add-Sequence([string]$Table,$Actions){foreach($action in $Actions.Keys){New-Row $Table @('Action','Sequence') @($action,[int]$Actions[$action])}}
Add-Sequence InstallExecuteSequence $common
Add-Sequence InstallExecuteSequence $exec
Add-Sequence AdminExecuteSequence $common
Add-Sequence AdminExecuteSequence $admin
Add-Sequence InstallUISequence $common
Add-Sequence InstallUISequence ([ordered]@{FindRelatedProducts=200;ExecuteAction=1300})
Add-Sequence AdminUISequence $common
Add-Sequence AdminUISequence ([ordered]@{FindRelatedProducts=200;ExecuteAction=1300})
foreach($v in @(@(1,1252),@(2,'Installation Database'),@(3,'CircuitPad Setup'),@(4,'Rithikraj'),@(7,'x64;1033'),@(9,('{'+[guid]::NewGuid().ToString().ToUpperInvariant()+'}')),@(14,500),@(15,10),@(19,4))){
    $db.Property([uint32]$v[0],$v[1])
}
$db.Save();$db.Dispose()
Get-Item -LiteralPath $msi|Select-Object FullName,Length

