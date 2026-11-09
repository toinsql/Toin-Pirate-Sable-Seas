const fs=require('node:fs');
const path=require('node:path');
const zlib=require('node:zlib');
const {spawnSync}=require('node:child_process');
const root=path.resolve(__dirname,'../src/main/resources/assets/sableseas');
const dir=path.join(root,'textures/block/cable_guide');
fs.mkdirSync(dir,{recursive:true});
const read=file=>JSON.parse(fs.readFileSync(path.join(root,file),'utf8'));
function json(file,value){fs.writeFileSync(path.join(root,file),JSON.stringify(value,null,2)+'\n');}
function rgba(file){
    const result=spawnSync('ffmpeg',['-v','error','-i',file,'-f','rawvideo','-pix_fmt','rgba','-'],{maxBuffer:16384});
    if(result.status!==0||result.stdout.length!==1024)throw Error(`Expected 16x16 RGBA: ${file}`);
    return result.stdout;
}
function crc(buffer){let c=0xffffffff;for(const b of buffer){c^=b;for(let i=0;i<8;i++)c=(c>>>1)^((c&1)?0xedb88320:0);}return(c^0xffffffff)>>>0;}
function chunk(type,data){const t=Buffer.from(type),len=Buffer.alloc(4),sum=Buffer.alloc(4);len.writeUInt32BE(data.length);sum.writeUInt32BE(crc(Buffer.concat([t,data])));return Buffer.concat([len,t,data,sum]);}
function png(file,data){
    const header=Buffer.alloc(13);header.writeUInt32BE(16,0);header.writeUInt32BE(16,4);header[8]=8;header[9]=6;
    const rows=Buffer.alloc(16*65);for(let y=0;y<16;y++)data.copy(rows,y*65+1,y*64,y*64+64);
    fs.writeFileSync(file,Buffer.concat([Buffer.from([137,80,78,71,13,10,26,10]),chunk('IHDR',header),chunk('IDAT',zlib.deflateSync(rows)),chunk('IEND',Buffer.alloc(0))]));
}
const originalSide=path.join(root,'textures/block/cable_guide_side.png');
const originalPort=path.join(root,'textures/block/cable_guide_port.png');
const side=rgba(originalSide),port=rgba(originalPort);
const wood=rgba(path.join(dir,'madeira_continua_sem_moldura.png'));
function copyPixel(to,x,y,from,sx=x,sy=y){from.copy(to,(y*16+x)*4,(sy*16+sx)*4,(sy*16+sx)*4+4);}
// Exact periodic boundaries prevent new seams between repeated connected tiles.
for(let x=0;x<16;x++)copyPixel(wood,x,15,wood,x,0);
for(let y=0;y<16;y++)copyPixel(wood,15,y,wood,0,y);
const edgeNames=['acima','abaixo','esquerda','direita'];
const descriptions=new Map();
function texture(curved,opening,mask){
    const type=curved?'curva':'reta',face=opening?'abertura':'lateral';
    const edges=edgeNames.filter((name,i)=>mask&(1<<i));
    const name=`guia_${type}_${face}_${mask?'conectada_'+edges.join('_e_'):'normal'}`;
    if(descriptions.has(name))return 'sableseas:block/cable_guide/'+name;
    const source=opening?port:side;
    if(!mask)fs.copyFileSync(opening?originalPort:originalSide,path.join(dir,name+'.png'));
    else{
        const result=Buffer.from(source);
        for(let y=0;y<16;y++)for(let x=0;x<16;x++){
            const removed=(mask&1&&y<2)||(mask&2&&y>=14)||(mask&4&&x<2)||(mask&8&&x>=14);
            if(!removed)continue;
            copyPixel(result,x,y,wood);
            const fixedTop=y<2&&!(mask&1),fixedBottom=y>=14&&!(mask&2);
            const fixedLeft=x<2&&!(mask&4),fixedRight=x>=14&&!(mask&8);
            if(fixedTop||fixedBottom||fixedLeft||fixedRight){
                let sx=x,sy=y;
                // Rivets belong only to an exposed corner, not a joined boundary.
                if((mask&1&&y<2)||(mask&2&&y>=14))sy=4;
                if((mask&4&&x<2)||(mask&8&&x>=14))sx=4;
                copyPixel(result,x,y,source,sx,sy);
            }
            if(opening&&x>=5&&x<=10&&y>=5&&y<=10)copyPixel(result,x,y,source);
        }
        png(path.join(dir,name+'.png'),result);
    }
    descriptions.set(name,`${curved?'Guia em cotovelo':'Guia reta'}, ${opening?'face com abertura':'face lateral'}, ${mask?'junção na imagem: '+edges.join(' e '):'normal, idêntica à original'}`);
    return 'sableseas:block/cable_guide/'+name;
}
const vectors={up:[0,1,0],down:[0,-1,0],north:[0,0,-1],south:[0,0,1],west:[-1,0,0],east:[1,0,0]};
function edgeMask(face,connections){
    let mask=0;
    for(const port of connections){
        const [x,y,z]=vectors[port];
        const [u,v]={up:[x,z],down:[x,-z],north:[-x,-y],south:[x,-y],west:[z,-y],east:[-z,-y]}[face];
        if(u<0)mask|=4;if(u>0)mask|=8;if(v<0)mask|=1;if(v>0)mask|=2;
    }
    return mask;
}
for(const [base,ports]of Object.entries({cable_guide:['up','down'],cable_guide_elbow:['up','north']})){
    const curved=base.endsWith('elbow');
    const normal=read(`models/block/${base}.json`);
    const oldVariants=read(`blockstates/${base}.json`).variants;
    const variants={};
    for(let bits=0;bits<4;bits++){
        const model=structuredClone(normal);
        const connections=ports.filter((p,i)=>bits&(1<<i));
        model.textures.side=texture(curved,false,0);
        model.textures.port=texture(curved,true,0);
        model.textures.particle=model.textures.side;
        for(const element of model.elements)for(const [face,data]of Object.entries(element.faces)){
            if(!data.cullface)continue;
            const opening=ports.includes(face);
            const key='face_'+face;
            model.textures[key]=texture(curved,opening,edgeMask(face,connections));
            data.texture='#'+key;
        }
        const modelName=bits?`${base}_connected_${bits===3?'both':bits===1?'first':'second'}`:base;
        json(`models/block/${modelName}.json`,model);
        for(const [state,rotation]of Object.entries(oldVariants)){
            if(state.includes('connected_'))continue;
            variants[`${state},connected_first=${!!(bits&1)},connected_second=${!!(bits&2)}`]={...rotation,model:'sableseas:block/'+modelName};
        }
    }
    json(`blockstates/${base}.json`,{variants});
}
const folder='C:/Projetos/Mod/Toin-Pirate-Sable-Seas/src/main/resources/assets/sableseas/textures/block/cable_guide/';
const rows=[...descriptions].sort(([a],[b])=>a.localeCompare(b)).map(([name,description])=>`| [${name}.png](${folder}${name}.png) | ${description} |`);
const doc=`# Texturas conectadas das guias de cabo\n\nTodas as texturas de jogo são PNG RGBA de **16×16 pixels**. A variante normal é uma cópia sem alterações das texturas anteriores. As variantes conectadas usam madeira contínua gerada com minecraft-imagegen; retiram a moldura cinza, os rebites da junção e as linhas separadoras nas áreas conectadas. O colar do furo permanece.\n\nAs direções dos nomes (acima, abaixo, esquerda, direita) são as bordas da **imagem**, vistas de frente. O Minecraft gira a imagem junto com o bloco para cobrir conexões em cima, embaixo, norte, sul, leste e oeste. Isso evita cópias idênticas com nomes diferentes.\n\nAs texturas mudam automaticamente quando duas aberturas de guias vizinhas se encaixam, inclusive reta com cotovelo e cotovelo com cotovelo. Guias encostadas por uma face sem abertura não se conectam. Remover ou girar a vizinha restaura a borda correspondente. O alcance e a física da corda não mudam.\n\nPasta: \`${folder}\`\n\n| Arquivo | Uso |\n|---|---|\n${rows.join('\n')}\n\nFonte de madeira sem moldura: [madeira_continua_sem_moldura.png](${folder}madeira_continua_sem_moldura.png).\n`;
fs.writeFileSync(path.resolve(__dirname,'../docs/notes/M6_cable_guide_textures.md'),doc);
console.log(`Generated ${descriptions.size} clearly named textures and 44 oriented connection variants.`);
