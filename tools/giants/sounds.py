"""Voices of the giants and of the sea events, made from scratch. python3 tools/giants/sounds.py [name...]"""
import json, os, subprocess, sys, tempfile
from concurrent.futures import ThreadPoolExecutor
import numpy as np
from scipy.signal import butter, sosfilt, fftconvolve
from scipy.io import wavfile

R = 32000
OUT = 'src/main/resources/assets/sableseas_giants'
rng = np.random.default_rng(7)


def t(s): return np.arange(int(R * s)) / R
def noise(s): return rng.standard_normal(int(R * s))
def band(x, lo, hi, o=2):
    lo, hi = max(lo, 12), min(hi, R * .49)
    return sosfilt(butter(o, [lo / (R / 2), hi / (R / 2)], 'band', output='sos'), x)
def low(x, f, o=2): return sosfilt(butter(o, min(f, R * .49) / (R / 2), 'low', output='sos'), x)
def high(x, f, o=2): return sosfilt(butter(o, f / (R / 2), 'high', output='sos'), x)
def env(n, *pts):
    p = np.array(pts, float)
    return np.interp(np.arange(n) / R, p[:, 0], p[:, 1])
def curve(x, *pts):
    p = np.array(pts, float)
    return np.interp(x, p[:, 0], p[:, 1])
def tone(freq, shape='sin', vib=0, rate=5):
    f = freq * (1 + vib * np.sin(2 * np.pi * rate * np.arange(len(freq)) / R))
    ph = np.cumsum(f) / R
    if shape == 'sin': return np.sin(2 * np.pi * ph)
    if shape == 'saw': return 2 * (ph % 1) - 1
    return np.tanh(3 * np.sin(2 * np.pi * ph))
def slow(n, rate, depth=1.):
    k = max(2, int(n / R * rate) + 3)
    return 1 + depth * np.interp(np.linspace(0, k - 1, n), np.arange(k), rng.uniform(-1, 1, k))
def drive(x, k): return np.tanh(x * k) / np.tanh(k)
def norm(x, peak=.93): return x / (np.abs(x).max() + 1e-9) * peak
def pad(x, s): return np.concatenate([x, np.zeros(int(R * s))])
def at(total, *parts):
    out = np.zeros(int(R * total))
    for s, x, g in parts:
        i = int(R * s)
        n = min(len(x), len(out) - i)
        out[i:i + n] += x[:n] * g
    return out
def room(x, size=1.6, wet=.35, dark=3500, pre=.012):
    """Tail of a big dark place."""
    n = int(R * size)
    ir = low(rng.standard_normal(n), dark) * np.exp(-np.arange(n) / R * 5.5 / size)
    ir[:int(pre * R)] = 0
    ir /= np.sqrt((ir ** 2).sum())
    y = fftconvolve(np.concatenate([x, np.zeros(n)]), ir)[:len(x) + n]
    return np.concatenate([x, np.zeros(n)]) * (1 - wet * .4) + y * wet
def formants(x, *fs):
    return sum(g * band(x, f * .82, f * 1.2) for f, g in fs)
def bubbles(s, rate, lo, hi):
    out = np.zeros(int(R * s))
    for _ in range(int(s * rate)):
        f = rng.uniform(lo, hi); d = rng.uniform(.02, .08); x = t(d)
        b = np.sin(2 * np.pi * (f * x + f * 3.2 * x * x)) * np.exp(-x / d * 4.5) * np.minimum(1, x * 400)
        i = rng.integers(0, max(1, len(out) - len(b)))
        out[i:i + len(b)] += b * rng.uniform(.2, 1)
    return out
def ring(s, partials, decay):
    x = t(s)
    return sum(a * np.sin(2 * np.pi * f * x + rng.uniform(0, 6)) * np.exp(-x * decay * (1 + i * .35)) for i, (f, a) in enumerate(partials))
def splash(s, weight):
    n = noise(s)
    x = np.arange(len(n)) / R
    body = low(n, 900 / weight) * np.exp(-x * 3.2 / weight) * 2.2
    hiss = band(n, 900, 9000) * np.exp(-x * 2.1 / weight) * np.minimum(1, x * 18) * slow(len(n), 40, .5)
    thump = tone(curve(x, (0, 92 / weight), (.25 * weight, 34 / weight))) * np.exp(-x * 7 / weight)
    return body + hiss * .8 + thump * 1.6 + bubbles(s, 34, 220, 1400) * .22


