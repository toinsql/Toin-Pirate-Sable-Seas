const fs=require('node:fs'),path=require('node:path'),assert=require('node:assert/strict');
const {spawnSync}=require('node:child_process');
const root=path.resolve(__dirname,'../src/main/resources/assets/sableseas');
const read=file=>JSON.parse(fs.readFileSync(path.join(root,file),'utf8'));
function pixels(file){const r=spawnSync('ffmpeg',['-v','error','-i',file,'-f','rawvideo','-pix_fmt','rgba','-']);assert.equal(r.status,0);assert.equal(r.stdout.length,1024);return r.stdout;}
const originals={lateral:pixels(path.join(root,'textures/block/cable_guide_side.png')),abertura:pixels(path.join(root,'textures/block/cable_guide_port.png'))};
const textureNames=new Set();
const xyz={up:[0,1,0],down:[0,-1,0],north:[0,0,-1],south:[0,0,1]};
// UV tangent vectors from Minecraft 1.21.1 FaceInfo vertex winding.
const uv={up:[[1,0,0],[0,0,1]],down:[[1,0,0],[0,0,-1]],north:[[-1,0,0],[0,-1,0]],south:[[1,0,0],[0,-1,0]],west:[[0,0,1],[0,-1,0]],east:[[0,0,-1],[0,-1,0]]};
const dot=(a,b)=>a.reduce((s,n,i)=>s+n*b[i],0);
let variants=0;
for(const [block,ports]of Object.entries({cable_guide:['up','down'],cable_guide_elbow:['up','north']})){
    for(const [state,entry]of Object.entries(read(`blockstates/${block}.json`).variants)){
        variants++;
        const props=Object.fromEntries(state.split(',').map(v=>v.split('=')));
        assert.ok(['true','false'].includes(props.connected_first));
        assert.ok(['true','false'].includes(props.connected_second));
        const model=read('models/block/'+entry.model.split(':')[1].replace(/^block\//,'')+'.json');
        const connected=ports.filter((p,i)=>props[i===0?'connected_first':'connected_second']==='true');
        for(const [face,[u,v]]of Object.entries(uv)){
            const edges=new Set();
            for(const p of connected){const d=xyz[p],du=dot(d,u),dv=dot(d,v);if(du<0)edges.add('esquerda');if(du>0)edges.add('direita');if(dv<0)edges.add('acima');if(dv>0)edges.add('abaixo');}
            const suffix=edges.size?'conectada_'+['acima','abaixo','esquerda','direita'].filter(e=>edges.has(e)).join('_e_'):'normal';
            const family=block==='cable_guide'?'reta':'curva',kind=ports.includes(face)?'abertura':'lateral';
            const expected=`sableseas:block/cable_guide/guia_${family}_${kind}_${suffix}`;
            assert.equal(model.textures['face_'+face],expected,`${state} ${face}`);
            textureNames.add(expected.split('/').pop());
        }
    }
}
assert.equal(variants,44);
for(const name of textureNames){
    const kind=name.includes('_lateral_')?'lateral':'abertura';
    const file=path.join(root,`textures/block/cable_guide/${name}.png`),png=fs.readFileSync(file);
    assert.equal(png.readUInt32BE(16),16);assert.equal(png.readUInt32BE(20),16);
    const p=pixels(file),base=originals[kind];
    if(name.endsWith('_normal'))assert.deepEqual(p,base);
    for(let y=0;y<16;y++)for(let x=0;x<16;x++){
        const touched=name.includes('conectada')&&((name.includes('acima')&&y<2)||(name.includes('abaixo')&&y>=14)||(name.includes('esquerda')&&x<2)||(name.includes('direita')&&x>=14));
        if(!touched){const offset=(y*16+x)*4;assert.deepEqual(p.subarray(offset,offset+4),base.subarray(offset,offset+4),`${name}: unrelated pixel ${x},${y} changed`);}
    }
}
console.log(`PASS: ${variants} connection/orientation cases; ${textureNames.size} textures at 16x16; normals and every pixel outside connected borders preserved.`);
