import subprocess as sp, os, pathlib, zipfile, shutil
P=pathlib.Path
sdk=P(os.environ['ANDROID_HOME'])
bt=sdk/'build-tools/35.0.0'
jar=sdk/'platforms/android-35/android.jar'
def run(*a): sp.run(a,check=True)
def java(tool,*args): run('java','-jar',bt/'lib'/(tool+'.jar'),*args)
b=P('build')
b.mkdir(exist_ok=True)
if (b/'classes').is_dir(): shutil.rmtree(b/'classes')
run(bt/'aapt2.exe','compile','--dir','res','-o',b/'res.zip')
run(bt/'aapt2.exe','link','-I',jar,'--manifest','AndroidManifest.xml','-o',b/'base.apk',b/'res.zip')
run('javac','-encoding','UTF-8','--release','8','-classpath',jar,'-d',b/'classes',*[str(f) for f in P('.').glob('*.java') if f.name!='Test.java'])
run('jar','cf',b/'code.jar','-C',b/'classes','.')
run('java','-cp',bt/'lib/d8.jar','com.android.tools.r8.D8','--min-api','30','--lib',jar,'--output',b,b/'code.jar')
with zipfile.ZipFile(b/'base.apk','a') as z:z.write(b/'classes.dex','classes.dex')
run(bt/'zipalign.exe','-f','4',b/'base.apk',b/'aligned.apk')
keys=P(os.environ.get('MEDIA_SIGNING_DIR','.')).resolve()
if not (keys/'private.p12').exists():
 if 'MEDIA_SIGNING_DIR' in os.environ: raise FileNotFoundError('Missing signing key')
 import secrets
 P('private.txt').write_text(secrets.token_hex(24))
 run('keytool','-genkeypair','-alias','preview','-keyalg','RSA','-keysize','3072','-validity','10000','-dname','CN=Media Organizer Preview','-keystore','private.p12','-storepass:file','private.txt')
out='MediaOrganizer-0.6.0.apk'
java('apksigner','sign','--ks',keys/'private.p12','--ks-pass','file:'+str(keys/'private.txt'),'--out',out,b/'aligned.apk')
java('apksigner','verify','--verbose',out)
run(bt/'aapt.exe','dump','badging',out)
