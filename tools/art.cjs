// Original 64x64 inventory sprites. Node 22+, no dependencies.
const fs = require('node:fs'), path = require('node:path'), z = require('node:zlib');
const dest=path.resolve(__dirname,'../src/main/resources/assets/erulindustry/textures');
const word=x=>{const b=Buffer.alloc(4);b.writeUInt32BE(x>>>0);return b};
function chunk(name,b){const d=Buffer.concat([Buffer.from(name),b]);return Buffer.concat([word(b.length),d,word(z.crc32(d))])}
function png(w,h,at){const raw=Buffer.alloc(h*(4*w+1));for(let y=0;y<h;y++)for(let x=0;x<w;x++){
 const c=at(x,y);if(c!=null)raw.writeUInt32BE((c*256+255)>>>0,y*(w*4+1)+x*4+1)}
 return Buffer.concat([Buffer.from('89504e470d0a1a0a','hex'),chunk('IHDR',Buffer.concat([word(w),word(h),Buffer.from([8,6,0,0,0])])),chunk('IDAT',z.deflateSync(raw,{level:9})),chunk('IEND',Buffer.alloc(0))])}
// Eyes blink in independent groups on a 32x32 grid over the 16x16 serum.
// Stages are fully open, half closed and closed. Offsets wrap the edges of the tile.
const eyes = [
 ['..DDD..','.DIIID.','DIWXHID','.DIXID.','..DDD..'],
 ['.......','.DDDDD.','DIIXHID','.DDDDD.','.......'],
 ['.......','.......','.DDDDD.','.......','.......']
];
const placements = [[4,4,0],[16,3,2],[26,7,3],[10,13,1],[21,17,0],[4,20,3],[13,25,2],[26,27,1]];
const timing=[13,2,2,2,8,2,2,2,17,2,2,2,6,2,2,2];
function serum(dir,rows){
 const frames=timing.map((_,i)=>{
  const cells=Array.from({length:32},(_,y)=>Array.from({length:32},(_,x)=>rows[y>>1][x>>1]));
  for(const [cx,cy,group] of placements){
   const stage=group===Math.floor(i/4)?[0,1,2,1][i%4]:0;
   eyes[stage].forEach((row,y)=>[...row].forEach((c,x)=>{
    if(c!=='.')cells[(cy+y+30)%32][(cx+x+29)%32]=c;
   }));
  }
  return cells;
 });
 fs.writeFileSync(path.join(dir,'primal_serum.png'),png(64,64*frames.length,(x,y)=>
   parseInt(palette[frames[y>>6][(y%64)>>1][x>>1]],16)));
 const meta={animation:{frames:timing.map((time,index)=>({index,time}))}};
 fs.writeFileSync(path.join(dir,'primal_serum.png.mcmeta'),JSON.stringify(meta,null,2)+'\n');
}
// Each character is one pixel. Export at 4x with no antialiasing.
const palette = {
 D:'60212e', I:'f3ac87', X:'351d29', k:'434347', S:'757578', L:'b9bbbd', W:'f3f4f3', s:'62646a',
 d:'632f34', r:'a6474d', h:'d97978', H:'f2b7a7',
 a:'746f96', c:'938ac1', C:'c1bdeb',
 p:'542f56', q:'754773', P:'a8779c',
 g:'854b32', G:'c27944', Y:'ebba71',
 b:'2e5a67', f:'438598', t:'68b5bd', T:'abdfe1'
};
// The bloodsteel metal channels range from blackened steel to a wine-red bevel.
// Independent of the stem cells, fluid palette and the BartWorks dish tint.
const bloodsteel = {...palette, k:'19161d', s:'30232b', S:'45323d', L:'753e49', W:'95616a',
 d:'411d2b', r:'962f41', h:'bd4e56', H:'e48376', g:'513031', G:'996047', Y:'cd8b61'};
