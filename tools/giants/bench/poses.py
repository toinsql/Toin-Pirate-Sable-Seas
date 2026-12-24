"""poses.py name Anim out.png "spec;spec" [--cam yaw,pitch,dist] [--target x,y,z] [--mood day] [--water 1] [--ship x,y,z] : one picture per pose, drawn with the animation of the game."""
import argparse, subprocess, sys, os
import numpy as np
from view import *

TMP = f'/tmp/_pose{os.getpid()}.bin'
POSE = os.environ.get('POSER', '/home/claude/bench/pose.sh')


def poses(body, anim, specs):
    subprocess.run([POSE, anim, TMP, specs], check=True, stdout=subprocess.DEVNULL)
    f = np.fromfile(TMP, '<f4').reshape(-1, len(body.bones), 3, 4)
    m = np.zeros((f.shape[0], f.shape[1], 4, 4))
    m[:, :, :3] = f
    m[:, :, 3, 3] = 1
    return m


if __name__ == '__main__':
    q = argparse.ArgumentParser()
    q.add_argument('name'); q.add_argument('anim'); q.add_argument('out'); q.add_argument('specs')
    q.add_argument('--cam', default='40,12,70'); q.add_argument('--target', default='0,0,0'); q.add_argument('--mood', default='day')
    q.add_argument('--water', type=int, default=1); q.add_argument('--ship', default=''); q.add_argument('--man', default=''); q.add_argument('--size', default='960x540')
    q.add_argument('--cols', type=int, default=2); q.add_argument('--sea', type=float, default=0); q.add_argument('--clear', type=float, default=.62)
    q.add_argument('--dead', default=''); q.add_argument('--fov', type=float, default=60)
    a = q.parse_args()
    w, h = map(int, a.size.split('x'))
    st = Stage(w, h)
    B = Body(a.name)
    cams = [tuple(map(float, c.split(','))) for c in a.cam.split(';')]
    tg = [np.array([float(x) for x in t.split(',')]) for t in a.target.split(';')]
    box = []
    if a.ship: box += ship(*map(float, a.ship.split(',')))
    if a.man: box += person(*map(float, a.man.split(',')))
    dead = set(map(int, a.dead.split(','))) if a.dead else ()
    ms = poses(B, a.anim, a.specs)
    n = max(len(ms), len(cams))
    ims = []
    for i in range(n):
        so, sf = B.mesh(ms[i % len(ms)], dead)
        y, p, d = cams[i % len(cams)]
        t = tg[i % len(tg)]
        ims.append(st.shot([(a.name, so, sf, {})], orbit(t, y, p, d), t, sea=a.sea, mood=a.mood, boxes=box, water=bool(a.water), clear=a.clear, fov=a.fov))
    sheet(ims, a.cols, path=a.out)
