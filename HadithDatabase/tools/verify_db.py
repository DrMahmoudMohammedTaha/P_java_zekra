"""Checks on the built database. usage: verify_db.py <hadith.db> [online json dir]"""
import json, os, re, shutil, sqlite3, sys, tempfile
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from narrators import norm
d = sqlite3.connect(sys.argv[1]); one = lambda q, *a: d.execute(q, a).fetchone()[0]
bad = []
def check(name, ok, info=''):
    print('OK  ' if ok else 'FAIL', name, info); ok or bad.append(name)
check('counts', one('select count(*) from hadiths') == one('select sum(hadith_count) from books') == one('select sum(hadith_count) from sections'), one('select count(*) from hadiths'))
check('no empty text', one('select count(*) from hadiths where length(trim(text))<5') == 0, one('select min(length(text)) from hadiths'))
check('no source marks left', one("select count(*) from hadiths where text glob '*[A-Za-z]*'") == 0, one("select count(*) from hadiths where text glob '*[A-Za-z]*'"))
check('no latin in grades', one("select count(*) from grades where grade glob '*[A-Za-z?]*'") == 0)
check('foreign keys', not d.execute('pragma foreign_key_check').fetchall())
check('badge = first grade', one("select count(*) from hadiths h left join grades g on g.hadith_id=h.id and g.position=0 where h.grade_class<>coalesce(g.grade_class,'none')") == 0)
check('no matn index past the end', one('select count(*) from hadiths where matn_start>=length(text)') == 0)
for b, n in ((1, 7563), (3, 5274), (4, 3950), (6, 4341), (8, 27600)):
    s = set()
    for x, in d.execute('select number_label from hadiths where book_id=?', (b,)):
        s |= set(map(int, re.findall(r'\d+', x)))
    miss = [i for i in range(1, n + 1) if i not in s]
    check(f'numbering of book {b} 1..{n}', len(miss) < 20, f'missing {len(miss)}: {miss[:20]}')
for q, book, num, nar in (('انما الاعمال بالنيات', 1, 1, 'عمر بن الخطاب'), ('بني الاسلام علي خمس', 1, 8, 'عبد الله بن عمر'), ('الدين النصيحه', 2, 55, 'تميم الداري'), ('لا ضرر ولا ضرار', 6, 2340, 'عبادة بن الصامت'), ('اتق الله حيثما كنت', 4, 1987, 'أبو ذر الغفاري')):
    r = d.execute('select h.number,n.name from hadith_fts f join hadiths h on h.id=f.docid left join narrators n on n.id=h.narrator_id where hadith_fts match ? and book_id=?', (q, book)).fetchall()
    check(f'known hadith {book}:{num}', (num, nar) in r, r[:4])
t = tempfile.mkdtemp(); c = os.path.join(t, 'c.db'); shutil.copy(sys.argv[1], c); e = sqlite3.connect(c); e.execute('drop table hadith_fts'); e.commit()
r = e.execute('pragma integrity_check').fetchone()[0]; check('integrity (without the contentless index)', r == 'ok', r); e.close(); shutil.rmtree(t)
print(d.execute('select b.name,h.grade_class,count(*) from hadiths h join books b on b.id=h.book_id group by h.book_id,2').fetchall())
print('no narrator:', one('select count(*) from hadiths where narrator_id is null'), ' standalone:', one('select sum(standalone) from hadiths'))
sys.exit(bool(bad))
