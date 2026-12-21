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
adb('install',OLD); seed(ring=8*60000); T0=time.time()
r=adb('install','-r',NEW); ok('upgrade','Success' in r.stdout)
sh(f'pm grant {P} android.permission.POST_NOTIFICATIONS'); sh('logcat -c'); start()
shot('1_dashboard'); t=texts(); ok('migration',any('Dərman' in str(x) for x in t) and any('Maaş' in str(x) for x in t))
ok('alarm scheduled',f'{P}' in sh(f'dumpsys alarm | grep {P}'))
tap('Xəbərdarlıq'); shot('2_reminders')
tap('Ödənişlər',True); shot('3_finance'); sh('input swipe 500 1500 500 500 300'); shot('4_finance_list')
tap('Əlavə et'); shot('5_txn_editor'); tap('',cls='android.widget.EditText'); sh('input text 99.5'); sh('input keyevent 4'); time.sleep(1); shot('5b_filled'); tap('Saxla'); shot('6_after_add')
tap('Ayarlar',True); shot('7_settings'); tap('Dil'); tap('Русский'); time.sleep(3); shot('8_russian'); tap('Тема'); tap('Тёмная'); shot('9_dark_settings'); tap('Обзор'); shot('10_dark_dash'); tap('Платежи',True); shot('11_dark_finance')

tap('Обзор'); tap('Настройки'); tap('Язык'); tap('Azərbaycanca'); time.sleep(3)
tap('İxrac et'); time.sleep(4); print(texts()[:30]); tap('SAVE') or tap('Save'); time.sleep(4); print('EXPORT',texts()[-6:]); f=sh('ls /sdcard/Download/ /sdcard/Documents/'); print('FILES',f)
b=sh('cat /sdcard/Download/qeyd_backup*'); ok('export file','"finance"' in b and 'Bazarl' in b)
tap('Xülasə'); 
if tap('Bazarlıq'): tap('Sil'); shot('13_deleted')
ok('deleted','Bazarlıq' not in texts())
tap('Ayarlar'); tap('İdxal et'); time.sleep(4); print(texts()[:30]); n=[t for t in texts() if t.startswith('qeyd_backup')]; tap(n[0] if n else '?'); time.sleep(2); shot('14_import'); tap('Əvəz et'); time.sleep(3); print('IMPORT',texts()[-8:]); tap('Xülasə'); ok('import restored','Bazarlıq' in texts()); shot('15_after_import')
tap('Əlavə et'); tap('Yeni xəbərdarlıq'); shot('16_reminder_editor'); sh('input keyevent 4'); sh('input keyevent 4')
sh('input keyevent 3')
print('BUDGET', re.findall(r'android.title=String \((.*?)\)',sh('dumpsys notification --noredact')))
print('LOGERR',sh('logcat -d -s AndroidRuntime:E QeydKitabcasi:E')[-1500:])
w=8*60-(time.time()-T0)+8; print('wait',w); time.sleep(max(w,0))
n=sh('dumpsys notification --noredact'); ok('ringing notif','Dərman' in n); sv=sh(f'dumpsys activity services {P}'); ok('ring service','AlarmService' in sv and 'isForeground=true' in sv)
ok('player',f'started' in sh('dumpsys audio | grep -i USAGE_ALARM | grep -i started')); sh('cmd statusbar expand-notifications'); shot('12_ringing')
tap('Expand'); shot('12b'); tap('Dayandır') or (tap('Expand') and tap('Dayandır')); time.sleep(2); ok('stopped','AlarmService' not in sh(f'dumpsys activity services {P} | grep ServiceRecord')); sh('cmd statusbar collapse')
a=sh(f'dumpsys alarm | grep -A3 {P}/.alarm'); 
s.run(['adb','reboot']); s.run(['adb','wait-for-device'])
while sh('getprop sys.boot_completed').strip()!='1': time.sleep(3)
time.sleep(45); d=sh(f'dumpsys alarm | grep "tag=.*{P}"'); print(d[:600]); ok('alarms after reboot','REMIND' in d)
sh('input keyevent 82'); adb('uninstall',P); adb('install',OLD); seed(pin='1234',ring=D); adb('install','-r',NEW); start()
ok('locked after upgrade','Kitabça kilidlidir' in texts()); tap('',cls='android.widget.EditText'); sh('input text 0000'); sh('input keyevent 66'); time.sleep(3); ok('wrong pin','PIN səhvdir' in texts())
tap('',cls='android.widget.EditText'); sh('input text 1234'); sh('input keyevent 66'); time.sleep(3); print(texts()[:10]); ok('unlock','Ümumi balans' in texts())
print('LOGERR',sh('logcat -d -s AndroidRuntime:E QeydKitabcasi:E')[-3000:])
