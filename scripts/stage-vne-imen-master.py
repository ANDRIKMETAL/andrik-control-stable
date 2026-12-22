"""One-off, fail-closed staging for the official Vne Imen -15 LUFS-I web master."""
from argparse import ArgumentParser
import concurrent.futures
import csv
import hashlib
import io
import json
import math
import os
from pathlib import Path
import re
import shutil
import signal
import subprocess
import sys
import urllib.error
import urllib.parse
import urllib.request
import zipfile

SITE = 'https://andrikmetal.com'
MEDIA = 'https://music.andrikmetal.com/albums/vne-imen/'
API = SITE + '/api/control/music/albums/mpu/'
ALBUM = 'vne-imen-lufs15'
ZIP_NAME = 'ANDRIK-VNE-IMEN-15-LUFS-MP3.zip'
KEY = 'web-masters/vne-imen-lufs15-v1/' + ZIP_NAME
CACHE_BUST = 'master-stage-v1'
ZIP_READBACK = SITE + '/api/music/album-download?' + urllib.parse.urlencode(
    {'album': ALBUM, 'rev': CACHE_BUST}
)
PART = 8 * 1024 * 1024
EXPECTED_COUNT = 11
ARCHIVE_MAX = 100_000_000
POOL_SIZE = 4

class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *args, **kwargs):
        return None

HTTP = urllib.request.build_opener(NoRedirect)

def ensure(condition, message):
    if not condition:
        raise RuntimeError(message)

def request(url, method='GET', data=None, headers=None, status=200):
    req_headers = {'User-Agent': 'ANDRIK-WebMaster-Stage-v1', **(headers or {})}
    req = urllib.request.Request(url, data=data, method=method, headers=req_headers)
    try:
        # Keep redirects off even for the public URLs. In particular do not ever
        # forward a bearer credential to a returned Location or a supplied host.
        r = HTTP.open(req, timeout=90)
    except urllib.error.HTTPError as error:
        r = error
    if r.code not in ((status,) if isinstance(status, int) else status):
        code = r.code
        r.close()
        raise RuntimeError(f'{method} {urllib.parse.urlsplit(url).path}: HTTP {code}')
    return r

def read_digest(fileobj, limit):
    h = hashlib.sha256()
    size = 0
    while part := fileobj.read(1 << 20):
        size += len(part)
        ensure(size <= limit, 'Body exceeds the pinned size')
        h.update(part)
    return (size, h.hexdigest())

def digest(path):
    with path.open('rb') as f:
        return read_digest(f, path.stat().st_size)[1]

def fetch(t, output):
    url = MEDIA + urllib.parse.quote(t['file'])
    with request(url) as r, output.open('xb') as f:
        count = 0
        while chunk := r.read(1 << 20):
            count += len(chunk)
            ensure(count <= t['bytes'], 'Source larger than pinned file')
            f.write(chunk)
    ensure(count == t['bytes'] and digest(output) == t['sha256'],
           f"Source bytes changed: {t['file']}")

def ff(src, opts):
    r = subprocess.run(
        ['ffmpeg', '-nostdin', '-hide_banner', '-nostats', '-threads', '1',
         '-i', str(src), *opts],
        stdout=subprocess.DEVNULL, stderr=subprocess.PIPE, text=True,
        encoding='utf-8', errors='replace', timeout=150,
    )
    ensure(r.returncode == 0, f'FFmpeg could not process {src.name}')
    return r.stderr

def r128(src):
    log = ff(src, ['-map', '0:a:0', '-af',
                   'ebur128=peak=true:metadata=1,ametadata=mode=print:key=lavfi.r128.I:file=-',
                   '-f', 'null', '-']).rsplit('Summary:', 1)[-1]
    result = {}
    for key, pattern in (('i', r'I:\s+(-?[\d.]+) LUFS'),
                         ('tp', r'Peak:\s+(-?[\d.]+) dBFS'),
                         ('lra', r'LRA:\s+([\d.]+) LU')):
        match = re.search(pattern, log)
        ensure(match is not None, f'Missing EBU R128 {key} for {src.name}')
        result[key] = float(match[1])
    return result

