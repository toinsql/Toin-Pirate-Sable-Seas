const fs = require('node:fs');
const path = require('node:path');
const assets = path.resolve(__dirname, '../src/main/resources/assets/sableseas');
const textures = {
    '0': 'sableseas:block/user_anchor_head_iron',
    '1': 'sableseas:block/user_anchor_head_dark',
    '2': 'sableseas:block/user_anchor_head_light',
    particle: 'sableseas:block/user_anchor_head_iron'
};
function cube(name, from, to, texture = '0') {
    if ([...from, ...to].some(n => !Number.isInteger(n))) throw Error(`Non-integral geometry: ${name}`);
    const [dx, dy, dz] = to.map((value, index) => value - from[index]);
    const dimensions = { north: [dx, dy], south: [dx, dy], east: [dz, dy],
        west: [dz, dy], up: [dx, dz], down: [dx, dz] };
    return { name, from, to, faces: Object.fromEntries(['north','south','east','west','up','down']
        .map(face => [face, { uv: [0, 0, Math.min(16, dimensions[face][0]), Math.min(16, dimensions[face][1])], texture: `#${texture}` }])) };
}
const small = [
    cube('shank', [7,3,7], [9,12,9]),
    cube('crown', [6,2,6], [10,4,10], '1'),
    cube('eye_bottom', [6,11,7], [10,12,9]),
    cube('eye_left', [6,12,7], [7,14,9]),
    cube('eye_right', [9,12,7], [10,14,9]),
    cube('eye_top', [7,13,7], [9,14,9], '2'),
    cube('arm_west', [3,2,7], [7,3,9]),
    cube('arm_east', [9,2,7], [13,3,9]),
    cube('arm_north', [7,2,3], [9,3,7]),
    cube('arm_south', [7,2,9], [9,3,13]),
    cube('fluke_west', [2,2,6], [4,5,10]),
    cube('fluke_east', [12,2,6], [14,5,10]),
    cube('fluke_north', [6,2,2], [10,5,4]),
    cube('fluke_south', [6,2,12], [10,5,14]),
    cube('tip_west', [1,4,7], [3,6,9], '2'),
    cube('tip_east', [13,4,7], [15,6,9], '2'),
    cube('tip_north', [7,4,1], [9,6,3], '2'),
    cube('tip_south', [7,4,13], [9,6,15], '2')
];
// Stockless heavy anchor: thick shank, reinforced crown and broad stepped flukes.
const large = [
    cube('heavy_shank', [6,6,6], [10,24,10]),
    cube('shank_reinforcement', [7,7,5], [9,21,6], '2'),
    cube('crown', [5,2,5], [11,7,11], '1'),
    cube('crown_plate', [6,3,4], [10,6,5], '2'),
    cube('eye_bottom', [5,23,5], [11,25,11], '1'),
    cube('eye_left', [5,25,6], [7,29,10]),
    cube('eye_right', [9,25,6], [11,29,10]),
    cube('eye_top', [7,28,6], [9,30,10], '2'),
    cube('arm_left_inner', [2,2,5], [6,5,11]),
    cube('arm_right_inner', [10,2,5], [14,5,11]),
    cube('arm_left_outer', [-1,3,5], [3,7,11]),
    cube('arm_right_outer', [13,3,5], [17,7,11]),
    cube('fluke_left_base', [-3,5,4], [1,9,12], '1'),
    cube('fluke_right_base', [15,5,4], [19,9,12], '1'),
    cube('fluke_left_blade', [-4,8,4], [2,12,12]),
    cube('fluke_right_blade', [14,8,4], [20,12,12]),
    cube('fluke_left_shoulder', [-3,12,5], [1,14,11]),
    cube('fluke_right_shoulder', [15,12,5], [19,14,11]),
    cube('fluke_left_tip', [-2,14,6], [0,16,10], '2'),
    cube('fluke_right_tip', [16,14,6], [18,16,10], '2'),
    cube('collar', [5,19,5], [11,21,11], '1')
];
function write(relative, data) {
    fs.writeFileSync(path.join(assets, relative), JSON.stringify(data, null, 2) + '\n');
}
for (const [name, elements] of [['small', small], ['large', large]]) {
    write(`models/block/anchor_head_${name}.json`, { textures, elements });
    write(`models/item/anchor_head_${name}.json`, { parent: `sableseas:block/anchor_head_${name}`, display: {
        gui: { rotation: [30, 225, 0], translation: [0, 0.5, 0], scale: name === 'small' ? [1,1,1] : [0.55,0.55,0.55] }
    } });
    write(`blockstates/anchor_head_${name}.json`, { variants: { '': { model: `sableseas:block/anchor_head_${name}` } } });
}
