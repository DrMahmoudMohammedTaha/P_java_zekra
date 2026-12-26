"""Build hadith.db.  usage: build_db.py <bok json dir> <online json dir> <local books dir> <out.db>"""
import collections, json, os, re, sqlite3, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from narrators import norm, chain_norm, extract, COMPANIONS, NOTPROPHET

BOK, ONLINE, LOCAL, OUT = sys.argv[1:5]
SLM = 'صلى الله عليه وسلم'
report = {}

BOOKS = [  # id, key, name, author, death (AH), note about the gradings
 (1, 'bukhari', 'صحيح البخاري', 'محمد بن إسماعيل البخاري', 256, 'اشترط البخاري الصحة في كتابه، وتلقته الأمة بالقبول'),
 (2, 'muslim', 'صحيح مسلم', 'مسلم بن الحجاج النيسابوري', 261, 'اشترط مسلم الصحة في كتابه، وتلقته الأمة بالقبول'),
 (3, 'abudawud', 'سنن أبي داود', 'سليمان بن الأشعث السجستاني', 275, 'أحكام الألباني، ومعها أحكام الأرنؤوط وزبير علي زئي'),
 (4, 'tirmidhi', 'سنن الترمذي', 'محمد بن عيسى الترمذي', 279, 'أحكام الترمذي نفسه والألباني، ومعهما بشار عواد وزبير علي زئي'),
 (5, 'nasai', 'سنن النسائي (المجتبى)', 'أحمد بن شعيب النسائي', 303, 'أحكام الألباني وزبير علي زئي'),
 (6, 'ibnmajah', 'سنن ابن ماجه', 'محمد بن يزيد القزويني', 273, 'أحكام الألباني والأرنؤوط وزبير علي زئي'),
 (7, 'malik', 'موطأ مالك', 'مالك بن أنس الأصبحي', 179, 'رواية يحيى الليثي، وأحكام سليم الهلالي'),
 (8, 'ahmad', 'مسند أحمد', 'أحمد بن حنبل الشيباني', 241, 'أحكام شعيب الأرنؤوط'),
 (9, 'nasai_kubra', 'السنن الكبرى للنسائي', 'أحمد بن شعيب النسائي', 303, 'الحكم متاح لما تكرر بإسناده ومتنه في المجتبى فقط'),
]
ALBANI, ARNAUT, ZUBAIR, BASHAR, HILALI = 'الألباني', 'شعيب الأرنؤوط', 'زبير علي زئي', 'بشار عواد معروف', 'سليم الهلالي'
# The data set also lists Shakir, Abdul Hamid, Abd al-Baqi and Abu Ghuddah. Those agree with al-Albani 95-97% of the
# time because their printed editions carry *his* rulings in the footnotes, so they are not separate opinions: left out.
GRADERS = {'Al-Albani': ALBANI, 'Shuaib Al Arnaut': ARNAUT, 'Zubair Ali Zai': ZUBAIR, 'Bashar Awad Maarouf': BASHAR, 'Salim al-Hilali': HILALI}
EN = [('Sahih - Isnaad Hasan Bukhari And Muslim', 'صحيح، وإسناده حسن (البخاري ومسلم)'), ('Sahih - Bukhari And Muslim', 'صحيح (البخاري ومسلم)'), ('Isnaad Sahih Bukhari And Muslim', 'إسناده صحيح (البخاري ومسلم)'),
 ('Sahih - Agreed Upon', 'صحيح متفق عليه'), ('Isnaad Sahih Agreed Upon', 'إسناده صحيح، متفق عليه')]
WORDS = {'sahih': 'صحيح', 'hasan': 'حسن', 'daif': 'ضعيف', 'mauquf': 'موقوف', 'muquf': 'موقوف', 'maqtu': 'مقطوع', 'shadh': 'شاذ', 'munkar': 'منكر', 'mawdu': 'موضوع', 'lighairihi': 'لغيره',
 'mursal': 'مرسل', 'batil': 'باطل', 'mutawatir': 'متواتر', 'matn': 'المتن', 'hadith': '', 'malool': 'معلول', 'witness': 'له شاهد في'}


def ar_grade(g):
    g = re.sub(r'\s+', ' ', g).strip()
    if g in ('-', ''):
        return None
    for e, a in EN:
        if g == e:
            return a
    refs = [('البخاري' if m[1] == 'Bukhari' else 'مسلم') + (f' ({m[2]})' if m[2] else '') for m in re.finditer(r'Sahih (Bukhari|Muslim)(?: \(([^)]*)\))?', g)]
    refs = [r.replace('After', 'بعد').replace('Mukhtasar', 'مختصرًا').replace('Through Last', 'بعد') for r in refs]
    g = re.sub(r'Sahih (Bukhari|Muslim)(?: \([^)]*\))?', '', g).strip(' ,')
    out = []
    if g:
        g = g.replace('Very Daif', 'ضعيف جدًا')
        g = re.sub(r'\b(Isnaad|Sanad) (\w+)', lambda m: 'إسناده ' + WORDS.get(m[2].lower(), m[2]), g)
        g = re.sub(r'\bIsnaad\b', 'الإسناد', g)
        g = re.sub(r'[A-Za-z]+', lambda m: WORDS.get(m[0].lower(), '?' + m[0]), g)
        out.append(re.sub(r'\s+', ' ', g).strip())
    if refs:
        out.append(('أخرجه ' if out else 'صحيح، أخرجه ') + ' و'.join(refs))
    return '، '.join(x for x in out if x)