def independent_meter(src):
    log = ff(src, ['-af', 'loudnorm=I=-15:LRA=11:TP=-1:print_format=json',
                   '-vn', '-sn', '-f', 'null', '-'])
    result = json.JSONDecoder().raw_decode(log[log.rindex('{'):])[0]
    return float(result['input_i']), float(result['input_tp'])

def probe(src):
    data = json.loads(subprocess.check_output(
        ['ffprobe', '-v', 'error', '-show_format', '-show_streams',
         '-of', 'json', str(src)], timeout=25,
    ))
    streams = [x for x in data['streams'] if x['codec_type'] == 'audio']
    ensure(len(streams) == 1 and streams[0]['codec_name'] == 'mp3',
           f'Not one MP3 stream: {src.name}')
    return streams[0], float(data['format']['duration']), data['format'].get('tags', {})

def process(t, source, out):
    a, duration, tags = probe(source)
    before = r128(source)
    ensure(abs(before['i'] - t['i']) < .32, f'Source meter mismatch: {source.name}')
    gain = -15 - t['i']
    used = 0
    if abs(gain) <= .05 and before['tp'] <= -1:
        shutil.copyfile(source, out)
        method = 'bit-identical copy'
    else:
        ensure(before['tp'] + gain < -1.35, f'Linear gain would clip: {source.name}')
        rate = 256 if int(a['bit_rate']) >= 300000 else 192
        method = f'constant gain, LAME CBR {rate}'
        for _ in range(3):
            used = gain
            ff(source, ['-y', '-loglevel', 'error', '-map', '0:a:0', '-map', '0:v?',
                        '-map_metadata', '0', '-af', f'volume={gain:.3f}dB:precision=double',
                        '-c:a', 'libmp3lame', '-b:a', f'{rate}k', '-c:v', 'copy',
                        '-ar', a['sample_rate'], '-id3v2_version', '3', str(out)])
            measured = r128(out)
            if abs(measured['i'] + 15) <= .051:
                break
            gain += -15 - measured['i']
    measured = r128(out)
    loud_i, true_peak = independent_meter(out)
    b, next_duration, next_tags = probe(out)
    ensure(abs(measured['i'] + 15) <= .101 and measured['tp'] <= -1,
           f'EBU R128 check failed: {out.name}')
    ensure(math.isfinite(loud_i) and math.isfinite(true_peak) and
           abs(loud_i + 15) <= .16 and true_peak <= -1,
           f'Independent loudnorm check failed: {out.name}')
    ensure(a['channels'] == b['channels'] == 2 and
           a['sample_rate'] == b['sample_rate'] == '48000' and
           abs(duration - next_duration) < .055, f'Stream/duration changed: {out.name}')
    for tag in ('title', 'artist', 'album', 'lyrics-eng'):
        ensure(tags.get(tag) == next_tags.get(tag), f'Tag changed: {out.name} {tag}')
    print(f'{out.name}: {t["i"]:.2f} -> {loud_i:.2f} LUFS-I; {true_peak:.2f} dBTP', flush=True)
    return dict(file=t['file'], title=t['title'], source_i=t['i'], source_tp=t['tp'],
                source_lra=before['lra'], lra=measured['lra'], gain_db=round(used, 3),
                method=method, duration=next_duration, source_sha256=t['sha256'],
                sha256=digest(out), bytes=out.stat().st_size,
                out_lufs_i=loud_i, out_dbtp=true_peak)

def info(name):
    zinfo = zipfile.ZipInfo(name, date_time=(2026, 12, 21, 0, 0, 0))
    zinfo.external_attr = 0o100644 << 16
    return zinfo