def roar(k):
    s = 3.4; x = t(s)
    f = curve(x, (0, 60), (.35, 96 + 10 * k), (1.3, 82), (2.4, 58), (s, 38)) * slow(len(x), 9, .05)
    v = tone(f, 'saw', .02, 23) + .6 * tone(f * .5, 'saw') + .5 * tone(f * 1.49, 'saw', .03, 17)
    v = drive(v + band(noise(s), 60, 900) * 1.1 * slow(len(x), 28, .7), 1.6)
    y = formants(v, (150, 1.4), (340 + 60 * k, 1.1), (720, .8), (1500, .45), (2700, .2)) + low(v, 110) * .9
    return room(y * env(len(x), (0, 0), (.12, .9), (.5, 1), (1.8, .75), (s, 0)), 2.4, .5, 2600)
def growl(k):
    s = 2.2; x = t(s)
    f = curve(x, (0, 38), (.8, 52), (s, 34)) * slow(len(x), 7, .08)
    v = drive(tone(f, 'saw') * (1 + .8 * tone(np.full(len(x), 21.))) + band(noise(s), 50, 500) * .8, 2)
    return room(formants(v, (110, 1.5), (260, 1), (560, .5)) * env(len(x), (0, 0), (.25, 1), (1.5, .8), (s, 0)), 1.8, .4, 1800)
def screech(k):
    s = 2.3; x = t(s)
    f = curve(x, (0, 420), (.12, 1180 + 120 * k), (.7, 960), (1.5, 700), (s, 330)) * slow(len(x), 24, .05)
    v = tone(f, 'saw', .05, 31) + .7 * tone(f * 1.505, 'saw', .04, 43) + .5 * tone(f * .5, 'saw')
    v = drive(v + band(noise(s), 800, 6000) * .8, 1.7)
    return room(formants(v, (900, 1), (1700, 1), (3100, .7), (5200, .3)) * env(len(x), (0, 0), (.04, 1), (1.2, .7), (s, 0)), 2.2, .5, 4200)
def hiss(k):
    s = 1.8; n = noise(s); x = t(s)
    return room((band(n, 2300, 8200) + band(n, 5200, 12500) * .6 + tone(np.full(len(x), 47.), 'saw') * .10) * env(len(x), (0, 0), (.18, 1), (.9, .7), (s, 0)) * slow(len(x), 26, .3), .9, .2, 6000)
def song(k):
    s = 6.0; x = t(s)
    glides = [((0, 92), (1.4, 138), (2.6, 104), (3.4, 176), (4.6, 150), (6, 84)), ((0, 150), (1.2, 118), (2.2, 214), (3.6, 160), (5, 98), (6, 90)), ((0, 74), (2, 88), (3, 240), (3.8, 262), (4.6, 130), (6, 100))][k]
    f = curve(x, *glides)
    f = np.convolve(f, np.ones(2400) / 2400, 'same')
    f[:2400] = f[2400]; f[-2400:] = f[-2400]
    v = tone(f, 'sin', .012, 4.3) + .42 * tone(f * 2.003, 'sin', .02, 4.3) + .2 * tone(f * 3.01) + .12 * tone(f * 5.02) + .05 * drive(tone(f, 'saw'), 2)
    v += band(noise(s), 70, 420) * .07
    return room(v * env(len(x), (0, 0), (.6, 1), (2.7, .8), (3, .55), (3.5, 1), (4.9, .8), (s, 0)), 4.2, .7, 1700, .03)
def sneeze(k):
    a = noise(1.0); xa = t(1.0)
    inn = band(a, 300, 2600) * env(len(xa), (0, 0), (.8, 1), (1, .1)) * .5
    b = splash(2.8, 1.7) + band(noise(2.8), 200, 5200) * np.exp(-t(2.8) * 2.4) * 1.6 + drive(tone(curve(t(2.8), (0, 190), (.4, 60), (2.8, 40)), 'saw'), 2) * np.exp(-t(2.8) * 3) * .8
    return room(at(4.0, (0, inn, 1), (1.0, b, 1)), 2.6, .45, 3000)
