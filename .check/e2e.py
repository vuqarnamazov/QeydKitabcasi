import subprocess as s,time,re,xml.etree.ElementTree as E,os,sys
P='com.qeyd.kitabcasi'; os.makedirs('shots',exist_ok=True)
def sh(c,t=120): return s.run(['adb','shell',c],capture_output=True,text=True,timeout=t).stdout
def adb(*a): r=s.run(['adb',*a],capture_output=True,text=True); print(a[0],r.stdout[-200:],r.stderr[-200:]); return r
def dump():
    for _ in range(6):
        sh('uiautomator dump /sdcard/u.xml'); x=sh('cat /sdcard/u.xml')
        if x.startswith('<?xml'): return E.fromstring(x)
        time.sleep(2)
    return E.fromstring('<a/>')
def texts(): return [n.get('text') or n.get('content-desc') for n in dump().iter('node') if n.get('text') or n.get('content-desc')]
def find(t,last=False,cls=None):
    r=[n for n in dump().iter('node') if (cls and n.get('class')==cls) or (not cls and t in (n.get('text'),n.get('content-desc')))]
    if not r: print('NOTFOUND',t,texts()[:40]); return None
    x=list(map(int,re.findall(r'\d+',r[-1 if last else 0].get('bounds')))); return (x[0]+x[2])//2,(x[1]+x[3])//2
def tap(t,last=False,cls=None):
    p=find(t,last,cls)
    if p: sh(f'input tap {p[0]} {p[1]}'); time.sleep(2)
    return bool(p)
def shot(n):
    time.sleep(1.5); open(f'shots/{n}.png','wb').write(s.run(['adb','exec-out','screencap','-p'],capture_output=True).stdout)
    print('SHOT',n,texts()[:60])
def ok(n,c): print('PASS' if c else 'FAIL',n)
def start(): sh(f'am start -W -n {P}/.MainActivity'); time.sleep(5)
D=86400000
def seed(pin='',ring=0):
    now=int(time.time()*1000)
    import json
    cats=['Qida','Nəqliyyat','Kommunal','Əyləncə','Sağlamlıq','Qida','Ümumi']
    fin=[dict(id=100+i,amount=a,type='xərc',period='aylıq',category=c,note=n,receipt='',recurring=False,time=now-i*D-3600000) for i,(a,c,n) in enumerate(zip([24.6,5.5,62.3,18,33.75,41.2,12],cats,['Bazarlıq','Taksi','İşıq pulu','Kino','','Restoran','']))]
    fin.append(dict(id=200,amount=1450,type='gəlir',period='aylıq',category='Ümumi',note='Maaş',receipt='',recurring=True,time=now-2*D))
    no=[dict(id=1,title='Dərman iç',time=now+ring,repeat='gündəlik',sound=''),dict(id=2,title='Kirayə haqqı',time=now+3*D,repeat='bir dəfə',sound=''),dict(id=3,title='Köhnə görüş',time=now-D,repeat='bir dəfə',sound='')]
    from xml.sax.saxutils import escape
    x='<?xml version="1.0" encoding="utf-8" standalone="yes" ?><map>'+f'<string name="notifications">{escape(json.dumps(no,ensure_ascii=False))}</string><string name="finance">{escape(json.dumps(fin,ensure_ascii=False))}</string><string name="budget">220</string>'+(f'<string name="pin">{pin}</string>' if pin else '')+'</map>'
    open('p.xml','w').write(x); adb('push','p.xml','/data/local/tmp/p.xml'); sh('chmod 644 /data/local/tmp/p.xml')
    print(sh(f'run-as {P} sh -c "mkdir -p shared_prefs; cp /data/local/tmp/p.xml shared_prefs/qeyd_store.xml; ls -l shared_prefs"'))
OLD,NEW=sys.argv[1:3]
adb('install',OLD); seed(ring=D); adb('install','-r',NEW); sh(f'pm grant {P} android.permission.POST_NOTIFICATIONS'); sh('logcat -c'); start(); time.sleep(60); shot('1')
W,H=map(int,re.findall(r'(\d+)x(\d+)',sh('wm size'))[-1])
def swipe(a,b,c,d,ms=250): sh(f'input swipe {int(a)} {int(b)} {int(c)} {int(d)} {ms}'); time.sleep(2)
swipe(W*.8,H*.5,W*.2,H*.5); ok('swipe page','Axtar' in texts() and 'Dərman iç' in texts())
y=find('Xülasə')[1]; swipe(W*.375,y,W*.62,y,600); ok('drag nav','Qəbzi skan et' in texts()); shot('2')
a=find('Əlavə et'); swipe(a[0],a[1],a[0]-W*.5,a[1]-H*.2,600); b=find('Əlavə et'); print(a,b); ok('drag fab',b[0]<a[0]-150); shot('3')
def pick(n):
    adb('push',f'.check/{n}.jpg',f'/sdcard/Pictures/{n}.jpg'); sh(f'am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file:///sdcard/Pictures/{n}.jpg'); time.sleep(4)
    tap('Qalereya'); time.sleep(4); ph=[t for t in texts() if t.startswith('Photo taken')]; print(ph); tap(ph[0]) if ph else shot('picker')
    for _ in range(10):
        t=texts()
        if any('yazıldı' in x or x=='Yeni əməliyyat' for x in t): break
    return t
t=pick('r1'); ok('scan sure',any('17,00' in x for x in t)); print(t); shot('4')
ok('expense total',any('214,35' in x for x in texts()))
t=pick('r2'); print(t); ok('scan unsure opens form','Yeni əməliyyat' in t and '7.40' in t); shot('5'); ok('save visible',find('Saxla') is not None); tap('Saxla'); shot('6'); ok('saved',any('221,75' in x for x in texts()))
sh('cmd uimode night yes'); time.sleep(3); shot('7')
print('LOGERR',sh('logcat -d -s AndroidRuntime:E QeydKitabcasi:E')[-3000:])
sh('ls'); print('SIZE',os.path.getsize(NEW))