def package(work, files, records):
    reports = io.StringIO(newline='')
    writer = csv.writer(reports, delimiter=';')
    writer.writerow(['Трек', 'До, LUFS-I', 'После, LUFS-I', 'До, dBTP', 'После, dBTP'])
    for row in records:
        writer.writerow([row[k] for k in ('title', 'source_i', 'out_lufs_i', 'source_tp', 'out_dbtp')])
    manifest = json.dumps(records, ensure_ascii=False, indent=2) + '\n'
    archive = work / ZIP_NAME
    with zipfile.ZipFile(archive, 'x', compression=zipfile.ZIP_STORED) as zipf:
        for path in files:
            with path.open('rb') as item, zipf.open(info(path.name), 'w') as stream:
                shutil.copyfileobj(item, stream, 1 << 20)
        zipf.writestr(info('measurements.csv'), '\uFEFF' + reports.getvalue())
        zipf.writestr(info('measurements.json'), manifest)
        zipf.writestr(info('Прочти меня.txt'),
            'ANDRIK • Вне имён • 11 треков\n'
            'Каждый трек приведён к −15 LUFS-I. Громкость и True Peak проверены после экспорта.\n'
            'Постоянное усиление без компрессии и лимитера. Исходники не изменены.\n')
    ensure(0 < archive.stat().st_size < ARCHIVE_MAX, 'ZIP larger than archive limit')
    with zipfile.ZipFile(archive) as zipf:
        ensure(zipf.testzip() is None and zipf.namelist() ==
               [p.name for p in files] + ['measurements.csv', 'measurements.json', 'Прочти меня.txt'],
               'ZIP failed CRC or member check')
    (work / 'measurements.json').write_text(manifest, encoding='utf-8')
    print(f'ZIP: {archive.stat().st_size} bytes, SHA-256 {digest(archive)}', flush=True)

def render(work, local_sources):
    tracks = json.loads(Path(__file__).with_name('vne-imen-source-manifest.json').read_text(encoding='utf-8'))
    ensure(len(tracks) == EXPECTED_COUNT, 'Expected exactly 11 pinned tracks')
    for n, t in enumerate(tracks, 1):
        ensure(re.fullmatch(f'{n:02}-[a-z0-9-]+[.]mp3', t['file']), 'Malformed track manifest')
        ensure(re.fullmatch('[a-f0-9]{64}', t['sha256']) and 0 < t['bytes'] <= 20_000_000,
               'Malformed source identity')
    work.mkdir(parents=True, exist_ok=False)
    inputs, outputs = work / 'source', work / 'mp3'
    inputs.mkdir()
    outputs.mkdir()
    def one(t):
        source = inputs / t['file']
        if local_sources:
            shutil.copyfile(local_sources / t['file'], source)
            ensure(source.stat().st_size == t['bytes'] and digest(source) == t['sha256'],
                   f'Local source SHA mismatch: {source.name}')
        else:
            fetch(t, source)
        return process(t, source, outputs / t['file'])
    with concurrent.futures.ThreadPoolExecutor(POOL_SIZE) as pool:
        records = list(pool.map(one, tracks))
    package(work, [outputs / t['file'] for t in tracks], records)

def mpu(key, operation, method, params=None, data=None, content_type=None):
    query = {'album': ALBUM, **(params or {})}
    headers = {'Authorization': f'Bearer {key}'}
    if content_type:
        headers['Content-Type'] = content_type
    with request(API + operation + '?' + urllib.parse.urlencode(query), method, data, headers) as r:
        raw = r.read(128 * 1024 + 1)
    ensure(len(raw) <= 128 * 1024, 'Oversize multipart JSON')
    parsed = json.loads(raw)
    ensure(isinstance(parsed, dict) and parsed.get('ok') is True, f'{operation} did not succeed')
    return parsed

