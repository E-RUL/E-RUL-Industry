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
parser.add_argument('--output', type=Path, default=project/'dist', help='Directory for the offline jar and checksum')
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
dist = options.output.resolve()
dist.mkdir(exist_ok=True)
jar = dist / f'E-RUL-Industry-{version}.jar'
classpath = [support/'minecraft-srg.jar', support/'forge-srg.jar']
classpath += sorted(libraries.rglob('log4j-api-*.jar'))
assets = res/'assets/erulindustry'
items = re.findall(r'^        [A-Z_]+\("([a-z_]+)"\)', (java/'com/erul/industry/Industry.java').read_text('utf8'), re.M)
faces = ['growth_front','branch_front','eden_front','matrix_frame','matrix_front','matrix_top'] + [f'matrix_frame_{i}' for i in range(1,16)]
faces += ['nac_dispatch'+suffix for suffix in ('','_side','_top','_rear','_base')]
faces += [name+'_front'+suffix for name in 'pulse stabilizer dish reactor siphon mobius resonator inducer magnet'.split()
          for suffix in ('', '_active')]
faces += ['magnet_'+str(i) for i in range(12)]
faces += ['recovery_'+str(i) for i in range(5)]
wildfire = 'wildfire_crude wildfire_refined wildfire_fuel wildfire_low wildfire_high wildfire_full wildfire_assimilated_crude wildfire_assimilated_refined wildfire_assimilated_fuel'.split()
wildfire += ['wildfire_' + key for key in ('slurry activated culture filtrate hydrogenated heavy light reformate blend '
                                         'igniter promoter concentrate chilled').split()]
fluid_sprites = ['primal_serum', 'stabilizer', 'bound_yazi', 'hes_plasma', 'aus_plasma'] + wildfire
fluids = ['primal_serum', 'stabilizer', 'bound_yazi', 'plasma.hes', 'plasma.aus'] + wildfire
alloys = ['z1', 'z2', 'z3']
metals = alloys + ['veyr', 'dorn', 'nyth', 'myr', 'helion']
fluids.append('hes_trifluoride')
metal_labels = ['erulindustry.material.'+key for key in ('star_tungsten', 'star_tungsten_ring', 'yarong')]
casting_forms = 'ingot plate stick stickLong gearGt gearGtSmall ring bolt screw rotor nugget'.split()
metal_items = {key+'_'+form for key in metals if key not in alloys for form in casting_forms}
metal_blocks = {key+'_block' for key in metals if key not in alloys}
metal_fluids = {'hes_trifluoride'} | {key+'_molten' for key in metals}
for key in metals:
    gt_name = 'deepspace'+key if key in alloys else key
    metal_labels.extend(['erulindustry.material.'+key, 'Material.'+gt_name, 'fluid.molten.'+gt_name])
for directory, keys in [('items', metal_items), ('blocks', metal_fluids | metal_blocks)]:
    folder = assets/'textures'/directory/'metals'
    if {icon.stem for icon in folder.glob('*.png')} != keys:
        raise ValueError('Unexpected metal textures in ' + directory)
if not items or len(items)!=len(set(items)):
    raise ValueError('No catalog or duplicate keys')
# Use the installed GTNH sprites, including resource pack overrides.
external = {'origin_dish': 'bartworks/textures/items/petriDish.png',
            'hes_plasma': 'gregtech/textures/items/materialicons/SHINY/cell.png',
            'aus_plasma': 'gregtech/textures/items/materialicons/METALLIC/cell.png',
            'hes_ingot': 'gregtech/textures/items/materialicons/SHINY/ingot.png',
            'aus_ingot': 'gregtech/textures/items/materialicons/METALLIC/ingot.png'}
sprites = [name for name in items if name not in external]
gt = next(mods.glob('gregtech-*.jar'))
classpath += [gt, next(mods.glob('BloodMagic-*.jar')), next(mods.glob('NotEnoughItems-*.jar'))]
# Neither a previous Industry build nor FixCore should mask missing source dependencies.
classpath += [p for p in sorted(mods.glob('*.jar'))
              if not p.name.startswith(('E-RUL-FixCore-', 'E-RUL-Industry-', 'local-'))]
classpath += sorted(libraries.rglob('*.jar'))
with zipfile.ZipFile(gt) as gtjar:
    for sprite in external.values():
        gtjar.getinfo('assets/'+sprite)
