from zipfile import ZipFile, ZIP_DEFLATED
from pathlib import Path
with ZipFile('original.apk') as old, ZipFile('man.apk') as man, ZipFile('hooked.apk') as hook, ZipFile('unsigned.apk','w') as out:
 for i in old.infolist():
  f=i.filename
  if f.startswith('META-INF/') and f.upper().endswith(('.RSA','.SF','.MF','.DSA','.EC')): continue
  if f.startswith('assets/dexopt/'):continue
  data=man.read(f) if f=='AndroidManifest.xml' else hook.read(f) if f=='classes.dex' else old.read(f)
  out.writestr(i,data)
 out.write('dex-tab/classes.dex','classes3.dex',compress_type=ZIP_DEFLATED)
