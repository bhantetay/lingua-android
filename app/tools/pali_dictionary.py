"""Build a read-only offline subset of Bodhirasa Bhikkhu's Digital Pāḷi Dictionary.
The adapted data remains CC BY-NC-SA 4.0. See UNIVERSAL-DICTIONARIES.md.
"""
import hashlib
import json
from pathlib import Path
import re
import shutil
import sqlite3
import sys
import tarfile
import tempfile
import unicodedata
import urllib.request

VERSION = 'v0.4.20261124'
URL = 'https://github.com/digitalpalidictionary/dpd-db/releases/download/' + VERSION + '/dpd.db.tar.xz'
DIGEST = '2dc01e40edd32e61a0ce3236169de15e972275aee9fa032b2e40a1076eaaa267'


def acquire(cache):
    cache.mkdir(parents=True, exist_ok=True)
    archive = cache / (VERSION + '.tar.xz')
    if not archive.exists():
        with tempfile.NamedTemporaryFile(dir=cache, delete=False) as tmp:
            with urllib.request.urlopen(URL, timeout=120) as response:
                for chunk in iter(lambda: response.read(1024 * 1024), b''):
                    if tmp.tell() + len(chunk) > 200 * 1024 * 1024:
                        raise ValueError('Unexpected DPD archive size')
                    tmp.write(chunk)
        Path(tmp.name).replace(archive)
    with archive.open('rb') as source:
        digest = hashlib.sha256()
        for chunk in iter(lambda: source.read(1024 * 1024), b''):
            digest.update(chunk)
    if digest.hexdigest() != DIGEST:
        archive.unlink()
        raise ValueError('DPD release checksum mismatch')
    return archive


def key(text):
    return unicodedata.normalize('NFC', text.lower().replace('ṁ', 'ṃ').replace('\u200d', '').replace('\u200c', ''))


def generate(source, destination):
    destination.unlink(missing_ok=True)
    src = sqlite3.connect(source.as_uri() + '?immutable=1', uri=True)
    db = sqlite3.connect(destination)
    db.executescript('''
        PRAGMA journal_mode=OFF;
        PRAGMA synchronous=OFF;
        PRAGMA cache_size=-100000;
        CREATE TABLE entries(id INTEGER PRIMARY KEY, head TEXT, meaning TEXT, pos TEXT, detail TEXT);
        CREATE TABLE forms(k TEXT PRIMARY KEY, ids TEXT) WITHOUT ROWID;
    ''')
    if src.execute("SELECT value FROM db_info WHERE key='dpd_release_version'").fetchone()[0] != VERSION:
        raise ValueError('Wrong DPD version')
    heads = {}
    for ident, lemma, pos, primary, secondary, literal, grammar, construction, root in src.execute(
            'SELECT id,lemma_1,pos,meaning_1,meaning_2,meaning_lit,grammar,construction,root_key FROM dpd_headwords'):
        meaning = primary or secondary
        if not meaning:
            continue
        head = re.sub(r' [0-9.]+$', '', lemma)
        detail = '\n'.join(label + ': ' + val for label, val in (
            ('Headword', head), ('Literally', literal), ('Grammar', grammar),
            ('Construction', construction), ('Root', root)) if val)
        db.execute('INSERT INTO entries VALUES(?,?,?,?,?)', (ident, head, meaning, pos, detail))
        heads.setdefault(key(head), []).append(ident)
    for row in src.execute("SELECT lookup_key,headwords,sinhala,thai,devanagari FROM lookup WHERE headwords!=''"):
        roman = key(row[0])
        ids = list(dict.fromkeys(heads.pop(roman, []) + json.loads(row[1])))
        spellings = {roman}
        for variants in row[2:]:
            if variants:
                spellings.update(key(x) for x in json.loads(variants) if x)
        for form in sorted(spellings):
            db.execute("INSERT INTO forms VALUES(?,?) ON CONFLICT(k) DO UPDATE SET ids=ids||','||excluded.ids",
                       (form, ','.join(map(str, ids))))
    for head, ids in heads.items():
        db.execute("INSERT INTO forms VALUES(?,?) ON CONFLICT(k) DO UPDATE SET ids=ids||','||excluded.ids",
                   (head, ','.join(map(str, ids))))
    for form in ('dhammo', 'dhammaṃ', 'ධම්මං', 'ธมฺมํ', 'धम्मं', 'bhikkhu'):
        found = db.execute('SELECT ids FROM forms WHERE k=?', (form,)).fetchone()
        if not found or not db.execute('SELECT meaning FROM entries WHERE id=?', (int(found[0].split(',')[0]),)).fetchone():
            raise ValueError('DPD index incomplete for ' + form)
    db.commit()
    db.execute('VACUUM')
    for table in ['entries', 'forms']:
        print(table, db.execute('SELECT COUNT(*) FROM ' + table).fetchone()[0])
    db.close()
    src.close()


if __name__ == '__main__':
    output = Path(sys.argv[1]).resolve()
    output.mkdir(exist_ok=True, parents=True)
    archive = acquire(Path.home() / '.cache' / 'lingua')
    with tempfile.TemporaryDirectory(dir=output.parent) as work:
        source = Path(work) / 'dpd.db'
        with tarfile.open(archive, 'r|xz') as tar:
            member = tar.next()
            if not member.isfile() or member.name != 'dpd.db' or member.size > 2600000000:
                raise ValueError('Unexpected DPD database')
            with source.open('wb') as dest:
                shutil.copyfileobj(tar.extractfile(member), dest, 1024 * 1024)
        generate(source, output / 'dpd.bin')