const powder = {...bloodsteel, S:'463941', L:'64535d', W:'876c77'};
const components = {
 fibrous_steel: {...bloodsteel, R:'702638'},
 // Dark gold alloy faces joined by red fibres across the split.
 yarong_composite: {...bloodsteel, R:'702638', m:'4a3422', T:'906634', P:'ad7e3c',
     M:'704b24', o:'37251b', X:'d2a85b', e:'5d3e21'},
 muscle_bundle: {...bloodsteel, R:'702638', X:'b38a86'},
 neural_mesh: {...bloodsteel, S:'39222e', L:'5b3542', h:'d46760', H:'f6987e'},
 bone_plate: {...bloodsteel, L:'81303b', W:'af4e54', r:'511b2e', h:'db766b', s:'4e1b28'}
};
const src=fs.readFileSync(path.join(__dirname,'bloodsteel.pix'),'utf8').replaceAll('\r','');
const ids=new Set();
for(const sprite of src.split('@').slice(1)) {
 const [name,...rows]=sprite.trimEnd().split('\n');
 const fluid=['primal_serum','stabilizer'].includes(name);
 if(!/^[a-z_]+$/.test(name)||ids.has(name))throw Error(name);
 ids.add(name);
 const colors = components[name] || (fluid || name.endsWith('_stem_cell') ? palette :
     name==='raw_bloodsteel_matrix' ? powder : bloodsteel);
 if(rows.length>16||fluid&&rows.length!==16)throw Error(name+' height');
 for(const row of rows){
  if(row.length>16||fluid&&row.length!==16)throw Error(name+' width: '+row);
  for(const c of row)if(!(c in colors)&&(c!=='.'||fluid))throw Error(name+' color '+c);
 }
 const dir=path.join(dest,fluid?'blocks':'items');fs.mkdirSync(dir,{recursive:true});
 if(name==='yarong_composite')continue; // Approved native 16px PNG supersedes this legacy draft.
 if(name==='primal_serum'){serum(dir,rows);continue;}
 fs.writeFileSync(path.join(dir,name+'.png'),png(64,64,(x,y)=>{
  const hex=colors[rows[y>>2]?.[x>>2]];
  return hex?parseInt(hex,16):null;
 }));
}
if(ids.size!==18)throw Error('Expected 18 sprites');
require('./matrix.cjs')((name,at)=>fs.writeFileSync(path.join(dest,'blocks',name+'.png'),png(64,64,at)));

// The two cartridge faces use the same 16-pixel contacts and different silhouettes.
for(const name of ['growth_module','branch_module','eden_front','growth_front','branch_front']){
 const front=name.endsWith('_front'), grow=name.startsWith('growth_');
 const rows=grow?[
 '..........','.....ggg..','....gwwg..','.gg.ggg...','.gwgg.....',
 '.ggg.g....','....g.g...','....g.....','...ggg....','..........'
 ]:[
 '..........','.gg....gg.','.ww....ww.','..g....g..','...g..g...',
 '....gg....','....gg....','....gg....','...gwwg...','..........'
 ];
 const draw=(px,py)=>{
  const x=px>>2,y=py>>2,d=Math.min(x,y,15-x,15-y);
  if(front&&d<3)return null;
  if(!front&&(d===0||d===1&&(x<=2||x>=13)&&(y<=2||y>=13)))return null;
  if(d===0)return 0x84542d;
  if(d===1)return y===1||x===1?0xffdd89:0x976336;
  if(d===2)return !front&&y===13&&x%2?0xffbe48:0xf4ebd8;
  if(d===3)return x+y<15?0x574334:0xaba9a2;
  const mark=rows[y-3][x-3];
  if(mark==='w')return 0xfff3c0;
  if(mark==='g')return name==='eden_front'?0xffc457:grow?0x7affb4:0xfd7457;
  return name==='eden_front'?(d===4?0x751f2b:0x310e19):(d===4?0x3b3542:0x191622);
 };
 fs.writeFileSync(path.join(dest,front?'blocks':'items',name+'.png'),png(64,64,draw));
}

// Hand-drawn wrapping grain, split armour and raised veins. Lower quarter is a leaf atlas.
fs.mkdirSync(path.join(dest,'model'),{recursive:true});
fs.writeFileSync(path.join(dest,'model','eden.png'),png(64,64,(x,y)=>{
 if(y>=48){
  const d=Math.abs(y-55.5), line=(x+Math.floor(d*2))%12;
  if(d<1)return 0xfff9db;
  if(line<2)return 0xffeab6;
  if(line==2||d>6)return 0x856569;
  return (x+y)%4?0xf2dacc:0xcb9980;
 }
 const wobble=Math.round(1.45*Math.sin(y*Math.PI/24)+.83*Math.sin((x>>3)+y*.3927));
 const u=(x+wobble+64)%64,k=u%8,band=u>>3;
 const h=(y+band*11+(k<4?k:7-k))%24;
 if(h===0&&band%3!==1)return 0x493643;
 if(h===1&&band%3!==1)return 0xffdcac;
 if(k===0)return 0x584356;
 if(k===1)return h<12?0xffdb9a:0xbd806e;
 if(k===7)return 0x8c6872;
 if(k===4&&h>6&&h<14)return 0xfff8ef;
 const b=180+((x*11+y*7+(y>>2)*23)%50);
 return (b<<16)|((b-9)<<8)|(b-6);
}));
