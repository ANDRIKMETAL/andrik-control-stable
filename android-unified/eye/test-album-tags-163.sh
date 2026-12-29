#!/usr/bin/env bash
# Independent FFmpeg/ffprobe round trip of generated noise, tags and two unique PNGs. No music or network.
set -euo pipefail
cd "$(dirname "$0")"
: "${ANDROID_HOME:?SDK path required}" "${JAVA_HOME:?JDK path required}"
T=$(mktemp -d);trap 'rm -rf "$T"' EXIT
python3 - "$T" <<'PY'
import os,zlib,sys,struct
for name,color in [('red',b'\xff\0\0'),('blue',b'\0\0\xff')]:
 def chunk(tag,data): return struct.pack('!I',len(data))+tag+data+struct.pack('!I',zlib.crc32(tag+data)&0xffffffff)
 open(os.path.join(sys.argv[1],name+'.png'),'wb').write(b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('!IIBBBBB',8,8,8,2,0,0,0))+chunk(b'IDAT',zlib.compress((b'\0'+color*8)*8))+chunk(b'IEND',b''))
PY
ffmpeg -loglevel error -nostdin -f lavfi -i anoisesrc=seed=22:color=pink:duration=1 -c:a pcm_s24le "$T/base.wav"
for dst in mp3 flac; do
 if [[ $dst = mp3 ]];then enc=(-c:a libmp3lame -b:a 320k -id3v2_version 3);else enc=(-c:a flac);fi
 ffmpeg -loglevel error -nostdin -i "$T/base.wav" "${enc[@]}" "$T/base.$dst"
 ffmpeg -loglevel error -nostdin -i "$T/base.wav" -i "$T/red.png" -map 0:a -map 1 -c:v copy -disposition:v attached_pic "${enc[@]}" -metadata:s:v comment="Cover (front)" -metadata title="Память" -metadata artist="Old Artist" -metadata album="Первый" -metadata date="2021" -metadata track="08" -metadata genre=Old -metadata CUSTOM_NOTE="private note" "$T/in.$dst"
done
orig=$(sha256sum "$T"/in.*)
j="$ANDROID_HOME/platforms/android-35/android.jar"
"$JAVA_HOME/bin/javac" --release 17 -encoding UTF-8 -cp "$j" -d "$T" code/Compat166.java code/{AlbumMaster,MasterWav,MasterSignal,MasterBackend,AlbumTags163,MasterPresets,MasterAnalysis,MasterDsp,MasterFormats,MasterContent,AudioMarkerResampler,TrackLoudness,TrackMp3,TrackLevelBatch,TrackLevelDecoder}.java tests/AlbumTags163Files.java
"$JAVA_HOME/bin/java" -cp "$T:$j" com.andrikmetal.eyelocal.AlbumTags163Files "$T"
python3 - "$T" <<'PY'
import json,pathlib,subprocess,sys
d=pathlib.Path(sys.argv[1]); count=0
for f in sorted(d.glob('*-*.*')):
 edit='-edit.' in f.name
 j=json.loads(subprocess.check_output(['ffprobe','-v','error','-show_format','-show_streams','-of','json',f]))
 tags={k.lower():v for k,v in j['format']['tags'].items()}
 expected={'title':'Память','artist':('ANDRIK' if edit else 'Old Artist'),'album':('Восьмой' if edit else 'Первый'),'genre':('Metal' if edit else 'Old'),'date':('2026' if edit else '2021'),'track':('02/09' if edit else '08')}
 assert all(tags.get(k)==v for k,v in expected.items()),(f,expected,tags)
 if f.suffix!='.wav':
  assert tags.get('custom_note')=='private note'; v=next(s for s in j['streams'] if s['codec_type']=='video');assert v['disposition']['attached_pic']==1 and v['width']==8 and v['height']==8
  data=subprocess.check_output(['ffmpeg','-loglevel','error','-i',f,'-map','0:v:0','-c','copy','-f','image2pipe','-'])
  assert data==(d/('blue.png' if edit else 'red.png')).read_bytes()
 else:
  assert (d/('blue.png' if edit else 'red.png')).read_bytes() in f.read_bytes()
 count+=1
 print(f.name+': '+tags['title']+' / '+tags['artist']+' / '+tags['album']+' / '+tags['date']+' / '+tags['track']+'; artwork verified')
assert count==12
PY
[[ "$orig" == "$(sha256sum "$T"/in.*)" ]]
echo 'PASS: 12 same/cross-format transfers; common fields, original tags, source/override pictures verified. Original files unchanged.'
