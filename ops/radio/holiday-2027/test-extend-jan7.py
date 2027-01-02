import importlib.util
from pathlib import Path
from datetime import datetime
import subprocess, tempfile
spec=importlib.util.spec_from_file_location('extend',Path(__file__).with_name('extend-jan7.py'))
m=importlib.util.module_from_spec(spec);spec.loader.exec_module(m)
assert datetime.fromisoformat('2027-01-08T00:00:00+01:00').timestamp()==1799362800
overlay=Path(__file__).with_name('overlay-v3.js').read_text()
anchors="\nconst CLIP_TICKER_AUTO_REENCODE_R2027=false;\nfunction a(){if(!CLIP_TICKER_AUTO_REENCODE_R2027)return false;}\nfunction b(){if(!CLIP_TICKER_AUTO_REENCODE_R2027)return;}\nfunction c(){if(isFrame&&Buffer.isBuffer(chunk))holidayOverlayR2027.apply(chunk,r1085);}\n"
text=overlay+anchors
old="2027-01-02T00:00:00+01:00"
new="2027-01-08T00:00:00+01:00"
patched=m.validate(text).decode()
assert patched==text.replace(old,new,1)
for bad in (text.replace(old,new),text+text,text.replace('const CLIP_TICKER_AUTO_REENCODE_R2027=false;','const CLIP_TICKER_AUTO_REENCODE_R2027=true;')):
    try:m.validate(bad)
    except RuntimeError:pass
    else:raise AssertionError('unsafe input accepted')
with tempfile.NamedTemporaryFile(suffix='.mjs') as f:
    f.write(patched.encode());f.flush();subprocess.run(['node','--check',f.name],check=True)
print('Deadline-only patch verified, source guards intact')
