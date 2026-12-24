"""film.py out.mp4 [name...] [--preview] : every creature for a few seconds, one frame per game tick, drawn with the game's animation and shaders."""
import subprocess, sys, os
from PIL import Image, ImageDraw, ImageFont
from view import *

CP = os.environ.get('POSER_CP', '/home/claude/bench/classes:/home/claude/bench/lib/joml-1.10.5.jar') + ':' + os.path.join(os.path.dirname(__file__), '../../../src/main/resources')
# name: title, animation, acts and ticks, speed, flags, sea, camera (yaw from, yaw to, pitch, distance), target, mood
CAST = {
    'boiuna': ('Boiúna', 'SerpentAnim', '0:22,1:34,2:44', 0.25, 0, 2, (48, 24, 6, 34), (0, 8, 6), 'dusk'),
    'tamarutaca': ('Tamarutaca-Trovão', 'MantisAnim', '0:16,1:20,3:62', 0.2, 0, 2.5, (52, 26, 8, 30), (0, 4, 4), 'day'),
    'krakhul': ('Krakhul', 'KrakenAnim', '1:40,2:44,6:30', 0, 0, 10, (40, 14, 10, 52), (0, 16, 0), 'day'),
    'bernardo': ('Bernardo, o Eremita', 'HermitAnim', '0:24,2:40,6:26', 0.15, 0, 3, (52, 24, 9, 56), (0, 12, 0), 'day'),
    'breu': ('Breu, o Monge do Mar', 'MonkAnim', '1:30,2:30,4:44', 0, 0, 13, (30, 8, 5, 56), (0, 20, 0), 'dusk'),
    'raijura': ('Raijura', 'OarfishAnim', '0:24,1:26,3:48', 0.4, 1, 3, (60, 34, 7, 42), (0, 12, 4), 'storm'),
    'candeeiro': ('Candeeiro do Abismo', 'LampAnim', '1:36,3:40,4:20', 0.1, 0, 5, (54, 30, 6, 56), (0, 14, 6), 'dusk'),
    'sorvedouro': ('Sorvedouro', 'DrainAnim', '1:44,3:40,4:16', 0, 0, 12, (30, 60, 34, 56), (0, 11, 0), 'day'),
    'cipactra': ('Cipactra', 'CrocAnim', '0:24,1:32,3:40', 0.35, 0, 2, (56, 24, 9, 44), (0, 4, 4), 'day'),
    'carranca': ('Carranca-Rei', 'CarrancaAnim', '1:26,4:44,2:34', 0.1, 0, 3, (44, 18, 5, 44), (0, 13, 6), 'dusk'),
    'comelua': ('Come-Lua', 'MoonAnim', '1:30,2:60,4:20', 0.1, 0, 3, (46, 20, 5, 46), (0, 12, 4), 'dusk'),
    'baleia': ('Baleia-Catedral', 'WhaleAnim', '0:40,3:56', 0.3, 0, 2, (66, 32, 9, 62), (0, 3, 4), 'day'),
    'tartaruga': ('Tartaruga-Ilha', 'TurtleAnim', '0:40,1:40', 0.2, 0, 2, (58, 28, 12, 52), (0, 8, 4), 'day'),
    'arraia': ('Arraia-Véu', 'RayAnim', '0:24,2:46', 0.6, 0, -10, (50, 10, 10, 42), (0, 2, 0), 'dusk'),
    'tubarao': ('Tubarão-Constelação', 'SharkAnim', '0:36,1:34', 0.35, 0, 0, (70, 30, 14, 38), (0, 1, 4), 'dusk'),
    'peixelua': ('Peixe-Lua-Jangada', 'SunfishAnim', '0:34,3:30', 0.3, 0, 4, (74, 44, 6, 30), (0, 2, 0), 'day'),
    'baiacu': ('Baiacu-Balão', 'PufferAnim', '0:16,1:44,2:20', 0.1, 0, 3, (54, 26, 8, 46), (0, 7, 0), 'day'),
    'medusa': ('Medusa-Lanterna', 'JellyAnim', '0:46,1:26', 0.02, 0, 1, (30, 62, 4, 34), (0, 0, 0), 'dusk'),
    'nautilo': ('Náutilo-Torre', 'NautilusAnim', '0:30,2:44', 0.15, 0, 4, (62, 32, 5, 36), (0, 4, 3), 'day'),
    'cavalo': ('Cavalo-Marinho-Rei', 'SeahorseAnim', '0:22,1:56', 0.1, 0, 3, (54, 26, 5, 30), (0, 7, 0), 'dusk'),
}

W, H, FPS = 1280, 720, 20
FONT = '/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf'


def frames(st, name, every=1):
    title, anim, acts, speed, flags, sea, (y0, y1, pitch, dist), target, mood = CAST[name]
    B = Body(name)
    tmp = f'/tmp/_film_{name}.bin'
    env = {k: v for k, v in os.environ.items() if k != 'JAVA_TOOL_OPTIONS'}
    subprocess.run(['java', '-cp', CP, 'Film', anim, tmp, acts, str(speed), str(flags), str(sea)], check=True, env=env)
    f = np.fromfile(tmp, '<f4').reshape(-1, len(B.bones), 3, 4)
    os.remove(tmp)
    n, x0 = len(f), f[0, :, :, 3].mean(0)
    font = ImageFont.truetype(FONT, 34)
    for i in range(0, n, every):
        m = np.zeros((f.shape[1], 4, 4)); m[:, :3] = f[i]; m[:, 3, 3] = 1
        so, sf = B.mesh(m)
        k = i / max(1, n - 1); k = k * k * (3 - 2 * k)
        eye = orbit(target, y0 + (y1 - y0) * k, pitch, dist)
        eye[1] = max(eye[1], sea + 2.2)
        im = st.shot([(name, so, sf, {})], eye, np.array(target, float), sea=sea, time=3 + i / FPS, mood=mood, water=True).convert('RGB')
        d = ImageDraw.Draw(im, 'RGBA'); a = int(255 * min(1, i / 8, (n - i) / 8))
        d.text((42, H - 82), title, font=font, fill=(255, 255, 255, a), stroke_width=3, stroke_fill=(6, 12, 20, a))
        yield im


if __name__ == '__main__':
    out, names = sys.argv[1], [a for a in sys.argv[2:] if not a.startswith('--')] or list(CAST)
    st = Stage(W, H)
    if '--preview' in sys.argv:
        ims = [im for n in names for im in list(frames(st, n, 22))[:5]]
        sheet(ims, 5, path=out)
    else:
        p = subprocess.Popen(['ffmpeg', '-y', '-loglevel', 'error', '-f', 'rawvideo', '-pix_fmt', 'rgb24', '-s', f'{W}x{H}', '-r', str(FPS), '-i', '-', '-c:v', 'libx264', '-pix_fmt', 'yuv420p', '-crf', '20', '-preset', 'medium', out], stdin=subprocess.PIPE)
        for n in names:
            for im in frames(st, n): p.stdin.write(im.tobytes())
        p.stdin.close(); p.wait()
