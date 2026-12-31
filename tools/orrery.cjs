// Native pixel art for the orrery's four-way star rail. Bits run clockwise from up.
const fs=require('node:fs'), path=require('node:path'), png=require('./png.cjs')
const root=path.join(__dirname,'../src/main/resources/assets/erulindustry/textures/blocks/factory')
const gold=[0x21121f,0x81482b,0xe39f47,0xffd569,0xffef9e,0xffef9e,0xdf9e43,0x603422,0x281924,0x181321]
function plate(x,y) {
    const u=Math.min(x,15-x),v=Math.min(y,15-y),d=Math.min(u,v)
    if(!d)return 0x21192c
    if(u===1&&v===1)return 0xa16f4c
    if(d===1)return x===1||y===1?0x766083:0x443552
    if(d===2)return x===2||y===2?0x49375b:0x30233d
    return x+y<14?0x392940:x+y>18?0x281e34:0x322439
}
function pixel(mask,x,y){
    const X=x-7.5,Y=y-7.5,a=Math.abs(X),b=Math.abs(Y)
    const openX=mask&(X>0?2:8),openY=mask&(Y>0?4:1)
    const n=[1,2,4,8].filter(i=>mask&i).length
    const side=Math.max(a,b)
    let c=plate(x,y)
    if(n===2&&mask!==5&&mask!==10){
        // A quarter tube about the shared corner. Both tangents match the straight
        // section. Reverse the specular edge on bends that turn away from the light.
        const i=mask&2?1:-1,j=mask&4?1:-1,u=8-X*i,v=8-Y*j
        const r=Math.hypot(u,v),d=r-8
        if(Math.abs(d)<5){
            const lit=-(u*i+v*j)
            const f=d*(lit>=0?1:-1)
            c=gold[Math.floor(5+f)]
        }
    } else {
        const dx=openX?b:99,dy=openY?a:99
        if(Math.min(dx,dy)<5)c=gold[dx<dy?y-3:x-3]
        if(n>=3&&side<6){
            // Paired highlights and paired tips meet on the half-pixel centre.
            const r=a+b
            if(r<=6)c=[0,0xfff7cd,0x714366,0x3d274c,0xffdf81,0xffbe52,0x67342b][r]
        }
        if(n<2){
            const r=Math.max(a,b,(a+b)*.72)
            if(r<5.5)c=r>4.6?0x211823:r>3.6?(x+y<15?0xffdb78:0xbf783a):r>2.7?0x95512e:0x433252
            if(a+b<=2)c=a+b===1?0xfff1b6:0xc18849
        }
    }
    // The final two pixels of each connected port are identical across all pieces.
    if(a>=6.5&&openX&&b<5)c=gold[y-3]
    if(b>=6.5&&openY&&a<5)c=gold[x-3]
    if(side===7.5&&!((a>b&&openX&&b<5)||(b>a&&openY&&a<5)))c=0x21192c
    return c
}
for(let i=0;i<16;i++){
    const name='orrery'+(i?'_'+i:'')+'.png'
    fs.writeFileSync(path.join(root,name),png(16,16,(x,y)=>pixel(i,x,y)))
}