def grade_class(g):
    """sahih | hasan | daif | mawdu | other -- from the first ruling word(s) of an Arabic grade."""
    if g.startswith('أورده في صحيحه'):
        return 'other'
    n = re.sub(r'(صحيح|ضعيف|حسن)(الاسناد)', r'\1 \2', norm(g))
    if not n:
        return 'other'
    if re.search(r'^(حديث )?(موضوع|باطل|كذب)', n) or re.match(r'(اسناده )?(تالف|موضوع)', n):
        return 'mawdu'
    m = re.search(r'(?<!\S)(صحيح|حسن|ضعيف|منكر|شاذ|موضوع|باطل|قوي|جيد|معلول|مرسل|منقطع|محتمل للتحسين|تالف|واه|متواتر|لا يصح|ليس بصحيح|لا باس به)(ه|ان)?(?!\S)', n)
    if not m:
        return 'other'
    w = m[1]
    if w == 'صحيح' and re.search(r'(غير|ليس|لا) $', n[:m.start()]):
        return 'daif'
    if w in ('صحيح', 'متواتر', 'قوي'):
        return 'sahih'
    if w in ('حسن', 'جيد', 'محتمل للتحسين', 'لا باس به'):
        return 'hasan'
    return 'mawdu' if w in ('موضوع', 'باطل') else 'daif'


def tidy(s):
    s = re.sub('[\u200c-\u200f\u202a-\u202e\ufeff]', '', s)
    s = s.replace('\r\n', '\n').replace('\r', '\n').replace('¶', '\n')
    s = re.sub(r'-?\s*صل[\u064b-\u0652]*ى?[\u064b-\u0652]*\s+ا[\u064b-\u0652]*لل[\u064b-\u0652]*ه[\u064b-\u0652]*\s+ع[\u064b-\u0652]*ل[\u064b-\u0652]*ي[\u064b-\u0652]*ه[\u064b-\u0652]*\s+و\s*[\u064b-\u0652]*\s*س[\u064b-\u0652]*ل[\u064b-\u0652]*م[\u064b-\u0652]*\s*-?', f' {SLM} ', s)
    s = re.sub(r'[ \t]+', ' ', s)
    s = re.sub(r' *\n *', '\n', s)
    s = re.sub(r'\n{2,}', '\n', s)
    s = re.sub(r' +([.،؛:؟!])', r'\1', s)
    s = re.sub(r'« +', '«', s)
    s = re.sub(r' +»', '»', s)
    return s.strip()


def bok(name):
    rows, tit, com = [], [], {}
    for l in open(os.path.join(BOK, name + '.jsonl'), encoding='utf8'):
        d = json.loads(l)
        if d['_t'] == 'b':
            rows.append(d)
        elif d['_t'] == 't':
            tit.append(d)
        else:
            com[d['id']] = d['com']
    rows.sort(key=lambda d: d['id'])
    tit.sort(key=lambda d: (d['id'], d['sub'] or 0))
    return rows, tit, com


def clean_title(t):
    t = tidy(re.sub(r'[()]', ' ', t or ''))
    t = re.sub(r'^\s*\d+\s*-?\s*', '', t)
    t = re.sub(r'\.?\s*\d*\s*$', '', t)
    return t.strip(' .-:')


class Titles:
    """section (kitab) and bab in force at a given row id"""
    def __init__(self, tit):
        self.tit, self.i, self.sec, self.bab = tit, 0, None, None

    def at(self, rid):
        while self.i < len(self.tit) and self.tit[self.i]['id'] <= rid:
            t = self.tit[self.i]
            if t['lvl'] == 1:
                self.sec, self.bab = clean_title(t['tit']), None
            else:
                self.bab = clean_title(t['tit'])
            self.i += 1
        return self.sec, self.bab


def rec(**k):
    r = dict(no=None, label=None, sec=None, bab=None, isnad='', text='', note=None, grades=[], mark=None)
    r.update(k)
    return r


def split_y(s):
    """Shamela marks the start of the matn with a latin Y (a lost ornament)"""
    if 'Y' in s:
        a, b = s.split('Y', 1)
        return a, b.replace('Y', ' ')
    return '', s


def join_y(s):
    return tidy(re.sub(r'\s*Y\s*', ' ', s))


HEAD = re.compile(r'^\s*\(?\s*(\d+)?\s*-?\s*(أبواب|باب|كتاب|بَاب|كِتَاب|بَابُ|كِتَابُ|أَبْوَابُ)')


