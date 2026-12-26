"""Offline Forge 1.7.10 SRG build. Run with Python 3.10+ and a JDK 21+ on PATH."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import struct
import subprocess
import tempfile
import zipfile

project = Path(__file__).resolve().parents[1]
workspace = Path(os.environ.get('ERUL_WORKSPACE', project / '../../..')).resolve()
parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('--instance', type=Path, default=workspace/'B293')
parser.add_argument('--libraries', type=Path, default=workspace/'MCROOT/libraries')
parser.add_argument('--compile-support', type=Path, default=workspace/'_work/90_待清理/B-Addon-Refresh-QA')
options = parser.parse_args()
support = options.compile_support.resolve()
mods = options.instance.resolve()/'mods'
libraries = options.libraries.resolve()
for dep in [mods, libraries, support/'minecraft-srg.jar', support/'forge-srg.jar']:
    if not dep.exists():
        parser.error('Missing build dependency: '+str(dep))
version = (project/'version.txt').read_text(encoding='utf8').strip()
java = project/'src/main/java'
res = project/'src/main/resources'
dist = project/'dist'
dist.mkdir(exist_ok=True)
jar = dist / f'E-RUL-Industry-{version}.jar'
classpath = [support/'minecraft-srg.jar', support/'forge-srg.jar']
classpath += sorted(libraries.rglob('log4j-api-*.jar'))
assets = res/'assets/erulindustry'
items = re.findall(r'^        [A-Z_]+\("([a-z_]+)"\)', (java/'com/erul/industry/Industry.java').read_text('utf8'), re.M)
faces = ['growth_front','branch_front','eden_front','matrix_frame','matrix_front','matrix_top'] + [f'matrix_frame_{i}' for i in range(1,16)]
faces += ['nac_dispatch'+suffix for suffix in ('','_side','_top','_rear','_base')]
fluids = ['primal_serum', 'stabilizer']
if not items or len(items)!=len(set(items)):
    raise ValueError('No catalog or duplicate keys')
# The culture uses the installed GTNH BartWorks texture, including pack overrides.
sprites = [name for name in items if name != 'origin_dish']
gt = next(mods.glob('gregtech-*.jar'))
classpath += [gt, next(mods.glob('BloodMagic-*.jar')), next(mods.glob('NotEnoughItems-*.jar'))]
# Neither a previous Industry build nor FixCore should mask missing source dependencies.
classpath += [p for p in sorted(mods.glob('*.jar'))
              if not p.name.startswith(('E-RUL-FixCore-', 'E-RUL-Industry-', 'local-'))]
classpath += sorted(libraries.rglob('*.jar'))
with zipfile.ZipFile(gt) as gtjar:
    gtjar.getinfo('assets/bartworks/textures/items/petriDish.png')
for directory, keys in [('items', sprites), ('blocks', fluids)]:
    actual = {icon.stem for icon in (assets/'textures'/directory).glob('*.png')}
    if directory=='blocks':
        keys = keys + faces
    if actual != set(keys):
        raise ValueError(f'Unmatched {directory} textures: {actual ^ set(keys)}')
for locale in ['zh_CN', 'en_US']:
    lines = (assets/'lang'/f'{locale}.lang').read_text('utf8').splitlines()
    labels = dict(l.split('=',1) for l in lines if '=' in l)
    expected = ['itemGroup.erulindustry'] + ['fluid.erulindustry.'+f for f in fluids]
    expected += [f'item.erulindustry.{i}.{k}' for i in items for k in ['name','tip']]
    for k in expected:
        if not labels.get(k): raise ValueError(locale+' missing '+k)
for layer in ('heart','vine','rim','root','bind','crown','chain','oath','altar','orb'):
    size=4096 if layer in ('heart','altar') else 2048
    texture=assets/'textures/model'/f'seal_{layer}.png'
    if struct.unpack('>IIBB',texture.read_bytes()[16:26])!=(size,size,8,6):
        raise ValueError(f'Expected {size}px RGBA seal: {texture}')
with tempfile.TemporaryDirectory(dir=dist) as tmp:
    root = Path(tmp)
    # GTNH Ext Lib bundles FastUtil and GTNLLib's Java 8 record base.
    with zipfile.ZipFile(next(mods.glob('gtnhextlib-*.jar'))) as ext:
        for name in ext.namelist():
            if name.startswith('META-INF/falsepatternlib_repo/') and (
                    ('/it/unimi/dsi/fastutil/' in name and name.endswith('.jar')) or
                    ('/xyz/wagyourtail/jvmdowngrader/' in name and name.endswith('-downgraded-8.jar'))):
                dep = root/Path(name).name
                dep.write_bytes(ext.read(name))
                classpath.append(dep)
    classes = root/'classes'
    classes.mkdir()
    generated = root/'Version.java'
    generated.write_text('package com.erul.industry; final class Version { static final String VALUE="'+version+'"; }', 'utf8')
    args=['--release','8','-Xlint:-options','-encoding','UTF-8','-proc:none','-classpath',
          os.pathsep.join(f.as_posix() for f in dict.fromkeys(classpath)),'-d',classes.as_posix(),generated.as_posix(),
          *(f.as_posix() for f in sorted(java.rglob('*.java')))]
    argfile=root/'javac.args'
    argfile.write_text('\n'.join('"'+arg+'"' for arg in args),'utf8')
    subprocess.run(['javac','-J-Dfile.encoding=UTF-8','@'+str(argfile)],check=True)
    for folder, names in [('items',sprites),('blocks',fluids+faces)]:
        for key in names:
            icon = assets/'textures'/folder/(key+'.png')
            data = icon.read_bytes()
            width,height,bits,mode=struct.unpack('>IIBB',data[16:26])
            if (data[:8]!=b'\x89PNG\r\n\x1a\n' or (bits,mode)!=(8,6) or width<16
                    or width & (width-1) or not height or height%width):
                raise ValueError(f'Expected square power-of-two RGBA frames: {icon}')
            count=height//width
            if key=='primal_serum':
                frames=json.loads(icon.with_suffix('.png.mcmeta').read_text('utf8'))['animation']['frames']
                if (count<2 or [f['index'] for f in frames]!=list(range(count))
                        or any(type(f['time'])!=int or f['time']<1 for f in frames)):
                    raise ValueError('Invalid blink animation')
            elif count!=1:
                raise ValueError(f'Unexpected vertical strip: {icon}')
    built = root/jar.name
    with zipfile.ZipFile(built,'w') as out:
        manifest = res/'META-INF/MANIFEST.MF'
        out.writestr(zipfile.ZipInfo('META-INF/MANIFEST.MF'), manifest.read_text('utf8').replace('\n','\r\n'))
        for file in [project/'LICENSE', project/'NOTICE.md', project/'THIRD_PARTY_NOTICES.md', *sorted((project/'LICENSES').glob('*.txt'))]:
            out.writestr(zipfile.ZipInfo('META-INF/erulindustry/'+file.relative_to(project).as_posix()), file.read_bytes(), zipfile.ZIP_DEFLATED)
        for base in [classes,res]:
            for path in sorted(base.rglob('*')):
                if not path.is_file() or path == manifest: continue
                data = path.read_bytes()
                if path.name=='mcmod.info':
                    data=data.replace(b'@VERSION@',version.encode('ascii'))
                    json.loads(data)
                out.writestr(zipfile.ZipInfo(path.relative_to(base).as_posix()),data,zipfile.ZIP_DEFLATED)
    with zipfile.ZipFile(built) as check:
        if check.testzip(): raise ValueError('CRC failure')
    digest = hashlib.sha256(built.read_bytes()).hexdigest().upper()
    built.replace(jar)
    Path(str(jar)+'.sha256').write_text(f'{digest}  {jar.name}\n','ascii')
    print(f'{jar.name} {digest} {len(items)} items {len(fluids)} fluids')
