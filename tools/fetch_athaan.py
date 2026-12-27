#!/usr/bin/env python3
"""Downloads the two athaan recordings from Wikimedia Commons, checks their licence, and prepares them for the app."""
import json, os, subprocess, sys, urllib.parse, urllib.request
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, 'app/src/main/assets/athaan'); os.makedirs(OUT, exist_ok=True)
UA = {'User-Agent': 'tuannaziq-quran-app/0.9 (https://github.com/tuannaziq/quran-app)'}
FILES = {'makkah': 'File:Adhan, Great Mosque of Mecca - Jan 21, 2013.webm', 'fajr': 'File:Eid al-Fitr Fajr azan at Malmö Mosque - 19 August 2012.webm'}
def out(s, k='notice'): print(f'::{k} title=Athaan::{s}', flush=True)
for name, title in FILES.items():
    q = 'https://commons.wikimedia.org/w/api.php?' + urllib.parse.urlencode({'action': 'query', 'format': 'json', 'titles': title, 'prop': 'imageinfo', 'iiprop': 'url|extmetadata|size'})
    p = next(iter(json.load(urllib.request.urlopen(urllib.request.Request(q, headers=UA), timeout=60))['query']['pages'].values()))
    if 'imageinfo' not in p: out(f'{title} was not found', 'error'); sys.exit(1)
    i = p['imageinfo'][0]; lic = i['extmetadata'].get('LicenseShortName', {}).get('value', '')
    if not lic.startswith(('CC BY 3.0', 'CC BY 4.0', 'CC0')): out(f'{title} licence is {lic}', 'error'); sys.exit(1)
    src = f'/tmp/{name}.webm'
    open(src, 'wb').write(urllib.request.urlopen(urllib.request.Request(i['url'], headers=UA), timeout=300).read())
    args = json.load(open(os.path.join(ROOT, 'source/athaan-trim.json'))).get(name, {})
    cut = (['-ss', str(args['from'])] if 'from' in args else []) + (['-to', str(args['to'])] if 'to' in args else [])
    f = 'highpass=f=70,loudnorm=I=-15:TP=-1.5:LRA=11' + (f",afade=t=in:d=0.4,afade=t=out:st={args['to'] - args.get('from', 0) - 1.5}:d=1.5" if 'to' in args else '')
    subprocess.run(['ffmpeg', '-v', 'error', '-y', *cut, '-i', src, '-vn', '-af', f, '-ac', '1', '-ar', '44100', '-c:a', 'aac', '-b:a', '80k', '-movflags', '+faststart', f'{OUT}/{name}.m4a'], check=True)
    d = subprocess.run(['ffprobe', '-v', 'error', '-show_entries', 'format=duration', '-of', 'csv=p=0', f'{OUT}/{name}.m4a'], capture_output=True, text=True).stdout.strip()
    out(f'{name}: {lic}, {d} seconds, {os.path.getsize(f"{OUT}/{name}.m4a") // 1024} KB')