def load_bukhari():
    t = '\n'.join(open(os.path.join(LOCAL, 'البخارى', 'صحيح البخاري1', f'bokhari {i}.txt'), encoding='utf-8-sig').read() for i in (1, 2, 3))
    out, cur, sec, bab, mx = [], None, 'بدء الوحي', None, 0
    marker = re.compile(r'^\s*(?:\d+\s+)?([^\-:.\d«(]{2,60}?)\s+باب \d+\s*$')
    buf = None  # 'h' hadith | 'b' bab
    for l in t.split('\n'):
        m = marker.match(l)
        if m:
            s = re.sub(r'^م\s+', '', m[1].strip())
            sec = re.sub(r'^التفسير\s+', 'تفسير سورة ', s)
            sec = sec.replace('فى ', 'في ').replace('المغازى', 'المغازي').replace('التمنى', 'التمني').replace('الأضاحى', 'الأضاحي').replace('بدء الوحى', 'بدء الوحي')
            continue
        if buf == 'h' and re.match(r'^\s*\d+[\s\d،]*(-\s*)?تحفة|^\s*\d+[\s\d،]*(-\s*\d+/\d+\s*)?$', l):
            cur['text'] += ' \u0002 ' + l.strip()   # wrapped cross-reference line
            continue
        m = re.match(r'^\s*(\d+)((?:\s*(?:و|،|,)\s*\d+)*)\s*(م)?\s*-\s*(.*)$', l)
        if m and re.match(r'(باب|كتاب|سوره|ومن سوره)(\s|$)', norm(m[4])):
            if not norm(m[4]).startswith('كتاب'):
                bab = m[4]; buf = 'b'
            else:
                sec = clean_title(m[4]).replace('كتاب ', '').replace('الوحى', 'الوحي'); buf = None
            continue
        if m and not m[3] and (sec or '').startswith('تفسير') and not mx < int(m[1]) <= mx + 30:
            bab = m[4]; buf = 'b'   # a numbered sura heading, not a hadith
            continue
        if m:
            nums = [int(m[1])] + [int(x) for x in re.findall(r'\d+', m[2])]
            mx = max(mx, nums[-1]) if nums[-1] <= mx + 30 else mx
            cur = rec(no=nums[0], label=' ، '.join(map(str, nums)) + (' م' if m[3] else ''), sec=sec, bab=bab, text=m[4], nums=nums)
            out.append(cur); buf = 'h'
            continue
        if 'بسم الله الرحمن الرحيم' in l and len(l.strip()) < 60 or re.match(r'^\s{4}\S.{0,40}\s*$', l) and buf != 'h':
            continue
        if buf == 'h':
            cur['text'] += ' ' + l.strip()
        elif buf == 'b':
            bab += ' ' + l.strip()
    for r in out:
        s = re.sub(r'\s+', ' ', r['text'])
        m = re.search(r'\s*(أطرافه|طرفه|أطرافها|طرفاه|طرفها)\s+[\d،\s\u0002]*(.*)$', s)
        c = re.search(r'\s*-?\s*تحفة(\s+\d|\s*$|\s+[-أ])', s)
        cutpos = min([x.start() for x in (m, c) if x] or [len(s)])
        if m:
            q = [int(x) for x in re.findall(r'\d+', re.split(r'-|تحفة', m[0].replace('\u0002', ' '))[0])]
            if q:
                r['note'] = 'أطراف الحديث في البخاري: ' + '، '.join(map(str, q))
        if '\u0002' in s:
            cutpos = min(cutpos, s.index('\u0002'))
        s = s[:cutpos]
        s = re.sub(r'\s*-?\s*\d+/\d+\s*$', '', s)
        r['text'] = tidy(glyph(s))
        b = re.sub(r'\s+', ' ', r['bab'] or '')
        b = glyph(re.sub(r'\(\s*\d+\s*[مأ]?\s*\)', '\u0001', b)).split('\u0001')[0]
        b = tidy(b).strip(' .')
        r['bab'] = (b[:300].rsplit(' ', 1)[0] + ' …') if len(b) > 300 else b or None
        # follow-ups and suspended reports (المعلقات) have no full chain of their own here
        full = re.match(r'(وعن|عن|و?(حدثنا|حدثني|حدثناه|اخبرنا|اخبرني|قال لنا|قال لي))(?!\S)', norm(r['text']))
        r['grades'] = [('البخاري', 'صحيح، أخرجه في صحيحه' if full else 'أورده في صحيحه معلقًا أو معطوفًا على إسناد سابق', 'local')]
    return out


def glyph(s):
    """In this file the ﷺ ornament was saved as a lone "(". Real parentheses are balanced and innermost."""
    out, stack = list(s), []
    for i, c in enumerate(s):
        if c == '(':
            before = norm(s[max(0, i - 40):i]).split()
            if s[:i].rstrip().endswith('('):
                before = []   # "( (": the first was the ornament, this one opens a verse
            if before and before[-1] in ('النبي', 'للنبي', 'بالنبي', 'والنبي', 'نبي') or before[-2:] in (['رسول', 'الله'], ['لرسول', 'الله'], ['برسول', 'الله'], ['ورسول', 'الله'], ['نبي', 'الله'], ['ورسوله', '']):
                out[i] = f' {SLM} '
                report['bukhari_glyph'] = report.get('bukhari_glyph', 0) + 1
            else:
                stack.append(i)
        elif c == ')':
            if stack:
                stack.pop()
    for i in stack:
        out[i] = f' {SLM} '
        report['bukhari_glyph_unpaired'] = report.get('bukhari_glyph_unpaired', 0) + 1
    return ''.join(out)


def load_muslim():
    rows, tit, _ = bok('muslim')
    T, out, last = Titles(tit), [], None
    for d in rows:
        sec, bab = T.at(d['id'])
        s = d['nass'] or ''
        m = re.match(r'^\s*(\d+)\s*(م)?\s*-\s*\(?\s*(\d+)\s*\)?\s*(.*)$', s, re.S)
        no = d['hno'] or (int(m[3]) if m and (m[4].strip()) and 'باب' not in s[:25] and 'كتاب' not in s[:25] and '(' in s[:15] else None)
        if not no:
            if HEAD.match(s) or not last or len(s) < 200 or 'مقدمة' in (sec or ''):
                continue
            last['raw'] += ' ' + s
            continue
        body = re.sub(r'^\s*\d*\s*م?\s*-?\s*\(?\s*\d*\s*\)?', '', s, count=1)
        if 'مقدمة' in (sec or ''):
            sec = 'مقدمة الصحيح'
        last = rec(no=int(no), sec=sec, bab=bab, raw=body)
        out.append(last)
    for r in out:
        s = r.pop('raw')
        m = re.search(r'\[\s*ش\s', s)
        if m:
            r['note'] = tidy(s[m.end():]).rstrip(' ]') or None
            if r['note']:
                r['note'] = 'شرح الألفاظ (محمد فؤاد عبد الباقي):\n' + r['note']
            s = s[:m.start()]
        r['isnad'], _ = split_y(s)
        r['text'] = join_y(s)
        r['grades'] = [] if r['sec'] == 'مقدمة الصحيح' else [('مسلم', 'صحيح، أخرجه في صحيحه', 'local')]
    return out