def gulp(k):
    s = 3.2; x = t(s)
    suck = band(noise(s), 90, 1500) * env(len(x), (0, 0), (1.5, 1), (1.9, .2), (s, 0)) * slow(len(x), 14, .5)
    g = tone(curve(t(.5), (0, 210), (.5, 46))) * np.exp(-t(.5) * 5)
    return room(at(s, (0, suck, 1), (1.7, g, 1.7), (2.1, g, 1.1), (.2, bubbles(2.6, 60, 90, 480), .5)), 2.2, .5, 1500)
def crack(k):
    s = 1.6; n = noise(s); x = t(s); y = np.zeros(len(x))
    for i in range(7):
        d = int(R * rng.uniform(0, .20) * (i > 0)); m = len(x) - d
        y[d:] += band(n[:m], 300 + 200 * i, 4200) * np.exp(-x[:m] * (40 + 12 * i)) * (1.2 - i * .12)
    y += tone(curve(x, (0, 150), (.2, 55))) * np.exp(-x * 12) + ring(s, [(233 + 30 * k, .5), (391, .4), (617, .25), (1180, .12)], 13)
    return room(drive(y, 1.5), 1.2, .3, 3600)
def boom(k):
    s = 2.4; x = t(s); n = noise(s)
    y = tone(curve(x, (0, 210), (.05, 88), (.5, 34), (s, 24))) * np.exp(-x * 2.7) * 1.7 + low(n, 520) * np.exp(-x * 6) * 1.4 + band(n, 900, 9000) * np.exp(-x * 38) * 1.5
    return room(drive(y, 1.8), 2.4, .4, 1900)
def clang(k):
    f = [412, 690, 1103, 1597, 2410, 3350][k % 3:]
    return room(ring(1.3, [(v * (1 + .03 * k), 1 / (i + 1)) for i, v in enumerate(f)], 7) + band(noise(1.3), 2000, 11000) * np.exp(-t(1.3) * 60) * 1.2, .9, .2, 5000)
def chip(k):
    s = .42; x = t(s)
    return drive(band(noise(s), 700, 6000) * np.exp(-x * 34) + ring(s, [(780 + 130 * k, .6), (1330, .4), (2150, .3)], 30), 1.5)
def squish(k):
    s = .55; x = t(s); n = noise(s)
    return low(n, 1500) * env(len(x), (0, 0), (.02, 1), (.12, .4), (.2, .8), (s, 0)) * slow(len(x), 46, .8) + tone(curve(x, (0, 170), (.2, 70))) * np.exp(-x * 13) * .9 + bubbles(s, 40, 200, 900) * .5
def tear(k):
    s = 1.3; x = t(s); n = noise(s)
    saw = (tone(curve(x, (0, 30), (s, 74)), 'saw') > .1).astype(float)
    return room(band(n, 260, 5200) * (.25 + .75 * saw) * env(len(x), (0, 0), (.08, 1), (.9, .8), (s, 0)) + squish(k)[:len(x)].sum() * 0, .8, .2, 3000)
def big_splash(k): return room(splash(3.0, 1.25 + .1 * k), 1.4, .2, 4000)
def crash(k): return room(splash(4.6, 2.3 + .2 * k) + pad(boom(k)[:int(R * 2)], 2.6)[:int(R * 4.6)] * .7, 2.6, .35, 2600)
def charge(k):
    s = 2.6; x = t(s)
    f = curve(x, (0, 54), (s, 400 + 40 * k))
    y = (tone(f, 'saw', .01, 11) * .5 + tone(f * 2.01) * .5 + band(noise(s), 1200, 7000) * .25 * slow(len(x), 60, .9)) * env(len(x), (0, 0), (2.3, 1), (s, .1))
    return room(y * (1 + .5 * np.sin(2 * np.pi * np.cumsum(curve(x, (0, 5), (s, 34))) / R)), 1.4, .3, 4000)
