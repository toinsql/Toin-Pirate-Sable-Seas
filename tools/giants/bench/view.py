"""Draws a giant with the shader of the game, without the game.
view.py whale out.png --cam 60,20,0,8 --pose pose.bin
cam: heading, height angle, target (x,y,z optional) and distance.
"""
import math, os, re, struct, sys, argparse
import numpy as np
import moderngl
from PIL import Image, ImageDraw, ImageFont

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, '..', '..', '..'))
RES = os.path.join(ROOT, 'src/main/resources/assets/sableseas')

FOG = '''
vec4 linear_fog(vec4 inColor, float d, float fogStart, float fogEnd, vec4 fogColor) {
    if (d <= fogStart) return inColor;
    float f = d < fogEnd ? smoothstep(fogStart, fogEnd, d) : 1.0;
    return vec4(mix(inColor.rgb, fogColor.rgb, f * fogColor.a), inColor.a);
}
'''


class Body:
    def __init__(self, name):
        b = open(f'{RES}/giants/{name}.body', 'rb').read()
        self.o = 0
        def r(fmt):
            v = struct.unpack_from('>' + fmt, b, self.o)
            self.o += struct.calcsize('>' + fmt)
            return v if len(v) > 1 else v[0]
        def s():
            n = r('H'); t = b[self.o:self.o + n].decode(); self.o += n
            return t
        assert r('i') == 0x47494131
        self.bones = []
        for _ in range(r('H')):
            self.bones.append((s(), r('h'), r('fff')))
        n = r('i')
        rec = np.frombuffer(b, dtype=np.dtype([('p', '>f4', 3), ('b', '>i2', 2), ('w', 'u1')]), count=n, offset=self.o)
        self.o += n * rec.dtype.itemsize
        self.p, self.b, self.w = rec['p'].astype('f4'), rec['b'].astype(int), rec['w'] / 255.
        self.cuts = r('H')
        self.hunks = []
        cd = np.dtype([('v', '>i4'), ('uv', '>f4', 2), ('n', 'i1', 3)])
        for _ in range(r('H')):
            part, flags, cut = s(), r('B'), r('h')
            nv = r('H'); vs = np.frombuffer(b, '>i4', nv, self.o); self.o += nv * 4
            groups = []
            for _ in range(2):
                nq = r('H')
                q = np.frombuffer(b, cd, nq * 4, self.o); self.o += nq * 4 * cd.itemsize
                groups.append(q)
            self.hunks.append((part, flags, cut, vs, groups[0], groups[1]))
        self.index = {x[0]: i for i, x in enumerate(self.bones)}

    def bind(self):
        return np.tile(np.eye(4)[None], (len(self.bones), 1, 1))

    def mesh(self, mats, dead=(), gone=()):
        """dead: cuts already flensed, gone: cuts already taken."""
        P = np.concatenate([self.p, np.ones((len(self.p), 1))], 1)
        A = np.einsum('nij,nj->ni', mats[self.b[:, 0]], P)[:, :3]
        B = np.einsum('nij,nj->ni', mats[self.b[:, 1]], P)[:, :3]
        w = self.w[:, None]
        V = A * w + B * (1 - w)
        out = []
        for part, flags, cut, vs, quads, hidden in self.hunks:
            bone = flags & 1
            if cut in gone or (bone and cut not in dead) or (not bone and cut in dead):
                continue
            use = [quads]
            if (dead or gone) and not bone:
                use.append(hidden)
            for q in use:
                if not len(q):
                    continue
                R = mats[self.b[q['v'], 0]][:, :3, :3]
                n = np.einsum('nij,nj->ni', R, q['n'] / 127.)
                rec = np.concatenate([V[q['v']], q['uv'], n], 1).reshape(-1, 4, 8)
                out.append((flags & 2, rec[:, [0, 1, 2, 0, 2, 3]].reshape(-1, 8)))
        solid = [x for f, x in out if not f]
        soft = [x for f, x in out if f]
        return (np.concatenate(solid) if solid else np.zeros((0, 8)), np.concatenate(soft) if soft else np.zeros((0, 8)))


def look(eye, to, up=(0, 1, 0)):
    f = np.array(to, float) - eye
    f /= np.linalg.norm(f)
    s = np.cross(f, up); s /= np.linalg.norm(s)
    u = np.cross(s, f)
    m = np.eye(4)
    m[0, :3], m[1, :3], m[2, :3] = s, u, -f
    return m


def persp(fov, asp, n, f):
    t = 1 / math.tan(math.radians(fov) / 2)
    return np.array([[t / asp, 0, 0, 0], [0, t, 0, 0], [0, 0, (f + n) / (n - f), 2 * f * n / (n - f)], [0, 0, -1, 0]])


