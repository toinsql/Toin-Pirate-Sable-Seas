// Always regenerate from the originals; never stack gain onto an existing OGG.
const { spawnSync } = require('node:child_process');
const fs = require('node:fs');
const path = require('node:path');
const root = path.resolve(__dirname, '..');
const output = path.join(root, 'src/main/resources/assets/sableseas/sounds');
const baseRmsDb = -24;
const files = ['drop_ancora.mp3', 'drop_final.wav', 'click_subindo.wav',
    'final_subindo.wav', 'ancora_subindo.wav', 'atracar.wav', 'nada.mp3',
    'real_drop_final.wav', 'real_drop_final_terra.wav', 'drop_final_agua_pesado.wav',
    'drop_final_agua_pequeno.wav', 'drop_chao_grandao.wav', 'drop_chao_pequeno.wav'];
function run(args) {
    const result = spawnSync('ffmpeg', ['-hide_banner', '-nostdin', ...args], { encoding: 'utf8' });
    if (result.status !== 0) throw new Error(result.stderr);
    return result.stderr;
}
function rms(file) {
    const report = run(['-i', file, '-ac', '1', '-af', 'volumedetect', '-f', 'null', '-']);
    const match = report.match(/mean_volume:\s*(-?[\d.]+) dB/);
    if (!match) throw new Error(`Cannot measure ${file}`);
    return Number(match[1]);
}
fs.mkdirSync(output, { recursive: true });
for (const file of files) {
    const name = path.parse(file).name;
    const source = path.join(root, 'audio_ancora', file);
    const destination = path.join(output, `${name}.ogg`);
    const boostDb = name === 'click_subindo' ? 6 : 3;
    const target = baseRmsDb + boostDb;
    let gain = target - rms(source);
    let measured;
    for (let attempt = 0; attempt < 3; attempt++) {
        run(['-y', '-i', source, '-ac', '1', '-ar', '44100', '-af',
            `volume=${gain}dB,alimiter=limit=0.95:level=false:latency=true`,
            '-c:a', 'libvorbis', '-q:a', '5', destination]);
        measured = rms(destination);
        if (Math.abs(measured - target) <= 0.2) break;
        gain += target - measured;
    }
    if (Math.abs(measured - target) > 0.2) throw new Error(`${name}: ${measured} vs ${target} dB RMS`);
    console.log(`${name}: ${measured.toFixed(1)} dB RMS (normalized base ${baseRmsDb}, +${boostDb} dB)`);
}
// 1 second at Minecraft sound pitch 5 plays as a 0.2 second connection cue.
run(['-y', '-i', path.join(output, 'ancora_subindo.ogg'), '-af', 'atrim=start=0:end=1,asetpts=N/SR/TB',
    '-ac', '1', '-ar', '44100', '-c:a', 'libvorbis', '-q:a', '5',
    path.join(output, 'ancora_conectando.ogg')]);
