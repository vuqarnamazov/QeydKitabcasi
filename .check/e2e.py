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
adb('install',OLD); seed(ring=100000); T0=time.time(); adb('install','-r',NEW); sh(f'pm grant {P} android.permission.POST_NOTIFICATIONS'); start()
tap('Ödənişlər',True); tap('Əlavə et'); tap('',cls='android.widget.EditText'); sh('input text 99.5'); sh('input keyevent 4'); tap('Saxla'); sh('input keyevent 3')
run=lambda: 'AlarmService' in sh(f'dumpsys activity services {P} | grep ServiceRecord')
def ring(btn):
    for _ in range(80):
        if run(): break
        time.sleep(2)
    ok('ringing',run()); sh('cmd statusbar expand-notifications'); time.sleep(2); t=time.time(); hit=tap(btn); r=run(); print('sec',time.time()-t); shot('n_'+btn[:3]); ok('button '+btn,hit and not r); sh('cmd statusbar collapse')
ring('10 dəqiqə sonra'); d=sh(f'dumpsys alarm | grep "tag=.*{P}"'); ok('snoozed alarm','SNOOZED' in d)
sh('cmd alarm set-time '+str(int(time.time()*1000)+11*60000)); sh('su 0 date @'+str(int(time.time())+11*60)); time.sleep(3)
ring('Dayandır')