class Stage:
    def __init__(self, w=1280, h=720):
        self.ctx = moderngl.create_standalone_context(backend='egl', require=330)
        self.size = (w, h)
        c = self.ctx
        self.ms = c.framebuffer([c.renderbuffer((w, h), 4, samples=4)], c.depth_renderbuffer((w, h), samples=4))
        self.fb = c.framebuffer([c.texture((w, h), 4)])
        def src(n):
            t = open(f'{RES}/shaders/core/{n}').read().replace('#version 150', '#version 330')
            return re.sub(r'#moj_import <fog.glsl>', FOG, t)
        vs = src('giant.vsh').replace('in ivec2 UV1;', '').replace('in ivec2 UV2;', '').replace('texelFetch(Sampler2, UV2 / 16, 0)', 'vec4(Ambient, 1.0)') \
            .replace('texelFetch(Sampler1, UV1, 0)', 'vec4(1.0)').replace('uniform sampler2D Sampler1;', 'uniform vec3 Ambient;').replace('uniform sampler2D Sampler2;', '')
        self.prog = c.program(vs, src('giant.fsh'))
        self.sky = c.program('#version 330\nin vec2 p; out vec2 q; void main(){q=p; gl_Position=vec4(p,.9999,1);}',
            '''#version 330
            in vec2 q; out vec4 o; uniform mat4 Inv; uniform vec3 Top; uniform vec3 Low; uniform float Night;
            float h(vec3 p){return fract(sin(dot(p,vec3(12.98,78.2,37.7)))*43758.5);}
            void main(){vec4 a=Inv*vec4(q,1,1); vec3 d=normalize(a.xyz/a.w); float k=smoothstep(-.02,.55,d.y);
            vec3 c=mix(Low,Top,k); if(Night>.5&&d.y>0.){vec3 g=floor(d*140.); if(h(g)>.996)c+=h(g+1.)*.8;} o=vec4(c,1);}''')
        self.skyv = c.vertex_array(self.sky, [(c.buffer(np.array([-1, -1, 3, -1, -1, 3], 'f4')), '2f', 'p')])
        self.water = c.program('''#version 330
            in vec2 p; out vec3 at; uniform mat4 VP; uniform vec3 Cam; uniform float T; uniform float Y;
            void main(){vec2 w=p+Cam.xz; float y=Y+.45*sin(w.x*.21+T)+.35*sin(w.y*.17-T*1.3+w.x*.09)+.16*sin(w.x*.6+w.y*.5+T*2.);
            at=vec3(w.x,y,w.y)-Cam; gl_Position=VP*vec4(at,1);}''',
            '''#version 330
            in vec3 at; out vec4 o; uniform vec3 Deep; uniform vec3 Low; uniform float Clear; uniform vec3 Sun; uniform float Far;
            void main(){vec3 n=normalize(cross(dFdy(at),dFdx(at))); if(n.y<0.)n=-n; vec3 v=normalize(-at);
            float f=pow(1.-max(dot(n,v),0.),3.); vec3 c=mix(Deep,Low,f*.8)*(.75+.35*n.x+.25*n.y)+pow(max(dot(n,normalize(Sun+v)),0.),90.)*.6;
            float d=length(at); c=mix(c,Low,smoothstep(Far*.4,Far,d)); o=vec4(c,mix(Clear,1.,max(f,smoothstep(20.,Far*.8,d))));}''')
        g = np.arange(-260, 261, 2.0)
        x, z = np.meshgrid(g, g, indexing='ij')
        v = np.stack([x, z], 2)
        q = np.concatenate([v[:-1, :-1], v[1:, :-1], v[1:, 1:], v[:-1, :-1], v[1:, 1:], v[:-1, 1:]], 2).reshape(-1, 2)
        self.sea = c.vertex_array(self.water, [(c.buffer(q.astype('f4')), '2f', 'p')])
        self.tex = {}
        self.plain = c.program('#version 330\nin vec3 p; in vec3 c; out vec3 k; out vec3 at; uniform mat4 VP; uniform vec3 Cam; void main(){k=c; at=p-Cam; gl_Position=VP*vec4(at,1);}',
            '#version 330\nin vec3 k; in vec3 at; out vec4 o; uniform vec3 Ambient; void main(){vec3 n=normalize(cross(dFdx(at),dFdy(at))); o=vec4(k*Ambient*(.6+.3*n.y+.12*n.x),1);}')

    def load(self, name):
        if name not in self.tex:
            r = []
            for suf in ('', '_glow'):
                im = Image.open(f'{RES}/textures/giants/{name}{suf}.png').convert('RGBA')
                t = self.ctx.texture(im.size, 4, im.tobytes())
                t.filter = (moderngl.NEAREST, moderngl.NEAREST)
                r.append(t)
            self.tex[name] = r
        return self.tex[name]

    def shot(self, things, eye, to, fov=60, sea=0.0, time=3.0, mood='day', wet=.6, glow=1.0, boxes=(), clear=.62, fog=None, water=True, hide=None):
        """things: (name, solid, soft, extra) meshes already in the world."""
        c = self.ctx
        moods = dict(day=((.42, .60, .98), (.72, .83, 1.0), (.10, .26, .46), (1, 1, 1), 0, (.2, 1, -.7), (-.2, 1, .7)),
                     dusk=((.16, .14, .30), (.86, .42, .28), (.07, .11, .22), (.82, .66, .66), 0, (.2, 1, -.7), (-.2, 1, .7)),
                     night=((.012, .015, .04), (.04, .06, .12), (.012, .03, .07), (.30, .34, .46), 1, (.2, 1, -.7), (-.2, 1, .7)),
                     storm=((.20, .23, .28), (.36, .40, .45), (.06, .12, .16), (.62, .66, .72), 0, (.2, 1, -.7), (-.2, 1, .7)),
                     deep=((.02, .11, .20), (.03, .17, .29), (.04, .22, .38), (.62, .78, .86), 0, (.2, 1, -.7), (-.2, 1, .7)))
        top, low, deep, amb, night, l0, l1 = moods[mood]
        eye = np.array(eye, float)
        V = look(eye, to)
        P = persp(fov, self.size[0] / self.size[1], .1, 1200)
        VP = P @ V
        far = fog or (110 if mood == 'deep' else 420)
        n0, n1 = np.array(l0, float) / np.linalg.norm(l0), np.array(l1, float) / np.linalg.norm(l1)
        self.ms.use()
        c.clear(0, 0, 0, 1, depth=1)
        c.disable(moderngl.BLEND | moderngl.CULL_FACE)
        c.disable(moderngl.DEPTH_TEST)
        self.sky['Inv'].write(np.linalg.inv(VP).T.astype('f4').tobytes())
        self.sky['Top'].value, self.sky['Low'].value, self.sky['Night'].value = top, low, night
        self.skyv.render()
        c.enable(moderngl.DEPTH_TEST)
        if len(boxes):
            data = []
            for lo, hi, col in boxes:
                lo, hi = np.array(lo, float), np.array(hi, float)
                for ax in range(3):
                    for s in (0, 1):
                        q = np.zeros((4, 3)); a, b = (ax + 1) % 3, (ax + 2) % 3
                        q[:, ax] = (lo, hi)[s][ax]
                        q[:, a] = [lo[a], hi[a], hi[a], lo[a]]; q[:, b] = [lo[b], lo[b], hi[b], hi[b]]
                        for i in (0, 1, 2, 0, 2, 3):
                            data.append([*q[i], *col])
            self.plain['VP'].write(VP.T.astype('f4').tobytes()); self.plain['Cam'].value = tuple(eye); self.plain['Ambient'].value = amb
            c.vertex_array(self.plain, [(c.buffer(np.array(data, 'f4')), '3f 3f', 'p', 'c')]).render()
        p = self.prog
        p['ProjMat'].write(P.T.astype('f4').tobytes()); p['ModelViewMat'].write(V.T.astype('f4').tobytes())
        for k, v in dict(Ambient=amb, ColorModulator=(1, 1, 1, 1), Light0_Direction=tuple(n0), Light1_Direction=tuple(n1), FogStart=far * .45 if mood != 'deep' else -8., FogEnd=far,
                         FogColor=(*low, 1.), Sea=(sea - eye[1], time, eye[0] % 512, eye[2] % 512), Hide=(wet, glow, 0, 0)).items():
            if k in p:
                p[k].value = v
        def draw(mesh, name, col=(1, 1, 1, 1)):
            if not len(mesh):
                return
            t = self.load(name)
            t[0].use(0); t[1].use(3)
            p['Sampler0'].value, p['Sampler3'].value = 0, 3
            m = mesh.astype('f4').copy()
            m[:, :3] -= eye
            full = np.concatenate([m, np.tile(np.array(col, 'f4'), (len(m), 1))], 1)
            c.vertex_array(p, [(c.buffer(full.astype('f4')), '3f 2f 3f 4f', 'Position', 'UV0', 'Normal', 'Color')]).render()
        c.enable(moderngl.CULL_FACE)
        for name, solid, soft, extra in things:
            if extra.get('ghost'):
                continue
            p['Hide'].value = extra.get('hide', (wet, glow, 0, 0))
            draw(solid, name)
        c.enable(moderngl.BLEND)
        def sea_():
            c.disable(moderngl.CULL_FACE)
            w = self.water
            w['VP'].write(VP.T.astype('f4').tobytes()); w['Cam'].value = tuple(eye); w['T'].value = time; w['Y'].value = sea
            w['Deep'].value, w['Low'].value, w['Clear'].value, w['Sun'].value, w['Far'].value = deep, low, clear, tuple(n0), far
            self.sea.render()
        if water and mood != 'deep':
            sea_()
        c.enable(moderngl.CULL_FACE)
        for name, solid, soft, extra in things:
            p['Hide'].value = extra.get('hide', (wet, glow, .5, 0))
            if extra.get('ghost'):
                # Depth first, so that only its nearest side is seen through.
                p['Hide'].value = extra['hide']
                self.ms.color_mask = (False,) * 4
                draw(solid, name)
                self.ms.color_mask = (True,) * 4
                c.depth_func = '<='
                draw(solid, name)
                c.depth_func = '<'
            draw(soft, name)
        c.copy_framebuffer(self.fb, self.ms)
        im = Image.frombytes('RGB', self.size, self.fb.read(components=3)).transpose(Image.FLIP_TOP_BOTTOM)
        return im