def simple(name, numre=None):
    rows, tit, com = bok(name)
    if name == 'ahmad':   # its index misses many companions; every heading row in the body is one
        have = {(x['id']) for x in tit}
        tit += [dict(id=x['id'], tit=x['nass'], lvl=2, sub=0) for x in rows if not x['hno'] and x['id'] not in have and len(x['nass'] or '') < 200]
        tit.sort(key=lambda x: (x['id'], x['lvl']))
    T, out, last = Titles(tit), [], None
    for d in rows:
        sec, bab = T.at(d['id'])
        s = d['nass'] or ''
        no = int(d['hno']) if d['hno'] else None
        if name == 'ibnmajah':
            s = s.replace('\r', '\n').replace('¶', '\n')
            if not no:
                m = re.match(r'\s*(\d+)-\s*(?!بَاب|كِتَاب|أَبْوَاب)', s)
                no = int(m[1]) if m and len(s) > 150 else None
        if not no:
            if last is not None and not HEAD.match(s) and name == 'ibnmajah' and len(s) > 150:
                last['raw'] += '\n' + s
            continue
        if name == 'ibnmajah':
            k = re.search(rf'(?<!\d){no}\s*-', s)
            pre, body = (s[:k.start()], s[k.end():]) if k else ('', s)
            m = re.search(r'(\d+)\s*-\s*(بَاب.*)$', pre, re.S)
            if m:
                load_ibab[0] = clean_title(m[2].replace('\n', ' '))
            m = re.search(r'(كِتَابُ|أَبْوَابُ)[^\n\d]+', pre)
            if m:
                load_ibab[1] = clean_title(re.sub('[\u064b-\u0652]', '', m[0]))
                if not re.search(r'بَاب', pre):
                    load_ibab[0] = None
            sec, bab = load_ibab[1], load_ibab[0]
        else:
            k = re.search(rf'{no}\s*-', s[:200])
            body = s[k.end():] if k else re.sub(r'^\s*\d+\s*-?', '', s)
        last = rec(no=no, sec=sec, bab=bab, raw=body, com=com.get(d['id']))
        out.append(last)
    return out


load_ibab = [None, 'المقدمة']


def load_abudawud():
    out = simple('abudawud')
    for r in out:
        body, _, gloss = r.pop('raw').partition('__________')
        r['text'] = tidy(body)
        c = r.pop('com')
        if c:
            c = tidy(c)
            m = re.search(r'قال الألباني\s*:?\s*(.*)$', c, re.S)
            if m:
                g = m[1].strip().split('\n')[0].strip(' .:')
                if g:
                    r['grades'].append((ALBANI, g, 'local'))
                rest = c[:m.start()].strip(' _\n')
            else:
                rest = c.strip(' _\n')
            r['note'] = rest or None
        if gloss.strip():
            r['note'] = '\n'.join(x for x in (tidy(gloss), r['note']) if x)
    return out


TIRMIDHI = re.compile(r'(?:هذا\s+)?(?:حديث(?:\s+\S+){0,9}?\s+)?(?:هو\s+)?حديث\s+((?:حسن|صحيح|غريب|ضعيف|منكر|مضطرب|مرسل|ليس|غير|فيه)(?:\s+(?:و\s*)?(?:حسن|صحيح|غريب|ضعيف|منكر|مضطرب|مرسل|إسناده|إسناد|بمتصل|بالقائم|بالقوي|بذاك|بذلك|محفوظ|اضطراب|جدا|بصحيح|ليس|جيد))*)')


def load_tirmidhi():
    out = simple('tirmidhi')
    for r in out:
        s = r.pop('raw'); r.pop('com')
        if 'K' in s:
            s, g = s.split('K', 1)
            g = tidy(g).strip(' .')
            if g:
                r['grades'].append((ALBANI, g, 'local'))
        r['isnad'] = split_y(s)[0]
        plain = re.sub(r'[\[\]]', ' ', s)
        i = plain.find('أبو عيسى')
        if i >= 0:
            m = TIRMIDHI.search(re.sub(r'\s+', ' ', plain[i:]))
            g = re.sub(r'\s+', ' ', m[1]).strip() if m else ''
            g = re.sub(r'(\s*(?<!\S)(و?ليس|غير|و?إسناده?|فيه|و))+$', '', g).strip()
            if g:
                r['grades'].insert(0, ('الترمذي', g, 'local'))
        r['text'] = join_y(s)
    return out


def load_ibnmajah():
    out = simple('ibnmajah')
    for r in out:
        r.pop('com')
        s = r.pop('raw')
        m = re.search(r'\n_{3,}\n', s)
        if m:
            r['note'] = tidy(s[m.end():]) or None
            s = s[:m.start()]
        r['text'] = tidy(s)
    return out


def load_malik():
    out = simple('malik')
    for r in out:
        r.pop('com')
        s = r.pop('raw')
        r['isnad'] = split_y(s)[0]
        r['text'] = join_y(s)
    return out


def load_kubra():
    return load_malik_like('nasai_kubra')


def load_malik_like(n):
    out = simple(n)
    for r in out:
        r.pop('com')
        s = r.pop('raw')
        r['isnad'] = split_y(s)[0]
        r['text'] = join_y(s)
    return [r for r in out if len(norm(r['text'])) >= 15]   # a few rows are empty in the source


