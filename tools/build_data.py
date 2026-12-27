#!/usr/bin/env python3
"""Builds the app's Quran data and refuses to finish if any check fails.

Arabic comes from source/quran-arabic.json and must match its recorded fingerprint.
Translations, Sinhala and Tamil surah names come from QuranEnc.com, unchanged.
Recitation files and verse timings come from quran.com. A surah whose timings fail a check is left out for that reciter.
"""
import concurrent.futures as cf, hashlib, json, os, re, sys, time, urllib.request

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, 'app/src/main/assets/data')
ARABIC_SHA = '62bcf8c32b4a8743509f14ce39c6efa2d74383873ad9598fcbebed50eb1403c1'
TRANSLATIONS = {'en': ('english_saheeh', 'en'), 'si': ('sinhalese_mahir', 'si'), 'ta': ('tamil_omar', 'ta')}
LABEL = {'en': 'English, Saheeh International', 'si': 'සිංහල, Rowwad Translation Center', 'ta': 'தமிழ், Omar Sharif'}
RECITERS = [('7', 'Mishary Alafasy', ['Alafasy_128kbps', 'Alafasy_64kbps']), ('6', 'Mahmoud Khalil Al-Husary', ['Husary_128kbps', 'Husary_64kbps']),
            ('10', 'Saud Al-Shuraim', ['Saood_ash-Shuraym_128kbps', 'Saood_ash-Shuraym_64kbps']), ('2', 'Abdul Basit Abdul Samad', ['Abdul_Basit_Murattal_192kbps', 'Abdul_Basit_Murattal_64kbps', 'AbdulSamad_64kbps_QuranExplorer.Com', 'Abdul_Basit_Mujawwad_128kbps']),
            ('3', 'Abdul Rahman Al-Sudais', ['Abdurrahmaan_As-Sudais_192kbps', 'Abdurrahmaan_As-Sudais_64kbps']), ('159', 'Maher Al-Muaiqly', ['MaherAlMuaiqly128kbps', 'Maher_AlMuaiqly_64kbps', 'Maher_AlMuaiqly_128kbps'])]
notes, problems = [], []

def note(s): notes.append(s); print(s, flush=True)
def bad(s): problems.append(s); print('PROBLEM', s, flush=True)

def get(url, head=False):
    err = None
    for k in range(5):
        try:
            r = urllib.request.Request(url, headers={'User-Agent': 'tuannaziq/quran-app build'}, method='HEAD' if head else 'GET')
            with urllib.request.urlopen(r, timeout=60) as f:
                return True if head else json.loads(f.read().decode('utf-8'))
        except urllib.error.HTTPError as x:
            err = x
            if x.code in (403, 404): break
        except Exception as x: err = x
        time.sleep(2 ** k)
    if head: return False
    raise RuntimeError(f'{url}: {err}')

def put(path, data):
    p = os.path.join(OUT, path); os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, 'w', encoding='utf-8') as f: json.dump(data, f, ensure_ascii=False, separators=(',', ':'))

def arabic():
    a = json.load(open(os.path.join(ROOT, 'source/quran-arabic.json'), encoding='utf-8'))
    if hashlib.sha256('\n'.join('\n'.join(x) for x in a).encode()).hexdigest() != ARABIC_SHA: bad('Arabic text has changed')
    if len(a) != 114 or sum(map(len, a)) != 6236: bad('Arabic verse count')
    for i, s in enumerate(a):
        for j, v in enumerate(s):  # a gap here would draw the last alif apart from its word
            if re.search('\u08f0[\u0651\u0654]* [\u0627\u0649](?![\u0600-\u06ff])', v) or '  ' in v: bad(f'{i+1}:{j+1}: broken word spacing')
        put(f'ar/{i+1}.json', s)
    put('counts.json', [len(s) for s in a])
    put('names/ar.json', NAMES_AR); put('names/en.json', NAMES_EN)
    if len(NAMES_AR) != 114 or len(NAMES_EN) != 114: bad('surah names')
    return a

def letters(s):
    """Bare letters, to compare copies that write the marks differently."""
    import unicodedata
    s = unicodedata.normalize('NFD', s)
    for x, y in (('\u0649', '\u064a'), ('\u06cc', '\u064a'), ('\u0671', '\u0627'), ('\u0621', '')): s = s.replace(x, y)
    return ''.join(c for c in s if '\u0621' <= c <= '\u064a' and c != '\u0640')

