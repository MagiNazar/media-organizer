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
    for _ in range(5):
        ui=tree()
        if any(n.get('text')=="Pixel Launcher isn't responding" for n in ui.iter('node')):
            wait=next(n for n in ui.iter('node') if n.get('text')=='Wait')
            x,y,u,v=map(int,re.findall(r'\d+',wait.get('bounds')))
            shell('input','tap',str((x+u)//2),str((y+v)//2))
            time.sleep(2)
            continue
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
                if ext=='.mp4':
                    length=float(sp.check_output(['ffprobe','-v','error','-show_entries','format=duration','-of','csv=p=0','export.mp4']))
                    assert 0<length<39,length
                print('Decoded' ,ext,'copy',flush=True)
                return
        time.sleep(1)
    print([n.get('text') for n in tree().iter('node') if n.get('text')],flush=True)
    print(adb('logcat','-b','crash','-d')[-1800:])
    raise AssertionError(names)
sp.run(['ffmpeg','-loglevel','error','-i','sample.jpg','-vf','scale=1152:256','small.jpg'],check=True)
for fixture in ['sample.jpg','sample.mp4','small.jpg']:
    dest='/sdcard/DCIM/'+fixture
    adb('push',fixture,dest)
    shell('am','broadcast','-a','android.intent.action.MEDIA_SCANNER_SCAN_FILE','-d','file://'+dest)
for media,fixture in [('images','sample.jpg'),('video','sample.mp4'),('images','small.jpg')]:
    for attempt in range(30):
        listing=shell('content','query','--uri','content://media/external_primary/'+media+'/media',
                      '--projection','_display_name','--where',"'is_trashed=0 AND is_pending=0'")
        if fixture in listing:break
        if attempt%5==0:
            shell('am','broadcast','-a','android.intent.action.MEDIA_SCANNER_SCAN_FILE','-d','file:///sdcard/DCIM/'+fixture)
        time.sleep(1)
    else:raise AssertionError(listing[-1000:])
shell('am','start' ,'-S','-W','-a','android.intent.action.MAIN','-c','android.intent.category.LAUNCHER','-f','0x10200000','-n','app.nazar.media.trial/app.nazar.media.preview.Main')
find('sample.jpg')
tap('First Steps  ·  Try 3 photos')
tap('Start practice')
find('Keep')
directions={n.get('content-desc') for n in tree().iter('node')}
assert {'Keep, swipe right','Discard, swipe left','Later, swipe down','Favorite, swipe up'}<=directions,directions
tap('Keep')
tap('Discard')
find('Morning hills is queued. Tap Undo to bring it back, or keep going with this photo.')
tap('Undo')
find('Restored! Choose another action for this photo.')
tap('Later')
find('Moonlit sail')
tap('Favorite')
tap('End')
find('3 selected  ·  0 queued for Trash')
photos=[n for n in tree().iter('node') if n.get('content-desc','').startswith('Enlarge ')]
assert len(photos)==3
x,y,u,v=map(int,re.findall(r'\d+',photos[0].get('bounds')))
shell('input','tap',str((x+u)//2),str((y+v)//2))
find('Sunset ridge  ·  Keep')
tap('Close')
tap('Finish practice')
find('Try a quest?')
find('Quick Draw')
find('Heavy Hitters')
tap('Lookalikes')
find('Compare')
def sides():
    ui=tree()
    captions=[n.get('content-desc') for n in ui.iter('node') if n.get('content-desc','').startswith('Open ')]
    return {s[5]:s[7:] for s in captions if s.startswith(('Open A ','Open B '))}
original=sides()
assert set(original.values())=={'sample.jpg','small.jpg'},original
tap('Swap')
find('Compare')
assert sides()=={'A':original['B'],'B':original['A']}
tap('Compare')
find('Drag the divider to reveal A on the left and B on the right.')
assert any('Higher resolution' in n.get('text','') for n in tree().iter('node'))
tap('Split View')
find('Pinch to zoom both photos. Drag while zoomed to move them together.')
tap('Hide details')
find('Show details')
assert not any(' MP' in n.get('text','') for n in tree().iter('node'))
tap('Show details')
tap('Overlay Comparison')
tap('Done')
for choice,total in [('Discard A',1),('Discard B',1),('Discard both',2),('Decide later',0),('Keep both',0)]:
    tap(choice)
    find('Undo last decision')
    assert any(n.get('text','').startswith(str(total)+' queued for Trash') for n in tree().iter('node')),choice
    tap('Undo last decision')
    find('1 / 1   ·   0 queued')
print('Lookalikes metadata, Swap, overlay, split, pair decisions and Undo passed',flush=True)
tap('Library')
find('Create folder')
assert not any('First Steps' in n.get('text','') for n in tree().iter('node'))
tap('Quests')
tap('Sort It Out')
find('Choose at least one folder')
tap('Right')
tap('Pictures/')
tap('Use this folder')
tap('Start sorting')
find('Pictures')
tap('Library')
print('Practice dismissal and quest setup passed',flush=True)
tap('Create folder')
find('Create')
field=next(n for n in tree().iter('node') if n.get('class')=='android.widget.EditText')
x,y,u,v=map(int,re.findall(r'\d+',field.get('bounds')))
shell('input','tap',str((x+u)//2),str((y+v)//2))
shell('input','text','TrailAlbum')
tap('Create')
time.sleep(1)
if any(n.get('text')=='Folder not created' for n in tree().iter('node')):
    tap('Add destination')
    print('Using deferred folder creation',flush=True)
else:
    shell('test','-d','/sdcard/DCIM/TrailAlbum')
    print('Created empty folder',flush=True)
tap('sample.jpg')
tap('Full detail')
find('Full detail  ·  Back to preview')
shell('input','keyevent','HOME')
time.sleep(2)
shell('am','start','-W','-a','android.intent.action.MAIN','-c','android.intent.category.LAUNCHER','-f','0x10200000','-n','app.nazar.media.trial/app.nazar.media.preview.Main')
tap('Full detail  ·  Back to preview')
print('Practice, full detail and resume passed',flush=True)
tap('Crop')
tap('Save copy')
find('Save a separate copy?')
tap('Save copy')
check_copy('Pictures','.png')
tap('Done')
tap('sample.mp4')
tap('+30s')
tap('−10s')
tap('−30s')
tap('+10s')
tap('Trim')
tap('Save copy')
find('Save a separate copy?')
tap('Save copy')
check_copy('Movies','.mp4')
find('Full')
shell('wm','user-rotation','lock','1')
time.sleep(2)
assert 'Full' not in [n.get('text') for n in tree().iter('node')]
shell('wm','user-rotation','lock','0')
find('Full')
print('Viewer checks passed')

tap('Done')
height=int(shell('wm','size').split('x')[-1])
density=int(shell('wm','density').split()[-1])/160
for mode,minimum in [('threebutton',76),('gestural',50)]:
    package='com.android.internal.systemui.navbar.'+mode
    shell('cmd','overlay','enable-exclusive','--category',package)
    time.sleep(3)
    assert '[x] '+package in shell('cmd','overlay','list')
    shell('am','start','-S','-W','-a','android.intent.action.MAIN','-c','android.intent.category.LAUNCHER','-f','0x10200000','-n','app.nazar.media.trial/app.nazar.media.preview.Main')
    tap('Photos')
    tap('sample.jpg')
    bottom=int(re.findall(r'\d+',find('Keep').get('bounds'))[-1])
    gap=(height-bottom)/density
    print('Photo controls',mode,gap,'dp above screen edge',flush=True)
    assert gap>=minimum,(mode,gap)
    tap('Done')

assert not any('First Steps' in n.get('text','') for n in tree().iter('node'))
tap('sample.jpg')
tap('Keep')
tap('End')
tap('Confirm selected changes')
tap('Continue')
find('Session complete')
find('Finish')
print('Review completion passed',flush=True)
