// Texture authoring for the 16px atlas. Run with node tools/fluid-art.cjs.
const fs = require('node:fs');
const path = require('node:path');
const png = require('./png.cjs');
const textures = path.resolve(__dirname, '../src/main/resources/assets/erulindustry/textures');
const palette = hex => hex.split(' ').map(color => parseInt(color, 16));
const wrap = position => (position + 32) % 16;
const wave = phase => Math.sin(phase * Math.PI / 8);

// Time and both texture coordinates share a 16-unit period. Each loop samples [0, 16).
function animate(name, ticks, pixel) {
  const target = path.join(textures, 'blocks', name + '.png');
  const frames = ticks.map((time, index) => ({index, time}));
  const pixels = png(16, 16 * frames.length, (x, row) => {
    const frame = Math.floor(row / 16);
    const color = pixel(x, row % 16, 16 * frame / frames.length);
    if (color == null) throw Error('Missing color in ' + name + ' at ' + [x, row]);
    return color;
  });
  fs.writeFileSync(target, pixels);
  fs.writeFileSync(target + '.mcmeta', JSON.stringify({animation: {frames}}) + '\n');
}

function flow(name, colors, ticks, sample) {
  const ramp = palette(colors);
  animate(name, Array(24).fill(ticks), (x, y, t) => {
    const level = Math.round(sample(x, y, t));
    return ramp[Math.max(0, Math.min(level, ramp.length - 1))];
  });
}

// Apply two integer shears to the approved keyframes. Sampling x from the displaced
// row keeps every texel exactly once per frame. Both offsets vanish at t=0.
function coupled() {
  const current = {
    veyr: [1, 2, 3], dorn: [2, 1, 3], nyth: [-1, 2, 2],
    myr: [2, -1, 2], helion: [-2, 1, 4]
  };
  const art = fs.readFileSync(path.join(__dirname, 'coupled.pix'), 'utf8');
  for (const tile of art.split('@').slice(1)) {
    const [header, ...rows] = tile.trim().split(/\r?\n/);
    const [metal, ...colors] = header.split(' ');
    const [drift, bend, rate] = current[metal];
    const ramp = palette(colors.join(' '));
    const pixels = rows.map(row => [...row].map(c => ramp[parseInt(c, 16)]));
    animate('metals/' + metal + '_molten', Array(16).fill(rate), (x, y, t) => {
      const dy = 0.5 * bend * (1 - wave(t + 4)) + 0.45 * (wave(x + t) - wave(x));
      const row = wrap(y + Math.round(dy));
      const dx = 0.8 * drift * wave(t) + 0.58 * (wave(row - t) - wave(row));
      return pixels[row][wrap(x + Math.round(dx))];
    });
  }
}

function deepSpace() {
  // Wide rolling banks of steel, a narrow white specular band on the crest.
  flow('metals/z1_molten', '132540 203957 315474 49739a 6591b6 8db6d4 b7daeb def5ff', 3, (x, y, t) => {
    const bank = y * 2 + x + 2.2 * wave(x - t) + wave(y + t) - t;
    const slope = wave(bank);
    return 2.6 + 2.3 * slope + 1.8 * Math.max(0, wave(2 * bank - 2)) + wave(x - y + t);
  });
  // Copper-gold lenses emerge and recede between darker islands of gunmetal.
  flow('metals/z2_molten', '15181f 242932 343943 464d56 61636a 86878a 694129 995827 c38236 efb858 ffe396', 3, (x, y, t) => {
    const seams = wave(2 * x + 2.1 * wave(y - t)) + 0.66 * wave(2 * y + x + t + wave(x + t));
    const gleam = wave(x - y - t);
    if (seams > 0.58) return 6 + 3.9 * (seams - 0.58) + 0.9 * gleam;
    return 2.3 - 1.55 * seams + 0.9 * gleam;
  });
  // Crossing cold filaments with a blue wake.
  flow('metals/z3_molten', '061325 0b2037 10304a 144565 196589 1686a2 2db7c7 73edf0 ccffff', 2, (x, y, t) => {
    const first = wave(2 * x + y - t + 1.8 * wave(y + t));
    const second = wave(x - 2 * y + t + 1.4 * wave(x - t));
    const hot = Math.max(first, second - 0.14 + 0.14 * wave(y + t));
    return 1.6 + wave(x + y + t) + 1.3 * hot + 4.2 * Math.pow(Math.max(0, hot), 8) + first * second;
  });
  const bubbles = [[3, 1], [11, 6], [6, 10], [14, 14]];
  flow('metals/hes_trifluoride', '256773 318692 45a4a4 6bc1b8 8ed9c7 bcf4dc e3fff2', 3, (x, y, t) => {
    for (const [cx, cy] of bubbles) {
      const dx = wrap(x - cx - Math.round(wave(t + cy)) + 8) - 8;
      const dy = wrap(y - cy + Math.floor(t) + 8) - 8;
      if (dx * dx + dy * dy === 1) return dx + dy < 0 ? 6 : 1;
    }
    return 2.7 + 1.4 * wave(y * 3 + t + 1.7 * wave(x + t)) + 0.7 * wave(x + y - t);
  });
}

