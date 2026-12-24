"""Breaking wave and swash, made from filtered noise. Requires numpy and ffmpeg. Run from the repository root."""
from pathlib import Path
import subprocess as sp
import numpy as np

RATE = 32000
OUT = Path("src/main/resources/assets/sableseas/sounds")


def band(x, lo, hi, order=4):
    f = np.fft.rfftfreq(len(x), 1 / RATE)
    gain = 1 / np.sqrt((1 + (lo / np.maximum(f, 1)) ** order) * (1 + (f / hi) ** order))
    return np.fft.irfft(np.fft.rfft(x) * gain, n=len(x))


def unit(x):
    return x / x.std()


def swell(t, rise, hold, fall):
    """Fast in, slow out."""
    return np.where(t < rise, (t / rise) ** 2, np.where(t < rise + hold, 1, np.exp(-(t - rise - hold) / fall)))


def bubbles(rng, t, count, start, spread, lo, hi):
    """Each bubble rings for a few milliseconds and rises in pitch as it closes."""
    y = np.zeros(len(t))
    for _ in range(count):
        at = start + rng.gamma(2, spread / 2)
        f, life = np.exp(rng.uniform(np.log(lo), np.log(hi))), rng.uniform(.006, .03)
        i = int(at * RATE)
        n = min(int(life * 6 * RATE), len(t) - i)
        if n <= 0:
            continue
        s = np.arange(n) / RATE
        y[i:i + n] += rng.uniform(.2, 1) * np.sin(2 * np.pi * f * s * (1 + 4 * s)) * np.exp(-s / life) * np.minimum(1, s / .001)
    return y


def save(name, x, rms):
    edge = np.minimum(1, np.minimum(np.arange(len(x)), np.arange(len(x))[::-1]) / (RATE * .02))
    y = .89 * np.tanh(x * edge * rms / (.89 * x.std()))
    sp.run(["ffmpeg", "-v", "error", "-y", "-f", "f32le", "-ar", str(RATE), "-ac", "1", "-i", "-", "-c:a", "libvorbis",
            "-q:a", "4", str(OUT / (name + ".ogg"))], input=y.astype("<f4").tobytes(), check=True)
    print(name, round(len(y) / RATE, 2), "s, peak", round(abs(y).max(), 2))


for i in range(3):
    rng = np.random.default_rng(910 + i)
    t = np.arange(int(RATE * 4.6)) / RATE
    noise = rng.standard_normal(len(t))
    flutter = 1 + .35 * unit(band(rng.standard_normal(len(t)), .6, 9))
    hit = .34 + .07 * i
    late = np.maximum(t - hit, 0)
    # The lip pours over, hits with a boom and turns into a wide roar that darkens as it spreads.
    pour = .30 * unit(band(noise, 900, 6500)) * np.where(t < hit, (t / hit) ** 2, np.exp(-late / .5))
    boom = 1.25 * unit(band(noise, 34, 120)) * np.where(t < hit, 0, (1 - np.exp(-late / .03)) * np.exp(-late / .55))
    body = 1.0 * unit(band(noise, 110, 900)) * np.where(t < hit, 0, (1 - np.exp(-late / .06)) * np.exp(-late / 1.05))
    crash = .62 * unit(band(noise, 800, 7500)) * np.where(t < hit, 0, (1 - np.exp(-late / .05)) * np.exp(-late / .75))
    fizz = .17 * unit(band(noise, 3500, 13000)) * np.where(t < hit, 0, (1 - np.exp(-late / .4)) * np.exp(-late / 1.5))
    save("surf_break%d" % (i + 1), (pour + boom + (body + crash) * flutter + fizz
                                    + .5 * bubbles(rng, t, 420, hit, 1.3, 260, 1900)) * np.minimum(1, (t[-1] - t) / .8), .13)

for i in range(2):
    rng = np.random.default_rng(930 + i)
    t = np.arange(int(RATE * 4.2)) / RATE
    noise = rng.standard_normal(len(t))
    up = unit(band(noise, 500, 5200)) * swell(t, .7, .25, .55)
    fizz = unit(band(noise, 3200, 13500)) * swell(t, 1.1, .3, 1.0)
    back = .35 * unit(band(noise, 260, 1500)) * np.exp(-((t - 2.5) / .7) ** 2)
    save("surf_wash%d" % (i + 1), (.8 * up + .5 * fizz + back + .35 * bubbles(rng, t, 700, .5, 1.7, 700, 4200))
         * np.minimum(1, (t[-1] - t) / .7), .085)
