import hashlib, re, zipfile
from pathlib import Path
root=Path.cwd()
pad=(root/'src/in/circuitpad/control/PadView.java').read_text(encoding='utf-8')
main=(root/'src/in/circuitpad/control/MainActivity.java').read_text(encoding='utf-8')
face=(root/'src/in/circuitpad/control/CarbonFace.java').read_text(encoding='utf-8')
f=re.compile(r'"([^"]+)",[^,]+,([.0-9]+)f,([.0-9]+)f,([.0-9]+)f,([.0-9]+)f,')
def parse(s): return [(n,*map(float,(x,y,w,h))) for n,x,y,w,h in f.findall(s)]
body=pad.split('void loadCarbon(){')[1].split('static Control[] carbonPedals')[0]
pedals=parse(pad.split('static Control[] carbonPedals')[1].split('void loadRace')[0])
base=parse(body)
for mode, controls in [('Combined',base+pedals[-1:]),('Split',base+pedals[:2])]:
    assert len(controls)==(21 if mode=='Combined' else 22),controls
    for i,(name,x,y,w,h) in enumerate(controls):
        assert x-w/2>=0 and x+w/2<=1 and y-h/2>=0 and y+h/2<=1,(name,x,y,w,h)
        assert w>=.04 and h>=.08,(name,w,h)
        for n,u,v,p,q in controls[i+1:]:
            assert abs(x-u)>=(w+p)/2-.001 or abs(y-v)>=(h+q)/2-.001,(name,n)
        assert abs(x-.510)>=(w+.135)/2 or abs(y-.468)>=(h+.120)/2,(name,'badge hotspot')
    print(f'PASS: {mode} Carbon layout: {len(controls)} targets, no overlaps (including badge) or out-of-bounds controls')
assert 'getBoolean("carbon_theme_053",false)' in main
for key in ['layout','split_pedals','race_dash_','race_wheel_']:
    assert '"carbon_'+key+'":"' + key + '"' in main,key
assert 'clear();prefs.edit().putBoolean("carbon_theme_053",selected).apply();' in main
assert 'pad.load();showDash();hub.setText(pad.edit?"BUTTON STYLE":cockpitName());clear();' in main
assert 'link.send(Input.ZERO)' in main and 'hid.send(Input.ZERO)' in main
assert 'if(app.carbon()){loadCarbon();return;}' in pad and 'app.prefs.edit().putString(app.layoutKey(app.profile),layout())' in pad
assert 'v?separate.getId()' in main and 'app.carbon()?carbonPedals(split):pedals(split)' in pad
assert 't.valid,RaceCluster.gear(t.gear),t.rpm,t.speedKmh' in pad
assert 'carbonLogoYear' in face and 'carbonLogoTeam' in face
print('PASS: source wiring for default Neon, separate persisted preferences, neutral-on-switch, actual telemetry, badge state')
assets=Path.home()/'CircuitPadCarbonInputs'/'CircuitPad-F1-Team-Icons.zip'
apk=root.parent/'dist/CircuitPad-Future-0.5.3-preview.apk'
with zipfile.ZipFile(assets) as ads, zipfile.ZipFile(apk) as binary:
    wanted=[n for n in ads.namelist() if n.endswith('.png')]
    packed=[n for n in binary.namelist() if n.startswith('assets/teams/') and n.endswith('.png')]
    assert set(wanted)==set(packed)
    for a in wanted: assert ads.read(a)==binary.read(a)
    counts={year:sum('/'+year+'/' in n for n in packed) for year in ('2025','2026')}
    assert counts=={'2025':10,'2026':11},counts
    ids=re.findall(r'\{"([a-z-]+)","',face)
    for year in ('2025','2026'):
        expected=[x for x in ids if not (year=='2025' and x in ('audi','cadillac')) and not (year=='2026' and x=='kick-sauber')]
        assert set(expected)=={Path(x).stem for x in packed if f'/{year}/' in x},expected
    print('PASS: all 21 year-specific PNGs inside APK exactly match approved assets and menu (2025: 10; 2026: 11)')
print('FINAL SHA256:',hashlib.sha256(apk.read_bytes()).hexdigest().upper())