def translations(ar):
    src, compared, differ = {}, 0, []
    for lang, (key, iso) in TRANSLATIONS.items():
        info = next((x for x in get(f'https://quranenc.com/api/v1/translations/list/{iso}')['translations'] if x['key'] == key), None)
        if not info: bad(f'{key} is not listed by QuranEnc'); continue
        with cf.ThreadPoolExecutor(4) as ex: rows = list(ex.map(lambda s: get(f'https://quranenc.com/api/v1/translation/sura/{key}/{s}?without_footnotes_symbols=1')['result'], range(1, 115)))
        n = empty = marks = 0
        for s, r in enumerate(rows, 1):
            r = sorted(r, key=lambda x: int(x['aya']))
            if [int(x['aya']) for x in r] != list(range(1, len(ar[s-1]) + 1)) or any(int(x['sura']) != s for x in r): bad(f'{key} {s}: verses missing or out of order')
            out = []
            for x in r:
                v = (x['translation'] or '').strip(); n += 1
                marks += bool(re.search(r'\[\d+\]', v))
                v = re.sub(r'\s*\[\d+\]', '', v)  # footnote numbers only, as QuranEnc's own option does; the words stay untouched
                empty += not v
                if '<' in v or '\ufffd' in v: bad(f'{key} {s}:{x["aya"]}: unexpected characters')
                out.append(v)
                if lang == 'en' and x.get('arabic_text'):
                    compared += 1
                    if letters(x['arabic_text']) != letters(ar[s-1][int(x['aya'])-1]): differ.append(f'{s}:{x["aya"]}')
            put(f'{lang}/{s}.json', out)
            if s == 67: note(f'{key} 67:3 {out[2]}')
            if s == 94: note(f'{key} 94:6 {out[5]}')
        if n != 6236 or empty: bad(f'{key}: {n} verses, {empty} empty')
        note(f'{key} version {info["version"]}: {n} verses, footnote numbers left out in {marks}')
        src[lang] = {'label': LABEL[lang], 'credit': f'{LABEL[lang]}: QuranEnc.com, version {info["version"]}'}
    put('sources.json', src)
    note(f'Arabic compared with QuranEnc: {compared} verses, letters differ in {len(differ)} {differ[:20]}')
    if len(differ) > 20: bad('Arabic differs from QuranEnc in too many verses')
    for iso in ('si', 'ta'):
        d = get(f'https://quranenc.com/api/v1/translations/sowar_names?iso_code={iso}')
        a = [str(d.get(str(i), '')).strip() for i in range(1, 115)]
        if not all(a): bad(f'{iso} surah names missing')
        put(f'names/{iso}.json', a)
        note(f'{iso} names: ' + ' | '.join(a[i-1] for i in (1, 2, 7, 13, 23, 67, 87)))

def reciter(r, ar):
    rid, name, folders = r
    def one(s):
        try: f = get(f'https://api.quran.com/api/v4/chapter_recitations/{rid}/{s}?segments=true')['audio_file']
        except Exception as x: return s, None, f'no data {x}'
        t = sorted(f.get('timestamps') or [], key=lambda x: int(x['verse_key'].split(':')[1]))
        if [x['verse_key'] for x in t] != [f'{s}:{i}' for i in range(1, len(ar[s-1]) + 1)]: return s, None, f'{len(t)} timings for {len(ar[s-1])} verses'
        a, b = [int(x['timestamp_from']) for x in t], [int(x['timestamp_to']) for x in t]
        fixed = []
        for i in range(1, len(a) - 1):  # one bad start is replaced by the recorded end of the verse before it, if that fits
            if not a[i-1] < a[i] < a[i+1] and a[i-1] < b[i-1] < a[i+1]: a[i] = b[i-1]; fixed.append(f'{s}:{i+1}')
        if len(a) > 2 and a[-1] <= a[-2] < b[-2]: a[-1] = b[-2]; fixed.append(f'{s}:{len(a)}')  # same for the last verse
        wrong = [f'{s}:{i+1} {a[i-1]}>{a[i]}' for i in range(1, len(a)) if a[i] <= a[i-1]]
        if wrong: return s, None, f'{len(wrong)} timings out of order {wrong[:4]}, last three starts {a[-3:]} ends {b[-3:]} words {[(q[0], q[1], q[2]) for q in (t[-2].get('segments') or [])[-2:] if len(q) > 2]} {[q[:3] for q in (t[-1].get('segments') or [])[:2]]}'
        if fixed: note(f'{name}: start taken from the end of the verse before for {fixed}')
        if a[0] < 0 or any(y <= x for x, y in zip(a, a[1:])): return s, None, 'timings out of order'
        u = f['audio_url'].replace('http://', 'https://')
        return s, {'u': u, 't': a, 'e': b[-1]}, None
    with cf.ThreadPoolExecutor(4) as ex: res = list(ex.map(one, range(1, 115)))
    good = 0
    for s, d, why in res:
        if d: put(f't/{rid}/{s}.json', d); good += 1
        else: note(f'left out: {name} surah {s}: {why}')
    audhu = next((u for f in folders for u in (f'https://everyayah.com/data/{f}/audhubillah.mp3',) if get(u, head=True)), '')
    if good and not get(next(d['u'] for s, d, w in res if d), head=True): note(f'{name}: first audio file did not answer'); 
    note(f'{name}: {good} of 114 surahs, audhu {audhu or "none"}')
    return {'id': rid, 'name': name, 'audhu': audhu} if good >= 100 else None