def check_readback(archive, tracks):
    wanted_size = archive.stat().st_size
    with request(ZIP_READBACK) as resp:
        ensure(read_digest(resp, wanted_size) == (wanted_size, digest(archive)),
               'Staged ZIP readback differs from checked local archive')
    for n, item in enumerate(tracks, 1):
        url = SITE + '/api/music/vne-imen-master?' + urllib.parse.urlencode(
            {'track': n, 'rev': CACHE_BUST})
        with request(url) as resp:
            ensure(read_digest(resp, item['bytes']) == (item['bytes'], item['sha256']),
                   f'Staged track {n} readback differs')
    print('Staged ZIP and 11 published track bytes verified. Canonical playback remains unchanged.', flush=True)

def upload(work):
    key = os.environ.get('ADMIN_KEY', '').strip()
    ensure(bool(key), 'Repository ADMIN_KEY is missing')
    archive = work / ZIP_NAME
    tracks = json.loads((work / 'measurements.json').read_text(encoding='utf-8'))
    ensure(len(tracks) == EXPECTED_COUNT and 0 < archive.stat().st_size < ARCHIVE_MAX,
           'No verified staged archive')
    with zipfile.ZipFile(archive) as z:
        ensure(z.testzip() is None, 'Staging ZIP CRC failed')
        for row in tracks:
            ensure(abs(row['out_lufs_i'] + 15) <= .16 and row['out_dbtp'] <= -1,
                   f"Unverified track {row['file']}")
            with z.open(row['file']) as f:
                ensure(read_digest(f, row['bytes']) == (row['bytes'], row['sha256']),
                       f"Staging ZIP changed: {row['file']}")
    with request(ZIP_READBACK, 'HEAD', status=(200, 404)) as r:
        existing = r.code == 200
    if not existing:
        with request(ZIP_READBACK, status=404) as resp:
            body = json.loads(resp.read(8192))
        ensure(isinstance(body, dict) and body.get('error') == 'zip-not-built',
               'Staging alias is not deployed')
    if existing:
        print('Staged version already exists; checking it instead of overwriting.', flush=True)
        return check_readback(archive, tracks)
    started = mpu(key, 'start', 'POST', {'direct': '1'}, data=b'')
    ensure(started.get('key') == KEY and started.get('zipName') == ZIP_NAME and
           started.get('partSize') == PART, 'Refusing unexpected multipart destination')
    upload_id = started.get('uploadId')
    ensure(isinstance(upload_id, str) and 0 < len(upload_id) <= 512,
           'Invalid staging upload identifier')
    params = {'uploadId': upload_id}
    completed = False
    try:
        parts = []
        with archive.open('rb') as f:
            while chunk := f.read(PART):
                n = len(parts) + 1
                reply = mpu(key, 'part', 'PUT', dict(params, partNumber=n), chunk,
                            'application/octet-stream')
                ensure(reply.get('partNumber') == n and isinstance(reply.get('etag'), str)
                       and bool(reply['etag']), f'Invalid staging part acknowledgement #{n}')
                parts.append({'partNumber': n, 'etag': reply['etag']})
        mpu(key, 'complete', 'POST', params,
            json.dumps({'parts': parts}).encode('utf-8'), 'application/json')
        completed = True
    finally:
        if not completed:
            try:
                mpu(key, 'abort', 'DELETE', params)
            except Exception:
                print('Multipart abort not confirmed; inspect staging before retry.', file=sys.stderr)
    check_readback(archive, tracks)

def stop_now(_sig, _frame):
    raise KeyboardInterrupt

def main():
    parser = ArgumentParser()
    parser.add_argument('action', choices=('render', 'upload'))
    parser.add_argument('--work', required=True, type=Path)
    parser.add_argument('--local-sources', type=Path)
    args = parser.parse_args()
    if args.action == 'render':
        render(args.work, args.local_sources)
    else:
        signal.signal(signal.SIGTERM, stop_now)
        upload(args.work)

if __name__ == '__main__':
    try:
        main()
    except (RuntimeError, ValueError, OSError, subprocess.SubprocessError, KeyboardInterrupt) as error:
        # Never print remote response bodies, redirect URLs, request headers, or upload IDs.
        print(str(error) if type(error) is RuntimeError else type(error).__name__, file=sys.stderr)
        sys.exit(1)