# Keep the native block-atlas variants in sync with SubspaceBlocks.
catalog = (java/'com/erul/industry/SubspaceBlocks.java').read_text('utf8')
layouts = dict(re.findall(r'\(\d+, "([a-z_]+)", Layout\.(\w+)\)', catalog))
bits = dict(SINGLE=0, VERTICAL=5, HORIZONTAL=10, PATH=15, PLANE=255)
animated = {'bloodsteel_feedback_array':100, 'spatial_oscillation_coil':64, 'spatial_containment_unit':80}
tiles = assets/'textures/blocks/subspace'
expected_tiles = set()
for key, layout in layouts.items():
    for mask in range(bits[layout]+1):
        if mask & ~bits[layout] or any(mask & (16<<i) and mask & pair != pair
                                      for i,pair in enumerate([3,6,12,9])):
            continue
        tile = tiles/(key + (f'_{mask}' if mask else '') + '.png')
        expected_tiles.add(tile)
        w,h,depth,mode = struct.unpack('>IIBB',tile.read_bytes()[16:26])
        if (w,depth,mode) != (16,8,6) or not h or h%16:
            raise ValueError(f'Invalid native tile: {tile}')
        if key in animated:
            meta = tile.with_suffix('.png.mcmeta')
            expected_tiles.add(meta)
            a = json.loads(meta.read_text('utf8'))['animation']
            order = [f if type(f) is int else f['index'] for f in a['frames']]
            times = [a['frametime'] if type(f) is int else f.get('time',a['frametime']) for f in a['frames']]
            if (h == 16 or order != list(range(h//16)) or sum(times) != animated[key]
                    or any(type(t) is not int or t < 1 for t in times)):
                raise ValueError(f'Invalid animation: {tile}')
        elif h != 16:
            raise ValueError(f'Unexpected animation: {tile}')
if len(layouts)!=16 or expected_tiles != set(tiles.iterdir()):
    raise ValueError('Unexpected subspace catalog or files')

for directory, keys in [('items', sprites), ('blocks', fluid_sprites)]:
    actual = {icon.stem for icon in (assets/'textures'/directory).glob('*.png')}
    if directory=='blocks':
        keys = keys + faces
    if actual != set(keys):
        raise ValueError(f'Unmatched {directory} textures: {actual ^ set(keys)}')
sprites += ['metals/'+key for key in sorted(metal_items)]
fluid_sprites += ['metals/'+key for key in sorted(metal_fluids)]
faces += ['metals/'+key for key in sorted(metal_blocks)]
stellar_items = ['star_tungsten_'+shape for shape in ('fragment', 'lining', 'vessel', 'bearing')]
forge_items = ['star_die', 'star_survey', 'star_array']
sprites += ['stellar/'+key for key in stellar_items] + ['starforge/'+key for key in forge_items]
fluid_sprites.append('stellar/yarong_molten')
metal_labels += ['Material.yarong', 'Material.startungsten', 'fluid.molten.yarong']
for locale in ['zh_CN', 'en_US']:
    lines = (assets/'lang'/f'{locale}.lang').read_text('utf8').splitlines()
    labels = dict(l.split('=',1) for l in lines if '=' in l)
    expected = ['itemGroup.erulindustry'] + [('fluid.' if f.startswith('plasma.') else 'fluid.erulindustry.')+f for f in fluids]
    expected += [f'item.erulindustry.{i}.{k}' for i in items+stellar_items+forge_items for k in ['name','tip']]
    expected += [f'tile.erulindustry.{k}.name' for k in layouts]
    for k in expected + metal_labels:
        if not labels.get(k): raise ValueError(locale+' missing '+k)
for layer in ('heart','vine','rim','root','bind','crown','chain','oath','altar','orb'):
    size=4096 if layer in ('heart','altar') else 2048
    texture=assets/'textures/model'/f'seal_{layer}.png'
    if struct.unpack('>IIBB',texture.read_bytes()[16:26])!=(size,size,8,6):
        raise ValueError(f'Expected {size}px RGBA seal: {texture}')
ritual = assets/'textures/effects/ritual'
layers = {'blood':4096, 'thaum':4096, 'botany':4096, 'witch':4096, 'transit':2048}
if {file.stem for file in ritual.glob('*.png')} != set(layers):
    raise ValueError('Unexpected ritual textures')
for layer, size in layers.items():
    texture = ritual/(layer+'.png')
    with texture.open('rb') as png:
        header = png.read(26)
    if header[:8] != b'\x89PNG\r\n\x1a\n' or header[12:16] != b'IHDR' or header[16:26] != struct.pack('>IIBB',size,size,8,6):
        raise ValueError(f'Expected {size}px RGBA ritual layer: {texture}')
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
    for folder, names in [('items',sprites),('blocks',fluid_sprites+faces)]:
        for key in names:
            icon = assets/'textures'/folder/(key+'.png')
            data = icon.read_bytes()
            width,height,bits,mode=struct.unpack('>IIBB',data[16:26])
            if (data[:8]!=b'\x89PNG\r\n\x1a\n' or (bits,mode)!=(8,6) or width<16
                    or width & (width-1) or not height or height%width):
                raise ValueError(f'Expected square power-of-two RGBA frames: {icon}')
            count=height//width
            if key in fluid_sprites or key in ('bloodsteel_circuit_uiv', 'bloodsteel_circuit_umv',
                                               'bloodsteel_circuit_uxv', 'bloodsteel_circuit_max'):
                anim = json.loads(icon.with_suffix('.png.mcmeta').read_text('utf8'))['animation']
                frames = anim.get('frames', list(range(count)))
                default_time = anim.get('frametime', 1)
                indices = [f if type(f) is int else f['index'] for f in frames]
                times = [f.get('time', default_time) if isinstance(f, dict) else default_time for f in frames]
                if (width != 16 or count < 2 or not indices or indices[0] != 0
                        or any(type(i) is not int for i in indices) or set(indices) != set(range(count))
                        or any(type(t) is not int or t < 1 for t in times)):
                    raise ValueError(f'Invalid 16px animation: {icon}')
            elif (key.startswith(('metals/', 'stellar/', 'starforge/')) or key in ('wildfire_egg','wildfire_shard','wildfire_dust')) and width!=16:
                raise ValueError(f'Expected 16px icon: {icon}')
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
    print(f'{jar.name} {digest} {len(items)+len(stellar_items)+len(forge_items)} catalog items {len(metals)+2} GT metals {len(fluid_sprites)} animated fluids')