def load_ahmad():
    out, skipped = [], 0
    for r in simple('ahmad'):
        r.pop('com')
        s = r.pop('raw')
        if 'K' in s:
            s, g = s.rsplit('K', 1)
            g = tidy(g).strip(' .')
            if g:
                r['grades'].append((ARNAUT, g, 'local'))
            s = s.replace('K', ' ')
        r['isnad'] = split_y(s)[0]
        r['text'] = join_y(s)
        if len(norm(r['text'])) < 15:
            skipped += 1
            continue
        out.append(r)
    report['ahmad_empty_in_source'] = skipped
    return out


NASAI_SECTIONS = ['', 'الطهارة', 'المياه', 'الحيض والاستحاضة', 'الغسل والتيمم', 'الصلاة', 'المواقيت', 'الأذان', 'المساجد', 'القبلة', 'الإمامة', 'الافتتاح', 'التطبيق', 'السهو', 'الجمعة', 'تقصير الصلاة في السفر', 'الكسوف', 'الاستسقاء', 'صلاة الخوف', 'صلاة العيدين', 'قيام الليل وتطوع النهار', 'الجنائز', 'الصيام', 'الزكاة', 'مناسك الحج', 'الجهاد', 'النكاح', 'الطلاق', 'الخيل', 'الأحباس', 'الوصايا', 'النحل', 'الهبة', 'الرقبى', 'العمرى', 'الأيمان والنذور والمزارعة', 'عشرة النساء', 'تحريم الدم', 'قسم الفيء', 'البيعة', 'العقيقة', 'الفرع والعتيرة', 'الصيد والذبائح', 'الضحايا', 'البيوع', 'القسامة', 'قطع السارق', 'الإيمان وشرائعه', 'الزينة', 'آداب القضاة', 'الاستعاذة', 'الأشربة']


def online(b):
    return json.load(open(os.path.join(ONLINE, f'ara-{b}.json'), encoding='utf8'))['hadiths']


def ogrades(h):
    out = []
    for g in h['grades']:
        if g['name'] in GRADERS:
            a = ar_grade(g['grade'])
            if a:
                out.append((GRADERS[g['name']], a, 'online'))
    return out


def load_nasai():
    out = []
    for h in online('nasai'):
        if not h['text'].strip():
            report['nasai_empty_online'] = report.get('nasai_empty_online', 0) + 1
            continue
        t = tidy(re.sub(r'\s*"\s*', ' " ', re.sub('[\u200e\u200f]', '', h['text'])))
        # paired straight quotes -> «»
        n = [0]
        def q(_):
            n[0] += 1
            return ' «' if n[0] % 2 else '» '
        if t.count('"') % 2 == 0:
            t = re.sub(r'\s*"\s*', q, t)
        t = tidy(re.sub(r'(\s*\.\s*){2,}$', '.', t))
        a = str(h.get('arabicnumber') or h['hadithnumber']).split('.')[0]
        out.append(rec(no=int(a), sec=NASAI_SECTIONS[h['reference']['book']], text=t, grades=ogrades(h)))
    return out


# ---- comparing the local text with the online edition -------------------------------------------------
SYN = {'ثنا': 'حدثنا', 'ثني': 'حدثني', 'انبا': 'اخبرنا', 'انبانا': 'اخبرنا', 'انا': 'اخبرنا', 'نا': 'حدثنا', 'وحدثنا': 'حدثنا', 'وحدثني': 'حدثني'}


def sig(t):
    w = [SYN.get(x, x) for x in chain_norm(t).split()]
    return set(zip(w, w[1:]))


def dice(a, b):
    return 2 * len(a & b) / (len(a) + len(b)) if a and b else 0


class Index:
    def __init__(self, hs):
        self.hs = [(h, sig(h['text'])) for h in hs if h['text'].strip()]
        self.inv = collections.defaultdict(list)
        for i, (_, s) in enumerate(self.hs):
            for g in s:
                self.inv[g].append(i)

    def best(self, text):
        s = sig(text)
        c = collections.Counter()
        for g in sorted((g for g in s if g in self.inv), key=lambda g: len(self.inv[g]))[:25]:
            if len(self.inv[g]) < 400:
                c.update(self.inv[g])
        top = [(dice(s, self.hs[i][1]), i) for i, _ in c.most_common(12)]
        if not top:
            return 0, None
        d, i = max(top)
        return d, self.hs[i][0]


def merge_online(key, recs, threshold):
    """verify local records against the online text; copy gradings the local source lacks"""
    ix = Index(online(key if key != 'nasai_kubra' else 'nasai'))
    st = collections.Counter(); agree = collections.Counter()
    for r in recs:
        d, h = ix.best(r['text'])
        st['>=0.9' if d >= .9 else '>=0.6' if d >= .6 else '<0.6'] += 1
        r['match'] = d
        if d < threshold:
            continue
        og = ogrades(h)
        if key == 'nasai_kubra':
            og = [(a, b, 'mujtaba') for a, b, _ in og]
        have = {g[0]: g[1] for g in r['grades']}
        for g in og:
            if g[0] in have:
                agree[grade_class(have[g[0]]) == grade_class(g[1])] += 1
            else:
                r['grades'].append(g)
    report['match_' + key] = dict(st)
    if agree:
        report['albani_local_vs_online_' + key] = f"{agree[True]}/{sum(agree.values())}"


