// Matrix inventory and casing faces. Use the same PNG writer as the items.
module.exports = function (save) {
 const face=[
 'kjjjjjjjjjjjjjjk',
 'jWWWgWWWWWWgWWSs',
 'jWLgLssggssLgLSs',
 'jWgsSkkyykksSgSs',
 'jgLskkYYYYkksLgs',
 'jWskkgYrrYgkksSs',
 'jWskgYrHhRYgksSs',
 'jWggYrHhhrrYggSs',
 'jWggYrhrrRdYggSs',
 'jWskgYrRRdYgksSs',
 'jWskkgYddYgkksSs',
 'jgLskkYYYYkksLgs',
 'jWgsSkkyykksSgSs',
 'jWLgLssggssLgLSs',
 'jSSSgSSSSSSgSSSs',
 'kssssssssssssssk'
 ];
 const top=[
 'kjjjjjjjjjjjjjjk',
 'jWWWgWWggWWgWWSs',
 'jWWgWWgLLgWWgWSs',
 'jWgWWgSLLSgWWgSs',
 'jgWWgSsggsSgWLgs',
 'jWWgSsgkkgsSgLSs',
 'jWgSsgkrrkgsSgSs',
 'jgLSgkrHhrkgSLgs',
 'jgLSgkrhrdkgSLgs',
 'jWgSsgkddkgsSgSs',
 'jWWgSsgkkgsSgLSs',
 'jgWWgSsggsSgLLgs',
 'jWgWWgSLLSgLLgSs',
 'jWWgWWgLLgLLgLSs',
 'jSSSgSSggSSgSSSs',
 'kssssssssssssssk'
 ];
 const colors={k:'1b1724',s:'53505d',S:'878797',L:'d0d1d6',W:'faf6e9',j:'b1abb3',
    g:'bb883d',Y:'ffe3a2',y:'855124',r:'b72939',H:'fff3c1',h:'fa6755',R:'781329',d:'481429'};
 // The gold rail follows only the free edges, including the ends of a beam.
 for(let mask=0;mask<16;mask++){
  save('matrix_frame'+(mask?'_'+mask:''),(x,y)=>{
   const u=x>>2,v=y>>2;
   const gaps=[v,15-u,15-v,u].map((d,i)=>mask&(1<<i)?99:d);
   const d=Math.min(...gaps), light=d===gaps[0]||d===gaps[3];
   if(d===0)return light?0xa47538:0x714323;
   if(d===1)return light?0xffdd89:0xd69a44;
   if(d===2)return light?0xffefbd:0xbab3aa;
   const bevel=Math.min(u,v,15-u,15-v);
   if(bevel===0)return 0xd7d6d3;
   if((u===4||u===11)&&(v===4||v===11))return 0xb7b5ae;
   return u+v<15?0xfaf8ef:0xe9e8e1;
  });
 }
 for(const [name,rows] of Object.entries({top,front:face})){
  if(rows.some(r=>r.length!==16||[...r].some(ch=>!colors[ch])))throw Error(name);
  save('matrix_'+name,(x,y)=>Math.min(x,y,63-x,63-y)<12?null:parseInt(colors[rows[y>>2][x>>2]],16));
 }
};