def person(x, y, z):
    """Two blocks tall, for scale."""
    return [((x - .25, y, z - .12), (x + .25, y + .75, z + .12), (.2, .25, .6)), ((x - .5, y + .75, z - .12), (x + .5, y + 1.4, z + .12), (.1, .6, .65)), ((x - .25, y + 1.4, z - .25), (x + .25, y + 1.9, z + .25), (.75, .55, .42))]


def ship(x, y, z):
    """Rough hull of a 36 block ship, for scale."""
    b = []
    for i in range(18):
        k = 1 - abs((i - 8) / 10) ** 3
        w = 4.5 * max(.25, k)
        b.append(((x - w, y - 2.5, z - 18 + i * 2), (x + w, y + 3.2, z - 16 + i * 2), (.45, .31, .18)))
    for q in (-8, 6):
        b.append(((x - .4, y + 3, z + q - .4), (x + .4, y + 22, z + q + .4), (.35, .25, .16)))
        b.append(((x - 6, y + 11, z + q + .6), (x + 6, y + 20, z + q + .8), (.12, .12, .14)))
    return b


def sheet(images, cols, labels=None, path='out.png', scale=1.0):
    w, h = images[0].size
    w2, h2 = int(w * scale), int(h * scale)
    rows = math.ceil(len(images) / cols)
    s = Image.new('RGB', (cols * w2, rows * h2))
    d = ImageDraw.Draw(s)
    font = ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf', max(14, h2 // 24))
    for i, im in enumerate(images):
        x, y = i % cols * w2, i // cols * h2
        s.paste(im.resize((w2, h2), Image.LANCZOS), (x, y))
        if labels and labels[i]:
            for o in ((1, 1), (-1, 1), (1, -1), (-1, -1)):
                d.text((x + 12 + o[0], y + 8 + o[1]), labels[i], font=font, fill=(0, 0, 0))
            d.text((x + 12, y + 8), labels[i], font=font, fill=(255, 255, 255))
    s.save(path)
    return s


