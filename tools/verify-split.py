"""Check the Industry / FixCore split using built jars, without launching Minecraft."""
import argparse
import json
from pathlib import Path
from zipfile import ZipFile


def require(ok, detail):
    if not ok:
        raise ValueError(detail)


def check(industry, core):
    root = 'com/erul/industry/'
    with ZipFile(industry) as jar, ZipFile(core) as fixes:
        for archive in (jar, fixes):
            require(archive.testzip() is None, f'CRC failure in {archive.filename}')
        manifest = jar.read('META-INF/MANIFEST.MF').decode()
        require('FMLCorePlugin: com.erul.industry.IndustryPlugin' in manifest, 'missing core plugin')
        require('MixinConfigs: mixins.erulindustry.json' in manifest, 'missing mixin manifest')
        config = json.loads(jar.read('mixins.erulindustry.json'))
        require(config['package'] == 'com.erul.industry.mixin', 'unexpected mixin package')
        early = json.loads(jar.read('mixins.erulindustry.early.json'))
        require(early['package'] == 'com.erul.industry.early', 'unexpected early package')
        plugin = jar.read(root + 'IndustryPlugin.class')
        for name in jar.namelist():
            if name.endswith('.class'):
                data = jar.read(name)
                require(b'com/erul/fixcore/' not in data and b'com.erul.fixcore.' not in data, name)
                if name.startswith(root + 'early/'):
                    require(Path(name).stem.encode() in plugin, 'unregistered early mixin ' + name)
        for side in ('mixins', 'server', 'client'):
            for entry in config[side]:
                jar.getinfo(root + 'mixin/' + entry + '.class')
        for key in ('halo/Halo', 'halo/HaloClient', 'HaloTransformer', 'nac/DispatchTile',
                    'nac/DispatchNei', 'nac/NacModule', 'nac/NacTooltip', 'mixin/NacPatternSlotAccess'):
            jar.getinfo(root + key + '.class')
        for suffix in ('', '_side', '_base', '_rear', '_top'):
            jar.getinfo('assets/erulindustry/textures/blocks/nac_dispatch' + suffix + '.png')
        require(any(n.startswith('assets/erulhalo/') for n in jar.namelist()), 'missing Halo GUI')
        for path in ('LICENSE', 'NOTICE.md', 'THIRD_PARTY_NOTICES.md',
                     'LICENSES/TenkeiTech-GPL-3.0-only.txt', 'LICENSES/ConstructionWand-MIT.txt'):
            jar.getinfo('META-INF/erulindustry/' + path)
        for name in fixes.namelist():
            require(not any(p in name for p in ('/halo/', '/nac/', 'MixinNac', 'Halo', 'erulhalo/', 'nac_dispatch')), name)
            if name.endswith(('.class', '.json', '.lang')):
                data = fixes.read(name)
                for pattern in (b'com/erul/industry/', b'com/erul/fixcore/halo/', b'com/erul/fixcore/nac/',
                                b'MixinNac', b'MixinHalo', b'erul:halo', b'nac_dispatch'):
                    require(pattern not in data, 'unexpected reference in ' + name)
    print('PASS', industry.name, core.name)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('industry', type=Path)
    parser.add_argument('core', type=Path)
    args = parser.parse_args()
    check(args.industry, args.core)