def zap(k):
    s = 1.2; x = t(s); n = noise(s)
    gate = (slow(len(x), 90, 1) > .8).astype(float)
    return room(drive(band(n, 700, 12000) * gate * np.exp(-x * 4) * 1.6 + tone(np.full(len(x), 118. + 7 * k), 'saw') * gate * np.exp(-x * 5) + band(n, 2000, 14000) * np.exp(-x * 45) * 2, 2), 1.4, .3, 5000)
def hum(k):
    s = 5.0; x = t(s)
    y = sum(tone(np.full(len(x), f), 'sin', .004, r) * g for f, g, r in ((66, 1, 3), (99.4, .8, 4.1), (132.7, .6, 2.3), (199, .35, 5), (318, .18, 6.2), (530, .07, 7)))
    return room(y * env(len(x), (0, 0), (.9, 1), (4, .9), (s, 0)) * (1 + .25 * np.sin(2 * np.pi * 1.7 * x)), 2.6, .5, 2200)
def whisper(k):
    s = 4.0; x = t(s); n = noise(s)
    syl = np.clip(slow(len(x), 9, 1.4) - .4, 0, 2)
    f1 = 420 + 260 * (slow(len(x), 7, 1) - 1)
    y = band(n, 500, 1500) * syl + band(n, 2200, 4800) * np.roll(syl, 2500) * .7 + band(n, 300, 700) * syl * .5
    return room(y * env(len(x), (0, 0), (.6, 1), (3.2, .8), (s, 0)) * (f1 * 0 + 1), 3.2, .8, 5200, .05)
def bell(k):
    f = 147 + 18 * k
    return room(ring(5.5, [(f * .5, .6), (f, 1), (f * 1.19, .7), (f * 1.5, .45), (f * 2, .6), (f * 2.74, .3), (f * 3.76, .18), (f * 5.1, .1)], .9) + band(noise(5.5), 800, 5000) * np.exp(-t(5.5) * 40) * .4, 3.4, .5, 3000)
def breath(k):
    s = 3.0; x = t(s); n = noise(s)
    return room((band(n, 120, 1700) + band(n, 1500, 6000) * .45) * env(len(x), (0, 0), (.10, 1), (.7, .75), (2, .25), (s, 0)) * slow(len(x), 18, .3) + low(n, 160) * env(len(x), (0, 0), (.1, 1), (1, .3), (s, 0)) * 1.4, 2.4, .35, 3200)
def step(k):
    s = .3; x = t(s)
    return low(noise(s), 1100) * np.exp(-x * 26) + tone(curve(x, (0, 130), (.1, 62))) * np.exp(-x * 24)
def heart(k):
    b = tone(curve(t(.34), (0, 78), (.1, 44), (.34, 34))) * np.exp(-t(.34) * 11)
    return room(low(at(1.0, (0, b, 1), (.27, b, .72)), 240), 1.2, .5, 500)
def hail(k):
    s = 6.0; out = np.zeros(int(R * s))
    for _ in range(900):
        d = rng.uniform(.006, .03); x = t(d); f = rng.uniform(900, 5200)
        b = (np.sin(2 * np.pi * f * x) * .5 + rng.standard_normal(len(x)) * .5) * np.exp(-x / d * 5) * rng.uniform(.1, 1) ** 2
        i = rng.integers(0, len(out)); m = min(len(b), len(out) - i); out[i:i + m] += b[:m]; 
        if m < len(b): out[:len(b) - m] += b[m:]
    return out + band(noise(s), 1500, 9000) * .06
def loop(y, s=1.2):
    n = int(R * s); f = np.linspace(0, 1, n)
    y[:n] = y[:n] * np.sqrt(f) + y[-n:] * np.sqrt(1 - f)
    return y[:-n]
def wind(k):
    s = 9.2; n = noise(s); x = t(s)
    y = band(n, 160, 700) * slow(len(x), 1.1, .6) + band(n, 700, 1500) * np.clip(slow(len(x), 1.6, .9), 0, 2) * .4 + low(n, 160) * .8
    return loop(y)
def drone(k):
    s = 9.2; x = t(s)
    y = sum(tone(np.full(len(x), f) * slow(len(x), .7, .012), 'saw') * g for f, g in ((41.2, 1), (61.9, .7), (82.6, .5), (98.1, .35)))
    return loop(low(y, 420) * slow(len(x), .8, .35) + band(noise(s), 200, 900) * .25 * slow(len(x), .9, .8))
