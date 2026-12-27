#!/usr/bin/env python3
"""Generate native font assets and Lucide vector resources for the Android build.
No binary font files are tracked in source. Build requires upstream HTTPS access.
"""
import hashlib, json, pathlib, re, subprocess, sys, time, urllib.parse, urllib.request, xml.etree.ElementTree as ET

FONTS = {
    'thai_looped': ('notosansthailooped', 'NotoSansThaiLooped[wdth,wght].ttf'),
    'thai_serif': ('notoserifthai', 'NotoSerifThai[wdth,wght].ttf'),
    'thai_modern': ('notosansthai', 'NotoSansThai[wdth,wght].ttf'),
    'latin_sans': ('notosans', 'NotoSans[wdth,wght].ttf'),
    'latin_serif': ('notoserif', 'NotoSerif[wdth,wght].ttf'),
}
ICONS = ('maximize', 'minimize', 'feather', 'info', 'image', 'camera', 'library', 'book-open', 'bookmark', 'settings', 'chevron-left', 'chevron-right', 'plus', 'volume-2', 'x', 'ellipsis', 'search', 'check', 'play', 'pause', 'skip-back', 'skip-forward', 'repeat', 'languages', 'sliders-horizontal', 'headphones', 'download', 'pencil', 'trash-2', 'history', 'clipboard-paste', 'file-text', 'file-up', 'table-2', 'copy', 'share-2', 'folders', 'undo-2', 'list-checks', 'circle-check', 'circle-dashed', 'circle-dot', 'clock', 'arrow-up-down', 'hard-drive', 'rotate-ccw', 'book-marked', 'folder-input', 'files', 'archive', 'list-filter', 'notebook-pen')
ANDROID = 'http://schemas.android.com/apk/res/android'
ET.register_namespace('android', ANDROID)

def fetch(url, cap=12_000_000):
    for attempt in range(3):
        try:
            with urllib.request.urlopen(urllib.request.Request(url, headers={'User-Agent':'Lingua-Android-build'}), timeout=30) as r:
                data = r.read(cap+1)
                if not data or len(data)>cap: raise ValueError('Invalid response size')
                return data
        except Exception:
            if attempt == 2: raise
            time.sleep(attempt+1)

def attrs(**items):
    return {'{'+ANDROID+'}'+k:str(v) for k,v in items.items()}

def vector(svg):
    root=ET.fromstring(svg)
    if root.tag.split('}')[-1]!='svg' or root.get('viewBox')!='0 0 24 24':
        raise ValueError('Unexpected Lucide viewport')
    out=ET.Element('vector',attrs(width='24dp',height='24dp',viewportWidth=24,viewportHeight=24))
    def num(e,k,default='0'):
        value=e.get(k,default)
        if not re.fullmatch(r'-?(?:\d+\.?\d*|\.\d+)',value): raise ValueError('Unexpected SVG coordinate')
        return float(value)
    for e in root:
        tag=e.tag.split('}')[-1]
        if 'transform' in e.attrib: raise ValueError('Unsupported SVG transform')
        if tag=='path': path=e.attrib['d']
        elif tag=='line': path=f'M{num(e,"x1")} {num(e,"y1")} L{num(e,"x2")} {num(e,"y2")}'
        elif tag in ('circle','ellipse'):
            x,y=num(e,'cx'),num(e,'cy'); rx=num(e,'r') if tag=='circle' else num(e,'rx'); ry=rx if tag=='circle' else num(e,'ry')
            path=f'M{x-rx} {y} a{rx} {ry} 0 1 0 {2*rx} 0 a{rx} {ry} 0 1 0 {-2*rx} 0 Z'
        elif tag in ('polyline','polygon'):
            points=re.findall(r'-?(?:\d+\.?\d*|\.\d+)',e.attrib['points'])
            if len(points)<4 or len(points)%2: raise ValueError('Invalid points')
            path='M'+' '.join(points[:2])+' L'+' '.join(points[2:])+(' Z' if tag=='polygon' else '')
        elif tag=='rect':
            x,y,w,h=num(e,'x'),num(e,'y'),num(e,'width'),num(e,'height'); rx=min(w/2,num(e,'rx',e.get('ry','0'))); ry=min(h/2,num(e,'ry',e.get('rx','0')))
            path=(f'M{x+rx} {y} H{x+w-rx} Q{x+w} {y} {x+w} {y+ry} V{y+h-ry} Q{x+w} {y+h} {x+w-rx} {y+h} H{x+rx} Q{x} {y+h} {x} {y+h-ry} V{y+ry} Q{x} {y} {x+rx} {y} Z' if rx and ry else f'M{x} {y} H{x+w} V{y+h} H{x} Z')
        else: raise ValueError('Unsupported SVG element '+tag)
        if not path.strip(): raise ValueError('Empty icon path')
        # Preserve Lucide geometry; use a common lighter editorial stroke.
        ET.SubElement(out,'path',attrs(pathData=path,fillColor='#00000000',strokeColor='#FF000000',strokeWidth='1.65',strokeLineCap='round',strokeLineJoin='round'))
    if not len(out): raise ValueError('No vector paths')
    return ET.tostring(out,encoding='utf-8',xml_declaration=True)