function bloodsteel() {
  const source = fs.readFileSync(path.join(__dirname, 'bloodsteel.pix'), 'utf8');
  const tiles = {};
  for (const tile of source.split('@').slice(1)) {
    const [name, ...rows] = tile.trim().split(/\r?\n/);
    tiles[name] = rows;
  }
  const serum = {r: 0xa6474d, h: 0xd97978, d: 0x632f34};
  const tide = {b: 0x2e5a67, f: 0x438598, t: 0x68b5bd};
  const eyes = [[3, 3], [11, 1], [8, 8], [14, 11], [3, 13]];
  const lid = 0x60212e;
  const blink = [13, 2, 2, 2, 8, 2, 2, 2, 17, 2, 2, 2, 6, 2, 2, 2];
  animate('primal_serum', blink, (x, y, t) => {
    for (const [i, [cx, cy]] of eyes.entries()) {
      const dx = wrap(x - cx + 8) - 8;
      const dy = wrap(y - cy + 8) - 8;
      if (Math.abs(dx) > 2 || Math.abs(dx) + 2 * Math.abs(dy) > 3) continue;
      const stage = Math.floor(t / 4) === i % 4 ? t % 4 : 0;
      if (dy !== 0 && stage !== 0) break;
      if (stage === 2 || dy !== 0 || Math.abs(dx) === 2) return lid;
      if (dx === 0) return 0x351d29;
      return dx < 0 && !stage ? 0xffe8bb : 0xf3ac87;
    }
    const pulse = Math.round(wave(y - t) - wave(y));
    return serum[tiles.primal_serum[y][wrap(x + pulse)]];
  });
  animate('stabilizer', Array(16).fill(4), (x, y, t) => {
    const row = tiles.stabilizer[wrap(y + Math.round(wave(x + t) - wave(x)))];
    const key = row[wrap(x - t)];
    if (key === 't' && wave(x - y + t) > 0.8) return 0xabdfdf;
    return tide[key];
  });
}

function particles() {
  // Sparse travelling pairs on a violet background.
  const sparks = [[2, 3], [10, 1], [7, 7], [13, 11], [4, 14]];
  flow('bound_yazi', '0e0824 1c0d35 29144a 401f68 5d3394 9353cf c687ff f5d4ff', 2, (x, y, t) => {
    for (const [cx, cy] of sparks) {
      const dx = wrap(x - cx + 8 - Math.round(1.5 * wave(cy + t))) - 8;
      const dy = wrap(y - cy + 8 - Math.round(1.5 * wave(cx - t))) - 8;
      const radius = dx * dx + dy * dy;
      if (radius <= 2) return 6 + wave(2 * t + cx) - 1.7 * radius;
    }
    return 1.2 + 0.7 * wave(x - y + t) + 0.6 * wave(y * 2 + wave(x + t));
  });
  // Branching arcs between cells of hot gas. Keep the centres dark blue.
  const cells = [[2, 2], [8, 1], [13, 4], [5, 7], [10, 9], [1, 12], [7, 14], [14, 13]];
  flow('hes_plasma', '081d52 0b3675 0b4d99 106abe 2e8edb 65bcf3 9bdefe e6faff', 2, (x, y, t) => {
    let first = Infinity;
    let second = Infinity;
    for (const [cx, cy] of cells) {
      const dx = wrap(x - cx + 8 + 1.25 * wave(t + cy)) - 8;
      const dy = wrap(y - cy + 8 + 1.15 * wave(t + cx)) - 8;
      const distance = Math.hypot(dx, dy);
      second = Math.min(second, Math.max(first, distance));
      first = Math.min(first, distance);
    }
    return 0.6 + first + 4 * Math.max(0, 1 - (second - first)) + 0.8 * wave(x - y + t);
  });
  flow('aus_plasma', '862307 b04009 d25d0b f08210 ffaa20 ffd250 ffe791 fff6cc fffdec', 2, (x, y, t) => {
    const eddy = wave(x + t) + wave(y - t);
    const flare = wave(3 * y + 2 * x + t + 2.6 * eddy);
    return 4 + 2.2 * flare + 1.5 * eddy + wave(x - 2 * y - t);
  });
}