def fill_bukhari(recs):
    """numbers absent from the local text: either merged into the previous hadith, or taken from the online edition"""
    have = {n for r in recs for n in r['nums']}
    on = {h['hadithnumber']: h for h in online('bukhari')}
    for n in range(1, 7564):
        if n in have:
            continue
        i = max(k for k, r in enumerate(recs) if r['nums'][-1] == n - 1 or (n - 2 in r['nums'] and n - 1 not in have))
        s = sig(on[n]['text'])
        if len(s & sig(recs[i]['text'])) >= .6 * len(s):
            recs[i]['nums'].append(n)
            recs[i]['label'] = ' ، '.join(map(str, recs[i]['nums']))
            report.setdefault('bukhari_merged_numbers', []).append(n)
        else:
            q = recs[i]
            recs.insert(i + 1, rec(no=n, label=str(n), nums=[n], sec=q['sec'], bab=q['bab'], text=tidy(on[n]['text'].replace('"', ' ')), grades=[('البخاري', 'صحيح، أخرجه في صحيحه', 'local')]))
            report.setdefault('bukhari_from_online', []).append(n)
        have.add(n)


def fill_ibnmajah(recs):
    have = {r['no'] for r in recs}
    on = {h['hadithnumber']: h for h in online('ibnmajah')}
    for n in range(2, 4342):
        if n not in have and n in on and on[n]['text'].strip():
            i = max(k for k, r in enumerate(recs) if r['no'] < n and r['no'] >= n - 3)
            s = sig(on[n]['text'])
            if any(len(s & sig(recs[k]['text'])) >= .6 * len(s) for k in range(max(0, i - 1), i + 2)):
                report.setdefault('ibnmajah_text_inside_neighbour', []).append(n)
                continue
            recs.insert(i + 1, rec(no=n, sec=recs[i]['sec'], bab=recs[i]['bab'], text=tidy(on[n]['text'].replace('"', ' ')), grades=ogrades(on[n])))
            report.setdefault('ibnmajah_from_online', []).append(n)


FOLLOWUP = re.compile(r'(?<!\S)(بمثله|بمثل|مثله|نحوه|بنحوه|بمعناه|معناه|بهذا الاسناد|بهذا الحديث|بهذا|باسناده|مثل حديث|نحو حديث|فذكر الحديث|الحديث)(?!\S)')


def matn_start(r):
    """index in the text where the chain ends (0 = unknown)"""
    t = r['text']
    if r['isnad']:
        n = len(tidy(r['isnad']))
        while n < len(t) and not t[n].isspace():
            n += 1
        return n + 1 if 0 < n < len(t) - 1 else 0
    w = [(m.start(), norm(m[0])) for m in re.finditer(r'\S+', t)]
    w = [(p, x) for p, x in w if x]
    for i in range(3, len(w)):
        x = w[i][1]
        if not (x == 'النبي' or x in ('رسول', 'نبي') and i + 1 < len(w) and w[i + 1][1] == 'الله'):
            continue
        if w[i - 1][1] in NOTPROPHET:
            continue
        j = i
        while j > i - 3 and w[j - 1][1] in ('عن', 'ان', 'قال', 'سمعت', 'قالت', 'سمع', 'انه', 'انها', 'يقول', 'رايت', 'كان', 'سالت'):
            j -= 1
        return w[j][0]
    return 0


def section_companion(title):
    """Musnad Ahmad is arranged by companion, so the section names the narrator"""
    t = re.sub(r'^(بقية|تتمة|تمام|أول|باقي|من|حديث|مسند|أحاديث|ومن|بقية حديث|بقية مسند|حديث حديث)\s+', '', title or '')
    t = re.sub(r'^(حديث|مسند)\s+', '', t)
    e = ' '.join(['عن', chain_norm(t)])
    n, how = extract(e, '')
    t = re.split(r'رضي الله|رضى الله|عن النبي|رضي|صلى الله', t)[0].strip(' -')
    return n if how == 'known' else None, t


def load(key):
    loaders = dict(bukhari=load_bukhari, muslim=load_muslim, abudawud=load_abudawud, tirmidhi=load_tirmidhi, nasai=load_nasai, ibnmajah=load_ibnmajah, malik=load_malik, ahmad=load_ahmad, nasai_kubra=load_kubra)
    recs = loaders[key]()
    th = {'nasai_kubra': .85, 'ahmad': None, 'nasai': None}.get(key, .6)
    if th:
        merge_online(key, recs, th)
    if key == 'bukhari':
        fill_bukhari(recs)
    if key == 'ibnmajah':
        fill_ibnmajah(recs)
    for r in recs:
        r['ms'] = matn_start(r)
        body = r['text'][len(tidy(r['isnad'])):] if r['isnad'] else r['text']
        r['nar'] = extract(r['isnad'], body)
    if key == 'ahmad':
        fix_ahmad(recs)
    return key, recs, report


