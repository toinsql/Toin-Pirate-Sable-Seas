const fs=require('node:fs');
const path=require('node:path');
const assert=require('node:assert/strict');
const root=path.resolve(__dirname,'../src/main/resources/assets/sableseas');
const read=file=>JSON.parse(fs.readFileSync(path.join(root,file),'utf8'));
const directions={up:[0,1,0],down:[0,-1,0],north:[0,0,-1],south:[0,0,1],east:[1,0,0],west:[-1,0,0]};
function transform(v,x=0,y=0){
    const a=-x*Math.PI/180,b=-y*Math.PI/180;
    let [xx,yy,zz]=v;
    [yy,zz]=[yy*Math.cos(a)-zz*Math.sin(a),yy*Math.sin(a)+zz*Math.cos(a)];
    return [xx*Math.cos(b)+zz*Math.sin(b),yy,-xx*Math.sin(b)+zz*Math.cos(b)].map(n=>Math.round(n));
}
function isSolid(model,p){return model.elements.some(e=>p.every((n,i)=>n>e.from[i]&&n<e.to[i]));}
for(const [name,ports] of Object.entries({cable_guide:['up','down'],cable_guide_elbow:['up','north']})){
    const model=read(`models/block/${name}.json`);
    const bounds=[0,1,2].map(i=>[Math.min(...model.elements.map(e=>e.from[i])),Math.max(...model.elements.map(e=>e.to[i]))]);
    assert.deepEqual(bounds,[[0,16],[0,16],[0,16]]);
    for(const [face,d]of Object.entries(directions)){
        const p=d.map(n=>8+n*7.99);
        assert.equal(isSolid(model,p),!ports.includes(face),`${name}: opening ${face}`);
    }
    assert.equal(isSolid(model,[8,8,8]),false);
    for(const port of ports)for(let distance=0;distance<8;distance+=0.25){
        const p=directions[port].map(n=>8+n*distance);
        assert.equal(isSolid(model,p),false,`${name}: tunnel obstructed`);
    }
    for(const [variant,rotation]of Object.entries(read(`blockstates/${name}.json`).variants)){
        const transformed=ports.map(p=>transform(directions[p],rotation.x,rotation.y).join(','));
        const state=Object.fromEntries(variant.split(',').map(s=>s.split('=')));
        let expected;
        if(name==='cable_guide'){
            const axis={x:'east',y:'up',z:'south'}[state.axis];
            expected=[directions[axis],directions[axis].map(n=>-n)];
        }else expected=[directions[state.half==='top'?'up':'down'],directions[state.facing]];
        assert.deepEqual(transformed.sort(),expected.map(p=>p.join(',')).sort(),`${name}: ${variant}`);
    }
    const family=name==='cable_guide'?'reta':'curva';
    assert.equal(model.textures.side,`sableseas:block/cable_guide/guia_${family}_lateral_normal`);
    assert.equal(model.textures.port,`sableseas:block/cable_guide/guia_${family}_abertura_normal`);
    assert.equal(read(`models/item/${name}.json`).parent,`sableseas:block/${name}`);
}
for(const name of ['cable_guide_side','cable_guide_port']){
    const png=fs.readFileSync(path.join(root,`textures/block/${name}.png`));
    assert.equal(png.readUInt32BE(16),16);
    assert.equal(png.readUInt32BE(20),16);
}
console.log('PASS: 16x16 textures, shared materials, full-block bounds, unobstructed bores, and all 11 model orientations.');
