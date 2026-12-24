"""Desenha a textura de espuma da praia (sem arquivo de terceiros), que emenda nos quatro lados.
   python3 tools/surf/foam_texture.py src/main/resources/assets/sableseas/textures/surf/foam.png
Canais: R espuma cheia, G renda (a rede que sobra quando a espuma rala), B riscos, A bolhas finas.
"""
import sys
import numpy as np
from PIL import Image
from scipy.spatial import cKDTree
from scipy.ndimage import gaussian_filter, map_coordinates

N = 512
rng = np.random.default_rng(7411)
yy, xx = np.mgrid[0:N, 0:N].astype(np.float64)


def noise(beta, lo, hi, sx=1.0, sy=1.0):
    """Ruído periódico por espectro, normalizado."""
    f = np.fft.fftfreq(N) * N
    kx, ky = np.meshgrid(f * sx, f * sy)
    k = np.hypot(kx, ky)
    amp = np.where((k >= lo) & (k <= hi), np.maximum(k, 1) ** -beta, 0)
    v = np.fft.ifft2(amp * np.exp(2j * np.pi * rng.random((N, N)))).real
    return (v - v.mean()) / v.std()


def cells(count, warp):
    """Distância à parede das células de um Voronoi periódico, com as coordenadas deformadas."""
    p = rng.random((count, 2)) * N
    tiled = np.concatenate([p + np.array([i, j]) * N for i in (-1, 0, 1) for j in (-1, 0, 1)])
    x = xx + warp * noise(1.6, 2, 24)
    y = yy + warp * noise(1.6, 2, 24)
    d, _ = cKDTree(tiled).query(np.stack([y.ravel(), x.ravel()], 1), k=3)
    d = d.reshape(N, N, 3)
    return d[..., 1] - d[..., 0], d[..., 0]


def level(v, lo, hi):
    lo, hi = np.percentile(v, [lo, hi])
    return np.clip((v - lo) / (hi - lo), 0, 1)


# Renda: três tamanhos de célula, com fios mais grossos onde o ruído largo pede.
thick = level(gaussian_filter(noise(1.4, 1, 10), 3, mode='wrap'), 2, 98)
lace = np.zeros((N, N))
for count, warp, width, gain in ((70, 13, 9.0, 1.0), (260, 7, 4.6, .82), (900, 4, 2.4, .56)):
    edge, _ = cells(count, warp)
    lace = np.maximum(lace, gain * np.exp(-(edge / (width * (.45 + 1.1 * thick))) ** 1.4))
lace = lace * (.55 + .45 * thick) + .10 * level(noise(.7, 20, 200), 5, 95)
lace = level(lace, 1, 99.5)

# Espuma cheia: grumos feitos de bolhas de vários tamanhos.
froth = np.zeros((N, N))
for count, warp, gain in ((500, 5, .9), (1800, 3, .7), (6000, 1.5, .5)):
    _, near = cells(count, warp)
    froth += gain * np.sqrt(np.clip(1 - (near / np.percentile(near, 97)) ** 2, 0, 1))
froth = level(froth + .75 * level(noise(1.1, 2, 60), 1, 99) + .35 * lace, 1, 99)

# Riscos: ruído esticado, para a água que escorre na parede da onda.
streak = level(gaussian_filter(np.abs(noise(.9, 4, 180, 1, 9)), .7, mode='wrap'), 8, 99)
streak = np.clip(1.15 * streak * (.35 + .65 * level(noise(1.2, 2, 20, 1, 3), 2, 98)), 0, 1)

_, near = cells(9000, 1.0)
bubbles = level(1 - near + .8 * noise(.4, 40, 250), 2, 99)

out = np.stack([froth, lace, streak, bubbles], -1)
Image.fromarray((out * 255 + .5).astype(np.uint8), 'RGBA').save(sys.argv[1], optimize=True)