def orbit(target, yaw, pitch, dist):
    a, b = math.radians(yaw), math.radians(pitch)
    return np.array(target) + dist * np.array([math.sin(a) * math.cos(b), math.sin(b), math.cos(a) * math.cos(b)])


if __name__ == '__main__':
    q = argparse.ArgumentParser()
    q.add_argument('name'); q.add_argument('out')
    q.add_argument('--dist', type=float, default=0)
    q.add_argument('--mood', default='day')
    q.add_argument('--size', default='960x540')
    q.add_argument('--views', default='40,14;90,4;180,20;0,6;90,-25;60,60')
    q.add_argument('--target', default='')
    q.add_argument('--water', type=int, default=0)
    q.add_argument('--cols', type=int, default=2)
    q.add_argument('--dead', type=int, default=0)
    a = q.parse_args()
    w, h = map(int, a.size.split('x'))
    st = Stage(w, h)
    B = Body(a.name)
    dead = set(range(0, B.cuts, 2)) if a.dead else ()
    so, sf = B.mesh(B.bind(), dead)
    P = np.concatenate([so, sf])[:, :3]
    lo, hi = P.min(0), P.max(0)
    mid = np.array([float(x) for x in a.target.split(',')]) if a.target else (lo + hi) / 2
    dist = a.dist or np.linalg.norm(hi - lo) * .78
    ims = []
    man = person(hi[0] + 2, 0, hi[2] * .3)
    for v in a.views.split(';'):
        y, p = map(float, v.split(','))
        ims.append(st.shot([(a.name, so, sf, {})], orbit(mid, y, p, dist), mid, water=bool(a.water), mood=a.mood, boxes=man, fog=2000))
    sheet(ims, a.cols, path=a.out)