def fix_ahmad(recs):
    """The musnad is arranged by companion. Some headings are missing in the source, so a long run of hadiths
    of one other companion up to the end of a heading gets its own heading; then the heading names the narrator
    of a hadith whose own chain did not."""
    i = 0
    while i < len(recs):
        j = i
        while j < len(recs) and recs[j]['bab'] == recs[i]['bab'] and recs[j]['sec'] == recs[i]['sec']:
            j += 1
        sn, _ = section_companion(recs[i]['bab'] or recs[i]['sec'])
        k = [x for x in range(i, j) if recs[x]['nar'][1] == 'known']
        if sn and len(k) >= 8:
            for a in range(len(k) - 7):
                tail = collections.Counter(recs[x]['nar'][0] for x in k[a:])
                x, c = tail.most_common(1)[0]
                if x != sn and c >= 8 and c >= .75 * sum(tail.values()) and tail[sn] == 0 and all(recs[y]['nar'][0] == x for y in k[a:a + 3]):
                    for y in range(k[a], j):
                        recs[y]['bab'] = 'أحاديث ' + re.sub('^أبو ', 'أبي ', x)
                    report.setdefault('ahmad_added_headings', []).append([recs[k[a]]['no'], sn, x, c])
                    j = k[a]
                    break
        i = j
    val = collections.Counter()
    for i, r in enumerate(recs):
        sn, _ = section_companion(r['bab'] or r['sec'])
        if not sn:
            continue
        nm, how = r['nar']
        if how == 'known':
            val[nm == sn] += 1
        else:
            near = [recs[q]['nar'][0] for q in range(max(0, i - 6), min(len(recs), i + 7)) if q != i and recs[q]['bab'] == r['bab'] and recs[q]['nar'][1] == 'known']
            if near.count(sn) * 2 >= len(near):
                r['nar2'] = (sn, 'known')
    for r in recs:
        r['nar'] = r.pop('nar2', r['nar'])
    report['ahmad_narrator_vs_heading'] = dict(val)


def main():
    from multiprocessing import Pool
    data = {}
    with Pool(5) as pool:
        for key, recs, rp in pool.imap_unordered(load, ['ahmad', 'nasai_kubra', 'bukhari', 'muslim', 'abudawud', 'tirmidhi', 'ibnmajah', 'malik', 'nasai'], chunksize=1):
            data[key] = recs
            report.update(rp)
    if os.path.exists(OUT):
        os.remove(OUT)
    db = sqlite3.connect(OUT)
    db.executescript('''
PRAGMA page_size=4096;
CREATE TABLE books(id INTEGER PRIMARY KEY, key TEXT NOT NULL UNIQUE, name TEXT NOT NULL, author TEXT NOT NULL, death_ah INTEGER NOT NULL, grading_note TEXT NOT NULL, hadith_count INTEGER NOT NULL);
CREATE TABLE sections(id INTEGER PRIMARY KEY, book_id INTEGER NOT NULL REFERENCES books(id), title TEXT NOT NULL, hadith_count INTEGER NOT NULL);
CREATE TABLE babs(id INTEGER PRIMARY KEY, title TEXT NOT NULL);
CREATE TABLE narrators(id INTEGER PRIMARY KEY, name TEXT NOT NULL UNIQUE, hadith_count INTEGER NOT NULL, is_companion INTEGER NOT NULL);
CREATE TABLE hadiths(id INTEGER PRIMARY KEY, book_id INTEGER NOT NULL REFERENCES books(id), section_id INTEGER NOT NULL REFERENCES sections(id), bab_id INTEGER REFERENCES babs(id),
  number INTEGER NOT NULL, number_label TEXT NOT NULL, narrator_id INTEGER REFERENCES narrators(id), text TEXT NOT NULL, matn_start INTEGER NOT NULL, note TEXT,
  mentions_prophet INTEGER NOT NULL, standalone INTEGER NOT NULL, grade_class TEXT NOT NULL);
CREATE TABLE grades(id INTEGER PRIMARY KEY, hadith_id INTEGER NOT NULL REFERENCES hadiths(id), position INTEGER NOT NULL, grader TEXT NOT NULL, grade TEXT NOT NULL, grade_class TEXT NOT NULL, source TEXT NOT NULL);
CREATE VIRTUAL TABLE hadith_fts USING fts4(content="", text);
''')
    hid = 0; nid = {}; ncount = collections.Counter(); companions = set(COMPANIONS)
    babs = {}; ns = collections.Counter()
    for bid, key, name, author, death, note in BOOKS:
        recs = data[key]
        db.execute('INSERT INTO books VALUES(?,?,?,?,?,?,?)', (bid, key, name, author, death, note, len(recs)))
        secs = {}; sc = collections.Counter()
        for r in recs:
            sec = r['sec'] or 'متفرقات'
            if sec not in secs:
                secs[sec] = bid * 10000 + len(secs) + 1
            sc[sec] += 1
        db.executemany('INSERT INTO sections VALUES(?,?,?,?)', [(i, bid, t, sc[t]) for t, i in secs.items()])
        for r in recs:
            hid += 1
            nm, how = r['nar']
            if how == 'raw':
                nm = original_form(nm, r['text'])
            elif how == 'rel':
                rel, p = nm.split(' ', 1)
                nm = rel + ' ' + re.sub('^أبو ', 'أبي ', original_form(p, r['text']))
            if nm and how != 'known':
                nm = polish_name(nm)
                how = how if nm else None
            ns[(key, how)] += 1
            n = None
            if nm:
                n = nid.setdefault(nm, len(nid) + 1); ncount[nm] += 1
                if how == 'known':
                    companions.add(nm)
            b = None
            if r['bab'] and r['bab'] != r['sec']:
                b = babs.setdefault(r['bab'], len(babs) + 1)
            gr = r['grades']
            # the class shown on the badge: the main grader of each book (first non-Tirmidhi one if available)
            main_g = next((g for g in gr if g[0] != 'الترمذي'), gr[0] if gr else None)
            cls = grade_class(main_g[1]) if main_g else 'none'
            marfu = int(bool(re.search(r'(?<!\S)(و|ف|ل|ب|لل)?(النبي|نبي الله|رسول الله|نبي)(?!\S)|رسول الله', norm(r['text']))))
            matn = norm(r['text'][r['ms']:]).replace('صلي الله عليه وسلم', '')
            # good on its own, e.g. as a random hadith: the prophet is mentioned, a named narrator, a real matn
            alone = int(bool(marfu and how == 'known' and r['ms'] and len(matn) >= 45 and not (len(matn) < 160 and FOLLOWUP.search(matn))
                             and not re.match(r'(مكرر|انظر|هو مكرر)', norm(main_g[1]) if main_g else '')))
            db.execute('INSERT INTO hadiths VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?)', (hid, bid, secs[r['sec'] or 'متفرقات'], b, r['no'], r['label'] or str(r['no']), n, r['text'], r['ms'], r['note'], marfu, alone, cls))
            if main_g:
                gr = [main_g] + [g for g in gr if g is not main_g]
            db.executemany('INSERT INTO grades(hadith_id,position,grader,grade,grade_class,source) VALUES(?,?,?,?,?,?)', [(hid, i, a, g, grade_class(g), s) for i, (a, g, s) in enumerate(gr)])
            db.execute('INSERT INTO hadith_fts(docid,text) VALUES(?,?)', (hid, norm(r['text'])))
    db.executemany('INSERT INTO babs VALUES(?,?)', [(i, t) for t, i in babs.items()])
    db.executemany('INSERT INTO narrators VALUES(?,?,?,?)', [(i, n, ncount[n], int(n in companions)) for n, i in nid.items()])
    db.executescript('''
CREATE INDEX hadiths_section ON hadiths(section_id, id);
CREATE INDEX hadiths_number ON hadiths(book_id, number);
CREATE INDEX hadiths_narrator ON hadiths(narrator_id, id);
CREATE INDEX hadiths_random ON hadiths(standalone, book_id, grade_class);
CREATE INDEX grades_hadith ON grades(hadith_id, position);
INSERT INTO hadith_fts(hadith_fts) VALUES('optimize');
PRAGMA user_version=1;
''')
    db.commit(); db.execute('VACUUM'); db.close()
    report['narrators'] = {f'{k}/{h}': v for (k, h), v in sorted(ns.items(), key=str)}
    json.dump(report, open(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'build_report.json'), 'w', encoding='utf8'), ensure_ascii=False, indent=1)
    print(json.dumps(report, ensure_ascii=False, indent=1))