HADITH = [('h_eating', [5431, 4828, 5882], []), ('h_sleep', [65060, 6076, 6034, 6167], []), ('h_morning', [5490, 5503, 6093, 6082], []),
          ('h_home', [], [303, 306]), ('h_travel', [5937, 5932], []), ('h_hard', [], [307]), ('h_dhikr', [5475, 5507, 6211], []), ('h_general', [5482, 5485, 5487, 5488, 5502, 5915, 3596], [])]

def hadith():
    H = 'https://hadeethenc.com/api/v1/hadeeths/'
    out, seen = [], set()
    clean = lambda x: re.sub(r'\s*\[\d+\]', '', x or '').strip()
    for topic, ids, cats in HADITH:
        for c in cats: ids = ids + [int(x['id']) for x in get(f'{H}list/?language=en&category_id={c}&page=1&per_page=30')['data']]
        items = []
        for i in ids:
            if i in seen: continue
            seen.add(i)
            en = get(f'{H}one/?language=en&id={i}')
            if not re.search('صحيح|حسن', en.get('grade_ar') or '') or re.search('ضعيف', en.get('grade_ar') or ''): note(f'hadith {i} left out, grade {en.get("grade")}'); continue
            h = {'id': i, 'ar': clean(en['hadeeth_ar']), 'en': {'text': clean(en['hadeeth']), 'grade': en['grade'].strip(), 'by': en['attribution'].strip().rstrip('.')}}
            for l in ('si', 'ta'):
                if l in en['translations']:
                    x = get(f'{H}one/?language={l}&id={i}')
                    h[l] = {'text': clean(x['hadeeth']), 'grade': x['grade'].strip(), 'by': x['attribution'].strip().rstrip('.')}
            if any('<' in v['text'] or not v['text'] for v in h.values() if isinstance(v, dict)) or not h['ar']: bad(f'hadith {i}: unexpected text'); continue
            items.append(h)
        if not items: bad(f'no hadith for {topic}')
        out.append([topic, items])
        note(f'{topic}: ' + ', '.join(f'{h["id"]} {h["en"]["grade"]} si:{"si" in h} ta:{"ta" in h} {len(h["en"]["text"])}' for h in items))
    put('hadith.json', out)

NAMES_AR = json.load(open(os.path.join(ROOT, 'source/names-ar.json'), encoding='utf-8'))
NAMES_EN = json.load(open(os.path.join(ROOT, 'source/names-en.json'), encoding='utf-8'))

def main():
    ar = arabic()
    with open(os.path.join(ROOT, 'hijri/sri-lanka.json'), encoding='utf-8') as f: put('hijri-sri-lanka.json', json.load(f))
    if '--local' not in sys.argv:
        translations(ar)
        hadith()
        rs = [x for x in (reciter(r, ar) for r in RECITERS) if x]
        if len(rs) < 3: bad(f'only {len(rs)} reciters available')
        put('reciters.json', rs)
    with open(os.path.join(ROOT, 'data-report.txt'), 'w', encoding='utf-8') as f: f.write('\n'.join(notes + ['PROBLEM ' + p for p in problems]) + '\n')
    if os.environ.get('GITHUB_ACTIONS'):
        for i in range(0, len(notes), 12): print('::notice title=Data::' + '%0A'.join(x[:300] for x in notes[i:i+12]))
        for p in problems[:9]: print(f'::error title=Data::{p[:400]}')
    sys.exit(bool(problems))
main()