function wildfire() {
  // The same distillate is visible under the raised vein of the assimilated form.
  const grades = [
    {
      name: 'crude',
      colors: '27270d 3b3c10 505215 666b1a 818523 9f9e2f bbbb48',
      liquid(x, y, t) {
        const pool = wave(x * 3 + wave(y * 2 + t) * 2) + wave(y * 2 + t + wave(x));
        return 3.1 + 1.25 * pool + 0.8 * wave(5 * x - 3 * y - t);
      }
    }, {
      name: 'refined',
      colors: '052419 083a20 0b5028 0c6930 189039 36b94c 67d754',
      liquid(x, y, t) {
        const fold = wave(3 * x + 2.4 * wave(y + t) + wave(y * 2 + x - t));
        return 2.7 + 1.7 * fold + wave(x - y + t) + wave(2 * x + y + t);
      }
    }, {
      name: 'fuel',
      colors: '021610 04271b 063727 074c31 0b6141 228553 47b968',
      liquid(x, y, t) {
        const tide = 2 * y + t + 1.4 * wave(x - t);
        return 2.6 + 1.7 * wave(tide) + 0.7 * wave(tide * 2 + x + t) + 0.8 * wave(x + y - t);
      }
    }
  ];
  grades.forEach(({name, colors, liquid}, grade) => {
    flow('wildfire_' + name, colors, 3, liquid);
    const vein = ['464d0d 838d16 b3c232 e0ea67', '114f22 248c30 5fce50 9df577', '095939 299052 52d671 99ffa2'];
    flow('wildfire_assimilated_' + name, colors + ' ' + vein[grade], 2, (x, y, t) => {
      const bend = 1.9 * wave(x - t + wave(y + t)) + 1.3 * wave(y * 2 + t);
      const seam = wave(2 * x + (1 + grade) * y + t + bend) + 0.19 * wave(x - y - t);
      if (seam < 0.59) return Math.floor(liquid(x, y, t) * 0.78);
      return 7 + 5.8 * (seam - 0.59) + wave(x + y - t);
    });
  });
  flow('wildfire_low', '0b3508 16540c 277b0c 3f9d0a 61c311 7bdc1c acf735 d2ff7a', 2, (x, y, t) => {
    const flame = 3 * x + 2.4 * wave(y + t) + 1.1 * wave(x + y - t);
    return 3.2 + 2 * wave(flame) + 1.3 * wave(x - 2 * y - t) + wave(2 * flame + t);
  });
  flow('wildfire_high', '128e26 25b729 3dd92f 60ef43 7dff5f adff81 d7ffae efffda', 2, (x, y, t) => {
    const flame = 2 * y + x + t + 2.1 * wave(x - t + wave(y + t));
    return 3.7 + 2 * wave(flame) + 1.4 * wave(y - x + t) + wave(2 * flame + t);
  });
  flow('wildfire_full', '26bf69 4cdd8d 76f8a9 9dffbc c3ffd8 ddffe2 efffef fffff9', 2, (x, y, t) => {
    const flame = x - y * 2 - t + 1.7 * wave(x + t + wave(y - t));
    return 3.7 + 1.5 * wave(flame) + 1.5 * wave(x + y + t) + 1.4 * wave(2 * x - y - t);
  });
}

function shellItems() {
  // Midnight-green shell, jade facets, leaf-green inner wall and hot yellow core.
  const colors = palette('0a1011 0d211d 13332a 204939 37684a 699564 96ba7a 246621 3b9a20 61d816 91fa1b c7ff51 f3ffa3');
  const items = {
    egg: [
      '................',
      '......0000......',
      '.....046430.....',
      '....0455a830....',
      '...046538b420...',
      '...35529c8230...',
      '..045188a12410..',
      '..034292ab7210..',
      '..038b7417ac80..',
      '..07ca23531720..',
      '..023b84332810..',
      '..01317941a210..',
      '...0128ba8100...',
      '....01182110....',
      '.....000000.....',
      '................'
    ],
    shard: [
      '................',
      '................',
      '...........00...',
      '....00....0b30..',
      '....0b0.00ca30..',
      '...04ca09ab410..',
      '...05acb913320..',
      '...0468824300...',
      '..0435433a0.....',
      '..0ab929c80..00.',
      '...034b820..0b8.',
      '...0233210.0970.',
      '....01100...00..',
      '.....00.........',
      '................',
      '................'
    ],
    dust: [
      '................',
      '................',
      '................',
      '.......77.......',
      '......78a70.....',
      '.....7ab7890....',
      '....79c99a870...',
      '...7ba87b87870..',
      '..79a7ac789971..',
      '..8b8989a78731..',
      '..1787a9783710..',
      '...0178771730...',
      '..7..017310..7..',
      '......0000......',
      '................',
      '................'
    ]
  };
  for (const [name, rows] of Object.entries(items)) {
    if (rows.length !== 16 || rows.some(row => !/^[.0-9abc]{16}$/.test(row))) throw Error(name);
    const image = png(16, 16, (x, y) => {
      const glyph = rows[y][x];
      return glyph === '.' ? null : colors[parseInt(glyph, 16)];
    });
    fs.writeFileSync(path.join(textures, 'items', 'wildfire_' + name + '.png'), image);
  }
}

shellItems();
coupled();
deepSpace();
bloodsteel();
particles();
wildfire();