def siren(k):
    # Two women's voices over an open fifth, no words.
    s = 4.6; x = t(s)
    lines = [((0, 330), (.7, 392), (1.5, 440), (2.3, 392), (3.1, 523), (4.0, 494), (s, 440)), ((0, 440), (.9, 523), (1.7, 494), (2.6, 587), (3.4, 523), (s, 392)), ((0, 294), (.8, 440), (1.9, 415), (2.8, 330), (3.6, 349), (s, 294))][k]
    f = np.convolve(curve(x, *lines), np.ones(5200) / 5200, 'same')
    f[:5200] = f[5200]; f[-5200:] = f[-5200]
    def voice(f, d):
        src = tone(f, 'saw', .011, 5.3 + d) * .6 + tone(f * 1.004, 'saw', .009, 4.7) * .4
        a = curve(x, (0, 0), (1.2, 1), (2.4, .2), (3.5, .9), (s, .1))
        ah, oo = formants(src, (800, 1), (1180, .7), (2850, .22)), formants(src, (340, 1.1), (820, .35), (2600, .10))
        return ah * a + oo * (1 - a) + band(noise(s), 2400, 5200) * .02
    v = voice(f, 0) + .62 * voice(f * 1.4983, .4) * env(len(x), (0, 0), (1.4, 0), (2.2, 1), (s, 1))
    return room(v * env(len(x), (0, 0), (.5, 1), (2.2, .75), (3.3, 1), (s, 0)), 3.6, .85, 4200, .03)
def chime(k):
    f = 660
    parts = [(i * .11, ring(2.4, [(f * r, 1), (f * r * 2.76, .3), (f * r * 5.4, .1)], 2.6), .8) for i, r in enumerate((1, 1.25, 1.5, 2, 2.5))]
    return room(at(3.2, *parts), 2.6, .5, 6000)


# name: (maker, variants, streamed)
ALL = dict(clang=(clang, 3), chip=(chip, 3), squish=(squish, 3), tear=(tear, 2), splash=(big_splash, 3), crash=(crash, 2), roar=(roar, 3), growl=(growl, 2), screech=(screech, 2),
           hiss=(hiss, 2), song=(song, 3), sneeze=(sneeze, 1), gulp=(gulp, 1), crack=(crack, 3), boom=(boom, 2), charge=(charge, 1), zap=(zap, 3), hum=(hum, 1), whisper=(whisper, 3), bell=(bell, 2),
           breath=(breath, 2), step=(step, 3), heart=(heart, 1), hail=(hail, 1), wind=(wind, 1), drone=(drone, 1), chime=(chime, 1), siren=(siren, 3))
STREAM = {'song', 'hail', 'wind', 'drone', 'hum'}


def save(job):
    name, y = job
    path = f'{OUT}/sounds/{name}.ogg'
    with tempfile.NamedTemporaryFile(suffix='.wav') as f:
        wavfile.write(f.name, R, (norm(y) * 32767).astype(np.int16))
        subprocess.run(['ffmpeg', '-v', 'error', '-y', '-i', f.name, '-ac', '1', '-c:a', 'libvorbis', '-q:a', '3', path], check=True)


def main():
    os.makedirs(f'{OUT}/sounds', exist_ok=True)
    only, jobs, table = sys.argv[1:], [], {}
    for name, (make, n) in ALL.items():
        files = [f'{name}{i + 1}' if n > 1 else name for i in range(n)]
        table[f'giant_{name}'] = {'sounds': [{'name': f'sableseas_giants:{f}', 'stream': True} if name in STREAM else f'sableseas_giants:{f}' for f in files], 'subtitle': f'subtitles.sableseas.giant_{name}'}
        if only and name not in only: continue
        for i, f in enumerate(files): jobs.append((f, high(make(i), 22)))
    with ThreadPoolExecutor() as pool: list(pool.map(save, jobs))
    with open(f'{OUT}/sounds.json', 'w') as f:
        json.dump(table, f, indent=2)
        f.write('\n')


main()