SINGLE = set('نافع مالك شعبة الزهري الأعمش قتادة الحسن مسروق عكرمة هشام علقمة إبراهيم عطاء مجاهد عروة محمد الأسود سفيان شقيق الشعبي حميد طاوس أيوب سهل قيس مطرف عامر سهيل عاصم سالم منصور إسماعيل سعيد زر الحكم معاذة يحيى عمرو كعب همام أيمن سماك المطلب يونس يعلى حمان الجارود ثابت القاسم مكحول صفية عقبة حجاج السائب النعمان عمرة كريب معمر داود حصين عبيدة زيد خالد حارثة حمران العلاء حماد مقسم مروان مجاشع زهدم يزيد الأعرج الأوزاعي قزعة الوليد الحارث الأشتر الصنابحي هشيم سيار الأغر الربيع عباس شريك فاطمة بشير شريح قتيلة أوس عطية البياضي إسرائيل'.split())
JUNK = set('بمثل بإسناد بإسناده حديثا سمعه رجلا الذي التي اللتين اللذين كذلك كل مثل ومثل يقبل هذا هذه أي حدثه أنه قالت قال نبيكم'.split())
ALIF_MAQSURA = set('موسى يحيى عيسى ليلى المثنى معلى المعلى يعلى مصطفى المصطفى سلمى أبزى أوفى بشرى المصفى مصفى الأعشى لبنى حبلى'.split())


def polish_name(nm):
    """consistent spelling; None when the words after the last link are not a person's name"""
    w = nm.replace('عبدالله', 'عبد الله').replace('عبيدالله', 'عبيد الله').replace('عبدالرحمن', 'عبد الرحمن').split()
    w = [x if x in ALIF_MAQSURA or not x.endswith('ى') else x[:-1] + 'ي' for x in w]
    w = [{'طاوسا': 'طاوس', 'مجاهدا': 'مجاهد', 'أوسا': 'أوس', 'مسروقا': 'مسروق', 'سعيدا': 'سعيد', 'عكرمه': 'عكرمة'}.get(x, x) for x in w]
    if len(w) == 1:
        return w[0] if w[0] in SINGLE else None
    if any(x in JUNK or (x.startswith('و') and x not in ('والد', 'والدة', 'وائل', 'واثلة', 'وهب', 'وكيع', 'واسع', 'وبرة', 'وهبان', 'وابصة', 'وحشي', 'وردان', 'ورقاء', 'واقد')) for x in w):
        return None
    if w[0] in ('والد', 'والدة', 'جد', 'عبد', 'عبيد', 'أبو', 'ابن', 'أم') or any(x in ('بن', 'ابن', 'بنت', 'ابنة', 'مولى', 'مولاة') for x in w) or w[0] in SINGLE:
        return ' '.join(w)
    return None


def original_form(raw, text):
    """raw is normalised; recover the spelling used in the text"""
    w = [re.sub('[\u0610-\u061a\u064b-\u065f\u0670\u0640،.:؛()\\[\\]«»"-]', '', x) for x in text[:2500].split()]
    w = [x for x in w if x]
    k = raw.split()
    for i in range(len(w)):
        for j in (len(k), len(k) - 1):
            if j > 0 and chain_norm(' '.join(w[i:i + j])) == raw:
                raw = ' '.join(w[i:i + j])
                raw = re.sub(r'^(أبي|أبى|أبا|ابي|ابا)(?= )', 'أبو', raw)
                raw = re.sub(r'^بن(?= )', 'ابن', raw)
                return re.sub(r'ى(?= |$)', lambda m: 'ى', raw)
    return raw


if __name__ == '__main__':
    main()