def generate(dest):
    dest=pathlib.Path(dest)
    fonts=dest/'assets'/'type'; notices=dest/'assets'/'notices'; drawable=dest/'res'/'drawable'
    for p in (fonts,notices,drawable): p.mkdir(parents=True,exist_ok=True)
    records={}
    def store(path,data,url):
        path.write_bytes(data); records[str(path.relative_to(dest))]={'source':url,'sha256':hashlib.sha256(data).hexdigest()}
    # Resolve the Google Fonts repository once per build, so all files and OFL notices share one revision.
    ref=subprocess.check_output(['git','ls-remote','https://github.com/google/fonts.git','HEAD'],text=True,timeout=60).split()[0]
    if not re.fullmatch('[0-9a-f]{40}',ref): raise ValueError('Invalid Google Fonts revision')
    for key,(family,file) in FONTS.items():
        base=f'https://raw.githubusercontent.com/google/fonts/{ref}/ofl/{family}/'
        url=base+urllib.parse.quote(file)
        try: data=fetch(url)
        except Exception:
            # Google Fonts sometimes changes variable-axis order or file names.
            metadata=fetch(base+'METADATA.pb',250_000).decode('utf-8')
            names=re.findall(r'filename:\s*"([^"/]+\.ttf)"',metadata)
            candidates=[n for n in names if 'italic' not in n.lower() and ('[' in n or 'regular' in n.lower())]
            if not candidates: raise
            file=candidates[0];url=base+urllib.parse.quote(file);data=fetch(url)
        if data[:4] not in (b'\x00\x01\x00\x00',b'OTTO',b'true'): raise ValueError('Invalid font '+family)
        store(fonts/(key+'.ttf'),data,url)
        licence=fetch(base+'OFL.txt',100_000)
        if b'OPEN FONT LICENSE' not in licence.upper(): raise ValueError('Unexpected font licence '+family)
        store(notices/(key+'-OFL.txt'),licence,base+'OFL.txt')
    # Pin Lucide to the evaluated release. Use its original SVGs, not hand-drawn approximations.
    base='https://raw.githubusercontent.com/lucide-icons/lucide/0.456.0/'
    try: licence=fetch(base+'LICENSE',150_000)
    except Exception:
        base='https://raw.githubusercontent.com/lucide-icons/lucide/v0.456.0/'
        licence=fetch(base+'LICENSE',150_000)
    if b'ISC' not in licence: raise ValueError('Unexpected Lucide licence')
    store(notices/'lucide-LICENSE.txt',licence,base+'LICENSE')
    for icon in ICONS:
        url=base+'icons/'+icon+'.svg'; data=fetch(url,100_000)
        store(drawable/('lucide_'+icon.replace('-','_')+'.xml'),vector(data),url)
    (notices/'visual-assets.json').write_text(json.dumps({'google_fonts_revision':ref,'lucide_release':'0.456.0','files':records},indent=2),encoding='utf-8')
    print(f'Generated {len(FONTS)} typefaces and {len(ICONS)} Lucide drawables')

if __name__=='__main__': generate(sys.argv[1])
