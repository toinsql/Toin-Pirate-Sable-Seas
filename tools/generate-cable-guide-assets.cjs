const fs = require('node:fs');
const path = require('node:path');
const root = path.resolve(__dirname, '..', 'src/main/resources');
function json(file, value) {
    const output = path.join(root, file);
    fs.mkdirSync(path.dirname(output), {recursive: true});
    fs.writeFileSync(output, JSON.stringify(value, null, 2) + '\n');
}
const faces = {down:[0,-1,0], up:[0,1,0], north:[0,0,-1], south:[0,0,1], west:[-1,0,0], east:[1,0,0]};
const edges = [0,6,10,16];
function model(ports) {
    function air(x,y,z) {
        return ports.some(face => {
            const d = faces[face];
            return x===1+d[0] && y===1+d[1] && z===1+d[2] || x===1 && y===1 && z===1;
        });
    }
    const elements = [];
    for (let x=0;x<3;x++) for(let y=0;y<3;y++) for(let z=0;z<3;z++) {
        if (air(x,y,z)) continue;
        const lo=[edges[x],edges[y],edges[z]], hi=[edges[x+1],edges[y+1],edges[z+1]];
        const elementFaces={};
        for (const [face,d] of Object.entries(faces)) {
            const next=[x+d[0],y+d[1],z+d[2]];
            const outside=next.some(n=>n<0||n>2);
            if (!outside && !air(...next)) continue;
            const uv = {
                up:[lo[0],lo[2],hi[0],hi[2]], down:[lo[0],16-hi[2],hi[0],16-lo[2]],
                north:[16-hi[0],16-hi[1],16-lo[0],16-lo[1]], south:[lo[0],16-hi[1],hi[0],16-lo[1]],
                west:[lo[2],16-hi[1],hi[2],16-lo[1]], east:[16-hi[2],16-hi[1],16-lo[2],16-lo[1]]
            }[face];
            elementFaces[face]={uv, texture: outside && ports.includes(face) ? '#port' : '#side'};
            if(outside) elementFaces[face].cullface=face;
        }
        elements.push({from:lo,to:hi,faces:elementFaces});
    }
    return {parent:'minecraft:block/block', ambientocclusion:true,
        textures:{particle:'sableseas:block/cable_guide_side',side:'sableseas:block/cable_guide_side',port:'sableseas:block/cable_guide_port'},elements};
}
json('assets/sableseas/models/block/cable_guide.json',model(['up','down']));
json('assets/sableseas/models/block/cable_guide_elbow.json',model(['up','north']));
json('assets/sableseas/blockstates/cable_guide.json',{variants:{
    'axis=y':{model:'sableseas:block/cable_guide'},
    'axis=z':{model:'sableseas:block/cable_guide',x:90},
    'axis=x':{model:'sableseas:block/cable_guide',x:90,y:90}
}});
const variants={};
for(const [facing,rotation] of Object.entries({north:0,east:90,south:180,west:270})) {
    variants[`facing=${facing},half=top`]={model:'sableseas:block/cable_guide_elbow',y:rotation};
    variants[`facing=${facing},half=bottom`]={model:'sableseas:block/cable_guide_elbow',x:180,y:(rotation+180)%360};
}
json('assets/sableseas/blockstates/cable_guide_elbow.json',{variants});
for(const name of ['cable_guide','cable_guide_elbow']) {
    json(`assets/sableseas/models/item/${name}.json`,{parent:`sableseas:block/${name}`});
    json(`data/sableseas/loot_table/blocks/${name}.json`,{type:'minecraft:block',pools:[{rolls:1,entries:[{type:'minecraft:item',name:`sableseas:${name}`}],conditions:[{condition:'minecraft:survives_explosion'}]}]});
}
json('data/sableseas/recipe/cable_guide.json',{type:'minecraft:crafting_shaped',category:'building',pattern:['PIP','I I','PIP'],key:{P:{tag:'minecraft:planks'},I:{tag:'c:ingots/iron'}},result:{id:'sableseas:cable_guide',count:4}});
json('data/sableseas/recipe/cable_guide_elbow.json',{type:'minecraft:crafting_shapeless',category:'building',ingredients:[{item:'sableseas:cable_guide'}],result:{id:'sableseas:cable_guide_elbow',count:1}});
json('data/sableseas/recipe/cable_guide_from_elbow.json',{type:'minecraft:crafting_shapeless',category:'building',ingredients:[{item:'sableseas:cable_guide_elbow'}],result:{id:'sableseas:cable_guide',count:1}});
for(const [locale,names] of Object.entries({en_us:['Straight Cable Guide','Elbow Cable Guide'],pt_br:['Guia de Cabo Reta','Guia de Cabo em Cotovelo']})) {
    const file=`assets/sableseas/lang/${locale}.json`;
    const full=path.join(root,file);
    const content=fs.existsSync(full)?fs.readFileSync(full,'utf8').replace(/^\uFEFF/,''):'{}';
    if(!JSON.parse(content)['block.sableseas.cable_guide']) {
        fs.mkdirSync(path.dirname(full),{recursive:true});
        const additions=`  "block.sableseas.cable_guide": ${JSON.stringify(names[0])},\n  "block.sableseas.cable_guide_elbow": ${JSON.stringify(names[1])}\n}`;
        fs.writeFileSync(full,content.replace(/\s*}\s*$/,match=>(Object.keys(JSON.parse(content)).length?',\n':'\n')+additions)+'\n');
    }
}
for(const tag of ['mineable/axe','mineable/pickaxe']) {
    const file=`data/minecraft/tags/block/${tag}.json`;
    const full=path.join(root,file);
    const content=fs.existsSync(full)?JSON.parse(fs.readFileSync(full,'utf8')):{replace:false,values:[]};
    for(const id of ['sableseas:cable_guide','sableseas:cable_guide_elbow']) if(!content.values.includes(id))content.values.push(id);
    json(file,content);
}
require('./generate-cable-guide-connections.cjs');
