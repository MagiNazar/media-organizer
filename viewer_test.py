"""Exercise real UI with generated fixtures on an isolated Actions emulator."""
import os,re,subprocess as sp,time,xml.etree.ElementTree as ET
def adb(*args):
    return sp.check_output(['adb',*args],text=True).strip()
def shell(*args):return adb('shell',*args)
assert os.environ.get('GITHUB_ACTIONS')=='true' and shell('getprop','ro.kernel.qemu')=='1'
def tree():
    shell('uiautomator','dump','/sdcard/window.xml')
    return ET.fromstring(adb('exec-out','cat','/sdcard/window.xml'))
def find(text):
    for _ in range(3):
        ui=tree()
        for node in ui.iter('node'):
            if node.get('text','').casefold()==text.casefold():return node
        time.sleep(1)
    raise AssertionError((text,[n.get('text') for n in ui.iter('node') if n.get('text')]))
def tap(text):
    x,y,u,v=map(int,re.findall(r'\d+',find(text).get('bounds')))
    shell('input','tap',str((x+u)//2),str((y+v)//2))
def check_copy(root,ext):
    for _ in range(12):
        names=shell('find','/sdcard/'+root,'-type','f').splitlines()
        for name in names:
            if '/Media Organizer/' in name and name.endswith(ext) and '/.pending-' not in name:
                adb('pull',name,'export'+ext)
                sp.run(['ffmpeg','-v','error','-xerror','-i','export'+ext,'-f','null','-'],check=True)
                print('Decoded',ext,'copy',flush=True)
                return
        time.sleep(1)
    raise AssertionError(names)
for fixture in ['sample.jpg','sample.mp4']:
    dest='/sdcard/DCIM/'+fixture
    adb('push',fixture,dest)
    shell('am','broadcast','-a','android.intent.action.MEDIA_SCANNER_SCAN_FILE','-d','file://'+dest)
time.sleep(3)
shell('am','start','-S','-W','-n','app.nazar.media.trial/app.nazar.media.preview.Main')
tap('sample.jpg')
tap('Crop')
tap('Save copy')
tap('Save copy')
check_copy('Pictures','.png')
tap('Done')
tap('sample.mp4')
tap('+30s')
tap('−10s')
tap('−30s')
tap('Trim')
tap('Save copy')
tap('Save copy')
check_copy('Movies','.mp4')
find('Full')
shell('wm','user-rotation','lock','1')
time.sleep(2)
assert 'Full' not in [n.get('text') for n in tree().iter('node')]
shell('wm','user-rotation','lock','0')
find('Full')
print('Viewer checks passed')
